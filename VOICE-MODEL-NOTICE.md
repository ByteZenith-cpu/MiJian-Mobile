# 离线语音模型包说明

APK 默认**不含**模型权重。语音识别需要用户在应用内导入本地 ZIP，飞行模式下也可完成。
应用内没有下载器，不申请 INTERNET 权限，不使用系统云识别或任何在线服务。

## 固定版本

- 引擎：sherpa-onnx 1.12.13，`sherpa-onnx-static-link-onnxruntime-1.12.13.aar`（ARM64，CPU，静态链接 ONNX Runtime）
- 模型：`sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01`
- 模型卡许可：Apache-2.0；修订：`763e4e5169ede1a08c65ee03b20ee6adb797ad0a`
- 权重：`model.int8.onnx`，26,342,340 字节，SHA-256 `68c9c943840f7d9cf3e8a4970ba50f404feb5277f611fa82b7e72267786fa84a`
- 词表：`tokens.txt`，13,366 字节，SHA-256 `6fed8c6c248516f38e7faa19404b57413e8ce259f1cbc1fa4aebc86eac32fdfd`
- 标识：`model.id`，纯文本，内容须等于模型 ID（UTF-8，≤256 字节）

中文流式 Zipformer2 CTC 采用字节级 BPE 解码；按官方示例使用 `model.int8.onnx` 与 `tokens.txt`，
不需要 `bbpe.model` 或其它文件（`OnlineRecognizerConfig.decodingMethod=greedy_search`）。

## ZIP 清单与上限

ZIP 根目录只允许上述三个固定文件名，不允许子目录、绝对路径、路径穿越、重复项、未知项、
目录项、非 STORED/DEFLATED 方法或加密项。整个压缩包读入上限 40 MiB，解压总量上限 40 MiB，
`model.int8.onnx` ≤32 MiB，`tokens.txt` ≤64 KiB，`model.id` ≤256 字节，压缩比上限 1000:1。
读入与解压都按实际字节数设限，导入在应用私有目录暂存，校验通过后才原子切换。

校验**不信任 ZIP 自带摘要**：每个文件的 SHA-256 与 APK 内置的 `ModelManifest` 常量比对，
`model.id` 与固定模型 ID 比对。取消、异常、空间不足或进程中断时保留上一个可用模型并清理残留。

## 本地打包

`tools/make_voice_model_zip.py` 从已下载的模型目录生成合规 ZIP，同时打印每个文件的 SHA-256：

~~~
python tools/make_voice_model_zip.py <模型目录> <输出ZIP路径>
~~~

模型文件请从上述模型卡自行获取；本项目不分发权重。生成后在
`密笺 → 键盘设置 → 离线语音 → 语音模型管理 → 导入本地 ZIP` 选择该文件。

## 许可

sherpa-onnx 1.12.13 与 Kotlin stdlib 1.9.24 为 Apache-2.0，ONNX Runtime 为 MIT，
模型卡标注 Apache-2.0；全文见随包 `APACHE-2.0.txt`、`ONNXRUNTIME-MIT.txt` 与 `NOTICE.md`。
本项目整体按 GPL-3.0 分发，随包第三方组件保留各自许可与版权声明。上游不为本产品背书。
