package com.liuyuanjun.sonpick.model

import androidx.annotation.StringRes
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.CarStrings

enum class MediaSource(
  @StringRes val labelRes: Int,
  @StringRes val shortLabelRes: Int,
  private val fallbackLabel: String
) {
  LOCAL(R.string.source_local, R.string.source_local_short, "Local"),
  U_DISK(R.string.source_usb, R.string.source_usb_short, "USB / TF"),
  WEBDAV(R.string.source_webdav, R.string.source_webdav_short, "Cloud");

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)
}

enum class PlaybackMode(
  @StringRes val labelRes: Int,
  @StringRes val shortLabelRes: Int,
  private val fallbackLabel: String
) {
  SEQUENCE(R.string.playback_mode_sequence, R.string.playback_mode_sequence_short, "Loop All"),
  REPEAT_ONE(R.string.playback_mode_repeat_one, R.string.playback_mode_repeat_one_short, "Repeat One"),
  SHUFFLE(R.string.playback_mode_shuffle, R.string.playback_mode_shuffle_short, "Shuffle");

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)
}

enum class LyricFontSize(
  @StringRes val labelRes: Int,
  private val fallbackLabel: String,
  val activeSp: Float,
  val inactiveSp: Float,
  val translationActiveSp: Float,
  val translationInactiveSp: Float
) {
  SMALL(R.string.lyric_size_small, "S", 17f, 13f, 11.5f, 10f),
  MEDIUM(R.string.lyric_size_medium, "M", 20f, 14.5f, 13f, 11f),
  LARGE(R.string.lyric_size_large, "L", 24f, 16.5f, 14.5f, 12f);

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)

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
val STANDBY_EMPTY_MEDIA: MediaItem
  get() = MediaItem(
    id = "",
    title = CarStrings.get(R.string.standby_title, "No Track Playing"),
    artist = CarStrings.get(R.string.standby_artist, "Connect WebDAV in Cloud or scan local / USB media"),
    album = CarStrings.get(R.string.app_name, "Sonpick"),
    durationSec = 0,
    format = CarStrings.get(R.string.standby_format, "IDLE"),
    audioSpecs = CarStrings.get(R.string.standby_audio_specs, "Ready for audio source"),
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
  val bands: List<Float>,
  @StringRes val nameRes: Int? = null,
  @StringRes val shortNameRes: Int? = null,
  @StringRes val descriptionRes: Int? = null,
  val loudnessBoost: Float = 0f
) {
  fun resolvedName(): String = nameRes?.let { CarStrings.get(it, name) } ?: name
  fun resolvedShortName(): String = shortNameRes?.let { CarStrings.get(it, name.take(6)) } ?: resolvedName()
  fun resolvedDescription(): String = descriptionRes?.let { CarStrings.get(it, description) } ?: description
}

data class CarSystemHealth(
  val usedRamMb: Int = 46,
  val totalRamMb: Int = 1024,
  val cpuLoadPercent: Int = 14,
  val fps: Int = 60,
  val hwDecoder: String = CarStrings.get(R.string.health_hw_decoder_passthrough, "VPU Hardware Passthrough Active"),
  val bufferHealthPercent: Int = 92
)
