package com.liuyuanjun.sonpick

import com.liuyuanjun.sonpick.model.ChinesePinyinIndex
import com.liuyuanjun.sonpick.model.LibraryGroupingEngine
import com.liuyuanjun.sonpick.model.LibraryQueueType
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackMode
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.viewmodel.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryGroupingAndQueueTest {

  private fun track(
    id: String,
    title: String,
    artist: String = "周杰伦",
    album: String = "范特西",
    format: String = "FLAC",
    source: MediaSource = MediaSource.WEBDAV,
    mediaUrl: String = "https://nas.local/dav/Music/Jay/Fantasy/$id.flac",
    isVideo: Boolean = false,
    durationSec: Int = 240,
    coverUrl: String? = null
  ): MediaItem = MediaItem(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationSec = durationSec,
    format = format,
    audioSpecs = "96kHz / 24bit",
    source = source,
    mediaUrl = mediaUrl,
    isVideo = isVideo,
    gradientStart = 0xFF0F172A,
    gradientEnd = 0xFF1E293B,
    coverUrl = coverUrl
  )

  @Test
  fun resolveAlbumName_usesParentFolderFallbackAndSkipsGenericDirs() {
    val webdavMissingAlbum = track(
      id = "w1",
      title = "夜曲",
      album = "未知专辑",
      mediaUrl = "https://nas.local/dav/Music/%E5%8D%81%E4%B8%80%E6%9C%88%E7%9A%84%E8%90%A7%E9%82%A6/01_%E5%A4%9C%E6%9B%B2.flac"
    )
    assertEquals("十一月的萧邦", LibraryGroupingEngine.resolveAlbumName(webdavMissingAlbum))

    val localMissingAlbum = track(
      id = "l1",
      title = "晴天",
      album = "",
      source = MediaSource.LOCAL,
      mediaUrl = "/storage/emulated/0/Music/叶惠美/晴天.flac"
    )
    assertEquals("叶惠美", LibraryGroupingEngine.resolveAlbumName(localMissingAlbum))

    val genericDirTrack = track(
      id = "g1",
      title = "单曲",
      album = "<unknown>",
      source = MediaSource.LOCAL,
      mediaUrl = "/storage/emulated/0/Music/single.mp3"
    )
    assertEquals(LibraryGroupingEngine.UNKNOWN_ALBUM, LibraryGroupingEngine.resolveAlbumName(genericDirTrack))
  }

  @Test
  fun groupByAlbums_excludesVideos_mergesCaseInsensitive_andSortsTracksNaturally() {
    val items = listOf(
      track(id = "t10", title = "10 威廉古堡", album = "Fantasy", format = "MP3"),
      track(id = "t2", title = "2 简单爱", album = "fantasy", format = "FLAC", coverUrl = "/cache/cover.jpg"),
      track(id = "v1", title = "MV", album = "Fantasy", isVideo = true),
      track(id = "u1", title = "无标签", album = "", artist = "", mediaUrl = "/mnt/usb/Music/unnamed.mp3")
    )

    val albums = LibraryGroupingEngine.groupByAlbums(items)
    assertEquals(2, albums.size)
    // Known album sorted before 未知专辑
    assertEquals("Fantasy", albums[0].name)
    assertEquals(2, albums[0].trackCount)
    assertEquals("t2", albums[0].tracks[0].id)
    assertEquals("t10", albums[0].tracks[1].id)
    assertEquals("FLAC", albums[0].highlightFormat)
    assertEquals("/cache/cover.jpg", albums[0].coverUrl)

    assertEquals(LibraryGroupingEngine.UNKNOWN_ALBUM, albums[1].name)
    assertEquals(LibraryGroupingEngine.UNKNOWN_ARTIST, albums[1].artist)
  }

  @Test
  fun groupByArtists_buildsNestedAlbumsAndSupportsSearch() {
    val items = listOf(
      track(id = "1", title = "晴天", artist = "周杰伦", album = "叶惠美"),
      track(id = "2", title = "爱在西元前", artist = "周杰伦", album = "范特西"),
      track(id = "3", title = "江南", artist = "林俊杰", album = "第二天堂"),
      track(id = "4", title = "未知曲目", artist = "Unknown Artist", album = "其他")
    )

    val artists = LibraryGroupingEngine.groupByArtists(items)
    assertEquals(3, artists.size)
    assertEquals(LibraryGroupingEngine.UNKNOWN_ARTIST, artists.last().name)

    val jay = artists.first { it.name == "周杰伦" }
    assertEquals(2, jay.albumCount)
    assertEquals(2, jay.trackCount)

    val searched = LibraryGroupingEngine.groupByArtists(items, query = "第二天堂")
    assertEquals(1, searched.size)
    assertEquals("林俊杰", searched.first().name)
  }

  @Test
  fun viewModel_scopedAlbumQueuePlaybackAndNavigation() {
    val vm = CarPlayerViewModel()
    val albumTracks = listOf(
      track(id = "a1", title = "Track 1", album = "专辑A"),
      track(id = "a2", title = "Track 2", album = "专辑A")
    )
    val otherTrack = track(id = "b1", title = "Track B", album = "专辑B")

    vm.toggleMusicLibrary(true)
    assertTrue(vm.showMusicLibrary.value)
    assertFalse(vm.showPlaylistDrawer.value)

    vm.playFromQueue(
      tracks = albumTracks,
      startTrack = albumTracks[0],
      label = "专辑 · 专辑A",
      groupType = LibraryQueueType.ALBUM,
      groupId = "album:专辑a",
      shuffle = false
    )

    assertNotNull(vm.activeQueueContext.value)
    assertEquals("a1", vm.currentMedia.value.id)
    assertEquals(listOf("a1", "a2"), vm.getActivePlaybackQueue().map { it.id })

    // Next stays within scoped album queue and wraps around
    vm.playNext()
    assertEquals("a2", vm.currentMedia.value.id)
    vm.playNext()
    assertEquals("a1", vm.currentMedia.value.id)

    // Shuffle mode works on scoped queue
    vm.playFromQueue(
      tracks = albumTracks,
      startTrack = null,
      label = "专辑 · 专辑A",
      groupType = LibraryQueueType.ALBUM,
      groupId = "album:专辑a",
      shuffle = true
    )
    assertEquals(PlaybackMode.SHUFFLE, vm.playbackMode.value)

    // Selecting from global playlist drawer clears scoped queue
    vm.selectMediaFromGlobalLibrary(otherTrack)
    assertNull(vm.activeQueueContext.value)
    assertEquals("b1", vm.currentMedia.value.id)

    // Returning to Now Playing closes music library
    vm.setViewMode(ViewMode.MUSIC)
    assertFalse(vm.showMusicLibrary.value)
  }

  @Test
  fun chinesePinyinIndex_extractsInitialsForSurnamesTraditionalArticlesAndSymbols() {
    // Multi-pronunciation surnames & artist names
    assertEquals('Z', ChinesePinyinIndex.extractInitial("曾轶可"))
    assertEquals('R', ChinesePinyinIndex.extractInitial("任贤齐"))
    assertEquals('S', ChinesePinyinIndex.extractInitial("单依纯"))
    assertEquals('P', ChinesePinyinIndex.extractInitial("朴树"))

    // Common Simplified Hanzi
    assertEquals('Z', ChinesePinyinIndex.extractInitial("周杰伦"))
    assertEquals('L', ChinesePinyinIndex.extractInitial("林俊杰"))
    assertEquals('C', ChinesePinyinIndex.extractInitial("陈奕迅"))
    assertEquals('D', ChinesePinyinIndex.extractInitial("邓紫棋"))
    assertEquals('W', ChinesePinyinIndex.extractInitial("王菲"))

    // Traditional Chinese overrides
    assertEquals('C', ChinesePinyinIndex.extractInitial("陳奕迅"))
    assertEquals('Z', ChinesePinyinIndex.extractInitial("張學友"))

    // English leading article stripping & punctuation tolerance
    assertEquals('B', ChinesePinyinIndex.extractInitial("The Beatles"))
    assertEquals('D', ChinesePinyinIndex.extractInitial("A Day in the Life"))
    assertEquals('Q', ChinesePinyinIndex.extractInitial("《晴天》"))

    // Numbers & symbols bucket into '#'
    assertEquals('#', ChinesePinyinIndex.extractInitial("1989"))
    assertEquals('#', ChinesePinyinIndex.extractInitial("   "))
  }

  @Test
  fun libraryGrouping_sortsSongsAlbumsArtistsByPinyinAndFiltersFavorites() {
    val items = listOf(
      track(id = "s1", title = "周大侠", artist = "周杰伦", album = "叶惠美"),
      track(id = "s2", title = "爱你", artist = "王心凌", album = "爱你"),
      track(id = "s3", title = "The Blower's Daughter", artist = "陈奕迅", album = "U87"),
      track(id = "s4", title = "1989", artist = "林俊杰", album = "第二天堂"),
      track(id = "s5", title = "浮夸", artist = "陈奕迅", album = "U87")
    )

    // All songs sorted by Pinyin A-Z then '#'
    val songs = LibraryGroupingEngine.buildSongList(items)
    assertEquals(listOf('A', 'B', 'F', 'Z', '#'), songs.map { it.indexLetter })
    assertEquals(listOf("爱你", "The Blower's Daughter", "浮夸", "周大侠", "1989"), songs.map { it.item.title })

    // Favorites filter retains only favorited IDs in Pinyin order
    val favorites = LibraryGroupingEngine.buildSongList(items, favoriteIds = setOf("s1", "s2"))
    assertEquals(listOf("s2", "s1"), favorites.map { it.item.id })

    // Artists sorted by Pinyin initial: 陈(C) -> 林(L) -> 王(W) -> 周(Z)
    val artists = LibraryGroupingEngine.groupByArtists(items)
    assertEquals(listOf("陈奕迅", "林俊杰", "王心凌", "周杰伦"), artists.map { it.name })
    assertEquals(listOf('C', 'L', 'W', 'Z'), artists.map { it.indexLetter })

    // Albums sorted by Pinyin initial: 爱你(A) -> 第二天堂(D) -> U87(U) -> 叶惠美(Y)
    val albums = LibraryGroupingEngine.groupByAlbums(items)
    assertEquals(listOf("爱你", "第二天堂", "U87", "叶惠美"), albums.map { it.name })
    assertEquals(listOf('A', 'D', 'U', 'Y'), albums.map { it.indexLetter })
  }

  @Test
  fun viewModel_supportsAllSongsAndFavoritesScopedQueues() {
    val vm = CarPlayerViewModel()
    val favTracks = listOf(
      track(id = "f1", title = "爱你"),
      track(id = "f2", title = "晴天")
    )

    vm.playFromQueue(
      tracks = favTracks,
      startTrack = favTracks[1],
      label = "我喜欢",
      groupType = LibraryQueueType.FAVORITES,
      groupId = "favorites:ALL",
      shuffle = false
    )

    assertEquals(LibraryQueueType.FAVORITES, vm.activeQueueContext.value?.groupType)
    assertEquals("f2", vm.currentMedia.value.id)
    vm.playNext()
    assertEquals("f1", vm.currentMedia.value.id)
  }
}
