# SennixCore Android App

完整安卓客户端源码，当前版本 1.0.12。仓库同时包含 App 和它依赖的硬件公共库，首次 clone 无需再下载其他源码仓库。

`develop/原有服务器` 分支使用与 iOS 正常连接一致的原有服务器：HTTP API 为 `http://47.107.92.138:18080/`，MQTT 为 `tcp://47.107.92.138:11883`。安卓 MQTT 首次连接和重连共用这一地址。

```text
MJMattress/             Android App（在 Android Studio 中打开此目录）
mattress-device-core/   BLE、MQTT、硬件协议公共库
```

这两个目录必须保持同级：App 通过 `includeBuild("../mattress-device-core")` 引用公共库。

## 编译环境

- Android Studio：安装支持 Android Gradle Plugin 9.1.1 的版本。
- JDK 21：用于运行 Gradle。Android Studio 自带的 JBR 21 也可使用。
- JDK 17：公共库 `protocol` 模块的 Java toolchain。请另行安装，并让 Gradle 能发现它；必要时在个人 `~/.gradle/gradle.properties` 中设置 `org.gradle.java.installations.paths` 为本机 JDK 17 路径。
- Android SDK Platform API 37、Build Tools 36.0.0、Platform Tools；Android Studio 同步时可提示补装缺失组件。
- Gradle 9.6.0 已由仓库中的 Wrapper 固定，无需单独安装 Gradle。
- 首次构建需要联网下载 Gradle 和 Google Maven、Maven Central、JitPack 依赖。Wrapper 当前使用腾讯镜像；若所在网络无法访问，可将两个工程的 `gradle/wrapper/gradle-wrapper.properties` 中 `distributionUrl` 改为 `https\://services.gradle.org/distributions/gradle-9.6.0-bin.zip`，保留 SHA-256 校验值。

## 获取与打开

```bash
git clone https://github.com/niuniu0214wang-afk/android-app.git
cd android-app
```

在 Android Studio 中打开 **MJMattress** 目录，设置 Gradle JDK 为 21，再执行 Sync。SDK 路径由 Android Studio 写入 `MJMattress/local.properties`，也可复制 `local.properties.example` 后修改 `sdk.dir`。公共库被 App 包含构建时使用同一 SDK；单独打开公共库时，也需要为公共库配置本地 SDK 路径。

## 命令行编译

先设置本机 `JAVA_HOME` 指向 JDK 21，并配置 Android SDK（`ANDROID_HOME` 或 `local.properties`）。

Windows PowerShell：

```powershell
cd MJMattress
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

macOS / Linux：

```bash
cd MJMattress
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

调试 APK：`MJMattress/app/build/outputs/apk/debug/app-debug.apk`。调试版使用自动生成的本机 debug 签名，包名为 `com.sennixcore.app.debug`，不需要正式签名密钥。最低支持 Android 8.0（API 26）。

公共库单元测试：

```powershell
cd ../mattress-device-core
.\gradlew.bat :protocol:test :device:testDebugUnitTest
```

macOS / Linux 将上述 ` .\gradlew.bat` 替换为 `./gradlew`。

## 正式版签名

正式包名为 `com.sennixcore.app`。已有 App 升级需要使用原有签名：向项目负责人单独获取 `mattress.p12`，放到 `MJMattress/`，并在该目录的 `local.properties` 中填写示例文件列出的三个 `MATTRESS_*` 字段，然后执行 `:app:assembleRelease` 或 `:app:bundleRelease`。

`setup-release-signing.ps1` 用于首次生成新签名，仅适用于明确需要新签名的情况；已有产品升级请使用原密钥。

本仓库忽略本地 SDK 路径、签名密钥和密码、IDE 配置、构建缓存、APK 及旧源码压缩包。后端服务不包含在此仓库；App 的接口地址沿用源码配置，编译不需要运行后端，登录与联网功能需要后端服务可用。

## 更新源码

```bash
git pull --ff-only
```

再按以上步骤同步和编译即可。
