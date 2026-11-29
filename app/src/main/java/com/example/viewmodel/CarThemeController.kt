package com.example.viewmodel

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import com.example.CarApplication
import com.example.engine.CarDeviceProfile
import com.example.engine.DevicePerformanceProfile
import com.example.model.MediaItem
import com.example.ui.theme.CarAccentColor
import com.example.ui.theme.CarThemePreset
import com.example.ui.theme.CarThemePresets
import com.example.ui.theme.CoverThemeExtractor
import com.example.ui.theme.ExtractedCoverPalette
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

  private var coverThemeJob: Job? = null
  private var coverThemeObserverJob: Job? = null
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
        }
    }
  }

  fun selectThemePreset(preset: CarThemePreset) {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = preset
    _currentTheme.value = preset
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
      _currentTheme.value = manualBaseTheme
    }
  }

  fun toggleStealthNightMode() {
    val newStealth = !manualBaseTheme.isStealthNightMode
    manualBaseTheme = if (newStealth) {
      manualBaseTheme.copy(
        isStealthNightMode = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0A0A0A),
        surfaceVariant = Color(0xFF141414),
        border = Color(0xFF222222)
      )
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

    val palette = activeCoverPalette
    _currentTheme.value = if (_isAutoCoverThemeEnabled.value && palette != null) {
      CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, palette)
    } else {
      manualBaseTheme
    }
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
    _currentTheme.value = manualBaseTheme
    persistPreferences()
  }

  fun resetToDefaultTheme() {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = CarThemePresets.defaultPreset
    _currentTheme.value = CarThemePresets.defaultPreset
    persistPreferences()
  }

  fun restorePreferences() {
    try {
      val prefs = prefsProvider() ?: return
      val savedPresetId = prefs.getString(KEY_THEME_PRESET_ID, null)
      val savedStealth = prefs.getBoolean(KEY_THEME_STEALTH_NIGHT, false)
      val savedAutoCover = prefs.getBoolean(KEY_THEME_AUTO_COVER, false)

      val base = CarThemePresets.presets.find { it.id == savedPresetId } ?: CarThemePresets.defaultPreset
      manualBaseTheme = if (savedStealth) {
        base.copy(
          isStealthNightMode = true,
          background = Color(0xFF000000),
          surface = Color(0xFF0A0A0A),
          surfaceVariant = Color(0xFF141414),
          border = Color(0xFF222222)
        )
      } else {
        base
      }
      _currentTheme.value = manualBaseTheme
      _isAutoCoverThemeEnabled.value = savedAutoCover
      _isLitePerformanceMode.value = if (prefs.contains(KEY_LITE_PERFORMANCE_MODE)) {
        prefs.getBoolean(KEY_LITE_PERFORMANCE_MODE, deviceProfile.isLegacyRecommended)
      } else {
        deviceProfile.isLegacyRecommended
      }
    } catch (_: Throwable) {}
  }

  private fun persistPreferences() {
    try {
      prefsProvider()?.edit()?.apply {
        putString(KEY_THEME_PRESET_ID, manualBaseTheme.id)
        putBoolean(KEY_THEME_STEALTH_NIGHT, manualBaseTheme.isStealthNightMode)
        putBoolean(KEY_THEME_AUTO_COVER, _isAutoCoverThemeEnabled.value)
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
      _currentTheme.value = manualBaseTheme
      return
    }

    val (cacheHit, cachedPalette) = CoverThemeExtractor.getCachedPalette(coverUrl)
    if (cacheHit) {
      if (cachedPalette != null) {
        activeCoverPalette = cachedPalette
        _isCoverThemeApplied.value = true
        _currentTheme.value = CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, cachedPalette)
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
        _currentTheme.value = manualBaseTheme
      }
      return
    }

    if (coverUrl.startsWith("http://", ignoreCase = true) || coverUrl.startsWith("https://", ignoreCase = true)) {
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      _currentTheme.value = manualBaseTheme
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
        _currentTheme.value = CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, extracted)
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
        _currentTheme.value = manualBaseTheme
      }
    }
  }

  fun cancel() {
    coverThemeJob?.cancel()
    coverThemeObserverJob?.cancel()
  }

  companion object {
    private const val KEY_THEME_PRESET_ID = "theme_preset_id"
    private const val KEY_THEME_STEALTH_NIGHT = "theme_stealth_night"
    private const val KEY_THEME_AUTO_COVER = "theme_auto_cover_enabled"
    private const val KEY_LITE_PERFORMANCE_MODE = "lite_performance_mode_enabled"
  }
}
