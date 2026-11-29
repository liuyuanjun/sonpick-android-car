# AGENTS.md — 拾音 Sonpick 协作与开发规范

本文件为所有 AI 编程助手与协作者提供统一的项目背景、分支管理与发版约束。开始开发前请优先遵循以下规范。

## 1. 项目概览
- **应用名称**：拾音（Sonpick）— 专为 Android 车载横屏中控（1024×600）与 Android TV / 移动端打造的 Hi-Fi 本地与私有云（WebDAV）无损音乐播放器。
- **技术栈**：Kotlin + Jetpack Compose + Material 3 + Room SQLite + OkHttp + Coil，单 Activity + 单 ViewModel（`CarPlayerViewModel` SSOT）架构。
- **工具链**：JDK 21（Temurin）、Gradle 9.3.1、AGP 9.1.1、`compileSdk = 36`、`minSdk = 21`（兼容 Android 5.0 / 5.1.1+）、`targetSdk = 36`。

## 2. 系统兼容与老旧车机适配规范（硬性约束）
- **最低系统版本红线：`minSdk = 21`（Android 5.0+）**：
  - 重点保障 **Android 5.1.1（API 22）及 1~2GB 内存老旧车机** 的稳定安装与流畅运行；明确不兼容 Android 4.x（Compose / OkHttp 4 / Coil 2 / Room 2.7 均要求 API 21+）。
  - 严禁擅自调高 `minSdk` 或引入最低版本高于 API 21 的依赖导致老车机无法安装。
- **单代码库 + 运行时性能分级（严禁拆独立老车机分支）**：
  - 所有新老设备共用同一主干与单一 APK，不新增 `productFlavors`、不维护平行老车机分支。
  - 通过 `CarDeviceProfile` 自动识别低配/老车机（`Build.VERSION.SDK_INT <= 23` 或 `ActivityManager.isLowRamDevice` 或物理内存 ≤ 2048MB），首次启动自动开启「老车机极速模式（Lite Performance Mode）」，并在系统看板支持手动切换。
- **高版本 Android API 显式守卫**：
  - 所有高于 API 21 的系统 API（如 API 23 `KeyGenParameterSpec`、API 24 `stopForeground(Int)`、API 26 `AudioFocusRequest` / `NotificationChannel`、API 29 `startForeground(..., type)`、API 33 `READ_MEDIA_*` / `POST_NOTIFICATIONS`）必须使用 `Build.VERSION.SDK_INT >= ...` 显式守卫，高版本专属类引用需隔离到 `@RequiresApi` 辅助方法，严禁在 API 21–22 上触发 `VerifyError` 或 `NoSuchMethodError`。
- **老旧车机渲染与内存红线**：
  - 极速模式下关闭 60fps 全屏持续 Canvas 动画（`CarAmbientWaveBackground` 降级为静态渐变背景、`VinylDiscView` 停用持续旋转并移除高耗阴影）。
  - 老旧设备图片加载默认使用 `Bitmap.Config.RGB_565`、关闭 `crossfade`、收敛 Coil 内存缓存占比，并在 `CarApplication.onTrimMemory` / `onLowMemory` 时主动释放缓存。
  - 极速模式下收敛后台并发（WebDAV 递归扫描并发降为 2 线程、跳过静默全库封面预抓取，仅按需加载当前曲目）。
  - 封面取色等图像处理必须先用 `BitmapFactory.Options.inSampleSize` 解码为极小缩略图并立刻 `recycle()`，禁止在主线程或原图尺寸上计算。
- **低版本回归校验**：核心修改需确保 API 22（Android 5.1.1）Robolectric 兼容性测试（`Android5LegacyCompatibilityTest`）通过。

## 3. 分支管理与发版规范（标准 Tag 发版流）
- **日常开发一律在开发分支进行**：
  - 持续迭代可使用 `dev` 分支；独立新功能建议从 `main` 切出 `feat/<功能名>`，缺陷修复切出 `fix/<问题名>`。
  - 禁止直接在 `main` 上提交未验证的日常开发代码。
- **`main` 分支 = 稳定主干（持续集成，不污染正式 Release）**：
  - 开发分支通过 Pull Request（PR）合并进 `main`；PR 与合入 `main` 时会自动运行单元测试、Android Lint 并生成可下载的测试包（Actions Artifact），不会产生多余的正式 Release。
- **打 `v*` Tag = 正式发版（推荐语义化版本，如 `v2.1.0`）**：
  - 准备正式发版前，先在 `app/build.gradle.kts` 中同步更新 `versionCode`（严格递增）与 `versionName`，合并进 `main`。
  - 在 `main` 上推送 `v*` Tag（如 `git tag v2.1.0 && git push origin v2.1.0`，或直接在 GitHub Releases 页面创建新 Tag/Release），GitHub Actions 会自动编译打包并把 APK 挂载到对应的 GitHub Release 附件中。

## 4. 安全与构建约束
- **严禁提交密钥**：`.env`、正式签名文件 `*.jks` / `*.keystore` 严禁提交到仓库；正式版签名仅通过 GitHub Actions Secrets（`RELEASE_KEYSTORE_BASE64`、`STORE_PASSWORD`、`KEY_PASSWORD`）在构建期注入。
- **保留模板与调试配置**：
  - 不要删除根目录的 `.env.example`（Secrets Gradle Plugin 依赖该文件）。
  - 不要修改或删除 `debug.keystore.base64`（CI 在未配置正式签名时会自动解码用于构建可安装的 Debug APK）。
  - 不要修改默认 APK 输出路径（`app/build/outputs/apk/debug/app-debug.apk`）或随意新增 `productFlavors`。
- **提交前校验**：修改代码后至少确认 Debug 编译（`./gradlew assembleDebug`）、Android Lint（`./gradlew lintDebug`）以及核心纯 JVM / API 22 兼容性单元测试通过。
