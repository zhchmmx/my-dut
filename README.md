# My大工

大连理工大学的非官方校园客户端，用 Kotlin Multiplatform + Compose Multiplatform 写的，安卓和 iOS 共用一套界面和业务逻辑。

课表、考试安排、玉兰卡、校园跑这些是原生页面；成绩、图书馆、办事大厅、体质测评之类直接承载学校原版网页，数据都来自学校系统。

非官方项目，与大连理工大学无隶属关系，仅供个人学习自用。

## 下载

到 [Releases](https://github.com/zhchmmx/my-dut/releases/latest) 页面：

- **安卓**：下 `MyDUT.apk`，直接安装。覆盖安装会保留数据。
- **iOS**：下 `MyDUT-*-unsigned.ipa`。这是未签名的包，需要自己签名才能装，见下。

## iOS 安装（Sideloadly）

iOS 只有一个未签名 IPA，得用你自己的 Apple ID 重签一遍。

1. 在电脑上装 [Sideloadly](https://sideloadly.io)，Windows 和 macOS 都有。
2. 数据线连上 iPhone，手机上点「信任」这台电脑。
3. 打开 Sideloadly，把 `MyDUT-*-unsigned.ipa` 拖进去，`Apple ID` 填你自己的。
4. 点 `Start`，按提示输入 Apple ID 密码，等进度走完，App 会自动装到手机上。
5. 手机上打开 **设置 → 通用 → VPN 与设备管理**，找到你的开发者证书，点「信任」。
6. iOS 16 及以上如果提示需要开发者模式，去 **设置 → 隐私与安全性 → 开发者模式** 打开，重启后生效。

几点说明：

- 免费 Apple ID 签出来的证书 **7 天过期**。过期后 App 打不开，用 Sideloadly 重签一次就好，数据不会丢。
- 免费账号同时最多装 3 个自签 App。
- 签名用的是你自己的账号和证书，IPA 本身没有签名，所以不涉及任何共享凭据。

## 开源协议

本项目采用 [GNU General Public License v3.0](LICENSE)（GPL-3.0）协议开源。
