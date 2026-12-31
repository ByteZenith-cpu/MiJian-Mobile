# 密笺移动端开发指南

本文是 Milian-Mobile 的开发指南初版框架。接口、调用方向及数据边界以 [开发接口](docs/interfaces.md) 和当前代码为准；标记“待补充”的内容尚未核实。

## 从哪里开始

先阅读 [README](README.md) 了解产品和使用方式，再阅读 [开发接口](docs/interfaces.md) 了解修改入口、输入与收发流程及接口边界。平台声明见 [AndroidManifest.xml](AndroidManifest.xml)。

## 按功能定位

首页、名片和设置从 [Demo.java](Demo.java) 开始；输入法服务与生命周期从 [Keyboard.java](Keyboard.java) 开始。按键和候选词见 [Panel.java](Panel.java)，明文与密文分流见 [SecureBar.java](SecureBar.java)。

拼音方案涉及 [schemes.py](schemes.py)、[Pinyin.java](Pinyin.java) 和 [bridge.c](bridge.c)；姓名建议见 [NameHints.java](NameHints.java)。身份、密钥与通讯录见 [Identity.java](Identity.java)，消息编解码见 [Mail.java](Mail.java)。

## 修改流程

先确认需求与影响范围，沿入口检查调用链、状态归属和数据流，再做最小改动。涉及接口、格式或权限时同步检查调用方和桌面端兼容性。完成后运行相关测试，记录已验证事项与未验证项，并同步更新文档。

## 边界约定

密信模式的明文草稿不要传给宿主输入框、日志或学习词库；加密成功后才交付密文，失败时保留草稿。真实密钥和明文不应进入日志或测试样本。具体流程以开发接口文档为准。

保持离线输入与跨端名片、私信格式的兼容；涉及网络、密钥存储、导出或 Android 权限的改动，应先明确数据流和影响，并补充验证。

## 构建与运行（待补充）

待核对并记录工具链和依赖版本、构建前准备、[build.py](build.py) 的用法、方案生成、产物位置及安装步骤。未验证的命令不要作为已验证步骤使用。

## 测试与回归（待补充）

查看 [tests](tests/) 中现有用例。按改动覆盖输入法生命周期、离线拼音、密信收发与失败处理，以及与桌面端双向互通。待补充自动化命令、设备矩阵和手工回归步骤。

## 文档维护

人与 AI 开发前均应先读本指南与接口文档，再核对当前代码。发现文档与实现不一致时记录差异并核实；不要把推测写成事实。接口或行为改变时同步维护相关文档和测试。

## 1.0.4 测试构建

本次使用 Windows、JBR 17、Android 35、原有 ARM64 Trime 和 Zig 工具链。设置 MIJIAN_SDK、JAVA_HOME 和已有签名环境 MJ_KEYSTORE、MJ_PASSWORD 后运行 python build.py。不要提交签名材料。新增 suggest.tsv 从 APK assets 直接加载，未修改部署到 profiles101b 的 Rime 配置。

在仓库根目录执行以下 PowerShell 命令。Windows 互通测试需要带 HPKE 的 PyCryptodome 和桌面端 desktop_app 路径。测试不需要真实身份。

~~~powershell
javac -encoding UTF-8 -d build/test MixedWords.java Suggestions.java tests/Spelling.java tests/Candidates.java
java -cp build/test fun.mijian.ime.Candidates build/assets
java -cp build/test fun.mijian.ime.Spelling build/assets/mixed.tsv
python -B tests/interop.py $desktop_app "$env:MIJIAN_SDK/bcprov-jdk18on-1.87.jar"
~~~

[本次变更与验收](CHANGELOG.md)
