# 拾音 Sonpick — Android 车载 Hi-Fi 私有云无损音乐播放器

**拾音（Sonpick）** 是一款专为 Android 车载中控屏（1024×600 横屏、车机系统及 Android Automotive）打造的 Hi-Fi 级本地与私有云无损音频播放器，采用 **Kotlin + Jetpack Compose** 构建，遵循单向数据流（UDF）与单 Activity + 单 ViewModel（SSOT）架构。

---

## 核心特性

### 1. 私有云 WebDAV 深度集成
- **多服务器管理**：支持添加、编辑、删除多个 WebDAV 服务器配置（兼容 AList / OpenList、群晖 NAS、威联通、Nextcloud 等）。
- **自签名 HTTPS 证书支持**：内置 `TrustAllCertsHelper`，兼容家庭私有云与内网自签名证书，解决 `SSLHandshakeException`。
- **智能目录浏览与筛选**：支持 RFC 4918 `PROPFIND` 协议浏览远程文件夹，按「全部 / 音频 / 视频 / 文件夹」分类筛选。
- **递归扫描与增量同步**：后台多线程递归扫描 WebDAV 曲库，与本地 SQLite（Room）执行三路增量比对（新增 / 更新 / 删除）。
- **离线缓存与 LRU 淘汰**：支持边听边存（Auto-Cache）、手动下载离线曲目、自定义最大缓存上限（MB）及自动 LRU 淘汰清理。

### 2. 车载高保真播放引擎
- **硬件解码与音频焦点**：基于原生 `MediaPlayer`（支持 FLAC / WAV / APE / ALAC / AAC / MP3 / OGG 等格式），自动管理车载 `AudioFocus`（导航语音播报时自动压低音量 Ducking）。
- **DSD 格式安全拦截**：自动识别 `.dsd` / `.dff` / `.dsf` 格式并给出明确提示，避免静默失败。
- **双阶段无缝播放（Gapless Playback）**：
  - 临近曲终（剩余 ≤ 18 秒或进度 ≥ 82%）自动触发 `CarGaplessPreloadEngine` 预下载下一首至本地缓存；
  - 结合 `MediaPlayer.setNextMediaPlayer()` 绑定底层硬件级无缝切换。
- **真硬件 DSP 均衡器（AudioEffect）**：基于 `android.media.audiofx.Equalizer` 与 `BassBoost`，提供 4 套车载调音预设，并支持用户**自定义预设**的创建、编辑与持久化保存。

### 3. 车载人机交互与安全设计
- **76dp 左侧盲操导航栏**：专为左舵驾驶优化，垂直布局释放中控屏宝贵纵向空间；集成时间显示与一键「R 档倒车防惊吓静音」。
- **三种驾驶视图模式**：
  - **音乐模式**：黑胶唱片动效 + 双语歌词流；
  - **视频模式**：车载视频全屏播放（支持手势/快进快退）；
  - **HUD 驾驶模式**：高对比度极简大字卡片，结合 GPS `LocationManager` 获取真实实时车速（km/h）。
- **睡眠定时（Sleep Timer）**：支持 10~120 分钟多档快捷定时，倒计时最后 30 秒平滑淡出音量后自动暂停。
- **双语歌词与时间微调**：支持外挂 `.lrc` 与内嵌歌词（MP3 ID3v2 / FLAC Vorbis Comment / M4A `©lyr`）自动解析、双语翻译展示、点击歌词跳转及 ±0.5s 时间轴偏移微调。
- **座舱主题系统**：内置多种车机氛围主题，支持「夜间隐身模式」（纯黑 OLED 护眼）与自定义强调色。

### 4. 系统与后台服务保障
- **后台播放服务与媒体会话**：基于前台 `Service`（`CarPlaybackService`）与 `MediaSessionCompat`，无缝响应方向盘切歌按键、系统锁屏/通知栏控制及蓝牙断开自动暂停（`ACTION_AUDIO_BECOMING_NOISY`）。
- **真实系统健康监控**：通过 `CarSystemHealthMonitor` 实时采集真实设备 RAM 用量、`/proc/stat` CPU 负载、Choreographer 实时帧率（FPS）及缓冲健康度。
- **播放持久化**：自动记忆上次播放曲目与进度（SharedPreferences），并记录曲目收藏与播放历史（Room SQLite）。

