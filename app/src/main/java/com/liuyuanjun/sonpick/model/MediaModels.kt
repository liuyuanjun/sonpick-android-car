package com.liuyuanjun.sonpick.model

enum class MediaSource(val label: String) {
  LOCAL("本地存储"),
  U_DISK("车载U盘/TF"),
  WEBDAV("私有云")
}

enum class PlaybackMode(val label: String) {
  SEQUENCE("列表循环"),
  REPEAT_ONE("单曲循环"),
  SHUFFLE("随机播放")
}

enum class LyricFontSize(
  val label: String,
  val activeSp: Float,
  val inactiveSp: Float,
  val translationActiveSp: Float,
  val translationInactiveSp: Float
) {
  SMALL("小", 17f, 13f, 11.5f, 10f),
  MEDIUM("中", 20f, 14.5f, 13f, 11f),
  LARGE("大", 24f, 16.5f, 14.5f, 12f);

  fun next(): LyricFontSize = when (this) {
    SMALL -> MEDIUM
    MEDIUM -> LARGE
    LARGE -> SMALL
  }
}

data class LyricLine(
  val timeSec: Float,
  val text: String,
  val translation: String? = null
)

data class MediaItem(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationSec: Int,
  val format: String,
  val audioSpecs: String,
  val source: MediaSource,
  val mediaUrl: String = "",
  val isVideo: Boolean = false,
  val videoSpecs: String? = null,
  val gradientStart: Long,
  val gradientEnd: Long,
  val lyrics: List<LyricLine> = emptyList(),
  val coverUrl: String? = null,
  val lrcUrl: String? = null,
  val contentLength: Long = 0L,
  val lastModified: String = "",
  val etag: String = "",
  val localCachedPath: String? = null,
  val cachedFileSizeBytes: Long = 0L,
  val isFavorite: Boolean = false,
  val cueStartSec: Float = 0f,
  val cueEndSec: Float? = null,
  val replayGainDb: Float? = null
) {
  val isOfflineCached: Boolean
    get() = !localCachedPath.isNullOrBlank()

  val isCueTrack: Boolean
    get() = cueStartSec > 0f || cueEndSec != null
}

/**
 * Clean standby state shown before the user connects a real WebDAV library or scans local media.
 */
val STANDBY_EMPTY_MEDIA = MediaItem(
  id = "",
  title = "暂无正在播放的曲目",
  artist = "请先在「私有云」连接真实 WebDAV 或扫描本机媒体",
  album = "拾音 Sonpick",
  durationSec = 0,
  format = "待机",
  audioSpecs = "等待加载真实音源",
  source = MediaSource.WEBDAV,
  gradientStart = 0xFF0F172A,
  gradientEnd = 0xFF090C12,
  lyrics = emptyList()
)

data class WebDavServer(
  val id: String,
  val name: String,
  val url: String,
  val username: String,
  val isConnected: Boolean = false,
  val latencyMs: Int = -1,
  val cachedTracksCount: Int = 0,
  val prefetchBufferSeconds: Int = 15
)

data class EqualizerPreset(
  val id: String,
  val name: String,
  val description: String,
  val bassBoost: Float,
  val vocalClarity: Float,
  val surroundStage: Float,
  val bands: List<Float>
)

data class CarSystemHealth(
  val usedRamMb: Int = 46,
  val totalRamMb: Int = 1024,
  val cpuLoadPercent: Int = 14,
  val fps: Int = 60,
  val hwDecoder: String = "VPU 硬件解码直通开启",
  val bufferHealthPercent: Int = 92
)
