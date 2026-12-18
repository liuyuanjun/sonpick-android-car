package com.liuyuanjun.sonpick.viewmodel

import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import com.liuyuanjun.sonpick.CarApplication
import com.liuyuanjun.sonpick.engine.CarDeviceProfile
import com.liuyuanjun.sonpick.engine.DevicePerformanceProfile
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.ui.theme.CarAccentColor
import java.util.Calendar
import com.liuyuanjun.sonpick.ui.theme.CarThemePreset
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.ui.theme.CoverBackdropPalette
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.ui.theme.ExtractedCoverPalette
import com.liuyuanjun.sonpick.ui.theme.PlayerSkin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages automotive cockpit theme presets, stealth night mode, custom accent colors,
 * dynamic album-cover palette extraction, and legacy-hardware Lite Performance Mode.
 */
internal class CarThemeController(
  private val scope: CoroutineScope,
  private val prefsProvider: () -> SharedPreferences?,
  private val onLiteModeEnabled: () -> Unit = {}
) {

  private val deviceProfile: DevicePerformanceProfile =
    CarDeviceProfile.detect(CarApplication.safeContext)

  val isLegacyHardwareDetected: Boolean
    get() = deviceProfile.isLegacyRecommended

  private var manualBaseTheme: CarThemePreset = CarThemePresets.defaultPreset
  private var activeCoverPalette: ExtractedCoverPalette? = null

  private val _currentTheme = MutableStateFlow(CarThemePresets.defaultPreset)
  val currentTheme: StateFlow<CarThemePreset> = _currentTheme.asStateFlow()

  private val _isLitePerformanceMode = MutableStateFlow(deviceProfile.isLegacyRecommended)
  val isLitePerformanceMode: StateFlow<Boolean> = _isLitePerformanceMode.asStateFlow()

  private val _isAutoCoverThemeEnabled = MutableStateFlow(false)
  val isAutoCoverThemeEnabled: StateFlow<Boolean> = _isAutoCoverThemeEnabled.asStateFlow()

  private val _isCoverThemeApplied = MutableStateFlow(false)
  val isCoverThemeApplied: StateFlow<Boolean> = _isCoverThemeApplied.asStateFlow()

  private fun defaultSkinForHardware(): PlayerSkin {
    return if (deviceProfile.isLegacyRecommended) PlayerSkin.COVER_FLOW else PlayerSkin.CLASSIC_COCKPIT
  }

  private val _isAutoNightModeEnabled = MutableStateFlow(false)
  val isAutoNightModeEnabled: StateFlow<Boolean> = _isAutoNightModeEnabled.asStateFlow()

  private val _playerSkin = MutableStateFlow(defaultSkinForHardware())
  val playerSkin: StateFlow<PlayerSkin> = _playerSkin.asStateFlow()

  private val _coverBackdrop = MutableStateFlow<CoverBackdropPalette?>(null)
  val coverBackdrop: StateFlow<CoverBackdropPalette?> = _coverBackdrop.asStateFlow()

  private var coverThemeJob: Job? = null
  private var coverBackdropJob: Job? = null
  private var prewarmBackdropJob: Job? = null
  private var coverThemeObserverJob: Job? = null
  private var autoNightMonitorJob: Job? = null
  private var currentMediaProvider: (() -> MediaItem)? = null

  fun observeCurrentMedia(mediaFlow: StateFlow<MediaItem>) {
    currentMediaProvider = { mediaFlow.value }
    coverThemeObserverJob?.cancel()
    coverThemeObserverJob = scope.launch {
      mediaFlow
        .map { Triple(it.id, it.coverUrl, it.isVideo) }
        .distinctUntilChanged()
        .collect {
          if (_isAutoCoverThemeEnabled.value) {
            applyCoverThemeForCurrentTrack(immediate = false)
          }
          if (_playerSkin.value == PlayerSkin.COVER_FLOW) {
            applyCoverBackdropForCurrentTrack(immediate = false)
          }
        }
    }
  }

  fun selectPlayerSkin(skin: PlayerSkin) {
    if (_playerSkin.value == skin) {
      if (skin == PlayerSkin.COVER_FLOW && _coverBackdrop.value == null) {
        applyCoverBackdropForCurrentTrack(immediate = true)
      }
      return
    }
    _playerSkin.value = skin
    persistPreferences()
    if (skin == PlayerSkin.COVER_FLOW) {
      applyCoverBackdropForCurrentTrack(immediate = true)
    } else {
      coverBackdropJob?.cancel()
    }
  }

  fun selectThemePreset(preset: CarThemePreset) {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = preset
    _currentTheme.value = resolveEffectiveTheme(manualBaseTheme)
    persistPreferences()
  }

  fun toggleLitePerformanceMode(enabled: Boolean? = null) {
    val target = enabled ?: !_isLitePerformanceMode.value
    _isLitePerformanceMode.value = target
    if (target) {
      onLiteModeEnabled()
    }
    try {
      prefsProvider()?.edit()?.putBoolean(KEY_LITE_PERFORMANCE_MODE, target)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleAutoCoverTheme(enabled: Boolean? = null) {
    val target = enabled ?: !_isAutoCoverThemeEnabled.value
    _isAutoCoverThemeEnabled.value = target
    persistPreferences()
    if (target) {
      applyCoverThemeForCurrentTrack(immediate = true)
    } else {
      coverThemeJob?.cancel()
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      refreshDisplayedTheme()
    }
  }

  fun toggleAutoNightMode(enabled: Boolean? = null) {
    val target = enabled ?: !_isAutoNightModeEnabled.value
    _isAutoNightModeEnabled.value = target
    persistPreferences()
    if (target) {
      startAutoNightMonitor()
    } else {
      autoNightMonitorJob?.cancel()
      autoNightMonitorJob = null
    }
    refreshDisplayedTheme()
  }

  fun toggleStealthNightMode() {
    val newStealth = !manualBaseTheme.isStealthNightMode
    manualBaseTheme = if (newStealth) {
      applyStealthSurfaces(manualBaseTheme)
    } else {
      val basePreset = CarThemePresets.presets.find { it.id == manualBaseTheme.id } ?: CarThemePresets.defaultPreset
      manualBaseTheme.copy(
        isStealthNightMode = false,
        background = basePreset.background,
        surface = basePreset.surface,
        surfaceVariant = basePreset.surfaceVariant,
        border = basePreset.border
      )
    }
    refreshDisplayedTheme()
    persistPreferences()
  }

  fun setCustomAccent(accent: CarAccentColor) {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = manualBaseTheme.copy(
      primary = accent.color,
      primaryGlow = accent.glow
    )
    refreshDisplayedTheme()
    persistPreferences()
  }

  fun resetToDefaultTheme() {
    coverThemeJob?.cancel()
    coverBackdropJob?.cancel()
    autoNightMonitorJob?.cancel()
    autoNightMonitorJob = null
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    _isAutoNightModeEnabled.value = false
    manualBaseTheme = CarThemePresets.defaultPreset
    _currentTheme.value = CarThemePresets.defaultPreset
    val defaultSkin = defaultSkinForHardware()
    _playerSkin.value = defaultSkin
    if (defaultSkin == PlayerSkin.COVER_FLOW) {
      applyCoverBackdropForCurrentTrack(immediate = true)
    } else {
      _coverBackdrop.value = null
    }
    persistPreferences()
  }

  private fun applyStealthSurfaces(theme: CarThemePreset): CarThemePreset {
    return theme.copy(
      isStealthNightMode = true,
      background = Color(0xFF000000),
      surface = Color(0xFF0A0A0A),
      surfaceVariant = Color(0xFF141414),
      border = Color(0xFF222222)
    )
  }

  private fun resolveEffectiveTheme(base: CarThemePreset): CarThemePreset {
    val nightEngaged = _isAutoNightModeEnabled.value && evaluateIsNightNow()
    val effectiveBase = if (nightEngaged && !base.isStealthNightMode) {
      applyStealthSurfaces(base)
    } else {
      base
    }
    val palette = activeCoverPalette
    return if (_isAutoCoverThemeEnabled.value && palette != null) {
      CoverThemeExtractor.buildAutomotiveTheme(effectiveBase, palette)
    } else {
      effectiveBase
    }
  }

  private fun refreshDisplayedTheme() {
    _currentTheme.value = resolveEffectiveTheme(manualBaseTheme)
  }

  private fun evaluateIsNightNow(): Boolean {
    val hour = try {
      Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    } catch (_: Throwable) {
      12
    }
    val systemNight = try {
      val ctx = CarApplication.safeContext
      val uiMode = ctx?.resources?.configuration?.uiMode ?: 0
      (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    } catch (_: Throwable) {
      false
    }
    return isNightTimeHour(hour, systemNight)
  }

  private fun startAutoNightMonitor() {
    autoNightMonitorJob?.cancel()
    autoNightMonitorJob = scope.launch {
      while (_isAutoNightModeEnabled.value) {
        refreshDisplayedTheme()
        delay(60_000L)
      }
    }
  }

  fun restorePreferences() {
    try {
      val prefs = prefsProvider() ?: return
      val savedPresetId = prefs.getString(KEY_THEME_PRESET_ID, null)
      val savedStealth = prefs.getBoolean(KEY_THEME_STEALTH_NIGHT, false)
      val savedAutoCover = prefs.getBoolean(KEY_THEME_AUTO_COVER, false)
      val savedAutoNight = prefs.getBoolean(KEY_THEME_AUTO_NIGHT, false)

      val base = CarThemePresets.presets.find { it.id == savedPresetId } ?: CarThemePresets.defaultPreset
      manualBaseTheme = if (savedStealth) applyStealthSurfaces(base) else base
      _isAutoCoverThemeEnabled.value = savedAutoCover
      _isAutoNightModeEnabled.value = savedAutoNight
      _currentTheme.value = resolveEffectiveTheme(manualBaseTheme)
      if (savedAutoNight) {
        startAutoNightMonitor()
      }
      _isLitePerformanceMode.value = if (prefs.contains(KEY_LITE_PERFORMANCE_MODE)) {
        prefs.getBoolean(KEY_LITE_PERFORMANCE_MODE, deviceProfile.isLegacyRecommended)
      } else {
        deviceProfile.isLegacyRecommended
      }
      val savedSkin = PlayerSkin.fromStorageKey(prefs.getString(KEY_PLAYER_SKIN, null))
      _playerSkin.value = savedSkin ?: defaultSkinForHardware()
    } catch (_: Throwable) {}
  }

  fun getManualBasePresetId(): String = manualBaseTheme.id

  fun isManualStealthNightMode(): Boolean = manualBaseTheme.isStealthNightMode

  fun applyBackupThemePreferences(
    presetId: String?,
    isStealth: Boolean,
    isAutoCover: Boolean,
    isAutoNight: Boolean,
    isLite: Boolean?,
    playerSkinKey: String? = null
  ) {
    coverThemeJob?.cancel()
    coverBackdropJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    val base = CarThemePresets.presets.find { it.id == presetId } ?: CarThemePresets.defaultPreset
    manualBaseTheme = if (isStealth) applyStealthSurfaces(base) else base
    _isAutoCoverThemeEnabled.value = isAutoCover
    _isAutoNightModeEnabled.value = isAutoNight
    if (isLite != null) {
      toggleLitePerformanceMode(isLite)
    }
    PlayerSkin.fromStorageKey(playerSkinKey)?.let { restoredSkin ->
      _playerSkin.value = restoredSkin
    }
    if (isAutoNight) {
      startAutoNightMonitor()
    } else {
      autoNightMonitorJob?.cancel()
      autoNightMonitorJob = null
    }
    refreshDisplayedTheme()
    persistPreferences()
    if (isAutoCover) {
      applyCoverThemeForCurrentTrack(immediate = true)
    }
    if (_playerSkin.value == PlayerSkin.COVER_FLOW) {
      applyCoverBackdropForCurrentTrack(immediate = true)
    }
  }

  private fun persistPreferences() {
    try {
      prefsProvider()?.edit()?.apply {
        putString(KEY_THEME_PRESET_ID, manualBaseTheme.id)
        putBoolean(KEY_THEME_STEALTH_NIGHT, manualBaseTheme.isStealthNightMode)
        putBoolean(KEY_THEME_AUTO_COVER, _isAutoCoverThemeEnabled.value)
        putBoolean(KEY_THEME_AUTO_NIGHT, _isAutoNightModeEnabled.value)
        putString(KEY_PLAYER_SKIN, _playerSkin.value.storageKey)
        apply()
      }
    } catch (_: Throwable) {}
  }

  private fun applyCoverThemeForCurrentTrack(immediate: Boolean = false) {
    coverThemeJob?.cancel()
    if (!_isAutoCoverThemeEnabled.value) return

    val media = currentMediaProvider?.invoke() ?: return
    val coverUrl = media.coverUrl
    if (media.id.isBlank() || media.isVideo || coverUrl.isNullOrBlank()) {
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      refreshDisplayedTheme()
      return
    }

    val (cacheHit, cachedPalette) = CoverThemeExtractor.getCachedPalette(coverUrl)
    if (cacheHit) {
      if (cachedPalette != null) {
        activeCoverPalette = cachedPalette
        _isCoverThemeApplied.value = true
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
      }
      refreshDisplayedTheme()
      return
    }

    if (coverUrl.startsWith("http://", ignoreCase = true) || coverUrl.startsWith("https://", ignoreCase = true)) {
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      refreshDisplayedTheme()
      return
    }

    val expectedTrackId = media.id
    coverThemeJob = scope.launch {
      if (!immediate) {
        delay(if (_isLitePerformanceMode.value) 150L else 60L)
      }
      val extracted = withContext(Dispatchers.Default) {
        val ctx = try {
          CarApplication.safeContext ?: CarApplication.instance
        } catch (_: Throwable) {
          null
        }
        CoverThemeExtractor.extractFromCoverSource(ctx, coverUrl)
      }
      val latestMedia = currentMediaProvider?.invoke()
      if (!_isAutoCoverThemeEnabled.value || latestMedia?.id != expectedTrackId) return@launch

      if (extracted != null) {
        activeCoverPalette = extracted
        _isCoverThemeApplied.value = true
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
      }
      refreshDisplayedTheme()
    }
  }

  /**
   * Pre-warms tiny 40x40 thumbnail backdrop & palette extraction in [CoverThemeExtractor]
   * for upcoming adjacent (next / previous) tracks so cover-swipe transitions hit cache in 0ms
   * without ever flashing a fallback blue background.
   */
  fun prewarmCoverBackdrops(coverUrls: List<String>) {
    if (_isLitePerformanceMode.value || _playerSkin.value != PlayerSkin.COVER_FLOW) return
    val candidates = coverUrls
      .map { it.trim() }
      .filter { raw ->
        raw.isNotBlank() &&
          !raw.startsWith("http://", ignoreCase = true) &&
          !raw.startsWith("https://", ignoreCase = true) &&
          !CoverThemeExtractor.getCachedBackdrop(raw).first
      }
      .distinct()
    if (candidates.isEmpty()) return

    prewarmBackdropJob?.cancel()
    prewarmBackdropJob = scope.launch(Dispatchers.Default) {
      val ctx = try {
        CarApplication.safeContext ?: CarApplication.instance
      } catch (_: Throwable) {
        null
      }
      for (url in candidates) {
        if (!CoverThemeExtractor.getCachedBackdrop(url).first) {
          CoverThemeExtractor.extractBackdropFromCoverSource(ctx, url)
        }
      }
    }
  }

  private fun applyCoverBackdropForCurrentTrack(immediate: Boolean = false) {
    coverBackdropJob?.cancel()
    if (_playerSkin.value != PlayerSkin.COVER_FLOW) return

    val media = currentMediaProvider?.invoke()
    if (media == null || media.id.isBlank() || media.isVideo) {
      _coverBackdrop.value = null
      return
    }

    val coverUrl = media.coverUrl
    if (coverUrl.isNullOrBlank() ||
      coverUrl.startsWith("http://", ignoreCase = true) ||
      coverUrl.startsWith("https://", ignoreCase = true)
    ) {
      // Keep the previous atmospheric backdrop while the new track's cover is downloading/resolving
      // instead of resetting to null and flashing a harsh blue fallback.
      return
    }

    val (cacheHit, cachedBackdrop) = CoverThemeExtractor.getCachedBackdrop(coverUrl)
    if (cacheHit) {
      if (cachedBackdrop != null) {
        _coverBackdrop.value = cachedBackdrop
      }
      return
    }

    val expectedTrackId = media.id
    coverBackdropJob = scope.launch {
      if (!immediate) {
        delay(if (_isLitePerformanceMode.value) 60L else 20L)
      }
      val extracted = withContext(Dispatchers.Default) {
        val ctx = try {
          CarApplication.safeContext ?: CarApplication.instance
        } catch (_: Throwable) {
          null
        }
        CoverThemeExtractor.extractBackdropFromCoverSource(ctx, coverUrl)
      }
      val latestMedia = currentMediaProvider?.invoke()
      if (_playerSkin.value != PlayerSkin.COVER_FLOW || latestMedia?.id != expectedTrackId) return@launch
      if (extracted != null) {
        _coverBackdrop.value = extracted
      }
    }
  }

  fun cancel() {
    coverThemeJob?.cancel()
    coverBackdropJob?.cancel()
    prewarmBackdropJob?.cancel()
    coverThemeObserverJob?.cancel()
    autoNightMonitorJob?.cancel()
  }

  companion object {
    private const val KEY_THEME_PRESET_ID = "theme_preset_id"
    private const val KEY_THEME_STEALTH_NIGHT = "theme_stealth_night"
    private const val KEY_THEME_AUTO_COVER = "theme_auto_cover_enabled"
    private const val KEY_THEME_AUTO_NIGHT = "theme_auto_night_enabled"
    private const val KEY_LITE_PERFORMANCE_MODE = "lite_performance_mode_enabled"
    private const val KEY_PLAYER_SKIN = "player_skin_id"

    /**
     * Night anti-glare hours: 19:00 through 06:59 local time, or system dark mode override.
     */
    fun isNightTimeHour(hourOfDay: Int, isSystemNight: Boolean = false): Boolean {
      val normalized = ((hourOfDay % 24) + 24) % 24
      return isSystemNight || normalized >= 19 || normalized < 7
    }
  }
}
