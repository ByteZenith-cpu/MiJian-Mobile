# MiJian-Mobile 移动端开发指南

当前开发副本为 Android 1.0.11（1011）离线中文语音预发布版，基于 1.0.10（基线 `86164bc`）；长按空格说话与会话边界见[开发接口](docs/interfaces.md)「1.0.11 离线语音增量接口」。先查下表和对应章节，再读相关实现与测试。产品用法见 [README](README.md)，历次变更和验收范围见[变更记录](CHANGELOG.md)。

## 按任务定位

| 任务 | 入口与职责 |
|---|---|
| 首页、设置、底部留白预览 | [Demo.java](Demo.java) 管理分组设置和试打框。[LetterClipboard.java](LetterClipboard.java) 负责取密文和按需复制正文，SecureBar 管理前台读信监听。试打框使用系统当前输入法 |
| 输入框切换、熄屏、导航栏 | [Keyboard.java](Keyboard.java) 管理服务生命周期、宿主连接与窗口安全区域 |
| 密信和普通输入 | [SecureBar.java](SecureBar.java) 分流草稿与宿主输入。[ModeMemory.java](ModeMemory.java) 判断重开时的模式 |
| 按键、候选栏、连续退格 | [Panel.java](Panel.java) 处理触摸、拼写和重复任务。[KeySymbols.java](KeySymbols.java) 定义长按映射，[CandidateBar.java](CandidateBar.java) 管理展开与滑选 |
| 全拼、双拼与混输 | [schemes.py](schemes.py) 生成方案和词表。[Pinyin.java](Pinyin.java) 调用 [bridge.c](bridge.c) 的 Rime 会话。[MixedWords.java](MixedWords.java) 匹配简拼和混输 |
| 英文补全 | [EnglishWords.java](EnglishWords.java) 读取 english.txt 并提供常用搭配。[EnglishInput.java](EnglishInput.java) 维护本次前缀和空格状态 |
| 排序、联想与学习 | [Suggestions.java](Suggestions.java) 合并候选、提供常用字和离线联想。[NameHints.java](NameHints.java) 处理姓名和普通输入记忆 |
| 自定义词库 | [DictionaryActivity.java](DictionaryActivity.java) 管理本机词条和系统文件选择器。[CustomWords.java](CustomWords.java) 负责校验、索引、合并和搜索。Panel 只读 |
| 读信校验 | [LetterCheck.java](LetterCheck.java) 分类错误和核对剪贴板快照。认证仍由 Mail.read 执行 |
| 身份、名片和消息 | [Identity.java](Identity.java) 管理密钥与联系人。[Mail.java](Mail.java) 实现 MJC1 名片和 MJA1 私信 |

## 修改时要保留的行为

- 首次打开默认普通。密信模式仅在服务内存记录最近操作时间。闲置满 5 分钟后重开、熄屏后重开或服务重建时回到普通。键盘展开期间不因超时切换。切换输入框、退出或熄屏时清除草稿和候选上下文。
- 普通模式直接输入。密信模式只向宿主提交加密成功的密文，失败保留草稿。草稿不得进入宿主组合文本、学习词库或日志。联想仅查本地静态表，不读取宿主上下文，不自动发送。
- 中文空闲显示常用字，拼写时显示编码，选字后优先联想。关闭联想仍显示常用字。全拼优先常用精确项，保留混输和 Rime 后续候选。双拼跳过全拼优先表。调整显示顺序时保留 Rime 原始选词索引。
- 单击退格删除一个拼写单位或码点。长按连续删除，松手、取消、失焦、切换模式或删空时停止。导航栏留白扣除系统已留空间，再加用户设置的 0–64 dp，默认额外 0 dp。
- 修改前核对远端基线和本地未提交改动。只改相关模块。协议、密钥存储、权限或数据流有变动时，同步核对桌面端兼容性、安全边界和接口文档。词表变更需核对 [NOTICE.md](NOTICE.md) 和随包许可。

## 构建与覆盖安装