---

## 技术架构

```text
app/src/main/java/com/liuyuanjun/sonpick/
├── CarApplication.kt                # 应用入口、TLS 1.2 兼容与 Coil 带鉴权图片加载器
├── MainActivity.kt                  # 单 Activity 宿主与沉浸式全屏/权限协调
├── data/
│   ├── EqualizerPresetRepository.kt # 内置与用户自定义 EQ 预设持久化管理
│   ├── WebDavConfigRepository.kt    # WebDAV 服务器配置持久化仓库
│   └── db/CloudMusicDatabase.kt     # Room 数据库（云端曲库、收藏、历史记录、播放列表）
├── engine/
│   ├── CarMediaPlayerEngine.kt      # 核心播放引擎（AudioFocus、AudioEffect、setNextMediaPlayer）
│   ├── CarGaplessPreloadEngine.kt   # 预加载、边听边存与 LRU 缓存管理引擎
│   ├── CarSystemHealthMonitor.kt    # 真实系统内存/CPU/帧率监控器
│   └── CarSpeedProvider.kt          # GPS 实时车速监听提供器
├── lyric/
│   └── LrcParser.kt                 # LRC 解析、编码识别与音频内嵌歌词提取
├── model/                           # 数据模型（MediaItem、LyricLine、EqualizerPreset 等）
├── scanner/
│   ├── LocalMediaScanner.kt         # 本机存储与车载 U 盘/TF 卡媒体扫描
│   └── WebDavRecursiveScanner.kt    # WebDAV 多线程递归扫描与 Room 增量对账
├── service/
│   ├── CarPlaybackService.kt        # 前台播放服务与 MediaSession 媒体控制中心
│   └── CarPlaybackSessionBridge.kt  # Service 与 ViewModel 之间的解耦通信桥
├── ui/
│   ├── CarPlayerMainScreen.kt       # 车载主界面编排
│   ├── components/                  # 侧边导航栏、控制条、黑胶唱片、歌词流、播放列表抽屉等
│   ├── dialogs/                     # 均衡器面板、睡眠定时、主题设置、性能监控对话框
│   ├── screens/                     # 私有云文件中心与 WebDAV 服务器配置页面
│   └── theme/                       # 车载暗色主题与动态主题预设
├── viewmodel/
│   └── CarPlayerViewModel.kt        # 全局状态管理（StateFlow SSOT）与业务逻辑编排
└── webdav/
    ├── TrustAllCertsHelper.kt       # 自签名 HTTPS 证书信任辅助工具
    ├── WebDavConnectivityVerifier.kt# WebDAV 连通性与延迟探测
    ├── WebDavDirectoryService.kt    # WebDAV PROPFIND 目录浏览服务
    └── WebDavEngine.kt              # 统一 WebDAV XML 解析与资源映射引擎
```

---

## 构建与运行

### 环境要求
- Android Studio Ladybug / Meerkat 或更高版本
- JDK 17+
- Android SDK `compileSdk = 36`、`minSdk = 21`（兼容 Android 5.0 / 5.1.1+）、`targetSdk = 36`

### 常用命令

```bash
# 编译 Debug 安装包
./gradlew assembleDebug

# 运行本地单元测试
./gradlew test

# 编译 Release（已开启 R8 代码压缩与资源缩减）
./gradlew assembleRelease
```

---

## 权限说明

- `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE`：访问 WebDAV 私有云与网络状态监测
- `READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE`：扫描本机与车载 U 盘本地音视频
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `WAKE_LOCK`：保证息屏或后台切歌时持续解码播放
- `ACCESS_FINE_LOCATION`：用于在 HUD 驾驶模式下获取真实 GPS 车速
- `POST_NOTIFICATIONS`：Android 13+ 前台媒体播放通知栏展示
