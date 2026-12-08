# My大工 KMP（kmp-migration 分支）

把 [zhchmmx/my-dut](https://github.com/zhchmmx/my-dut) 从纯 Android 工程改造为
**Kotlin Multiplatform + Compose Multiplatform** 项目，只保留两类 target：

- **Android**（`androidTarget`，minSdk 26 / targetSdk 34）
- **iOS**（`iosArm64` / `iosSimulatorArm64` / `iosX64`，deployment target 14.1）

main 分支与已上线的发布流程（tag 触发的 `release.yml`）不受本分支影响。

## 工程结构

```
composeApp/                 唯一的 KMP 模块（Android 应用 + iOS Framework）
  src/commonMain/kotlin/com/zhchmmx/idut/
    json/                   org.json 风格的跨平台 JSON 包装（kotlinx.serialization 底层）
    util/                   SHA-256/HMAC（纯 Kotlin）、URL 编码、Prefs 存储
    http/                   Ktor 请求层：手动重定向 + 每跳 Set-Cookie 收集（CAS 换票）
    data/                   登录(CAS/skey/whistle 签名)、课表、成绩/考试、玉兰卡、消息
    platform/               expect：Cookie 桥、RSA、隐藏 WebView、设备信息
    ui/                     Compose Multiplatform 界面（Material 3）
  src/androidMain/          actual：WebView/CookieManager/javax.crypto + MainActivity
  src/iosMain/              actual：WKWebView/WKHTTPCookieStore/Security.framework
  src/commonTest/           签名/JSON/URL 工具单元测试
iosApp/                     SwiftUI 壳 + Xcode 工程（调用 ComposeApp framework）
app/                        旧 Android 单模块，保留作参考，不参与构建
ci/kmp-ci.yml               CI 模板（复制到 .github/workflows/ 即启用，仅本分支触发）
```

## 功能范围

| 功能 | 状态 | 说明 |
| --- | --- | --- |
| 账号登录 | ✅ 双端 | userLoginCas + RSA 密码加密 + 官方 6 头签名 + 图片验证码 |
| 登录态续期 | ✅ 双端 | skey（getSkeyInfo）与 CAS TGT（checkCasService）按官方半衰期规则续期 |
| 课表 | ✅ 双端 | jxgl get-data + datum 路线，周次切换、本地缓存 |
| 成绩 / 考试 | ✅ 双端 | 隐藏 WebView 注入 JS 抽取（Android=WebView，iOS=WKWebView），GPA 5.0 制 |
| 玉兰卡余额 | ✅ 双端 | lightapp ecard 接口；充值/流水走官方 H5 |
| 消息 | ✅ 双端 | setClientId + reSendMsgInfo + getMsgInfo 轮询，本地收件箱缓存 |
| 校园服务网页 | ✅ 双端 | 内嵌 WebView/WKWebView，打开前注入 Cookie |
| 外观 | ✅ 双端 | 强调色预设 + 深色模式 |
| 桌面小组件 / 通知轮询 / 校园跑 / 扫码 / 虚拟卡 | ⛔ 暂未迁移 | Android 专属能力，请使用 main 分支版本 |

包名：Android `com.zhchmmx.idutmaterial.kmp`（debug 再加 `.debug`），iOS bundle id
`com.zhchmmx.idutmaterial.kmp`——与已上线版本可共存安装。

## 构建

需要 JDK 17；Android 需要 SDK 36；iOS 需要 macOS + Xcode 15+。

```bash
# Android debug APK
./gradlew :composeApp:assembleDebug

# 单元测试（签名/JSON/URL 工具）
./gradlew :composeApp:testDebugUnitTest

# iOS framework（仅 macOS；Linux/Windows 上 iOS target 自动禁用）
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64

# iOS 应用：用 Xcode 打开 iosApp/iosApp.xcodeproj 直接 Run
# （构建脚本会自动执行 :composeApp:embedAndSignAppleFrameworkForXcode）
```

CI 模板在 `ci/kmp-ci.yml`：推送本分支时跑 Android 编译+测试，并在 macOS runner 上
编译 iOS framework 与 iosApp（免签名模拟器构建）。

> 启用方法：把 `ci/kmp-ci.yml` 复制到 `.github/workflows/kmp-ci.yml` 后提交推送。
> 本次改造使用的 GitHub App 凭据没有 `workflows` 权限，无法代写 `.github/workflows/`，
> 需要你在网页端（或用自己的凭据）完成这一步。它只监听 `kmp-migration` 分支，
> 不会影响 main 的 tag 发布流程（release.yml）。

## 关键移植决策

- **签名/加密**：whistle 6 头签名的 HMAC-SHA256 用纯 Kotlin 实现（双端一致，避免
  iOS CommonCrypto cinterop）；登录密码 RSA/PKCS1 加密 Android 走 javax.crypto，
  iOS 走 Security.framework（同一把公钥的 PKCS#1 DER）。
- **Cookie**：Android 直接读写 `CookieManager`；iOS 写 `WKHTTPCookieStore` 并维护
  内存镜像供 HTTP 层同步读取，网页关闭时把新 Cookie（如网页登录的 CASTGC）同步回镜像。
- **网络**：Ktor（OkHttp/Darwin 引擎），关闭自动重定向，逐跳收集 Set-Cookie 并重算
  Cookie 头——与原版 HttpURLConnection 行为一致，保证 CAS 多跳换票不丢票。
- **网关参数**：`device_type/platform/app_version` 保持官方 Android 客户端取值以通过
  学校网关校验；`os_version/phone_type` 反映真实设备。
- **成绩/考试**：沿用原版「隐藏 WebView + JS 抽取」路线，轮询逻辑在 commonMain，
  平台只提供 load/evalJs 原语。

## 已知限制

- iOS 端无法在本改造环境（Linux）编译验证（Kotlin/Native 的 Apple target 需要 macOS）。
  Android 侧 `assembleDebug` + 全部单元测试已通过；iOS 侧代码经过静态审查，
  启用 `ci/kmp-ci.yml` 后由 macOS runner 验证构建，运行时行为（尤其 WKWebView
  隐藏抽取）建议在真机/模拟器上回归。
- 提醒/后台轮询开关仅持久化偏好，未接系统通知。
- 与官方 i大工 的账号登录互斥问题与原版一致（学校服务端限制）。