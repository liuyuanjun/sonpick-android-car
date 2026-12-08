package com.liuyuanjun.sonpick

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackMode
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.webdav.WebDavResource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("拾音 Sonpick", appName)
  }

  @Test
  fun `test car player view model clean empty startup and webdav`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.clearAllConfigs()

    val viewModel = CarPlayerViewModel(repo)
    assertEquals(com.liuyuanjun.sonpick.model.STANDBY_EMPTY_MEDIA.id, viewModel.currentMedia.value.id)
    assertTrue(viewModel.mediaList.value.isEmpty())
    assertFalse(viewModel.isPlaying.value)
    assertEquals(0, viewModel.simulatedSpeedKmh.value)
    assertTrue(viewModel.webDavServers.value.isEmpty())

    // Test reverse gear mute simulation
    assertEquals(false, viewModel.isReverseMuted.value)
    viewModel.toggleReverseGearMute()
    assertEquals(true, viewModel.isReverseMuted.value)

    // Test WebDAV server add and list
    viewModel.addWebDavServer("我的私有云", "https://192.168.1.50:5006/music", "user1", "pass1")
    assertTrue(viewModel.webDavServers.value.isNotEmpty())
  }

  @Test
  fun `test automotive theme presets and customization`() {
    val viewModel = CarPlayerViewModel()
    assertEquals(CarThemePresets.CYBER_AURORA.id, viewModel.currentTheme.value.id)

    // Switch to Track Red (Porsche GT)
    viewModel.selectThemePreset(CarThemePresets.TRACK_RED)
    assertEquals(CarThemePresets.TRACK_RED.id, viewModel.currentTheme.value.id)
    assertEquals(CarThemePresets.TRACK_RED.primary, viewModel.currentTheme.value.primary)

    // Switch to Luxury Amber
    viewModel.selectThemePreset(CarThemePresets.LUXURY_AMBER)
    assertEquals(CarThemePresets.LUXURY_AMBER.id, viewModel.currentTheme.value.id)

    // Test Stealth Night Anti-Glare mode toggle
    assertFalse(viewModel.currentTheme.value.isStealthNightMode)
    viewModel.toggleStealthNightMode()
    assertTrue(viewModel.currentTheme.value.isStealthNightMode)
    assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), viewModel.currentTheme.value.background)

    viewModel.toggleStealthNightMode()
    assertFalse(viewModel.currentTheme.value.isStealthNightMode)

    // Test Custom Accent Swatch
    val customGreen = CarThemePresets.customAccents.first { it.name == "翡翠绿" }
    viewModel.setCustomAccent(customGreen)
    assertEquals(customGreen.color, viewModel.currentTheme.value.primary)

    // Test reset to default
    viewModel.resetToDefaultTheme()
    assertEquals(CarThemePresets.defaultPreset.id, viewModel.currentTheme.value.id)
  }

  @Test
  fun `test webdav persistent repository and okhttp verification`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)

    // Verify initial clean state without hardcoded mock servers
    val initialConfigs = repository.getAllConfigs()
    assertNotNull(initialConfigs)

    // Save a new WebDAV configuration
    val customServer = com.liuyuanjun.sonpick.model.WebDavConfig(
      id = "test_custom_server_1",
      name = "测试车载Alist云盘",
      url = "http://192.168.1.100:5244/dav/Music",
      username = "car_user",
      password = "secret_password",
      isAutoConnect = true,
      prefetchBufferSeconds = 20,
      isDefault = true
    )
    repository.saveConfig(customServer)

    // Verify persistence
    val reloaded = repository.getAllConfigs()
    assertTrue(reloaded.any { it.id == "test_custom_server_1" })
    val newActive = repository.getActiveConfig()
    assertEquals("test_custom_server_1", newActive?.id)
    assertEquals("secret_password", newActive?.password)
    assertEquals("••••••••••••", newActive?.maskedPassword())

    // Update test results
    repository.updateTestResult("test_custom_server_1", 32, "HTTP 207 正常", true)
    val afterTest = repository.getConfigById("test_custom_server_1")
    assertEquals(32, afterTest?.lastTestedLatencyMs)
    assertEquals(true, afterTest?.lastTestedSuccess)

    // Test ViewModel integration
    val viewModel = CarPlayerViewModel(repository)
    assertEquals(false, viewModel.showWebDavConfigScreen.value)
    viewModel.toggleWebDavConfigScreen(true)
    assertEquals(true, viewModel.showWebDavConfigScreen.value)

    assertTrue(viewModel.savedWebDavConfigs.value.any { it.id == "test_custom_server_1" })

    // Test OkHttp Connectivity Verifier with blank URL
    val blankResult = com.liuyuanjun.sonpick.webdav.WebDavConnectivityVerifier.verifyConnectivity("", "", "")
    assertFalse(blankResult.isSuccess)
    assertEquals("URL地址为空", blankResult.title)

    // Clean up
    repository.deleteConfig("test_custom_server_1")
    assertFalse(repository.getAllConfigs().any { it.id == "test_custom_server_1" })
  }

  @Test
  fun `test webdav directory xml parsing and audio video extraction`() = kotlinx.coroutines.test.runTest {
    val sampleXml = """
      <?xml version="1.0" encoding="utf-8" ?>
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/Music/</D:href>
          <D:propstat>
            <D:prop>
              <D:resourcetype><D:collection/></D:resourcetype>
            </D:prop>
            <D:status>HTTP/1.1 200 OK</D:status>
          </D:propstat>
        </D:response>
        <D:response>
          <D:href>/Music/周杰伦 - 晴天.flac</D:href>
          <D:propstat>
            <D:prop>
              <D:displayname>周杰伦 - 晴天.flac</D:displayname>
              <D:getcontentlength>62100000</D:getcontentlength>
              <D:getcontenttype>audio/flac</D:getcontenttype>
              <D:resourcetype/>
            </D:prop>
            <D:status>HTTP/1.1 200 OK</D:status>
          </D:propstat>
        </D:response>
        <D:response>
          <D:href>/Music/蔡琴 - 渡口.dsd</D:href>
          <D:propstat>
            <D:prop>
              <D:displayname>蔡琴 - 渡口.dsd</D:displayname>
              <D:getcontentlength>115000000</D:getcontentlength>
              <D:getcontenttype>audio/dsd</D:getcontenttype>
              <D:resourcetype/>
            </D:prop>
            <D:status>HTTP/1.1 200 OK</D:status>
          </D:propstat>
        </D:response>
        <D:response>
          <D:href>/Music/TopGear 纽北极速志.mp4</D:href>
          <D:propstat>
            <D:prop>
              <D:displayname>TopGear 纽北极速志.mp4</D:displayname>
              <D:getcontentlength>420000000</D:getcontentlength>
              <D:getcontenttype>video/mp4</D:getcontenttype>
              <D:resourcetype/>
            </D:prop>
            <D:status>HTTP/1.1 200 OK</D:status>
          </D:propstat>
        </D:response>
        <D:response>
          <D:href>/Music/Hi-Res 无损母带子目录/</D:href>
          <D:propstat>
            <D:prop>
              <D:displayname>Hi-Res 无损母带子目录</D:displayname>
              <D:resourcetype><D:collection/></D:resourcetype>
            </D:prop>
            <D:status>HTTP/1.1 200 OK</D:status>
          </D:propstat>
        </D:response>
      </D:multistatus>
    """.trimIndent()

    val parsed = com.liuyuanjun.sonpick.webdav.WebDavDirectoryService.parsePropfindXml(sampleXml, "/Music", "https://nas.test:5006")
    assertEquals(4, parsed.size) // Root collection /Music/ is filtered out

    val audioFiles = parsed.filter { it.isAudio }
    val videoFiles = parsed.filter { it.isVideo }
    val directories = parsed.filter { it.isDirectory }

    assertEquals(2, audioFiles.size)
    assertEquals(1, videoFiles.size)
    assertEquals(1, directories.size)

    val flacItem = audioFiles.first { it.name.endsWith(".flac") }
    assertEquals("FLAC", flacItem.formatBadge())
    assertTrue(flacItem.formattedSize().contains("MB"))

    val videoItem = videoFiles.first { it.name.endsWith(".mp4") }
    assertEquals("MP4", videoItem.formatBadge())
    assertTrue(videoItem.isVideo)

    val dirItem = directories.first()
    assertEquals("目录", dirItem.formatBadge())
    assertEquals("--", dirItem.formattedSize())

    // Test directory retrieval service when remote server is unreachable (honestly returns error, no fake items)
    val result = com.liuyuanjun.sonpick.webdav.WebDavDirectoryService.listDirectory(
      "https://nas.invalid.test:5006",
      "/Music",
      "user",
      "pass"
    )
    assertNotNull(result)
    assertFalse(result.isSuccess)
    assertTrue(result.resources.isEmpty())

    // Test ViewModel integration with remote media playback & batch add using real parsed XML items
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.saveConfig(
      com.liuyuanjun.sonpick.model.WebDavConfig(
        id = "xml_test_server",
        name = "测试私有云",
        url = "https://192.168.1.20:5006",
        username = "u",
        password = "p",
        isDefault = true
      )
    )
    val viewModel = CarPlayerViewModel(repo)
    val remoteAudio = audioFiles.first()
    viewModel.playRemoteResource(remoteAudio)
    assertTrue(remoteAudio.name.contains(viewModel.currentMedia.value.title))
    assertTrue(viewModel.isPlaying.value)
    viewModel.togglePlayPause()
    assertFalse(viewModel.isPlaying.value)

    viewModel.addAllRemoteMediaToPlaylist(parsed)
    assertTrue(viewModel.mediaList.value.any { it.title.contains("晴天") || it.title.contains("渡口") })
    repo.clearAllConfigs()

    // Test LocalMediaScanner integration
    viewModel.scanLocalMedia()
    assertNotNull(viewModel.localScanner)

    // Test filter state
    viewModel.setRemoteFilter(com.liuyuanjun.sonpick.viewmodel.RemoteMediaFilter.AUDIO)
    assertEquals(com.liuyuanjun.sonpick.viewmodel.RemoteMediaFilter.AUDIO, viewModel.remoteFilter.value)

    // Test navigation up
    viewModel.loadRemoteDirectory("/Music/SubFolder")
    assertEquals("/Music/SubFolder", viewModel.currentRemotePath.value)
    viewModel.navigateUpRemoteFolder()
    assertEquals("/Music", viewModel.currentRemotePath.value)
  }

  @Test
  fun `test disc display mode enum`() {
    val vinylMode = com.liuyuanjun.sonpick.ui.components.DiscDisplayMode.VINYL
    val posterMode = com.liuyuanjun.sonpick.ui.components.DiscDisplayMode.POSTER
    assertEquals("黑胶模式", vinylMode.label)
    assertEquals("画框大封面", posterMode.label)
  }

  @Test
  fun `test in-car gapless preload engine honest behavior without fake cache`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine(context)

    assertTrue(engine.isGaplessEnabled.value)

    // Preload local item -> instant ready
    val tempAudio = java.io.File(context.cacheDir, "local_test_track.flac").apply {
      writeBytes(ByteArray(1024) { 1 })
    }
    val localItem = com.liuyuanjun.sonpick.model.MediaItem(
      id = "local_test_1",
      title = "本地测试曲目",
      artist = "歌手",
      album = "专辑",
      durationSec = 200,
      source = MediaSource.LOCAL,
      format = "FLAC",
      audioSpecs = "本地无损",
      mediaUrl = tempAudio.absolutePath,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    engine.preloadNextTrack(localItem)
    assertTrue(engine.isTrackReady(localItem.id))
    assertTrue(engine.preloadStatus.value is com.liuyuanjun.sonpick.engine.PreloadStatus.Ready)

    // Handoff to this track
    val savedMs = engine.onTrackHandoff(localItem.id)
    assertTrue(savedMs > 0)
    assertEquals(1, engine.totalZeroGapHandoffs.value)
    assertTrue(engine.totalLatencySavedMs.value > 0)

    // Unreachable WebDAV URL must honestly report Error instead of creating fake 0x7F cache
    val unreachableItem = com.liuyuanjun.sonpick.model.MediaItem(
      id = "webdav_unreachable_1",
      title = "远程未连通曲目",
      artist = "歌手",
      album = "云端",
      durationSec = 0,
      source = MediaSource.WEBDAV,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      mediaUrl = "http://127.0.0.1:59999/audio.flac",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    engine.preloadNextTrack(unreachableItem, "user", "pass")
    engine.awaitPreloadCompletion()
    assertFalse(engine.isTrackReady(unreachableItem.id))
    assertTrue(engine.preloadStatus.value is com.liuyuanjun.sonpick.engine.PreloadStatus.Error)

    // Test toggle gapless
    engine.setGaplessEnabled(false)
    assertFalse(engine.isGaplessEnabled.value)
    assertEquals(com.liuyuanjun.sonpick.engine.PreloadStatus.Idle, engine.preloadStatus.value)

    engine.setGaplessEnabled(true)
    assertTrue(engine.isGaplessEnabled.value)

    // Test cache clear
    engine.clearCache()
    assertEquals(0f, engine.getCacheSizeMb())
    tempAudio.delete()
  }

  @Test
  fun `test webdav subpath url resolution and sibling cover lrc matching`() {
    // Prevent duplicating /dav/Music when serverUrl includes subpath and PROPFIND href starts with /dav/Music/
    val resolved = com.liuyuanjun.sonpick.webdav.WebDavDirectoryService.buildFullUrl(
      baseUrl = "http://192.168.1.10:5244/dav/Music",
      path = "/dav/Music/周杰伦/叶惠美/晴天.flac"
    )
    assertFalse(resolved.contains("/dav/Music/dav/Music"))
    assertTrue(resolved.startsWith("http://192.168.1.10:5244/dav/Music/"))

    val songRes = com.liuyuanjun.sonpick.webdav.WebDavResource(
      name = "周杰伦 - 晴天.flac",
      path = "/dav/Music/周杰伦/叶惠美/周杰伦 - 晴天.flac",
      isDirectory = false,
      isAudio = true
    )
    val coverRes = com.liuyuanjun.sonpick.webdav.WebDavResource(
      name = "cover.jpg",
      path = "/dav/Music/周杰伦/叶惠美/cover.jpg",
      isDirectory = false
    )
    val lrcRes = com.liuyuanjun.sonpick.webdav.WebDavResource(
      name = "周杰伦 - 晴天.lrc",
      path = "/dav/Music/周杰伦/叶惠美/周杰伦 - 晴天.lrc",
      isDirectory = false
    )

    val item = com.liuyuanjun.sonpick.webdav.WebDavEngine.toMediaItem(
      resource = songRes,
      serverUrl = "http://192.168.1.10:5244/dav/Music",
      serverName = "我的 Alist",
      siblingResources = listOf(songRes, coverRes, lrcRes)
    )
    assertEquals("晴天", item.title)
    assertEquals("周杰伦", item.artist)
    assertEquals(0, item.durationSec)
    assertNotNull(item.coverUrl)
    assertNotNull(item.lrcUrl)
    assertFalse(item.coverUrl!!.contains("/dav/Music/dav/Music"))
    assertFalse(item.lrcUrl!!.contains("/dav/Music/dav/Music"))
  }

  @Test
  fun `test webdav recursive scanner caching and Steve Jobs pure library`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scanner = com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner.getInstance(context)
    val testServerId = "nas_server_test_123"

    val sampleDiscovered = listOf(
      com.liuyuanjun.sonpick.model.MediaItem(
        id = "cloud_1",
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        durationSec = 269,
        format = "FLAC",
        audioSpecs = "云端无损母带",
        source = MediaSource.WEBDAV,
        mediaUrl = "https://nas.local:5006/周杰伦/叶惠美/晴天.flac",
        coverUrl = "https://nas.local:5006/周杰伦/叶惠美/cover.jpg",
        gradientStart = 0xFF0D324D,
        gradientEnd = 0xFF007A87
      ),
      com.liuyuanjun.sonpick.model.MediaItem(
        id = "cloud_2",
        title = "富士山下",
        artist = "陈奕迅",
        album = "What's Going On...?",
        durationSec = 258,
        format = "FLAC",
        audioSpecs = "云端无损母带",
        source = MediaSource.WEBDAV,
        mediaUrl = "https://nas.local:5006/陈奕迅/WhatsGoingOn/富士山下.flac",
        coverUrl = "https://nas.local:5006/陈奕迅/WhatsGoingOn/cover.jpg",
        gradientStart = 0xFF0D324D,
        gradientEnd = 0xFF007A87
      )
    )

    // Save to Room SQLite database (initial scan: +2 added)
    val initialDiff = scanner.reconcileCachedLibrary(testServerId, sampleDiscovered)
    assertEquals(2, initialDiff.addedCount)
    assertEquals(0, initialDiff.updatedCount)
    assertEquals(0, initialDiff.deletedCount)

    // Load back from SQLite database (ordered by album ASC, title ASC)
    val cached = scanner.loadCachedLibrary(testServerId)
    assertEquals(2, cached.size)
    val qingtian = cached.first { it.title == "晴天" }
    assertEquals("周杰伦", qingtian.artist)
    assertEquals("叶惠美", qingtian.album)
    assertEquals(269, qingtian.durationSec)
    assertEquals("https://nas.local:5006/周杰伦/叶惠美/cover.jpg", qingtian.coverUrl)

    val fushi = cached.first { it.title == "富士山下" }
    assertEquals("陈奕迅", fushi.artist)

    // Simulate subsequent scan where:
    // 1. "晴天" gained a sibling LRC file (updated), with scan durationSec=0 (should preserve 269s!)
    // 2. "富士山下" was deleted on the WebDAV server (deleted)
    // 3. "七里香" was newly uploaded to the WebDAV server (added)
    val secondScan = listOf(
      com.liuyuanjun.sonpick.model.MediaItem(
        id = "cloud_1",
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        durationSec = 0, // raw PROPFIND scan reports 0; SQLite must preserve 269s
        format = "FLAC",
        audioSpecs = "云端无损母带",
        source = MediaSource.WEBDAV,
        mediaUrl = "https://nas.local:5006/周杰伦/叶惠美/晴天.flac",
        coverUrl = "https://nas.local:5006/周杰伦/叶惠美/cover.jpg",
        lrcUrl = "https://nas.local:5006/周杰伦/叶惠美/晴天.lrc",
        gradientStart = 0xFF0D324D,
        gradientEnd = 0xFF007A87
      ),
      com.liuyuanjun.sonpick.model.MediaItem(
        id = "cloud_3",
        title = "七里香",
        artist = "周杰伦",
        album = "七里香",
        durationSec = 0,
        format = "FLAC",
        audioSpecs = "云端无损母带",
        source = MediaSource.WEBDAV,
        mediaUrl = "https://nas.local:5006/周杰伦/七里香/七里香.flac",
        gradientStart = 0xFF0D324D,
        gradientEnd = 0xFF007A87
      )
    )

    val secondDiff = scanner.reconcileCachedLibrary(testServerId, secondScan)
    assertEquals(1, secondDiff.addedCount)
    assertEquals(1, secondDiff.updatedCount)
    assertEquals(1, secondDiff.deletedCount)
    assertEquals(2, secondDiff.totalCount)

    val afterReconcile = scanner.loadCachedLibrary(testServerId)
    assertEquals(2, afterReconcile.size)
    assertTrue(afterReconcile.none { it.title == "富士山下" })
    val updatedQingtian = afterReconcile.first { it.title == "晴天" }
    assertEquals(269, updatedQingtian.durationSec)
    assertEquals("https://nas.local:5006/周杰伦/叶惠美/晴天.lrc", updatedQingtian.lrcUrl)
    assertTrue(afterReconcile.any { it.title == "七里香" })

    // Clean up
    scanner.clearCachedLibrary(testServerId)
    val cleared = scanner.loadCachedLibrary(testServerId)
    assertTrue(cleared.isEmpty())
  }

  @Test
  fun `test multi-threaded incremental webdav scan syncs sqlite in real time`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val serverId = "mt_incremental_server_01"
    val baseUrl = "https://nas.local:8443"

    // Wave 1 remote directory state: 2 artist folders, 3 songs total
    var remoteTree = mapOf(
      "/" to listOf(
        WebDavResource(name = "周杰伦", path = "/周杰伦/", isDirectory = true),
        WebDavResource(name = "陈奕迅", path = "/陈奕迅/", isDirectory = true)
      ),
      "/周杰伦" to listOf(
        WebDavResource(
          name = "周杰伦 - 晴天.flac",
          path = "/周杰伦/周杰伦 - 晴天.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 28_000_000L,
          etag = "etag_qingtian_v1"
        ),
        WebDavResource(
          name = "周杰伦 - 东风破.flac",
          path = "/周杰伦/周杰伦 - 东风破.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 26_500_000L,
          etag = "etag_dongfengpo_v1"
        ),
        WebDavResource(
          name = "cover.jpg",
          path = "/周杰伦/cover.jpg",
          isDirectory = false
        )
      ),
      "/陈奕迅" to listOf(
        WebDavResource(
          name = "陈奕迅 - 浮夸.flac",
          path = "/陈奕迅/陈奕迅 - 浮夸.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 31_000_000L,
          etag = "etag_fukua_v1"
        )
      )
    )

    val scanner = com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner(
      context = context,
      defaultConcurrency = 4,
      directoryLister = { _, path, _, _ ->
        val norm = if (path == "/") "/" else path.trimEnd('/')
        val res = remoteTree[norm] ?: emptyList()
        com.liuyuanjun.sonpick.webdav.WebDavDirectoryResult(
          isSuccess = true,
          currentPath = norm,
          resources = res,
          audioFiles = res.filter { it.isAudio },
          videoFiles = res.filter { it.isVideo },
          subDirectories = res.filter { it.isDirectory }
        )
      }
    )
    scanner.clearCachedLibrary(serverId)

    var lastProgress = com.liuyuanjun.sonpick.scanner.CloudScanProgress()
    val firstScanItems = scanner.scanRecursive(
      serverUrl = baseUrl,
      rootPath = "/",
      username = "u",
      password = "p",
      serverId = serverId,
      concurrency = 4
    ) { _, progress ->
      lastProgress = progress
    }

    assertEquals(3, firstScanItems.size)
    assertEquals(3, lastProgress.addedCount)
    assertEquals(0, lastProgress.updatedCount)
    assertEquals(0, lastProgress.deletedCount)
    assertEquals(0, lastProgress.unchangedCount)

    // Simulate hardware player resolving duration (269s) for "晴天" in SQLite
    val qingtianItem = firstScanItems.first { it.title == "晴天" }
    scanner.updateTrackDuration(qingtianItem.id, 269)

    // Wave 2 remote directory state:
    // - "晴天" is unchanged (etag_qingtian_v1) -> should be UNCHANGED and preserve 269s duration
    // - "东风破" gained a sibling "周杰伦 - 东风破.lrc" -> should be UPDATED
    // - "浮夸" was removed from "/陈奕迅" -> should be DELETED from SQLite
    // - "/林俊杰/林俊杰 - 江南.flac" was newly added -> should be ADDED to SQLite
    remoteTree = mapOf(
      "/" to listOf(
        WebDavResource(name = "周杰伦", path = "/周杰伦/", isDirectory = true),
        WebDavResource(name = "陈奕迅", path = "/陈奕迅/", isDirectory = true),
        WebDavResource(name = "林俊杰", path = "/林俊杰/", isDirectory = true)
      ),
      "/周杰伦" to listOf(
        WebDavResource(
          name = "周杰伦 - 晴天.flac",
          path = "/周杰伦/周杰伦 - 晴天.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 28_000_000L,
          etag = "etag_qingtian_v1"
        ),
        WebDavResource(
          name = "周杰伦 - 东风破.flac",
          path = "/周杰伦/周杰伦 - 东风破.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 26_500_000L,
          etag = "etag_dongfengpo_v1"
        ),
        WebDavResource(
          name = "周杰伦 - 东风破.lrc",
          path = "/周杰伦/周杰伦 - 东风破.lrc",
          isDirectory = false
        ),
        WebDavResource(
          name = "cover.jpg",
          path = "/周杰伦/cover.jpg",
          isDirectory = false
        )
      ),
      "/陈奕迅" to emptyList(),
      "/林俊杰" to listOf(
        WebDavResource(
          name = "林俊杰 - 江南.flac",
          path = "/林俊杰/林俊杰 - 江南.flac",
          isDirectory = false,
          isAudio = true,
          contentLength = 24_000_000L,
          etag = "etag_jiangnan_v1"
        )
      )
    )

    val secondScanItems = scanner.scanRecursive(
      serverUrl = baseUrl,
      rootPath = "/",
      username = "u",
      password = "p",
      serverId = serverId,
      concurrency = 4
    ) { _, progress ->
      lastProgress = progress
    }

    assertEquals(3, secondScanItems.size)
    assertEquals(1, lastProgress.addedCount)
    assertEquals(1, lastProgress.updatedCount)
    assertEquals(1, lastProgress.deletedCount)
    assertEquals(1, lastProgress.unchangedCount)

    val sqliteStored = scanner.loadCachedLibrary(serverId)
    assertEquals(3, sqliteStored.size)
    assertTrue("Deleted track '浮夸' must be removed from SQLite", sqliteStored.none { it.title == "浮夸" })
    assertTrue("New track '江南' must be inserted into SQLite", sqliteStored.any { it.title == "江南" })
    val syncedQingtian = sqliteStored.first { it.title == "晴天" }
    assertEquals("Unchanged track must preserve resolved durationSec", 269, syncedQingtian.durationSec)
    val syncedDongfengpo = sqliteStored.first { it.title == "东风破" }
    assertNotNull("Updated track must have new sibling lrcUrl", syncedDongfengpo.lrcUrl)

    scanner.clearCachedLibrary(serverId)
  }

  @Test
  fun `test webdav offline caching strategy configurable cache size and lru eviction`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scanner = com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner.getInstance(context)
    val serverId = "offline_cache_srv_01"
    scanner.clearCachedLibrary(serverId)

    // Create deterministic stream fetcher returning 600KB audio payload per track
    val engine = com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine(
      context = context,
      customStreamFetcher = { _, _, _ ->
        ByteArray(600 * 1024) { 0x5A }
      }
    )
    engine.clearCache()
    engine.setMaxCacheSizeMb(512)

    // 1. Verify configurable cache size presets (128MB .. 4096MB)
    assertEquals(512, engine.maxCacheSizeMb.value)
    engine.setMaxCacheSizeMb(1024)
    assertEquals(1024, engine.maxCacheSizeMb.value)
    engine.setMaxCacheSizeMb(2048)
    assertEquals(2048, engine.maxCacheSizeMb.value)

    val track1 = com.liuyuanjun.sonpick.model.MediaItem(
      id = "offline_track_1",
      title = "夜曲",
      artist = "周杰伦",
      album = "十一月的萧邦",
      durationSec = 226,
      source = MediaSource.WEBDAV,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      mediaUrl = "https://nas.local:5006/周杰伦/夜曲.flac",
      lrcUrl = "https://nas.local:5006/周杰伦/夜曲.lrc",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    val track2 = com.liuyuanjun.sonpick.model.MediaItem(
      id = "offline_track_2",
      title = "发如雪",
      artist = "周杰伦",
      album = "十一月的萧邦",
      durationSec = 299,
      source = MediaSource.WEBDAV,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      mediaUrl = "https://nas.local:5006/周杰伦/发如雪.flac",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )

    // Save tracks to SQLite first
    scanner.reconcileCachedLibrary(serverId, listOf(track1, track2))

    // 2. Download track1 for offline playback and update SQLite localCachedPath
    var cachedPath1: String? = null
    engine.downloadTrackForOffline(
      mediaItem = track1,
      serverUsername = "u",
      serverPassword = "p",
      onTrackCached = { id, localPath, sizeBytes ->
        cachedPath1 = localPath
        scanner.updateTrackLocalCacheBlocking(id, localPath, sizeBytes)
      }
    )
    engine.awaitPreloadCompletion()

    assertNotNull("Track 1 must be downloaded to local offline cache", cachedPath1)
    assertTrue("Cached file must preserve .flac extension for hardware playback", cachedPath1!!.endsWith(".flac"))
    assertTrue(engine.isTrackReady(track1.id))
    assertTrue(engine.cachedTrackIds.value.contains(track1.id))

    // 3. Verify offline LRC lyric cache
    engine.saveCachedLrc(track1.id, "[00:01.00]一群嗜血的蚂蚁 被腐肉所吸引")
    assertEquals("[00:01.00]一群嗜血的蚂蚁 被腐肉所吸引", engine.getCachedLrc(track1.id))

    // 4. Verify SQLite preserves localCachedPath across subsequent incremental WebDAV scans
    val rescanDiff = scanner.reconcileCachedLibrary(serverId, listOf(track1, track2))
    assertEquals(2, rescanDiff.unchangedCount)
    val reloadedFromDb = scanner.loadCachedLibrary(serverId)
    val dbTrack1 = reloadedFromDb.first { it.id == track1.id }
    assertTrue("Track 1 loaded from SQLite must be marked isOfflineCached", dbTrack1.isOfflineCached)
    assertEquals(cachedPath1, dbTrack1.localCachedPath)

    // 5. Verify LRU eviction when cache quota is exceeded
    // Put two 70MB tracks in cache, then set max cache size to 128MB -> oldest track must be evicted
    val bigItemOld = track1.copy(id = "big_old", title = "大文件1")
    val bigItemNew = track2.copy(id = "big_new", title = "大文件2")
    val bigTrackOld = engine.putTrackInCacheBlocking(bigItemOld, ByteArray(70 * 1024 * 1024))
    Thread.sleep(20)
    val bigTrackNew = engine.putTrackInCacheBlocking(bigItemNew, ByteArray(70 * 1024 * 1024))
    assertNotNull(bigTrackOld)
    assertNotNull(bigTrackNew)
    assertTrue(bigTrackOld!!.exists())
    assertTrue(bigTrackNew!!.exists())

    val evictedIds = mutableListOf<String>()
    engine.setMaxCacheSizeMb(128) { evicted ->
      evictedIds.addAll(evicted)
    }
    assertFalse("Oldest track exceeding 128MB quota must be LRU-evicted", engine.isTrackReady("big_old"))
    assertTrue("Newest track within 128MB quota must be retained", engine.isTrackReady("big_new"))
    assertTrue(evictedIds.contains("big_old"))

    // Clean up
    engine.setMaxCacheSizeMb(512)
    engine.clearCache()
    scanner.clearCachedLibrary(serverId)
  }

  @Test
  fun `test embedded mp3 id3v2 apic and flac cover extraction for webdav tracks`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine(context)
    engine.clearCache()

    // 1. Construct a valid synthetic MP3 with an ID3v2.3 APIC frame containing a JPEG image
    val fakeJpegBytes = ByteArray(256) { idx ->
      when (idx) {
        0 -> 0xFF.toByte()
        1 -> 0xD8.toByte()
        2 -> 0xFF.toByte()
        3 -> 0xE0.toByte()
        254 -> 0xFF.toByte()
        255 -> 0xD9.toByte()
        else -> (idx and 0x7F).toByte()
      }
    }
    // APIC payload: encoding(0=ISO-8859-1) + "image/jpeg\0" + picType(3=FrontCover) + "cover\0" + fakeJpegBytes
    val mimeBytes = "image/jpeg\u0000".toByteArray(Charsets.ISO_8859_1)
    val descBytes = "cover\u0000".toByteArray(Charsets.ISO_8859_1)
    val apicPayload = ByteArray(1 + mimeBytes.size + 1 + descBytes.size + fakeJpegBytes.size)
    apicPayload[0] = 0 // ISO-8859-1
    System.arraycopy(mimeBytes, 0, apicPayload, 1, mimeBytes.size)
    apicPayload[1 + mimeBytes.size] = 3 // Front Cover
    System.arraycopy(descBytes, 0, apicPayload, 2 + mimeBytes.size, descBytes.size)
    System.arraycopy(fakeJpegBytes, 0, apicPayload, 2 + mimeBytes.size + descBytes.size, fakeJpegBytes.size)

    // Frame header: "APIC" (4B) + size (4B BE) + flags (2B)
    val frameSize = apicPayload.size
    val tagBodySize = 10 + frameSize
    val mp3Bytes = ByteArray(10 + tagBodySize + 64)
    // ID3v2.3 header
    mp3Bytes[0] = 'I'.code.toByte()
    mp3Bytes[1] = 'D'.code.toByte()
    mp3Bytes[2] = '3'.code.toByte()
    mp3Bytes[3] = 3 // v2.3
    mp3Bytes[4] = 0
    mp3Bytes[5] = 0
    // Synchsafe tag size
    mp3Bytes[6] = ((tagBodySize shr 21) and 0x7F).toByte()
    mp3Bytes[7] = ((tagBodySize shr 14) and 0x7F).toByte()
    mp3Bytes[8] = ((tagBodySize shr 7) and 0x7F).toByte()
    mp3Bytes[9] = (tagBodySize and 0x7F).toByte()
    // Frame header at offset 10
    mp3Bytes[10] = 'A'.code.toByte()
    mp3Bytes[11] = 'P'.code.toByte()
    mp3Bytes[12] = 'I'.code.toByte()
    mp3Bytes[13] = 'C'.code.toByte()
    mp3Bytes[14] = ((frameSize shr 24) and 0xFF).toByte()
    mp3Bytes[15] = ((frameSize shr 16) and 0xFF).toByte()
    mp3Bytes[16] = ((frameSize shr 8) and 0xFF).toByte()
    mp3Bytes[17] = (frameSize and 0xFF).toByte()
    mp3Bytes[18] = 0
    mp3Bytes[19] = 0
    System.arraycopy(apicPayload, 0, mp3Bytes, 20, apicPayload.size)

    // Verify direct buffer extraction
    val extracted = com.liuyuanjun.sonpick.engine.AudioCoverExtractor.extractCoverBytesFromBuffer(mp3Bytes)
    assertNotNull("ID3v2.3 APIC JPEG bytes must be extracted", extracted)
    assertEquals(fakeJpegBytes.size, extracted!!.size)
    assertEquals(0xFF.toByte(), extracted[0])
    assertEquals(0xD8.toByte(), extracted[1])

    // Verify caching MP3 track automatically extracts and saves cover to offline_cover_cache
    val mp3Url = "https://nas.local:5006/周杰伦/晴天.mp3"
    val mp3Track = com.liuyuanjun.sonpick.model.MediaItem(
      id = "cloud_${mp3Url.hashCode()}",
      title = "晴天",
      artist = "周杰伦",
      album = "叶惠美",
      durationSec = 269,
      format = "MP3",
      audioSpecs = "云端高保真",
      source = MediaSource.WEBDAV,
      mediaUrl = mp3Url,
      coverUrl = null,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    engine.putTrackInCacheBlocking(mp3Track, mp3Bytes)
    val cachedCoverPath = engine.getCachedCoverPath(mp3Track.id)
    assertNotNull("Embedded MP3 cover must be saved to local cover cache upon track caching", cachedCoverPath)
    assertTrue(java.io.File(cachedCoverPath!!).exists())
    assertEquals(fakeJpegBytes.size.toLong(), java.io.File(cachedCoverPath).length())

    engine.clearCache()
  }
}



