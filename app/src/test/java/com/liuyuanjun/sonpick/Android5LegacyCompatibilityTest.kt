package com.liuyuanjun.sonpick

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.CredentialCipher
import com.liuyuanjun.sonpick.engine.CarDeviceProfile
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Compatibility & Legacy Performance Mode verification targeting Android 5.1.1 (API 22) head units.
 *
 * Note: Robolectric 4.16+ dropped built-in SDK 21/22 framework jars (throwing UnknownSdk at runtime),
 * so tests execute on supported SDK 30 while explicitly exercising API 22 fallback code paths in
 * CredentialCipher and CarDeviceProfile without reflection.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.R])
class Android5LegacyCompatibilityTest {

  private inline fun withSimulatedLegacySdk(sdkInt: Int, block: () -> Unit) {
    val previousProvider = CarDeviceProfile.sdkIntProvider
    CarDeviceProfile.sdkIntProvider = { sdkInt }
    try {
      block()
    } finally {
      CarDeviceProfile.sdkIntProvider = previousProvider
    }
  }

  @Test
  fun `device profile classifies Android 5_1_1 and low RAM head units as legacy`() {
    val android511 = CarDeviceProfile.evaluate(
      sdkInt = Build.VERSION_CODES.LOLLIPOP_MR1,
      totalRamMb = 1024,
      isLowRamDevice = false
    )
    assertTrue("Android 5.1.1 (API 22) must enable legacy recommendation", android511.isLegacyRecommended)

    val lowRamModern = CarDeviceProfile.evaluate(
      sdkInt = 30,
      totalRamMb = 2048,
      isLowRamDevice = false
    )
    assertTrue("2GB RAM head unit must enable legacy recommendation", lowRamModern.isLegacyRecommended)

    val modernHeadUnit = CarDeviceProfile.evaluate(
      sdkInt = 34,
      totalRamMb = 8192,
      isLowRamDevice = false
    )
    assertFalse("Modern 8GB Android 14 device should use standard quality by default", modernHeadUnit.isLegacyRecommended)
  }

  @Test
  fun `credential cipher works safely on Android 5_1_1 without API 23 KeyGenParameterSpec`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cipher = CredentialCipher(context, sdkInt = Build.VERSION_CODES.LOLLIPOP_MR1)

    val secret = "webdav-secret-pass-511!"
    val encrypted = cipher.encrypt(secret)
    assertTrue(cipher.isEncryptedValue(encrypted))
    assertEquals(secret, cipher.decrypt(encrypted))
  }

  @Test
  fun `view model boots cleanly on Android 5_1_1 with Lite Performance Mode enabled by default`() {
    withSimulatedLegacySdk(Build.VERSION_CODES.LOLLIPOP_MR1) {
      val viewModel = CarPlayerViewModel()

      assertTrue("Android 5.1.1 must auto-enable Lite Performance Mode", viewModel.isLegacyHardwareDetected)
      assertTrue(viewModel.isLitePerformanceMode.value)
      assertEquals(
        "Android 5.1.1 legacy head unit should default to 0-fps Cover Ambience skin",
        com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW,
        viewModel.playerSkin.value
      )

      // User can manually switch skins and toggle Lite Performance Mode off and back on
      viewModel.selectPlayerSkin(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.CLASSIC_COCKPIT)
      assertEquals(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.CLASSIC_COCKPIT, viewModel.playerSkin.value)
      viewModel.selectPlayerSkin(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW)
      assertEquals(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW, viewModel.playerSkin.value)

      viewModel.toggleLitePerformanceMode(false)
      assertFalse(viewModel.isLitePerformanceMode.value)

      viewModel.toggleLitePerformanceMode(true)
      assertTrue(viewModel.isLitePerformanceMode.value)

      // Theme & auto cover theme toggles remain stable on API 22
      viewModel.toggleAutoCoverTheme(true)
      assertTrue(viewModel.isAutoCoverThemeEnabled.value)
      viewModel.selectThemePreset(CarThemePresets.TRACK_RED)
      assertFalse(viewModel.isAutoCoverThemeEnabled.value)
      assertEquals(CarThemePresets.TRACK_RED.id, viewModel.currentTheme.value.id)

      // Pure-Kotlin cover palette & spatial backdrop extraction run cleanly on API 22
      val pixels = IntArray(128) { 0xFF00C853.toInt() }
      val palette = CoverThemeExtractor.extractPaletteFromPixels(pixels)
      assertNotNull(palette)
      val backdrop = CoverThemeExtractor.extractBackdropFromPixels(pixels, 16, 8)
      assertNotNull(backdrop)
    }
  }
}