按 [README 构建与互通测试](README.md#构建与互通测试) 准备 Windows、Python 3、JDK 17、Android 35、Zig 0.13.0 和 ARM64 依赖。设置 MIJIAN_SDK、JAVA_HOME、MJ_KEYSTORE 和 MJ_PASSWORD，确保 java、javac 在 PATH 中。不要提交签名材料、私钥或真实聊天内容。

在仓库根目录运行 `python build.py`。脚本生成 build/assets 下的方案、mixed.tsv 和 suggest.tsv，并在仓库根目录输出签名 APK。修改部署到应用私有目录的 Rime 配置时同步更新 Pinyin 的资源目录版本。直接从 APK 加载的 suggest.tsv 不依赖该目录的 ready 标记。

仅在授权测试机上安装。用 `adb devices -l` 确认设备，用 `apksigner verify --print-certs` 分别核对新旧 APK。包名和签名一致、版本允许升级时执行 `adb -s <设备序列号> install -r <APK路径>`。签名不符时停止，禁止卸载或清数据来绕过检查。

## 按改动选择回归项

在仓库根目录运行。候选测试依赖构建生成的词表。互通测试另需支持 HPKE 的 PyCryptodome，并将 PowerShell 变量 $desktop_app 指向桌面源码的 desktop_app 目录。脚本使用临时身份。

~~~powershell
javac -encoding UTF-8 -d build/test EnglishWords.java EnglishInput.java Shift.java tests/English.java tests/ShiftTest.java
java -ea -cp build/test fun.mijian.ime.ShiftTest
javac -encoding UTF-8 -d build/test KeySymbols.java tests/Symbols.java
java -ea -cp build/test fun.mijian.ime.Symbols
java -ea -cp build/test fun.mijian.ime.English english.txt
javac -encoding UTF-8 -d build/test MixedWords.java Suggestions.java ModeMemory.java tests/Spelling.java tests/Candidates.java tests/Modes.java
java -cp build/test fun.mijian.ime.Candidates build/assets
java -cp build/test fun.mijian.ime.Spelling build/assets/mixed.tsv
java -ea -cp build/test fun.mijian.ime.Modes
$bc = "$env:MIJIAN_SDK/bcprov-jdk18on-1.87.jar"
javac -encoding UTF-8 -cp $bc -d build/test Mail.java CustomWords.java LetterCheck.java tests/LocalInput.java
java -ea -cp "build/test;$bc" fun.mijian.ime.LocalInput
python -B tests/interop.py $desktop_app "$env:MIJIAN_SDK/bcprov-jdk18on-1.87.jar"
~~~

- 候选与联想：检查 ni、hao、nihao、简拼混输重码、横向滚动和[各双拼键码](docs/interfaces.md#拼音引擎)。选“你”后检查“好、们、的”，再选词、继续输入并关闭联想。
- 模式与安全：检查首次打开、短时重开、超时、熄屏和切换输入框。用虚构消息验证普通输入、密信只提交密文、加密失败保留草稿和密信不学习。
- 触摸与布局：两种模式均检查单击、长按、松手和取消。检查手势与三键导航、横竖屏、深浅色、大字号、留白预览和恢复默认。分别记录本地模拟、真机结果和待验项。

### 1.0.10 真机验收

1. 普通模式与密信模式分别输入「甲乙丙🙂」。轻点退格只去掉表情，长按后中途松手观察一秒。重复检查滑出、收起、删空、组词中退格。候选刷新不能取消正常连删。
2. 用测试身份复制有效密文，检查自动读信后剪贴板已清、重开不弹。解密期间改复制其他内容，应保留新内容。错误收件人、普通文本、错误格式、未知版本和空剪贴板须自动静默，手动显示不同原因。
3. 键盘设置 → 自定义词库，添加 zxy 和张小艺，重开中文输入框检查首选。改名、搜索、删除，分别导入导出 TXT/TSV，检查重复行、错误编码和失败后旧数据。密信草稿不得改变词库。

## 提交与发布

提交前检查差异，确认没有夹带无关文件。文档修改可单独提交，无需重建 APK 或发布版本。正式发布时核对 AndroidManifest.xml 的版本号与版本码、build.py 产物名、README 下载链接、NOTICE 和变更记录。确认签名与 APK 摘要后，从对应提交创建版本标签，上传同一份 APK 并核对发布附件。
