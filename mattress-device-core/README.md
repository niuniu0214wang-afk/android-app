# mattress-device-core

智能床垫硬件公共库：二进制协议、BLE、MQTT。不含任何 App 的 UI、账号接口、品牌资源。

BLE 与 MQTT 是独立会话，App 分别调用 `client.ble` / `client.mqtt`。

## 模块

| 模块 | 坐标 | 说明 |
|---|---|---|
| `:protocol` | `com.mattress.device:protocol:0.1.0` | 纯 Kotlin：组包、拆包、命令、领域事件 |
| `:device` | `com.mattress.device:device:0.1.0` | Android Library：扫描、BleSession、MqttSession |

## App 里怎么引用

```kotlin
includeBuild("../mattress-device-core")
// implementation("com.mattress.device:device:0.1.0")
```

```kotlin
val client = DeviceClient(context, viewModelScope, nameFilter)
viewModelScope.launch { client.ble.linkEvents.collect { /* Connected / ConnectFailed / Disconnected / Send* */ } }
client.ble.connect(macAddress)
val sent = client.ble.send(MattressCommands.queryWorkMode())
```

库会合并 BLE / 网络权限，运行时申请仍由 App 做。MQTT 不使用 Paho `MqttService`，后台保活由 App 前台服务负责。枕头设备传 `FrameKind.Pillow`。

## 文档

- [架构](docs/ARCHITECTURE.md)
- [计划](docs/PLAN.md)
- [控制盒协议](docs/control-box-protocol.md)

## 本地检查

```bash
./gradlew :protocol:test :device:test
```
