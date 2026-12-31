# 密笺移动端 · MiJian Mobile

[下载 Android 1.0.1](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/download/v1.0.1/MiJian-Mobile-1.0.1.apk) · [密笺桌面版](https://github.com/ByteZenith-cpu/MiJian-Crypto) · [开发接口与回归测试](docs/interfaces.md)

Android 9 及以上，ARM64。离线全拼和六种双拼，支持与桌面端互发 MJA1 加密私信。应用未申请网络权限。1.0.1 修复启动闪退，建议直接覆盖安装以保留身份。

## 第一次互发私信

1. 在手机打开密笺输入法，点「复制我的名片」。把 MJC1. 开头的公开名片发给电脑端，在电脑的通讯录里添加它。
2. 在电脑的「我的名片」复制名片，手机填备注、粘贴名片，点击「添加联系人」。通过当面或电话核对安全码后保存。手机和电脑各有独立身份。
3. 点击「启用密笺输入法」，在系统设置中启用，返回后点「切换输入法」。首次加载词库需要一些时间。
4. 在聊天框打开密笺键盘。确认处于「密信」模式，选好收件人，输入拼音并点候选词。点「加密 ↑」，确认输入框中是 MJA1. 开头的密文后再发送。电脑复制完整密文，点「读信」。
5. 电脑选择手机名片写信。手机复制收到的整条密文，在密笺键盘点「读信」。也可以在应用试打区粘贴密文后解密。

## 使用边界

- 「普通」模式直接输入明文。独立试打区使用当前系统键盘，输入内容可能被该键盘处理。密信草稿切换输入框后清空。
- 私信上限为 2986 个 UTF-8 字节。当前仅支持一对一 MJA1，暂未实现群信、文件、身份迁移或云同步。
- 手机私钥以 Android Keystore 管理的 AES-GCM 密钥加密存储。卸载或清空应用数据会丢失身份和旧信读取能力。收件人仍能复制、保存和转发内容。
- 私信使用 Bouncy Castle HPKE Auth，X25519、HKDF-SHA256、ChaCha20-Poly1305。身份是否可信取决于名片核对。

## 键盘设置

可切换全拼、自然码、小鹤、微软、智能 ABC、拼音加加和四通双拼。智能拼写默认开启，提供补全与全拼纠错。模糊音可单独开启。

- 通讯录姓名联想默认关闭。开启并授权后读取显示姓名，在内存中按全码和首字母匹配，例如 zs → 张三。多音字可能匹配不准。
- 普通输入记忆默认关闭。开启后，本机应用私有存储以明文保存选过的中文短词和频次，包括主动选中的姓名。常选李四后，ls 会优先提示李四。密信模式不学习。可在键盘设置里清空记忆。

## 构建与互通测试

[开发指南](docs/interfaces.md) 包含各模块入口、JNI 调用约定、消息字节布局、权限和数据保存规则。

Windows 下设置 JAVA_HOME 指向 JDK 17 或更高版本，安装 Python 3。MIJIAN_SDK 指向本机依赖目录，布局如下。

- android-15/ 放 Android Build Tools 35，platform/android-35/android.jar 放 API 35 平台库。
- 在该目录执行 `python -m pip install --target compiler ziglang==0.13.0`。
- 将 [Rime 双拼方案](https://github.com/rime/rime-double-pinyin/tree/6fe1fc507ff3301972c28c4f23ec89679815a743) 检出到 double/，固定提交 6fe1fc507ff3301972c28c4f23ec89679815a743。
- 下载 [Trime ARM64 APK](https://github.com/osfans/trime/releases/download/v3.3.13/com.osfans.trime-v3.3.13-0-gb5cad1a4-arm64-v8a-release.apk) 并命名为 trime.apk。使用其原版 ARM64 运行库与 Rime 配置。[对应源代码和编译说明](https://github.com/osfans/trime/tree/v3.3.13)。
- 下载 [Bouncy Castle 1.87](https://repo.maven.apache.org/maven2/org/bouncycastle/bcprov-jdk18on/1.87/bcprov-jdk18on-1.87.jar) 和 [rime_api.h](https://raw.githubusercontent.com/rime/librime/master/src/rime_api.h)。
- 将 [公开词表仓库](https://github.com/tcmygg/Mijian-IME-Public/tree/90d495b40c67ec1ad589a5bac90227c41e5d6f3a) 检出到 words/，固定提交 90d495b40c67ec1ad589a5bac90227c41e5d6f3a。只使用四份词表与许可说明。
- 设置 MJ_KEYSTORE 指向自己的单密钥签名库，MJ_PASSWORD 为签名库密码。回到本仓库运行 `python build.py`。
- 使用安装了 PyCryptodome 的 Python 执行 `python tests/interop.py 桌面源码的desktop_app路径 bcprov的jar路径`，需要 java、javac 在 PATH 中。

移动端源码按 GPL-3.0 发布。第三方词库、引擎与组件遵循各自许可，详见 [NOTICE.md](NOTICE.md)。
