# 构建与测试指南 (BUILD_GUIDE.md)

## 环境要求

- **JDK**: Java 21 (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`)，编译目标字节码为 Java 17。
- **Android SDK**: `compileSdk = 35`、`minSdk = 26`、`targetSdk = 35`、`buildToolsVersion = "35.0.0"`。
- **Gradle Wrapper**: Gradle `8.11.1`（通过 `./gradlew` 执行）。

## 镜像仓库配置说明

`settings.gradle.kts` 使用 `google()` 与 Google 官方 Maven Central 镜像 `https://maven-central.storage-download.googleapis.com/maven2/`；Robolectric 单测同步配置了该镜像属性以确保离线/限流环境稳定解析依赖。

## 常用构建与测试命令

```bash
# 运行全模块单元测试与 Compose Robolectric UI 测试
./gradlew testDebugUnitTest --continue

# 编译生成可安装 Debug APK
./gradlew assembleDebug

# 生成 APK 位置
# app/build/outputs/apk/debug/app-debug.apk
```

## APK 安装与签名验证

```bash
# 使用 apksigner 校验签名
/opt/android-sdk/build-tools/35.0.0/apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk

# 查看 APK 包名与 SDK 信息
/opt/android-sdk/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -n 20

# 通过 ADB 安装到真机或模拟器
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
