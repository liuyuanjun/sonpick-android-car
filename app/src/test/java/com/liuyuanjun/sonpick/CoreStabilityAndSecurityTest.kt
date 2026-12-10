package com.liuyuanjun.sonpick

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.CredentialCipher
import com.liuyuanjun.sonpick.data.WebDavConfigRepository
import com.liuyuanjun.sonpick.data.db.CarMusicDatabase
import com.liuyuanjun.sonpick.data.db.CloudMusicRepository
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.engine.PreloadStatus
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.scanner.CloudScanProgress
import com.liuyuanjun.sonpick.scanner.CueSheetParser
import com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner
import com.liuyuanjun.sonpick.service.CarPlaybackService
import com.liuyuanjun.sonpick.service.CarPlaybackSessionBridge
import com.liuyuanjun.sonpick.service.PlaybackCommandDelegate
import com.liuyuanjun.sonpick.service.PlaybackSessionState
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryResult
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import com.liuyuanjun.sonpick.webdav.WebDavResource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class CoreStabilityAndSecurityTest {

  private lateinit var context: Context
  private lateinit var testDb: CarMusicDatabase
  private lateinit var cloudRepo: CloudMusicRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    testDb = Room.inMemoryDatabaseBuilder(context, CarMusicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    cloudRepo = CloudMusicRepository(testDb.cloudTrackDao())
  }

  @After
  fun tearDown() {
    testDb.close()
  }

  @Test
  fun testCarPlaybackService_handlesForegroundLifecycleAndMediaActions() {
    val events = mutableListOf<String>()
    val delegate = object : PlaybackCommandDelegate {
      override fun onMediaPlay() { events.add("play") }
      override fun onMediaPause() { events.add("pause") }
      override fun onMediaTogglePlayPause() { events.add("toggle") }
      override fun onMediaSkipToNext() { events.add("next") }
      override fun onMediaSkipToPrevious() { events.add("prev") }
      override fun onMediaSeekTo(positionMs: Long) { events.add("seek:$positionMs") }
      override fun onMediaStop() { events.add("stop") }
    }

    CarPlaybackSessionBridge.registerDelegate(delegate)
    try {
      CarPlaybackSessionBridge.updatePlaybackState(
        context = null,
        state = PlaybackSessionState(
          mediaId = "track_1",
          title = "晴天",
          artist = "周杰伦",
          album = "叶惠美",
          durationMs = 269_000L,
          positionMs = 15_000L,
          isPlaying = true
        )
      )

      val controller = Robolectric.buildService(CarPlaybackService::class.java).create()
      val service = controller.get()

      service.onStartCommand(Intent(context, CarPlaybackService::class.java).setAction(CarPlaybackService.ACTION_START_PLAYBACK), 0, 1)
      service.onStartCommand(Intent(context, CarPlaybackService::class.java).setAction(CarPlaybackService.ACTION_NEXT), 0, 2)
      service.onStartCommand(Intent(context, CarPlaybackService::class.java).setAction(CarPlaybackService.ACTION_PREVIOUS), 0, 3)
      service.onStartCommand(Intent(context, CarPlaybackService::class.java).setAction(CarPlaybackService.ACTION_PLAY_PAUSE), 0, 4)
      service.onStartCommand(Intent(context, CarPlaybackService::class.java).setAction(CarPlaybackService.ACTION_STOP), 0, 5)

      assertEquals(listOf("next", "prev", "toggle", "stop"), events)
      controller.destroy()
    } finally {
      CarPlaybackSessionBridge.unregisterDelegate(delegate)
    }
  }

  @Test
  fun testPreloadEngine_isIdempotentOnRepeatedCallsAndProtectsManualDownloads(): Unit = runBlocking {
    val fetchCount = AtomicInteger(0)
    val gate = CompletableDeferred<Unit>()
    val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val engine = CarGaplessPreloadEngine(
      context = context,
      scope = ioScope,
      customStreamFetcher = { url, _, _ ->
        fetchCount.incrementAndGet()
        gate.await()
        "FAKE_FLAC_AUDIO_PAYLOAD_$url".toByteArray()
      }
    )
    engine.clearCache()

    val trackA = MediaItem(
      id = "cloud_track_a",
      title = "Track A",
      artist = "Artist",
      album = "Album",
      durationSec = 240,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      source = MediaSource.WEBDAV,
      mediaUrl = "https://nas.local/music/trackA.flac",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    val trackB = MediaItem(
      id = "cloud_track_b",
      title = "Track B",
      artist = "Artist",
      album = "Album",
      durationSec = 210,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      source = MediaSource.WEBDAV,
      mediaUrl = "https://nas.local/music/trackB.flac",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )

    try {
      // Simulate 500ms ticker calling preloadNextTrack 10 times for the same track while download is active
      repeat(10) {
        engine.preloadNextTrack(trackA)
      }
      delay(80)
      assertEquals("Repeated preload calls for same track must NOT cancel/restart download", 1, fetchCount.get())

      gate.complete(Unit)
      engine.awaitPreloadCompletion()

      assertTrue(engine.isTrackReady(trackA.id))
      assertTrue(engine.preloadStatus.value is PreloadStatus.Ready)

      // Now verify manual download is NOT hijacked by automatic look-ahead preload
      val manualGate = CompletableDeferred<Unit>()
      val manualUrls = mutableListOf<String>()
      val engine2 = CarGaplessPreloadEngine(
        context = context,
        scope = ioScope,
        customStreamFetcher = { url, _, _ ->
          synchronized(manualUrls) { manualUrls.add(url) }
          manualGate.await()
          "MANUAL_FLAC_BYTES".toByteArray()
        }
      )
      engine2.clearCache()

      engine2.downloadTrackForOffline(trackB)
      delay(60)
      // Look-ahead tries to preload trackA while user's manual download for trackB is running
      engine2.preloadNextTrack(trackA)
      delay(60)

      manualGate.complete(Unit)
      engine2.awaitPreloadCompletion()

      assertEquals(listOf(trackB.mediaUrl), manualUrls)
      assertTrue("Manual offline download must finish without being hijacked", engine2.isTrackReady(trackB.id))
      assertFalse("Look-ahead preload must not have hijacked manual download", engine2.isTrackReady(trackA.id))
    } finally {
      engine.clearCache()
      ioScope.cancel()
    }
  }

  @Test
  fun testWebDavConfigRepository_encryptsPasswordsAtRestAndMigratesLegacyPlaintext() {
    val prefs = context.getSharedPreferences("car_webdav_configuration_store", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    val repo = WebDavConfigRepository(context)
    val secretPass = "MySuperSecretNasPassword#2026"
    repo.saveConfig(
      WebDavConfig(
        id = "nas_home",
        name = "群晖主库",
        url = "https://nas.example.com:5006/music",
        username = "car_user",
        password = secretPass,
        isDefault = true
      )
    )

    val rawStoredJson = prefs.getString("saved_webdav_servers_json", "").orEmpty()
    assertFalse("Plaintext password must NEVER be stored in SharedPreferences", rawStoredJson.contains(secretPass))
    assertTrue("Stored password must carry encrypted v1 prefix", rawStoredJson.contains(CredentialCipher.ENCRYPTED_PREFIX))

    val loaded = repo.getConfigById("nas_home")
    assertNotNull(loaded)
    assertEquals(secretPass, loaded?.password)

    // Simulate upgrading from an older app version with plaintext password on disk
    val legacyPass = "LegacyPlaintextPass!99"
    val legacyJson = """[{"id":"legacy_1","name":"旧版NAS","url":"https://old.local/dav","username":"u","password":"$legacyPass","isDefault":true}]"""
    prefs.edit().putString("saved_webdav_servers_json", legacyJson).commit()

    val migratedRepo = WebDavConfigRepository(context)
    val postMigrationRaw = prefs.getString("saved_webdav_servers_json", "").orEmpty()
    assertFalse("Legacy plaintext password must be migrated to ciphertext on init", postMigrationRaw.contains(legacyPass))
    assertTrue(postMigrationRaw.contains(CredentialCipher.ENCRYPTED_PREFIX))
    assertEquals(legacyPass, migratedRepo.getConfigById("legacy_1")?.password)
  }

  @Test
  fun testRecursiveScanner_doesNotDeleteTracksOrOfflineCacheWhenScanIsTruncated(): Unit = runBlocking {
    val serverId = "srv_large_lib"
    val baseUrl = "https://nas.local/dav"

    // Create a genuine local cached audio file for a deep track
    val fakeCachedFile = File(context.cacheDir, "test_deep_track.flac").apply {
      writeBytes("REAL_OFFLINE_FLAC_DATA".toByteArray())
    }

    val trackRoot = MediaItem(
      id = "cloud_root",
      title = "Root Song",
      artist = "A",
      album = "Root",
      durationSec = 200,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      source = MediaSource.WEBDAV,
      mediaUrl = "$baseUrl/root.flac",
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    val trackDeep = MediaItem(
      id = "cloud_deep",
      title = "Deep Song",
      artist = "B",
      album = "Deep",
      durationSec = 240,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      source = MediaSource.WEBDAV,
      mediaUrl = "$baseUrl/sub1/sub2/deep.flac",
      localCachedPath = fakeCachedFile.absolutePath,
      cachedFileSizeBytes = fakeCachedFile.length(),
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )

    cloudRepo.reconcileServerLibrary(serverId, listOf(trackRoot, trackDeep), allowDeletions = true)

    // Mock a 3-level WebDAV hierarchy where maxScanDepth = 1 truncates /sub1/sub2
    val truncatedScanner = WebDavRecursiveScanner(
      context = context,
      repository = cloudRepo,
      defaultConcurrency = 2,
      maxScanDepth = 1,
      maxFoldersLimit = 100,
      directoryLister = { _, path, _, _ ->
        when (path) {
          "/" -> WebDavDirectoryResult(
            isSuccess = true,
            currentPath = "/",
            resources = listOf(
              WebDavResource(name = "root.flac", path = "/root.flac", isDirectory = false, isAudio = true),
              WebDavResource(name = "sub1", path = "/sub1", isDirectory = true)
            ),
            audioFiles = emptyList(),
            videoFiles = emptyList(),
            subDirectories = emptyList()
          )
          else -> WebDavDirectoryResult(
            isSuccess = true,
            currentPath = path,
            resources = emptyList(),
            audioFiles = emptyList(),
            videoFiles = emptyList(),
            subDirectories = emptyList()
          )
        }
      }
    )

    var finalProgress = CloudScanProgress()
    val resultAfterTruncated = truncatedScanner.scanRecursive(
      serverUrl = baseUrl,
      rootPath = "/",
      username = "u",
      password = "p",
      serverId = serverId
    ) { _, progress ->
      finalProgress = progress
    }

    assertTrue("Scan hitting maxScanDepth with skipped subdirs must be marked truncated", finalProgress.isTruncated)
    assertEquals("Truncated scan must NOT delete unscanned tracks", 0, finalProgress.deletedCount)
    assertEquals("Both root and unscanned deep track must remain in SQLite", 2, resultAfterTruncated.size)
    assertTrue("Local offline cache file of unscanned track must NOT be deleted", fakeCachedFile.exists())

    // Also test maxFoldersLimit truncation
    val folderLimitScanner = WebDavRecursiveScanner(
      context = context,
      repository = cloudRepo,
      defaultConcurrency = 1,
      maxScanDepth = 10,
      maxFoldersLimit = 1,
      directoryLister = { _, path, _, _ ->
        WebDavDirectoryResult(
          isSuccess = true,
          currentPath = path,
          resources = listOf(
            WebDavResource(name = "root.flac", path = "/root.flac", isDirectory = false, isAudio = true),
            WebDavResource(name = "sub1", path = "/sub1", isDirectory = true)
          ),
          audioFiles = emptyList(),
          videoFiles = emptyList(),
          subDirectories = emptyList()
        )
      }
    )

    var limitProgress = CloudScanProgress()
    val resultAfterFolderLimit = folderLimitScanner.scanRecursive(
      serverUrl = baseUrl,
      rootPath = "/",
      username = "u",
      password = "p",
      serverId = serverId
    ) { _, progress ->
      limitProgress = progress
    }

    assertTrue("Scan hitting maxFoldersLimit must be marked truncated", limitProgress.isTruncated)
    assertEquals(0, limitProgress.deletedCount)
    assertEquals(2, resultAfterFolderLimit.size)
    assertTrue(fakeCachedFile.exists())

    fakeCachedFile.delete()
  }

  @Test
  fun testCueSheetParser_rejectsPathTraversalOutsideCueDirectory() {
    val rootDir = File(context.cacheDir, "cue_security_test_${System.currentTimeMillis()}").apply { mkdirs() }
    val albumDir = File(rootDir, "album").apply { mkdirs() }
    val outsideAudio = File(rootDir, "outside.flac").apply { writeBytes(ByteArray(32) { 1 }) }
    val insideAudio = File(albumDir, "inside.flac").apply { writeBytes(ByteArray(32) { 2 }) }
    val cueFile = File(albumDir, "album.cue").apply { writeText("REM TEST") }

    try {
      // Traversal to parent directory must be blocked
      val escaped = CueSheetParser.resolveAudioFile(cueFile, "../outside.flac")
      assertEquals("CUE directive must not resolve files outside parent directory", null, escaped)

      // Valid sibling audio inside the same directory must still resolve
      val resolved = CueSheetParser.resolveAudioFile(cueFile, "inside.flac")
      assertNotNull(resolved)
      assertEquals(insideAudio.canonicalPath, resolved?.canonicalPath)
    } finally {
      outsideAudio.delete()
      insideAudio.delete()
      cueFile.delete()
      albumDir.delete()
      rootDir.delete()
    }
  }

  @Test
  fun testWebDavEngine_rejectsXmlWithDoctypeOrEntityDeclarations() {
    val maliciousXml = """
      <?xml version="1.0" encoding="utf-8"?>
      <!DOCTYPE d [ <!ENTITY xxe SYSTEM "file:///etc/hosts"> ]>
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/music/test.flac</D:href>
          <D:propstat><D:prop><D:displayname>&xxe;</D:displayname></D:prop></D:propstat>
        </D:response>
      </D:multistatus>
    """.trimIndent()

    val blocked = WebDavEngine.parsePropfindXml(maliciousXml, "https://nas.local/dav")
    assertTrue("XML with DOCTYPE/ENTITY declarations must be rejected", blocked.isEmpty())

    val validXml = """
      <?xml version="1.0" encoding="utf-8"?>
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/music/track01.flac</D:href>
          <D:propstat>
            <D:prop>
              <D:displayname>track01.flac</D:displayname>
              <D:getcontentlength>1048576</D:getcontentlength>
            </D:prop>
          </D:propstat>
        </D:response>
      </D:multistatus>
    """.trimIndent()

    val parsed = WebDavEngine.parsePropfindXml(validXml, "https://nas.local/dav")
    assertEquals(1, parsed.size)
    assertEquals("track01.flac", parsed.first().name)
    assertTrue(parsed.first().isAudio)
  }

  @Test
  fun testMediaPlayerEngine_reportsUnsupportedFormatErrorAndResetsPlayingState() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val engine = CarMediaPlayerEngine(context, scope)
    var reportedError: String? = null
    try {
      engine.setDataSource(
        mediaUrl = "/storage/emulated/0/Music/master.dsd",
        autoPlay = true,
        onError = { reportedError = it }
      )
      assertFalse("Unsupported format must reset isPlaying to false", engine.isPlaying.value)
      assertNotNull("Unsupported format must invoke onError callback", reportedError)
    } finally {
      engine.release()
      scope.cancel()
    }
  }
}
