# 计划

目标顺序：**先交 EON v1，Sennix 工程重构后置。** 协议与传输现在就落在本仓库。云账号的 HTTP 等接口列表到齐后再写在 `eon-android`，不进 core。

## 已完成（本仓库骨架）

- [x] 独立 git 仓库 `mattress-device-core`
- [x] `:protocol` 组包/拆包/命令/领域事件（去掉全局 `GlobalMattressUser`）
- [x] `:device` BLE / MQTT **独立会话**（不互相抢通道）
- [x] 架构说明与本计划
- [x] `:protocol` 单测（组包、F0 昵称、E0/F6/F7/E7/F8/F1、枕头、presence）
- [x] GATT 写队列、MTU 失败仍 discover、CCC 串行写
- [x] `send(): Result<Unit>`；MQTT 连接失败不影响 BLE
- [x] Kotlin 2.4.20 / coroutines 1.11.0
- [x] MQTT 订阅完成后再 Connected；重连补订阅；shutdown 关闭 in-flight client
- [x] BLE 等 GATT close 后再连；通知 copy；RX 拼帧；超 MTU 写拒绝
- [x] 库 Manifest 合并 BLE 权限；不嵌入已停更的 Paho `MqttService`

## 下一步（仍在 core，不依赖 UI 稿）

1. 用真机或现有 Sennix 抓包核对：E0 左右床、F6 通道偏移、E7 心率下标、F1 用户回包。解析以真机为准，改 parser 不改 App。
2. 补 OTA 组包（现 Sennix 有下行、回包仍是注释）。EON v1 不做 OTA UI。
3. 需要时加 `DeviceCapability`（是否 MQTT、气囊路数、是否枕头），避免 App 里散落 `if (model)`。

## EON v1（另开 `eon-android`，等 UI 和接口列表）

你提供完整 UI 和 HTTP 列表之后再开工。App 侧预期：

- 单 Activity + Compose + Hilt + Navigation
- `includeBuild` 本仓库
- 登录/绑定走 EON 自己的 `AccountRepository`
- 登录成功后组 `MqttAuth`，MJ-06/08 同类机型走配网 + MQTT
- 扫描过滤、主题、文案全部留在 EON 仓

在此之前 **不要** 把 Sennix 的 Retrofit 接口拷进 EON 或 core。

## Sennix（后置）

- EON v1 发出去之后，MJMattress `includeBuild` 本仓库，删掉仓内 `MattressCommands` / `KBluetoothManager` / `PureMqttHelper` 重复实现。
- 单 Activity、Hilt、去掉 EventBus 再往后排。
- 联调若发现协议 bug：**只改本仓库**。Sennix 未接 core 前仍用旧代码对照。

## 不做

- 把两个 App 合并成一个工程
- Core 上 Maven / 私服（个人开发不需要）
- 在 core 里写死 `47.107.92.138` 或任何一家的账号域名
