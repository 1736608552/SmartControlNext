# SmartControlNext（智控插座）

基于 **Kotlin + Jetpack Compose + Material 3 + Room + DataStore + Paho MQTT v3** 全新重构的现代化 Android 智能插座控制端，兼容原仓库 [SmartControl_Android_MQTT](https://github.com/a2633063/SmartControl_Android_MQTT) 固件通信协议。

## 核心特性

- **现代化 UI 设计**：柔和圆角设备卡片网格、翡翠青绿通电高亮、深浅色主题切换、Android 12+ 动态取色、触觉反馈与防抖动等宽数字排版。
- **全屋实时总功率汇总与曲线**：自动记录每台计量设备（zTC1 / zDC1）的历史总功率采样，绘制平滑趋势曲线并用梯形积分估算今日耗电量（kWh）。
  - *注：zTC1 / zDC1 硬件仅上报整排总功率，不支持单插孔独立计量。*
- **MVP 完整控制支持**：
  - `zTC1`（6 路排插）：总功率、累计运行时长、单孔/全开全关、插孔重命名、5 组定时与快捷倒计时
  - `zDC1`（4 路排插）：总功率 / 电压 / 电流、单孔/全开全关、插孔重命名、5 组定时与快捷倒计时
  - `zMOPS`（单口插座）：主开关与 5 组定时/快捷倒计时
  - 其余 11 类设备已预留完整 `DeviceType` 枚举与 MQTT Topic 订阅监听
- **局域网与 MQTT 双通道**：支持 UDP 广播（`10181` / `10182`）自动发现设备、一键同步 MQTT 配置到设备，以及在未连接 MQTT 时自动降级走局域网控制。
- **内置示例预览模式**：空状态下可一键加载 3 台示例设备体验完整界面与实时功率波动曲线。

## 下载与云端编译（GitHub Actions）

本地无需安装 JDK / Android SDK：
- **直接下载安装包**：前往仓库 [Releases](https://github.com/1736608552/SmartControlNext/releases) 页面下载 `*.apk` 直接安装（Android 7.0+）。
- **自动发布新版本**：推送形如 `v2.0.1` 的 tag 即可自动构建并创建 GitHub Release（配置 `KEYSTORE_BASE64` 等 Secrets 后会自动附带正式签名 Release APK）。
