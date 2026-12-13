# 架构

本仓库只解决「怎么连上床垫、怎么发同一套二进制命令」。账号 HTTP、登录态、品牌 UI 全部留在各 App 仓库。

## 仓库边界

```text
mattress-device-core     本仓库，可交给任何一家（纯硬件）
eon-android              公司 B：UI + 自己的 HTTP + 注入 MqttAuth
MJMattress / sennix      公司 A：同上，后续再接 core
```

交 EON 源码时给 `eon-android` + 本仓库。不要把两个 App 放进同一个 git 仓库。

## 分层

```text
App (Compose / ViewModelScope)
    │  注入：扫描名过滤、MqttAuth、账号 Repository
    ▼
DeviceClient
    ├─ ble: BleSession → 每次连接新建 BleConnection（独立 callback，用完即关）
    └─ mqtt: MqttSession → 每次连接新建 MqttConnection
            │
            ▼
MattressCommands / MattressParser    :protocol
```

BLE 和 MQTT 是两条通道，互不抢写、互不因失败而关掉另一条。近场还是远程由 App 决定。

## 协议（两家硬件共用）

下行 `A5 A5 | CMD | LEN | DATA | CHECKSUM | 5E`  
上行 `B5 B5 | …`  
枕头在 CMD 前加设备码 `0x01`，用 `decodePillow` / `parsePillow`，不要靠 `bytes[2]==0x01` 猜测。  
昵称按现网单字节（`Char.code & 0xFF`）；Wi‑Fi SSID/密码用 UTF-8。

MQTT topic 默认：

- `mattress/device/{mac}/command`
- `mattress/device/{mac}/telemetry`
- `mattress/device/{mac}/presence`

broker、clientId、username、password 由 App 注入。`ssl://` 走 TLS。`tcp://` 必须 `allowCleartext = true`，否则连接直接失败。Android 9+ 还要在 App 的 `networkSecurityConfig` 里允许该明文 broker。

## 权限与 MQTT 进程

库 Manifest **会合并** BLE / 网络权限：`INTERNET`、`ACCESS_NETWORK_STATE`、API 31+ 的 `BLUETOOTH_SCAN`（`neverForLocation`）与 `BLUETOOTH_CONNECT`，以及 API 30 及以下的 `BLUETOOTH` / `BLUETOOTH_ADMIN` / `ACCESS_FINE_LOCATION`。扫描策略（名字过滤、ScanFilter）仍由 App 注入，不在库里写死品牌。

运行时权限弹窗必须由 App 发起，库无法代申请。API 26–30 扫描仍要定位权限。只走 MQTT、不扫描的 App 可在自身 Manifest 里 `tools:node="remove"` 掉 `ACCESS_FINE_LOCATION` 和 BLE 权限；不为此拆模块。

不嵌入 Paho Android `MqttService`（官方包停更、还依赖 Support 库）。MQTT 用 `mqttv3` 直连：订阅成功后才报 Connected，断线且 `automaticReconnect=true` 时会重新 subscribe，网络恢复时 `reconnect()`。进程被杀或 Doze 下的保活由 App 自己的前台服务负责。

枕头设备：`client.ble.connect(address, FrameKind.Pillow)` / `client.mqtt.connect(mac, auth, FrameKind.Pillow)`，不要靠 `bytes[2]==0x01` 猜测。

## App 最小用法

```kotlin
val client = DeviceClient(context, viewModelScope) { name ->
    name?.startsWith("MJ") == true || name?.contains("EON") == true
}

client.ble.connect(address)
val bleResult = client.ble.send(MattressCommands.queryWorkMode())

client.mqtt.connect(
    mac = mac,
    auth = MqttAuth(
        brokerUri = broker,
        clientId = "app-$userId-$rand",
        username = "app-$userId",
        password = token,
        allowCleartext = broker.startsWith("tcp://"),
    ),
)
val mqttResult = client.mqtt.send(MattressCommands.queryWorkMode())
```

读状态（持续）：

- BLE：`client.ble.connection`（Idle / Connecting / Connected / Failed / Disconnected）
- MQTT：`client.mqtt.link.connection`，另有 `presenceOnline`

读事件（一次性，做 Toast / 日志；**先 collect 再 connect**）：

```kotlin
viewModelScope.launch {
    client.ble.linkEvents.collect { event ->
        when (event) {
            is LinkEvent.Connected -> { }
            is LinkEvent.ConnectFailed -> { }
            is LinkEvent.Disconnected -> { }
            is LinkEvent.SendSucceeded -> { }
            is LinkEvent.SendFailed -> { }
            else -> { }
        }
    }
}
```

MQTT 同样 collect `client.mqtt.linkEvents`。`send()` 仍返回 `Result`，调用处也可以直接判断。

## 个人开发依赖方式

不用 Maven。两个 App 用 `includeBuild("../mattress-device-core")` 直接编源码。
