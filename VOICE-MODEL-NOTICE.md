# 离线语音模型包说明

Android 1.0.12 支持两种中文流式 Zipformer CTC 模型。APK 不含模型权重；识别在 ARM64 CPU 本地运行，不申请 INTERNET 权限或联网识别。

## 小号模型

- 模型 ID：`sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01`
- 上游修订：`763e4e5169ede1a08c65ee03b20ee6adb797ad0a`；许可：Apache-2.0
- `model.int8.onnx`：26,342,340 字节；SHA-256 `68c9c943840f7d9cf3e8a4970ba50f404feb5277f611fa82b7e72267786fa84a`
- `tokens.txt`：13,366 字节；SHA-256 `6fed8c6c248516f38e7faa19404b57413e8ce259f1cbc1fa4aebc86eac32fdfd`

## 大号模型

- 模型 ID：`sherpa-onnx-streaming-zipformer-ctc-zh-int8-2025-06-30`
- 上游修订：`f29132af655b91f258800df19c5b5d9b9281a5cd`；许可：Apache-2.0
- `model.int8.onnx`：162,290,887 字节；SHA-256 `24ffdc19ba9aaed5a6a9beaede1e087745217d82425cf4041bca0c696661801e`
- `tokens.txt`：20,628 字节；SHA-256 `6193c7ea1c96d0d9a1e9652789b40d13a8a913b434a5451e93158f5a09fd6652`

## 下载与导入

1. 安装密笺 Android 1.0.12。下载[大号模型 ZIP](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/download/v1.0.12/mijian-voice-model-large-1.12.13.zip)或[小号模型 ZIP](https://github.com/ByteZenith-cpu/MiJian-Mobile/releases/download/v1.0.11/mijian-voice-model-1.12.13.zip)。
2. 打开密笺 → 键盘设置 → 离线语音 → 语音模型管理 → 导入本地 ZIP。
3. 导入任一模型 ZIP 会在内置 ID 和 SHA-256 校验通过后启用，并替换当前模型。校验失败、取消或空间不足时保留旧模型。飞行模式下可导入。
4. 返回键盘，长按空格进行语音输入。上游大号原始 `.tar.bz2` 不能直接导入，发行页提供的密笺 ZIP 才符合应用格式。

## ZIP 格式与边界

ZIP 根目录必须只含 `model.int8.onnx`、`tokens.txt`、`model.id` 三个文件，不允许子目录或未知文件。应用按 `model.id` 选择内置清单，并核对模型和词表摘要。压缩包上限 190 MiB，解压总量上限 180 MiB，模型文件上限 170 MiB，词表上限 64 KiB，ID 上限 256 字节，压缩比上限 1000:1。

本地打包命令：

```text
python tools/make_voice_model_zip.py <模型目录> <输出ZIP路径>
```

打包后应只包含上述三个固定文件；`model.id` 必须是该模型的精确 ID，摘要需与本文件及 APK 内置清单一致。

## 许可

sherpa-onnx 1.12.13 与 Kotlin stdlib 1.9.24 为 Apache-2.0，ONNX Runtime 为 MIT；两种模型卡均标注 Apache-2.0。许可全文见随包 `APACHE-2.0.txt`、`ONNXRUNTIME-MIT.txt` 和 `NOTICE.md`。上游不为本产品背书。
