# My大工 KMP（kmp-migration 分支）

把 [zhchmmx/my-dut](https://github.com/zhchmmx/my-dut) 从纯 Android 工程改造为
**Kotlin Multiplatform + Compose Multiplatform** 项目，只保留两类 target：

- **Android**（`androidTarget`，minSdk 26 / targetSdk 34）
- **iOS**（`iosArm64` / `iosSimulatorArm64` / `iosX64`，deployment target 14.1）

main 分支与已上线的发布流程（tag 触发的 `release.yml`）不受本分支影响。

## 迁移原则：原版界面原封不动

原版 `app/src/main/java/com/zhchmmx/idutmaterial/**` 的 **全部 Compose 界面、主题、
背景层、组件与数据层** 已整体迁入 `commonMain`，包名保持 `com.zhchmmx.idutmaterial`，
**不做任何重设计**。Jetpack Compose 与 Compose Multiplatform 的写法差异通过一个极薄的
`compat/` 替身层抹平（`Context`/`LocalContext`/`org.json`/`java.time`/`Log`/`Build` 等），
屏幕代码本身与原版逐行对应。Android 侧渲染结果已用 Robolectric 截图与原版逐 Tab 核对一致
（见 `composeApp/build/screenshots/`）。

## 工程结构

```
composeApp/                 唯一的 KMP 模块（Android 应用 + iOS Framework）
  src/commonMain/kotlin/com/zhchmmx/
    idutmaterial/ui/        原版全部屏幕 + AppRoot + ScreenHosts + 组件 + HtmlCompat
    idutmaterial/ui/theme/  原版 Theme / BackgroundLayer
    idutmaterial/data/      原版全部 Repository / Store / Manager（IO 已转 Ktor suspend）
    idutmaterial/notification/  通知 expect + ExamTimeParser
    idutmaterial/web/       跨平台网页读取器
    idutmaterial/compat/    替身层：Context/Time/Shims/UiBridge/PageBridges/NetworkProbe/Dialogs
    idut/json|util|http|platform/  跨平台 JSON、纯 Kotlin 加密(MD5/AES-CFB/SHA256)、Ktor、expect
  src/androidMain/          actual：Activity/Widget/通知/校园跑/WebView/javax.crypto + MainActivity
  src/iosMain/              actual：WKWebView/WKHTTPCookieStore/Security/UNUserNotificationCenter
                            + IosNavHub/IosRoot/IosWebScreen + IosLiveActivity(ActivityKit 桥)
  src/androidUnitTest/      Robolectric 截图自查 + 加密 parity 测试
iosApp/                     SwiftUI 壳 + Xcode 工程（调用 ComposeApp framework）
app/                        旧 Android 单模块，保留作参考，不参与构建
ci/kmp-ci.yml               CI 模板（复制到 .github/workflows/ 即启用，仅本分支触发）
```

## 功能范围

| 功能 | Android | iOS | 说明 |
| --- | --- | --- | --- |
| 全部原版界面（首页/服务/消息/我的/登录/课表/成绩/考试/卡/设置/背景编辑…） | ✅ | ✅ | commonMain 原样迁移，设计一致 |
| 账号登录 / 续期 | ✅ | ✅ | CAS + RSA + whistle 6 头签名 + 验证码 |
| 课表 / 成绩 / 考试 / 玉兰卡 / 消息 | ✅ | ✅ | 数据层 commonMain，隐藏 WebView 双端 actual |
| 校园服务网页 | ✅ | ✅ | WebView / WKWebView，注入 Cookie |
| 外观 / 背景 / 强调色 | ✅ | ✅ | 原版 Theme/BackgroundLayer |
| 通知 / 考试提醒 | ✅ | ✅ | Android NotificationManager；iOS UNUserNotificationCenter |
| 实时活动（考试倒计时） | ✅ | 桥接 | Android 原生；iOS 提供 `IosLiveActivity` ActivityKit 桥，Swift 侧接 WidgetKit |
| 桌面小组件 | ✅ | ⛔ | Android AppWidget；iOS 无对应系统能力（用实时活动/通知替代） |
| 校园跑后台心跳 | ✅ | 桥接 | Android Service；iOS `CampusRunBridge` actual 占位 |
| 扫码 / 虚拟卡二维码 | ✅ | ⚠️ | Android zxing；iOS `qrBitmap` 暂返回 null（见已知限制） |
| 本机 IPv4 / 校园网判定 | ✅ | ⚠️ | iOS 统一走 WebVPN 入口，localIpv4 返回 null |

包名：Android `com.zhchmmx.idutmaterial.kmp`（debug 再加 `.debug`），iOS bundle id
`com.zhchmmx.idutmaterial.kmp`——与已上线版本可共存安装。

版本号：KMP 线固定领先主分支一个次版本（当前 `1.9.0` / versionCode `10900`，
算法与主分支一致：主\*10000 + 次\*100 + 修）。主分支的功能改动按 KMP 架构
移植进 `composeApp`（main 1.8.16/1.8.17 的消息已读+未读徽标、首页静默更新
横幅已并入），不做 git merge。

## 构建

需要 JDK 17；Android 需要 SDK 36；iOS 完整 framework/应用需要 macOS + Xcode 15+。

```bash
# Android debug APK
./gradlew :composeApp:assembleDebug

# 单元测试（加密 parity + Robolectric 四 Tab 截图自查）
./gradlew :composeApp:testDebugUnitTest

# iOS Kotlin klib（Linux/Windows 也可交叉编译验证，需带开关）
./gradlew :composeApp:compileKotlinIosSimulatorArm64 \
    -Pkotlin.native.enableKlibsCrossCompilation=true

# iOS framework / 应用（仅 macOS）
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
# 用 Xcode 打开 iosApp/iosApp.xcodeproj 直接 Run
```

> 不带 `-Pkotlin.native.enableKlibsCrossCompilation=true` 时，非 macOS 上 iOS task 会被
> 标记 SKIPPED（`gradle.properties` 里 `kotlin.native.ignoreDisabledTargets=true`）。

CI 模板在 `ci/kmp-ci.yml`：推送本分支时跑 Android 编译+测试，并在 macOS runner 上
编译 iOS framework 与 iosApp（免签名模拟器构建）。

> 启用方法：把 `ci/kmp-ci.yml` 复制到 `.github/workflows/kmp-ci.yml` 后提交推送。
> 本次改造使用的 GitHub App 凭据没有 `workflows` 权限，无法代写 `.github/workflows/`，
> 需要你在网页端（或用自己的凭据）完成这一步。它只监听 `kmp-migration` 分支，
> 不会影响 main 的 tag 发布流程（release.yml）。

## 关键移植决策

- **界面零重设计**：原版 Compose 代码整体进 commonMain；仅把 JVM 专用 API 换成 compat
  替身或跨平台等价实现（`Dispatchers.IO`→`Default`、`System.currentTimeMillis`→`nowMillis`、
  `org.json`→`idut.json`、`android.text.Html`/`AnnotatedString.fromHtml`→`HtmlCompat`、
  `java.util.LinkedHashMap` LRU→手写 LRU 等）。
- **签名/加密**：whistle HMAC-SHA256、体育 MD5 与 WebVPN AES-CFB 全部纯 Kotlin 实现
  （双端逐字节一致，附 JVM parity 测试）；登录 RSA/PKCS1 Android 走 javax.crypto、
  iOS 走 Security.framework（同一把公钥的 PKCS#1 DER）。
- **Cookie**：Android 读写 `CookieManager`；iOS 写 `WKHTTPCookieStore` + 内存镜像，
  网页关闭时把新 Cookie 同步回镜像。
- **网络**：Ktor（OkHttp/Darwin），关闭自动重定向、逐跳收集 Set-Cookie 并重算 Cookie 头，
  与原版 HttpURLConnection 行为一致，保证 CAS 多跳换票不丢票。
- **Android 独有能力**：一律 `expect/actual`。iOS 给对应 actual（通知=UNUserNotificationCenter、
  实时活动=ActivityKit 桥、网页=WKWebView）；无对应系统能力的（桌面小组件）在 iOS 侧降级。

## 已知限制

- iOS 的 **Kotlin klib 已在本环境（Linux）交叉编译通过**；但完整 framework 链接与
  iosApp 运行仍需 macOS + Xcode，运行时行为（尤其 WKWebView 隐藏抽取、ActivityKit）
  建议在真机/模拟器回归。
- iOS `qrBitmap`（虚拟卡/扫码二维码）暂返回 null：CoreImage `CIQRCodeGenerator` 的
  Kotlin/Native 绑定在本版本不可用，且未引入纯 Kotlin QR 编码器。Android 不受影响。
- iOS `patternImage`（背景纹理）返回 null，背景回退纯色/渐变；`localIpv4` 返回 null、
  网络状态按可达处理（不做 NWPathMonitor 常驻监听）。
- 与官方 i大工 的账号登录互斥问题与原版一致（学校服务端限制）。