# AGENTS.md — 拾音 Sonpick 协作与开发规范

本文件为所有 AI 编程助手与协作者提供统一的项目背景、分支管理与发版约束。开始开发前请优先遵循以下规范。

## 1. 项目概览
- **应用名称**：拾音（Sonpick）— 专为 Android 车载横屏中控（1024×600）与 Android TV / 移动端打造的 Hi-Fi 本地与私有云（WebDAV）无损音乐播放器。
- **技术栈**：Kotlin + Jetpack Compose + Material 3 + Room SQLite + OkHttp + Coil，单 Activity + 单 ViewModel（`CarPlayerViewModel` SSOT）架构。
- **工具链**：JDK 21（Temurin）、Gradle 9.3.1、AGP 9.1.1、`compileSdk = 36`、`minSdk = 24`、`targetSdk = 36`。

## 2. 分支管理与发版规范（标准 Tag 发版流）
- **日常开发一律在开发分支进行**：
  - 持续迭代可使用 `dev` 分支；独立新功能建议从 `main` 切出 `feat/<功能名>`，缺陷修复切出 `fix/<问题名>`。
  - 禁止直接在 `main` 上提交未验证的日常开发代码。
- **`main` 分支 = 稳定主干（持续集成，不污染正式 Release）**：
  - 开发分支通过 Pull Request（PR）合并进 `main`；PR 与合入 `main` 时会自动运行单元测试、Android Lint 并生成可下载的测试包（Actions Artifact），不会产生多余的正式 Release。
- **打 `v*` Tag = 正式发版（推荐语义化版本，如 `v2.1.0`）**：
  - 准备正式发版前，先在 `app/build.gradle.kts` 中同步更新 `versionCode`（严格递增）与 `versionName`，合并进 `main`。
  - 在 `main` 上推送 `v*` Tag（如 `git tag v2.1.0 && git push origin v2.1.0`，或直接在 GitHub Releases 页面创建新 Tag/Release），GitHub Actions 会自动编译打包并把 APK 挂载到对应的 GitHub Release 附件中。

## 3. 安全与构建约束
- **严禁提交密钥**：`.env`、正式签名文件 `*.jks` / `*.keystore` 严禁提交到仓库；正式版签名仅通过 GitHub Actions Secrets（`RELEASE_KEYSTORE_BASE64`、`STORE_PASSWORD`、`KEY_PASSWORD`）在构建期注入。
- **保留模板与调试配置**：
  - 不要删除根目录的 `.env.example`（Secrets Gradle Plugin 依赖该文件）。
  - 不要修改或删除 `debug.keystore.base64`（CI 在未配置正式签名时会自动解码用于构建可安装的 Debug APK）。
  - 不要修改默认 APK 输出路径（`app/build/outputs/apk/debug/app-debug.apk`）或随意新增 `productFlavors`。
- **提交前校验**：修改代码后至少确认 Debug 编译（`./gradlew assembleDebug`）、Android Lint（`./gradlew lintDebug`）以及核心纯 JVM 单元测试通过。
