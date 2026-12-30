# 输入法快切 (ImeQuickSwitch)

一款轻量、免 Root 的 Android 快捷开关应用，用于在控制中心（Quick Settings）一键按顺序轮流切换多个输入法。

## 功能特性

- **控制中心快捷开关 (`TileService`)**：下拉控制中心点击「切换输入法」圆形图标，即可在已选输入法间循环切换，并实时显示当前输入法名称。
- **长按直达配置**：长按快捷开关图标可直接打开应用配置页面。
- **自定义轮换列表与顺序**：在应用内自由勾选参与轮流切换的输入法，并通过 `↑` / `↓` 调整切换顺序；勾选未启用的输入法时，切换时会自动启用。
- **零第三方依赖**：纯 Android SDK 实现，APK 体积仅约 30 KB，支持浅色 / 深色模式自适应。

## 权限说明

切换默认输入法需要 `WRITE_SECURE_SETTINGS` 权限（免 Root，只需通过电脑 ADB 授权一次，重启后持续有效）：

```bash
adb shell pm grant com.imequickswitch.app android.permission.WRITE_SECURE_SETTINGS
```

## 构建方式

需要 JDK 17+ 与 Android SDK（`platforms/android-36` 和 `build-tools/36.0.0`，或按需调整 `build.ps1` 中的版本号）：

```powershell
$env:JAVA_HOME = "<path-to-jdk>"
$env:ANDROID_HOME = "<path-to-android-sdk>"
pwsh -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

构建产物位于 `build/ImeQuickSwitch.apk`。
