# Agent

原生 Android 客户端，不套 WebView。Kotlin + Jetpack Compose。

## 已实现

- 对话与工具调用：`list_files`、`read_file`、`write_file`、`fetch_url`、`speak_text`、`get_time`
- TTS 前台服务，通知栏可停止，退到后台继续读
- 工作区文件：系统文件选择器导入手机文件，工作区内读写
- 本地积分：首次 400 分，按模型返回的 token 扣减（1 分 = 1000 token）
- 四页界面：对话 / 文件 / 语音 / 我的
- 兼容任意 OpenAI 格式接口：Base URL + API Key + 模型名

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
- 首次使用在“我的”里填 Base URL、API Key、模型名。
- 当前只提供 Android；iOS 端需要单独的 SwiftUI 工程，不能在此 Linux 环境编译。
- 积分账本在本地，清除数据会重置；正式收费需要接远端账本。
