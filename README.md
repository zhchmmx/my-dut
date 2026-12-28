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

## 维护课表调休

根据学校正式教学通知修改仓库根目录的 [schedule-adjustments.json](schedule-adjustments.json)，每次修改都递增 `revision`，合入 `main` 后无需重新发版。以下仅为格式示例，日期不代表学校安排。

```json
{
  "revision": 2,
  "holidays": ["2026-05-04", "2026-05-05"],
  "makeups": [
    { "date": "2026-05-16", "source": "2026-05-04" }
  ]
}
```

- `holidays` 逐日列出停课日期。仅凭教职工放假或补班通知无法确定学生安排。
- `date` 当天的全部课程会被 `source` 当天的原始课程替换，保留原周次对应的教师和教室。`source` 必须列入 `holidays`。停课日与补课日不能重叠，各自不可重复。
- 只录入全校统一的整日调整。局部调课、保留原课再加课或分校区安排不适用。
- 每次发布完整列表，保留本学期仍有效的历史安排。撤销时删除对应条目并增加版本号，清空时保留两个空数组。
- 客户端在刷新教务课表时优先读取 [jsDelivr](https://cdn.jsdelivr.net/gh/zhchmmx/my-dut@main/schedule-adjustments.json)，失败、格式错误或版本低于本地缓存时尝试 GitHub Raw，均不可用时沿用有效缓存。CDN 缓存可能延迟更新，发布后可核对链接中的版本号。
- 未获取到教学周时不应用规则。已导入系统日历的旧日程需要先移除再重新导入。
