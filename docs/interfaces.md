# 密笺移动端 1.0.12 开发接口

适用于包 fun.mijian.ime。跨端兼容契约是名片和私信字节格式。下列 Java 方法为包内开发接口。应用提供 Android 输入法服务及启动页，没有 HTTP 服务、第三方解密 Intent 或导出私钥的接口。

## 1.0.12 离线语音模型

[下载与导入](../README.md#离线语音输入) · [模型 ID 与文件摘要](../VOICE-MODEL-NOTICE.md)

- `ModelManifest.forId` 根据 `model.id` 返回小号或大号模型的校验清单。未知 ID、权重与词表不匹配时，导入返回 `MODEL_INVALID`。
- `ModelStore.ready()` 返回当前模型的目录、ID、修订和字节数，缺失或校验失败时返回 `null`。每次只启用一个模型，升级后可沿用 1.0.11 的小号模型。
- `VoiceHost` 使用引擎版本和当前模型修订绑定会话。两款模型共用原有流式识别引擎。

## 1.0.10 增量接口

- CandidateBar.collapse 仅在实际退出展开态时通知布局。Panel.resizeKeys 仅在展开时终止退格，普通候选刷新不影响触摸任务。Keyboard 在退格时检查光标前最多三个 UTF-16 单位，用码点数判断能否继续。SecureBar 仅在普通模式调用宿主退格。
- LetterClipboard.snapshot 一次获取首项文本和时间戳。LetterCheck.error 区分空、普通文本、格式错误、未知版本。格式通过后由 Mail.read 认证，失败提示无法解密。自动失败不提示、不清空。手动成功保留剪贴板。
- 只有认证成功才调用 processed。进程内用时间戳和密文摘要去重。自动读信仅清除时间戳有效的单项纯文本，清除前重取并核对原文与时间戳，再检查最新描述。多项、无时间戳或内容已变均跳过。系统读取与清空是两个操作，不能保证原子性。
- DictionaryActivity 不对外导出。用户明确保存或导入才写应用私有 custom_words/tsv 偏好。与 learned、联系人、密钥隔离，不从正文学习。Panel.reset 读取快照，非敏感中文候选中按原始编码完全匹配，排在系统候选之前，经 Target.insert 分流，不进入普通学习。无新增权限。
- CustomWords.entry 规范为小写英文字母编码（1–48）及词条（1–64 个码点，不含控制符）。同码可有多词，手工添加或编辑的排前。UTF-8 TXT/TSV 每行「编码 + 制表符或空格 + 词条」，如 `zxy 张小艺`。支持 BOM、空行、# 注释及汉字在前的反向列。导出统一制表符。导入上限 2 MB，合并后最多 5000 条；完整校验后去重合并，失败保留原表。导出是明文，文件位置由用户选择。

## 1.0.11 离线语音增量接口

以下接口自 1.0.11 起提供。APK 不含模型权重，无 INTERNET 权限，不新增后台服务。

| 任务 | 实现 | 调用方向与边界 |
|---|---|---|
| 会话门控与主线程复核 | [VoiceHost.java](../VoiceHost.java) | 纯 Java，实现 VoiceCallback；绑定会话号、输入框代次、模式、模型版本和 VoiceTarget 实例，最终回调经 `VoiceSession.accepts` 全量复核后才交付一次 |
| 宿主只读环境 | [VoiceEnvironment.java](../VoiceEnvironment.java)、[VoiceTarget.java](../VoiceTarget.java) | Keyboard 只向语音模块暴露可见性、输入就绪、锁屏、权限与代次；SecureBar 只暴露允许输入、模式、状态刷新和 `insert(String)` |
| 语音状态机与假引擎 | [voice/VoiceController.java](../voice/VoiceController.java)、[voice/VoiceEngine.java](../voice/VoiceEngine.java) | 只接收 start/stop/cancel/destroy，经 VoiceDispatcher 回主线程；只输出状态、最终文本和不含正文的错误码 |
| 录音与原生适配 | [voice/AndroidRecorder.java](../voice/AndroidRecorder.java)、[voice/SherpaEngine.java](../voice/SherpaEngine.java)、[voice/VoiceRuntime.java](../voice/VoiceRuntime.java) | 16 kHz 单声道 PCM16，后台串行采集与推理；仅在语音会话内加载运行库与模型 |
| 模型包校验与原子切换 | [voice/ModelManifest.java](../voice/ModelManifest.java)、[voice/ModelArchive.java](../voice/ModelArchive.java)、[voice/ModelStore.java](../voice/ModelStore.java) | 应用内预置可信 SHA-256 清单，导入/删除/识别互斥，成功后原子切换 |
| 权限与模型管理界面 | [VoicePermissionActivity.java](../VoicePermissionActivity.java)、[VoiceModelActivity.java](../VoiceModelActivity.java)、[Demo.java](../Demo.java) | 语音权限与模型管理活动均非导出。复用 DictionaryActivity 的 ACTION_OPEN_DOCUMENT 方式选择本地 ZIP |

- 取消独立「🎙 语音」按钮，空格键标明「长按说话」。Panel 通过 `Panel.VoiceControl`（由 SecureBar 实现）驱动长按手势：达到 `ViewConfiguration.getLongPressTimeout()` 才调用 `voiceBegin()`；短按仍走原 `tap("空格")`（中文首选词、普通空格、英文补空格）。松开且会话已启动调用 `voiceFinish()` 而非点击；上滑、移出键区、ACTION_CANCEL 或多指按下调用 `voiceCancel()` 丢弃结果。
- 录音及收尾期间 SecureBar 工具栏显示「正在听，松开转文字，上滑取消」或「识别中」，保留模式标识与「✕ 取消」「⌄ 收起」。Panel 新增只读 `allowVoice()`、`hasComposition()`、`isSensitive()`，复用敏感框、密码、组词与展开候选判断；组词时提示先选词并保留拼写。
- 敏感框、密码、无有效编辑器、锁屏、读信、组词或候选展开时禁止启动，并由 `VoiceTarget.voiceBlockCode()` 给出具体原因码，不再静默返回。录音及收尾期间 `checkClipboard` 跳过自动读信；手动读信、模式切换、收起、切换键盘、视图移除、reset、finish 先同步 `VoiceHost.invalidate()` 或 `cancel()`，并清除长按计时器。
- 普通模式最终文本只走一次 `SecureBar.insert(String)` → `editor.insert`；密信模式只追加内存 draft 并刷新本地预览，不提交宿主、不写 setComposingText、剪贴板、日志、偏好或学习词库。加密仍由用户点击原「加密 ↑」按钮，经 `Mail.send` 成功后提交 MJA1 密文。
- 错误只以 `VoiceCodes` 整数码向上传递（NO_MODEL、MODEL_INVALID、BUSY、UNSUPPORTED_ABI、ENGINE_FAILED、PERMISSION_NEEDED、PERMISSION_DENIED、RECORDER_FAILED、MIC_MUTED、DECODE_FAILED、COMPOSING、NOT_ALLOWED、CANCELLED 等），不含识别正文；`VoiceHost.requestStart()` 对所有拒绝路径发出明确状态与提示，`onFinal` 交付前 `VoiceSession.claim` 保证重复与旧会话回调被丢弃。

## 1.0.4 至 1.0.9 接口变更

| 引入版本 | 调用入口和行为 | 回归重点 |
|---|---|---|
| 1.0.4 | Panel.render → Suggestions.merge / idle；ModeMemory.reopen 管理短时模式。Keyboard.fitNavigation 计算安全区域，Target.erase 返回是否继续退格 | ni 首选你、选你联想好；松手停止；超时重开恢复普通 |
| 1.0.5 | Pinyin.prepare 加载 english.txt；EnglishInput.choices 调用 EnglishWords.complete / next。前缀只来自本次键入 | h → hello → world，关闭联想仍可补全 |
| 1.0.6 | EnglishInput 空闲常用词；Shift.tap / consume 管理单次大写和双击锁定。Demo 写入 typing.theme | 单击只大写下一字母，双击锁定；四种主题保留模式标识 |
| 1.0.7 | EnglishInput.select 返回补全部分和尾随空格。Panel 保存 typing.chinese。SecureBar 通过回调请求收起 | 连选不重复空格；密码框不改语言偏好；收起不发送 |
| 1.0.8 | Pinyin.select → JNI preedit → Suggestions.remaining，重放剩余拼音。Suggestions.completion 读取高频补全表 | niha 可选你好；选你后留 ha，补 o 选好，前缀只交付一次 |
| 1.0.9 | KeySymbols.forKey 提供角标；CandidateBar 统一中英文候选，按需调用 Pinyin.page 并滑选 | 横滑不选词、跨行滑选、移出取消、收起保留拼写；自动读信和分组设置见下文 |

## 1.0.9 候选与触摸

- [KeySymbols](../KeySymbols.java) 根据字母和中英文模式返回一个字符。Q–P 对应 1–0，A–L 和 Z–M 对应符号。长按复用 Panel.tap 并消费长按事件，松手不再输入原字母。数字面板与退格独立处理。
- [CandidateBar](../CandidateBar.java) 的 reset 清空旧回调和滑选状态。add 注册横排项，extra 只加入展开列表。按显示文字去重，保留首次注册的回调。展开时 Panel.resizeKeys 隐藏四行按键，等高面板可纵向滚动。收起不调用 Pinyin.clear。
- 仅中文组词时展开才请求 [Pinyin.page](../Pinyin.java)。[JNI candidates](../bridge.c) 遍历最多 60 个原始候选，数组位置是 Rime 全局索引，空项跳过。缺少迭代接口时保留当前候选。选择继续调用 Pinyin.select，禁止用去重后的显示顺序代替引擎索引。
- 短按直接选择，普通滑动交给滚动容器。长按高亮后按可见区域命中，松手只执行目标一次，移出松手或取消不选。普通和密信均走原有 Target 分流，展开与滚动不提交内容。

## 1.0.9 读信与设置

- Keyboard.onWindowShown 和 SecureBar.watch 在显示时刷新监听，隐藏、结束输入、熄屏或视图移除时解绑。自动检查跳过锁屏、敏感框、组词、展开候选、退格、阅读和非空密信草稿。按时间戳和密文摘要抑制重复弹出。非密笺内容或认证失败静默跳过，手动读信显示错误提示。
- [LetterClipboard](../LetterClipboard.java) 仅取首项文本，不解析 URI。只将 MJA1. 开头且不超过 4096 字符的内容交给 Mail.read。复制由用户点击触发，仅将明文正文写入剪贴板，并设置敏感标记。标记不保证其他应用无法读取。
- 阅读区替代按键区，上下滚动，固定显示关闭、复制、回复。回复只使用经过认证的发件人名片，不添加联系人，不自动发送。对未保存发件人先核对安全码。键盘回复切入密信，首页回复使用临时 replyCard。已有写信草稿时禁止覆盖。
- Demo.settings 显示外观与布局、拼音与候选、读信与隐私三组。保留旧 typing 偏好，新增 autoRead。设置关闭时释放偏好监听。
- 验收覆盖长信与换行、同一密文重复打开、无关剪贴板、错误收件人、关闭自动读信、复制正文、带草稿回复、锁屏清理和设置项持久化。

## 修改入口

| 任务 | 实现 | 调用方向与边界 |
|---|---|---|
| 首页、名片、设置 | [Demo.java](../Demo.java) | Activity 持有界面状态，调用 Identity、Mail 与 Pinyin。试打区由当前系统输入法处理 |
| 宿主输入框 | [Keyboard.java](../Keyboard.java) | InputMethodService 管理生命周期，只有 Android 绑定输入法服务的权限 BIND_INPUT_METHOD 可绑定 |
| 明文、密文分流 | [SecureBar.java](../SecureBar.java) | 实现 Panel.Target，普通模式调用宿主，密信模式写入内存草稿 |
| 按键与候选 | [Panel.java](../Panel.java) | 调用 Pinyin 与 NameHints，只向 Target 交付已选文本和删除动作 |
| 拼音方案 | [schemes.py](../schemes.py)、[Pinyin.java](../Pinyin.java)、[bridge.c](../bridge.c) | 构建期生成配置，运行期选择方案，JNI 持有 Rime 会话 |
| 联系人姓名与记忆 | [NameHints.java](../NameHints.java) | 只给当前候选栏提供建议，不修改收件人 |
| 身份和密笺通讯录 | [Identity.java](../Identity.java) | 管理本机密钥、名片与选择状态 |
| 消息编解码 | [Mail.java](../Mail.java) | 纯 Java，依赖 Bouncy Castle，支持独立运行互通测试 |
| 离线语音会话 | [VoiceHost.java](../VoiceHost.java)、[voice/](../voice/) | 独立包，只接收启动/停止/取消/销毁，不持有 InputConnection、草稿、收件人、密钥或学习接口 |
| 语音模型管理 | [VoiceModelActivity.java](../VoiceModelActivity.java)、[voice/ModelStore.java](../voice/ModelStore.java) | 应用私有目录暂存、校验、原子切换；系统文件选择器只读用户选定的本地 ZIP |
| 麦克风授权 | [VoicePermissionActivity.java](../VoicePermissionActivity.java) | 非导出 Activity，显式启动，仅申请 RECORD_AUDIO |

## 输入与收发

Demo.checkUpdates() 由首页「检查更新」触发，通过 ACTION_VIEW 交给浏览器打开移动端仓库 releases/latest。当前版本从 PackageManager 读取，用户手动比对版本。设备没有浏览器时可复制地址。移动端和桌面端各有独立发布渠道。

1. Keyboard.onCreateInputView 创建容器，异步等待 Pinyin.prepare。初始化失败显示切换入口。onStartInputView 调用 SecureBar.reset(EditorInfo)，切换输入框重置草稿。ModeMemory 仅在输入法服务内存保存最近密信操作时间，首次默认普通，距上次键盘操作满 5 分钟后重新打开回普通。熄屏清除记忆。已展开时不因超时切换，避免误送明文。
2. Panel.Target.insert(String) 接收候选词或符号，erase() 删除一个字符。密信草稿用 Unicode 码点退格。普通模式转给 InputConnection，回车走编辑器动作。
3. SecureBar.encrypt 要求收件人、已完成选词及非空正文。Mail.send 成功后把整条密文交给宿主。提交失败保留草稿。不要将密信正文传给 setComposingText、commitText、日志或学习词库。
4. SecureBar.watch 在键盘可见时监听剪贴板，typing.autoRead 默认开启。手动读信始终可用。仅使用第一项文本，经 Mail.read 认证后显示。已有草稿时禁止快捷回复。
5. onFinishInputView 调用 finish 清空输入、候选和本次姓名索引。界面重新创建时禁止自动恢复密信明文。

## 语音会话与模型包

1. Keyboard.onCreate 建立唯一 VoiceHost 与 VoiceController（VoiceRuntime.create），onStartInputView、视图重建、onFinishInputView、窗口隐藏、熄屏和 onDestroy 递增 inputGeneration 并销毁或取消会话；重建输入视图按 VoiceTarget 实例身份失效。
2. VoiceHost.requestStart 在主线程检查 controller 空闲、窗口可见、输入就绪、非锁屏、`voiceInputAllowed()`、模型就绪和麦克风授权，所有拒绝均通过 `voiceState(IDLE, code)` 反馈原因（不再静默返回）。缺模型或模型损坏提示「密笺 → 键盘设置 → 离线语音 → 语音模型管理」；未授权则显式启动非导出 VoicePermissionActivity，可跳转密笺系统设置授权，授权后由用户再次长按空格，不跨窗口自动录音。模型或控制器忙时返回 BUSY/NO_MODEL。
3. 通过 `ModelStore.tryAcquire()` 占位后绑定会话；VoiceController 在后台串行线程准备 SherpaEngine 与 AndroidRecorder，按空闲 → 准备 → 录音 → 收尾 → 空闲/失败推进状态。`stop()` 结束采集并做尾帧解码，`cancel()` 与生命周期中断一律丢弃结果。先同步失效会话，再停止采集、解除阻塞并释放 AudioRecord、识别流、识别器、线程任务和 UI 回调。
   - 模型加载在控制器锁之外进行；随后在同一把锁内原子判定「已取消／已销毁／非准备态 → 不启动录音器」并调用 `start()`，因此 `e.open()` 期间取消的会话不会启动麦克风；取消与启动并发时，要么取消先于闸门（不启动），要么停止紧随启动（不读取、不交付）。`stop()` 对收尾/取消态幂等。
   - `AndroidRecorder.stop()` 解除 `read()` 阻塞并使其返回 -1：正常停止时**保留已喂入引擎的音频**并进入尾帧解码，取消/销毁时丢弃结果，无停止请求的 -1 才报 `RECORDER_FAILED`。`AndroidRecorder.stop()` 不与 `start()`/`release()` 争同一把锁，主线程不等待模型加载或原生释放。
   - `VoiceController.setReleaseHook` 携带会话号，在引擎与录音器释放完成后向主线程投递 `ReleaseHook.onReleased(session)`；`VoiceHost` 的 `ModelStore` 占位锁保持到该回调，取消/销毁不提前释放，避免导入与识别并发。迟到的旧会话释放钩子不会释放新会话的占位锁。
   - 启动闸门被拒（模型加载期间取消或停止）时 `run()` 不再提前 `return`，而是跳过录音与收尾后走统一尾部。所有退出路径（闸门被拒、取消、销毁、故障、正常完成）都在后台释放完两个原生持有者之后投递一次 `IDLE`，且仅当 `session` 仍属于该 worker 时发送；`VoiceHost.onState` 对 `IDLE` 也用 `VoiceSession.matches` 复核。旧回调因此不会把新会话置为空闲、不会提前恢复自动读信或释放新会话的占位锁。工具栏据此退回普通态，`checkClipboard` 的 `voice.active()` 门控同时解除。
4. SherpaEngine 使用官方 `OnlineRecognizer`/`OnlineStream` Java API，`OnlineStream.acceptWaveform(float[], int)` 第二参数是采样率而非样本数。上游实测：停止后仅 `inputFinished()` 会丢尾字，需在 inputFinished 之后补 ≥0.5 s 尾端静音再解码；模型需 `model.int8.onnx` 与 `tokens.txt`，不依赖 bbpe.model。引擎调试输出关闭。
5. 模型 ZIP 只允许固定文件名 `model.int8.onnx`、`tokens.txt`、`model.id`；拒绝路径穿越、重复项、未知项、目录项、异常压缩比、超单项与超总量解压（ZIP 上限 190 MiB，解压总量上限 180 MiB，权重上限 170 MiB，词表上限 64 KiB，ID 上限 256 字节）。按实际读入字节核对应用内预置 SHA-256 与大小，ZIP 自带摘要不参与信任。校验成功后在应用私有 `filesDir/voice` 原子切换；取消、异常、空间不足或中断保留上一个可用模型并清理暂存。飞行模式下可导入本地文件，无广泛存储权限，不长期保留 URI 授权。
6. VoiceHost.onFinal 回到主线程，复核会话号、键盘实例、输入框代次、模式、模型版本、窗口、锁屏和允许输入，再由 `VoiceSession.claim` 保证只交付一次；空结果、旧回调、重复回调全部丢弃。语音取消不动已有草稿；切换输入框、退出或熄屏沿用原有草稿清理规则。
7. `VoiceDelivery.java` 是 `SecureBar.insert(String)` 的纯 Java 路由核心：普通模式只调用宿主 `insert`（`InputConnection.commitText`），密信模式只追加内存 `draft`；不经过宿主组合文本、剪贴板、`NameHints` 学习、日志或候选链路。JVM 测试用同一路由核心与可观测接收器驱动 `VoiceHost.onFinal` 的实际交付路径，并以普通模式作阳性对照。

## 消息格式与异常

| 方法 | 输入和返回 |
|---|---|
| Mail(byte[] secret) | 32 字节 X25519 私钥。生产代码由 Identity 构造 |
| mine() / card(byte[] key) | 返回本机或指定 32 字节公钥的 MJC1 名片 |
| parse(String) | 接受 MJC1 名片或标准 Base64 公钥，返回 32 字节。调用方先 trim |
| fingerprint(String) | SHA-256(公钥) 前 16 字节，以八组大写十六进制显示 |
| send(String text, String recipient) | 返回 MJA1 密文。空白正文或超过 2986 个 UTF-8 字节失败 |
| read(String token) | 返回 String[]，索引 0 是发件人名片，1 是原文。仅接受完整 MJA1，最长 4096 字符 |

标准 Base64，发送端保留填充，不换行。以下 + 表示依顺序拼接。

- MJC1. + Base64(公钥 32 字节 + SHA-256(公钥) 前 4 字节)。校验只检测录入错误，首次交换需独立核对安全码。
- MJA1. + Base64(发件人静态公钥 32 字节 + enc 32 字节 + 密文和认证标签)。固定开销 80 字节，长度为 5 + 4 × ceil((80 + 正文字节数) / 3)。
- HPKE Auth 模式，DHKEM(X25519, HKDF-SHA256)，HKDF-SHA256，ChaCha20-Poly1305。info 为 UTF-8 的 MJA1.，AAD 为空，无 PSK。每封信独立封装。BC seal 返回 [密文, enc]，组包时先放 enc。
- 解析失败、认证失败或收件人不匹配时向上抛异常。UI 提示检查名片或密文，不显示部分明文。新增类型使用独立前缀，保持旧消息格式可读。

## 身份与本地数据

Identity(Context) 首次生成本机身份。AndroidKeyStore 别名 mijian.identity 中的 AES 密钥用于 GCM 包装私钥。identity 偏好文件保存 secret 和 iv。已存在但无法解包时应向用户报告，禁止自动重置旧身份。

- contacts() 按备注返回名片列表。name(card) 缺失返回空串。selected() 缺失返回空串。
- save(name, card) 接收已由 Mail.card(Mail.parse(value)) 规范化的名片。备注长度 1 到 20，同名不同卡拒绝；保存后自动选中。select(card) 只传入已有名片。
- 公开名片、备注和选中状态存于应用私有偏好。删除应用数据会丢失本机身份。自动备份关闭。

## 拼音引擎

Pinyin.prepare(Context, Ready) 在单线程执行器准备资源，通过主线程 Ready.accept(boolean) 返回结果。切换方案后重新调用。编译时的 LAYOUTS 顺序必须与 Pinyin.layouts 及已保存的编号一致，只在末尾追加新方案。

| layout | 方案 | “你好”测试键码 |
|---|---|---|
| 0 | 全拼 | nihao |
| 1 | 自然码 | nihk |
| 2 | 小鹤 | nihc |
| 3 | 微软 | nihk |
| 4 | 智能 ABC | nihk |
| 5 | 拼音加加 | nihd |
| 6 | 四通 | nihd |

配置名为 mj + layout + flags。flags 位 0 开启模糊音，位 1 开启补全及全拼纠错。微软和四通需提供分号键。更新词库或配置时同步修改 Pinyin 的资源目录版本，避免复用旧 ready 标记。

- JNI_OnLoad 由密笺桥接库自身导出。移除它会导致 Android 查找依赖库中同文专用的初始化逻辑，引发启动崩溃。
- start(folder) 建立 Rime 会话。choose(file, schema) 部署方案、选择方案并开启简体。切换时禁止并发操作同一会话。
- press(code) 传 0 清空，正数为 Rime 键值，负数为 -(候选序号 + 1)。退格 0xff08，回车 0xff0d，空格 32。
- Pinyin.select 在全拼部分选词后读取 preedit，按尾部拼音长度取原始剩余键码，重放后只交付一次已选词。智能拼写开启时 suggest.tsv 的 ~ 行提供缺末字母的高频词补全。
- 返回数组 [已上屏词或 null, 拼写串或 null, 候选 0, …]。前两项可能为空。引擎切换中返回空状态。常规状态取第一页，展开时按需补充候选。

## 姓名联想与记忆

typing 偏好键包括 layout（默认 0）、smart（默认开）、fuzzy、names、learn（默认关）。

- NameHints.load(context, sensitive, ordinary) 每次重建内存索引。敏感编辑器和禁止个性化学习的输入框跳过。异步回调通过 generation 丢弃旧请求。
- 仅在开启 names 且授权 READ_CONTACTS 时查询 DISPLAY_NAME_PRIMARY。按当前方案和拼音首字母分别索引。通讯录查询结果仅在内存使用。姓名作为普通词被选中时，如果另行开启学习，也会进入记忆。
- remember(word) 仅在普通模式并开启学习时处理。接受 2 到 6 个汉字的候选词，或 5 秒内连续选择的两个单字。learned 偏好文件以明文词语为键、次数为值，最多 500 项。关闭记忆保留已有数据，清空需单独操作。
- find(context, spelling) 至少两个字母，精确匹配完整编码或首字母，最多返回三项，普通学习模式按次数降序。当前按单字首个读音索引，多音姓名可能匹配不准。不会根据姓名自动绑定收件人。

## 回归检查

运行 [互通脚本](../tests/interop.py) 前按 [构建指南](../README.md) 准备依赖。脚本临时生成双方身份，桌面加密、移动端解密回复、桌面解密并比对发件人。测试数据不得使用生产私钥。

真机验证应覆盖冷启动、上表七组键码、切换输入框、离线读信、拒绝联系人权限和清空学习。使用模拟数据张三、老鼠、李四。选择李四两次、老鼠一次，检查 zs 命中张三、ls 优先李四。另测密信不增加学习次数。

## 混输候选

schemes.py 在构建时生成 mixed.tsv。MixedWords.find(input, fuzzy, smart) 匹配全拼、简拼、混输和音节交界处重字母省略。Pinyin.suggestions 仅在全拼方案调用，Panel 合并去重并复用首选项处理空格。用 tests/Spelling.java 传入 build/assets/mixed.tsv 运行回归测试。

## 1.0.4 候选与输入生命周期

- schemes.build_shortcuts 输出 suggest.tsv，等号行保存常用完整拼写，加号行保存单字后续。Suggestions.merge 对全拼先加入高频精确项，再加入姓名、原混输与 Rime 页，按文本去重。双拼跳过全拼优先表。JNI 仍按原候选位置选词。其余按钮清空拼写后走 Target.insert。
- Panel.render 仅在拼写中显示编码，中文空闲显示固定常用字。Suggestions.idle 在 typing.predict（默认开）允许时按本次选词末字查表，未命中回到常用字。关闭联想仍可点常用字。密码、敏感输入框不展示空闲建议。没有跨词历史、宿主取词或新增学习。密信始终禁用 NameHints 学习。空闲空格和回车不触发候选。
- Target.erase() 的布尔返回值表示是否允许继续尝试删除。普通模式只在退格时检查选区和光标前最多三个 UTF-16 单位，密信只操作草稿。Panel.stopDelete 撤销重复任务，切换模式、失焦或离开窗口均停止。服务处理熄屏和窗口隐藏，清理草稿与候选上下文。
- Keyboard.fitNavigation 取根窗口导航栏和强制手势底部区域，扣除窗口已经留出的间距，旧系统使用系统窗口底部 inset。typing.bottom 默认 0，额外 0–64 dp。Demo.spacing 预览额外距离，保存后下次显示键盘应用。

## 英文补全与键盘外观

Shift 以系统双击间隔判断锁定，单次大写由下一字母消耗。typing.theme 按 0–3 对应默认、黑、白、灰。模式栏保留蓝粉区分。

非敏感英文输入框空闲时可点选固定常用词，无下一词时也显示常用词。英文模式下 Panel 仍通过 Target.insert 逐字母输入。EnglishInput 只保留本次键入的前缀，点选补全插入余下字母和一个尾随空格，紧接着手动按一次空格不重复插入。选词后或手动空格后按末词提供常用搭配。typing.chinese 仅在手动切换中英文时更新，特殊输入框的自动布局不覆盖偏好。普通模式收起按钮调用 Keyboard.requestHideSelf(0)。typing.predict 控制下一词，关闭后仍可补全。退格同步缩短前缀，模式、输入框切换或结束时清空。敏感输入框不启用。词库不读取宿主文本，不学习或联网。词表来源见 NOTICE.md。
