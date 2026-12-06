# Agent

原生 Android 客户端，不套 WebView。Kotlin + Jetpack Compose。

## 已实现

- 对话与工具调用：`list_files`、`read_file`、`write_file`、`fetch_url`、`speak_text`、`get_time`
- TTS 前台服务，通知栏可停止，退到后台继续读
- 工作区文件：系统文件选择器导入手机文件，工作区内读写
- 积分：默认 400 分，按模型返回的 token 扣减（1 分 = 1000 token）
- 五页界面：对话 / 文件 / 语音 / 部署 / 我的
- 部署向导：服务器一键命令、连接测试、管理员初始化、登录/注册
- 管理员权限：只有 admin 能改默认积分和指定账号积分；普通账号只读
- 本机管理员 PIN：不接服务器时也能锁住积分设置
- 兼容任意 OpenAI 格式接口：Base URL + API Key + 模型名

## 相关仓库

- [agent-api](https://github.com/cvcxx000/agent-api)：旧版网页 / 终端工具型 Agent API，包含网页界面、终端 TUI、Skill、工作流、子 Agent 和 Python 工具执行。
- 本仓库 `agent-app`：新的原生 Android 客户端，不套 WebView；服务端部署、账号和积分以这里的 Node 服务为准。

## 界面预览

![五页界面预览](docs/previews/overview.png)

| 对话 | 文件 | 语音 |
| --- | --- | --- |
| ![对话](docs/previews/chat.png) | ![文件](docs/previews/files.png) | ![语音](docs/previews/voice.png) |

| 部署 | 我的 |
| --- | --- |
| ![部署](docs/previews/deploy.png) | ![我的](docs/previews/me.png) |

预览图带斜向水印，来源：`cvcxx000/agent-app`。

## 后端部署

服务器需要 Linux + Node.js 18+：

```bash
curl -fsSL https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/install.sh | sudo bash -s -- --port 8787 --credits 400
```

装完在 App「部署」页填 `http://服务器IP:8787`，测试连接，再初始化管理员。管理员账号默认是 `admin@local`。

不指定管理员密码时，服务保持未初始化，由 App 初始化；也可以加 `--admin-pass '你的密码'` 直接建好管理员。

详见 [server/README.md](server/README.md)。

## 构建

需要 JDK 17、Android SDK 34、Gradle 8.7。

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
gradle :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

## 说明

- 这是原生工程，模型请求、工具执行、积分账本都在 Kotlin 内完成，不启动本地 Python 服务，也不加载网页。
- 首次使用在「我的」里填 Base URL、API Key、模型名。
- 接服务器后，账号和积分由服务器记账；不接服务器时用本机账本，清数据会重置。
- 当前只提供 Android；iOS 端需要单独的 SwiftUI 工程，不能在此 Linux 环境编译。

