<div align="center">

<img src="https://raw.githubusercontent.com/ByteZenith-cpu/MiJian-Crypto/v1.7.0/logo.png" width="96" alt="密笺">

# 密笺 MiJian Mobile · 安卓离线加密输入法

**在密笺键盘里写原文，在微信里发密文。好友复制后，点「读信」就能解密。**

An open-source, offline Android keyboard for encrypted private messages, compatible with MiJian desktop.

**[下载 Android 1.0.0 · APK](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/download/v1.0.0/MiJian-Mobile-1.0.0.apk)**

Android 9 及以上 · ARM64 · 离线中文全拼 · GPL-3.0 开源

[官方网站](https://mijian.fun/) · [Windows / macOS 桌面版](https://github.com/ByteZenith-cpu/MiJian-Crypto) · [第一次使用](#第一次使用) · [安全说明](#安全说明) · [开发路线](#开发路线) · [全部发行版](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases)

</div>

> **首个公开测试版本。** 已通过桌面端与移动端 Java 加密模块的双向互通测试；手机安装、词库加载、键盘布局及真实聊天应用中的体验仍需真机验证。请先使用虚构内容测试。

## 用手机怎么发加密消息？

密笺是一款独立的安卓离线输入法。双方互换公开名片后，可以在微信等聊天软件里切换到密笺键盘，在键盘自己的草稿区写下正文，选择收件人并加密。密笺不修改微信客户端，也不需要把消息正文发送到密笺服务器。密信模式只将加密后的内容提交给聊天输入框，最后由你确认并发送。

| 一条消息的去向 | 看到的内容 |
| --- | --- |
| 在密笺键盘输入 | 明天下午三点见面。 |
| 微信聊天框中发出 | MJA1.…（示意，非完整密文） |
| 好友用密笺解密 | 明天下午三点见面。 |

> 先确认键盘处于「密信」模式，再输入需要保密的文字。「普通」模式直接输入明文。已交给微信的原文不能靠事后加密收回。

## 当前功能

| 功能 | Android 1.0.0 |
| --- | --- |
| 离线输入 | 基于 Rime 的中文全拼、候选词与中英切换 |
| 普通 / 密信模式 | 支持在同一键盘内切换 |
| 公开名片 | 本机生成身份、复制 MJC1. 名片 |
| 联系人 | 添加名片、填写备注、显示安全码 |
| 写信 | 选择联系人，在键盘草稿区输入并加密 |
| 读信与回复 | 复制完整私信后在键盘内解密，已保存的发件人可直接回复 |
| 桌面端互通 | 兼容支持 MJA1. 的桌面端一对一私信 |
| 网络权限 | 应用未申请 Android 网络权限 |
| 群聊、密件、备忘录、密钥迁移、云同步 | 暂未支持 |

## 第一次使用

### 1. 安装并启用密笺输入法

1. 从 [GitHub Releases](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases) 下载 APK；当前支持 Android 9 及以上 ARM64 设备。
2. 打开 APK 安装。部分手机需允许当前下载来源安装应用；请仅从官方发行页下载，安装完成后可撤回临时授权。
3. 打开密笺 App，等待「离线词库已就绪」。首次准备词库可能需要一点时间。
4. 点击「启用密笺输入法」，在系统设置中启用，返回后点「切换输入法」。
5. 在聊天框或试打区确认键盘能正常出现和选词。

### 2. 互换公开名片，核对身份

- 打开密笺 App，点「复制我的名片 · 可公开发送」，将完整的 MJC1. 名片直接发送给好友。
- 好友从手机或桌面版复制自己的名片发给你。
- 输入联系人备注、粘贴对方名片或公钥，点击「添加联系人」。
- 建议通过电话或当面逐组核对双方安全码，一致后保存；如果不一致，先不要发送密信。

公开名片包含可分享的公钥，不是私钥。手机和电脑目前各有独立身份，即使是同一个人，也需要分别交换设备名片。

### 3. 在密笺键盘里写信

1. 在微信或其他聊天软件中切换到密笺输入法。
2. 确认顶部显示「密信 ▾」，选好收件人。
3. 输入拼音并选择候选词，正文保留在密笺草稿区。
4. 点「加密 ↑」，确认聊天输入框中只有以 MJA1. 开头的完整密文。
5. 核对聊天对象与密笺选择的联系人，然后自己点击发送。

当前每封私信正文上限为 2986 个 UTF-8 字节，通常中文字符比英文字母占用更多字节；长文建议分封发送。密笺不会自动发送消息。

### 4. 复制密文，点「读信」

1. 长按收到的消息，复制完整 MJA1. 密文。
2. 打开密笺键盘，点击「读信」。
3. 本机验证并解密，显示原文；未保存的发件人会显示安全码，请核实身份。
4. 已保存的发件人可以点击「回复」，阅读完请关闭明文显示。

也可以在 App 试打区粘贴密文后点「解密试打区私信」。试打区使用当前系统输入法，私信正文建议在密笺键盘的密信草稿区输入。

## 与 Windows / macOS 一起使用

| 场景 | 操作 |
| --- | --- |
| 手机发给电脑 | 选择电脑端公钥，写信加密；电脑复制密文后点读信 |
| 电脑发给手机 | 选择手机端公钥，写信加密；手机复制密文后在键盘点读信 |
| 两部安卓手机 | 互换手机名片并核对安全码，再选择联系人 |
| 同一人拥有多台设备 | 当前每台设备独立保管密钥，暂不支持统一身份或迁移 |

应使用支持 MJA1. 协议的桌面版。桌面版的群信、密件和个人备忘录暂不能在安卓 1.0.0 中直接使用。

[桌面版下载](https://github.com/ByteZenith-cpu/MiJian-Crypto/releases) · [桌面图文指南](https://github.com/ByteZenith-cpu/MiJian-Crypto/blob/main/GUIDE.md)

## 常见问题

- **键盘没有出现或词库未加载**：检查系统输入法启用状态，等待 App 显示离线词库已就绪。
- **无法解密**：确认复制完整密文，且收件人是本机对应的名片。
- **安全码不一致**：核实名片来源后再发送，不要盲目替换原公钥。
- **切换输入框后草稿消失**：当前版本会清空草稿；请先加密或完成写信。
- **换手机或重装应用**：当前不能迁移身份，卸载、清除数据或设备损坏可能导致私钥丢失和旧信无法读取。

## 安全说明

双方设备可信、已经核对身份且私钥未泄露时，密笺能保护你主动加密的一对一消息正文。加解密在本机完成，应用未申请网络权限，离线词库随应用提供。本机私钥以 Android Keystore 管理的 AES-GCM 密钥保护。

| 当前不能解决的风险 | 说明 |
| --- | --- |
| 手机被入侵或截屏录屏 | 原文仍可能在加密前、解密后被读取 |
| 收件人复制或转发 | 无法限制对方对已解密内容的处理 |
| 通信元数据 | 无法隐藏通信双方、时间或密文长度 |
| 长期私钥泄露 | 尚未实现前向保密，历史密文可能被解密 |
| 重放旧密文 | 能解密不代表对方刚刚发送了这条消息 |
| 普通模式或其他键盘输入 | 明文可能被当前输入法及聊天应用处理 |
| 文件、图片、语音、群信 | 尚不在安卓 1.0.0 支持范围内 |

当前版本尚未完成独立安全审计。请妥善保管本机身份，勿向任何人发送私钥。密笺用于保护合法的非国家秘密信息。

<details>
<summary>加密协议、本机存储和权限</summary>

| 项目 | 当前实现 |
| --- | --- |
| MJA1. 私信 | [HPKE 认证模式](https://www.rfc-editor.org/rfc/rfc9180.html)，X25519、HKDF-SHA256、ChaCha20-Poly1305 |
| MJC1. 名片 | 与桌面版兼容的公开名片 |
| 本机私钥 | Android Keystore 管理的 AES-GCM 密钥保护 |
| 密码库 | Bouncy Castle Java |
| 输入引擎 | Rime / librime 与离线词表 |
| 网络和备份 | AndroidManifest 未申请 INTERNET 权限，系统应用数据备份已禁用 |

[私信实现](Mail.java) · [身份存储](Identity.java) · [加密栏](SecureBar.java) · [权限清单](AndroidManifest.xml)

</details>

## 开发路线

**长期目标：实现 Windows 1.7.0 的全部核心业务功能与协议互通。** Android 用符合手机操作习惯的交互实现等效功能，不机械照搬 Windows 专属快捷键、悬浮栏、OCR 框选或 Windows Hello。以下版本是开发规划，不承诺具体发布日期，实际顺序以测试及反馈为准。

| 计划版本 | 功能目标 | 验收重点 |
| --- | --- | --- |
| 1.0.0（已发布） | 离线 Rime 键盘、普通/密信模式、名片与联系人、一对一私信、读信回复 | Java 与桌面端双向互通已测试；待真机验证 |
| 1.0.x（稳定迭代） | 键盘适配、词库候选、长文本、草稿保护、字号与读信时间、首次使用教程 | 切换应用、旋转屏幕、剪贴板及异常输入场景；避免明文误上屏 |
| 1.1.0 | 离线加密身份备份恢复、联系人迁移导入导出、二维码名片、搜索、安全码核对、应用锁与系统生物认证 | Windows 加密迁移格式兼容；重装恢复、错误口令、换钥及旧钥保留 |
| 1.2.0 | 群信、群名片、群主增减成员、换钥申请与名单更新、群内备注 | 兼容 MGC1./MGC2./MGC3./MJG1.；跨端验证成员权限及旧名单处理 |
| 1.3.0 | 个人加密备忘录、密件（给自己/好友）、系统文件选择和分享 | 兼容 Windows MJN1. 和 .mjf；大小限制、分块处理、原文件保留及损坏拒绝解密 |
| 1.4.0 | 可选在线公钥发布、查询、续期撤回、账户及通讯录与群名单同步 | 联网服务与离线键盘隔离，默认关闭，无明文上传；验证服务端信任边界 |
| 1.5.0 | 可选云端身份备份恢复、版本检查及可靠更新、跨端操作指南 | 私钥备份单独授权，明确服务端解密能力；校验更新签名与摘要 |
| 2.0.0（目标） | 对齐 Windows 1.7.0 的核心功能，完成稳定性和兼容性测试 | 手机与电脑之间私信、群信、密件、备忘录、身份和联系人交叉验证 |

离线仍是默认使用路径；在线功能仅由用户主动开启，尽可能保留无网络权限的独立键盘组件。优先兼容已经验证的现有协议，不因扩展功能随意修改密码算法或密文格式。

## Android 1.0.0 · 首次发布

- 离线中文全拼键盘与普通/密信模式切换。
- 本机身份、公开名片、联系人及安全码。
- 与桌面端一对一私信双向加解密互通测试。

[发行说明与 APK](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/tag/v1.0.0)

## 构建与互通测试

Windows 下设置 JAVA_HOME 指向 JDK 17 或更高版本，安装 Python 3。MIJIAN_SDK 指向本机依赖目录，布局如下。

- android-15/ 放 Android Build Tools 35，platform/android-35/android.jar 放 API 35 平台库。
- 在该目录执行 `python -m pip install --target compiler ziglang==0.13.0`。
- 下载 [Trime ARM64 APK](https://github.com/osfans/trime/releases/download/v3.3.13/com.osfans.trime-v3.3.13-0-gb5cad1a4-arm64-v8a-release.apk) 并命名为 trime.apk。使用其原版 ARM64 运行库与 Rime 配置。[对应源代码和编译说明](https://github.com/osfans/trime/tree/v3.3.13)。
- 下载 [Bouncy Castle 1.87](https://repo.maven.apache.org/maven2/org/bouncycastle/bcprov-jdk18on/1.87/bcprov-jdk18on-1.87.jar) 和 [rime_api.h](https://raw.githubusercontent.com/rime/librime/master/src/rime_api.h)。
- 将 [公开词表仓库](https://github.com/tcmygg/Mijian-IME-Public/tree/90d495b40c67ec1ad589a5bac90227c41e5d6f3a) 检出到 words/，固定提交 90d495b40c67ec1ad589a5bac90227c41e5d6f3a。只使用四份词表与许可说明。
- 设置 MJ_KEYSTORE 指向自己的单密钥签名库，MJ_PASSWORD 为签名库密码。回到本仓库运行 `python build.py`。
- 使用安装了 PyCryptodome 的 Python 执行 `python tests/interop.py 桌面源码的desktop_app路径 bcprov的jar路径`，需要 java、javac 在 PATH 中。

不要将签名库、密码、私钥或真实聊天内容提交到仓库。

## 开源与反馈

移动端源码按 [GPL-3.0 许可证](LICENSE) 发布。Rime、Trime、词库与密码库遵循各自许可，详见 [第三方许可说明](NOTICE.md)。桌面版和移动端为独立仓库，许可证有所不同。

欢迎在 [Issues](https://github.com/ByteZenith-cpu/MiJian-Mobile/issues) 提交建议或故障报告，请注明手机型号、Android 版本、密笺版本和复现步骤。请用虚构消息测试，勿上传真实聊天、私钥、口令或个人资料。

密笺是独立开源项目，并非微信或其他聊天平台的官方功能。

[密笺官方网站](https://mijian.fun/) · [桌面版](https://github.com/ByteZenith-cpu/MiJian-Crypto) · [Android 发行版](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases)
