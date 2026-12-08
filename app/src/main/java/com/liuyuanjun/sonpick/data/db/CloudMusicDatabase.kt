package com.liuyuanjun.sonpick.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.liuyuanjun.sonpick.model.ChinesePinyinIndex
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * Room SQLite Entity representing a discovered WebDAV track.
 * Indexed by (serverId, mediaUrl) composite primary key for fast O(1) upsert & diffing.
 */
@Entity(
  tableName = "webdav_tracks",
  primaryKeys = ["serverId", "mediaUrl"],
  indices = [
    Index(value = ["serverId"]),
    Index(value = ["id"])
  ]
)
data class CloudTrackEntity(
  val serverId: String,
  val mediaUrl: String,
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationSec: Int,
  val format: String,
  val audioSpecs: String,
  val isVideo: Boolean,
  val coverUrl: String?,
  val lrcUrl: String?,
  val contentLength: Long = 0L,
  val lastModified: String = "",
  val etag: String = "",
  val localCachedPath: String? = null,
  val cachedFileSizeBytes: Long = 0L,
  val titleInitial: String = "#",
  val artistInitial: String = "#",
  val albumInitial: String = "#",
  val titleSortKey: String = "",
  val updatedAt: Long = System.currentTimeMillis()
) {
  fun toMediaItem(): MediaItem {
    val validLocalPath = localCachedPath?.takeIf { it.isNotBlank() }
    val validCachedBytes = if (validLocalPath != null) cachedFileSizeBytes else 0L
    val validCoverUrl = coverUrl?.takeIf { it.isNotBlank() }
    return MediaItem(
      id = id,
      title = title,
      artist = artist,
      album = album,
      durationSec = durationSec,
      format = format,
      audioSpecs = audioSpecs,
      source = MediaSource.WEBDAV,
      mediaUrl = mediaUrl,
      isVideo = isVideo,
      coverUrl = validCoverUrl,
      lrcUrl = lrcUrl,
      contentLength = contentLength,
      lastModified = lastModified,
      etag = etag,
      localCachedPath = validLocalPath,
      cachedFileSizeBytes = validCachedBytes,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
  }

  companion object {
    fun fromMediaItem(
      serverId: String,
      item: MediaItem,
      updatedAt: Long = System.currentTimeMillis()
    ): CloudTrackEntity {
      return CloudTrackEntity(
        serverId = serverId,
        mediaUrl = item.mediaUrl,
        id = item.id,
        title = item.title,
        artist = item.artist,
        album = item.album,
        durationSec = item.durationSec,
        format = item.format,
        audioSpecs = item.audioSpecs,
        isVideo = item.isVideo,
        coverUrl = item.coverUrl?.takeIf { it.isNotBlank() },
        lrcUrl = item.lrcUrl?.takeIf { it.isNotBlank() },
        contentLength = item.contentLength,
        lastModified = item.lastModified,
        etag = item.etag,
        localCachedPath = item.localCachedPath?.takeIf { it.isNotBlank() },
        cachedFileSizeBytes = item.cachedFileSizeBytes,
        titleInitial = ChinesePinyinIndex.extractInitial(item.title).toString(),
        artistInitial = ChinesePinyinIndex.extractInitial(item.artist).toString(),
        albumInitial = ChinesePinyinIndex.extractInitial(item.album).toString(),
        titleSortKey = ChinesePinyinIndex.buildSortKey(item.title),
        updatedAt = updatedAt
      )
    }
  }
}

/**
 * 用户收藏曲目实体。
 * 记录用户标记为"我喜欢"的歌曲 ID。
 */
@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
  @androidx.room.PrimaryKey val trackId: String,
  val addedAt: Long = System.currentTimeMillis()
)

/**
 * 播放历史记录实体。
 * 记录每首歌曲的播放次数和最近播放时间。
 */
@Entity(
  tableName = "play_history",
  indices = [Index(value = ["lastPlayedAt"])]
)
data class PlayHistoryEntity(
  @androidx.room.PrimaryKey val trackId: String,
  val title: String = "",
  val artist: String = "",
  val playCount: Int = 1,
  val lastPlayedAt: Long = System.currentTimeMillis()
)

@Dao
interface CloudTrackDao {
  @Query("SELECT * FROM webdav_tracks WHERE serverId = :serverId ORDER BY album ASC, title ASC")
  fun observeTracksByServer(serverId: String): Flow<List<CloudTrackEntity>>

  @Query("SELECT * FROM webdav_tracks WHERE serverId = :serverId ORDER BY album ASC, title ASC")
  suspend fun getTracksByServer(serverId: String): List<CloudTrackEntity>

  @Query("SELECT * FROM webdav_tracks WHERE serverId = :serverId ORDER BY album ASC, title ASC")
  fun getTracksByServerBlocking(serverId: String): List<CloudTrackEntity>

  @Query("SELECT COUNT(*) FROM webdav_tracks WHERE serverId = :serverId")
  suspend fun countTracksByServer(serverId: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTracks(tracks: List<CloudTrackEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  fun upsertTracksBlocking(tracks: List<CloudTrackEntity>)

  @Query("DELETE FROM webdav_tracks WHERE serverId = :serverId AND mediaUrl IN (:mediaUrls)")
  suspend fun deleteTracksByUrls(serverId: String, mediaUrls: List<String>)

  @Query("DELETE FROM webdav_tracks WHERE serverId = :serverId AND mediaUrl IN (:mediaUrls)")
  fun deleteTracksByUrlsBlocking(serverId: String, mediaUrls: List<String>)

  @Query("DELETE FROM webdav_tracks WHERE serverId = :serverId")
  suspend fun deleteAllForServer(serverId: String)

  @Query("DELETE FROM webdav_tracks WHERE serverId = :serverId")
  fun deleteAllForServerBlocking(serverId: String)

  @Query("DELETE FROM webdav_tracks")
  suspend fun clearAll()

  @Query("UPDATE webdav_tracks SET durationSec = :durationSec, updatedAt = :updatedAt WHERE id = :trackId AND durationSec != :durationSec")
  suspend fun updateTrackDuration(
    trackId: String,
    durationSec: Int,
    updatedAt: Long = System.currentTimeMillis()
  )

  @Query("UPDATE webdav_tracks SET localCachedPath = :localPath, cachedFileSizeBytes = :sizeBytes, updatedAt = :updatedAt WHERE id = :trackId")
  suspend fun updateTrackLocalCache(
    trackId: String,
    localPath: String?,
    sizeBytes: Long,
    updatedAt: Long = System.currentTimeMillis()
  )

  @Query("UPDATE webdav_tracks SET localCachedPath = :localPath, cachedFileSizeBytes = :sizeBytes, updatedAt = :updatedAt WHERE id = :trackId")
  fun updateTrackLocalCacheBlocking(
    trackId: String,
    localPath: String?,
    sizeBytes: Long,
    updatedAt: Long = System.currentTimeMillis()
  )

  @Query("UPDATE webdav_tracks SET coverUrl = :coverUrl, updatedAt = :updatedAt WHERE id = :trackId")
  suspend fun updateTrackCoverUrl(
    trackId: String,
    coverUrl: String?,
    updatedAt: Long = System.currentTimeMillis()
  )

  @Query("UPDATE webdav_tracks SET localCachedPath = NULL, cachedFileSizeBytes = 0, updatedAt = :updatedAt WHERE localCachedPath IS NOT NULL")
  suspend fun clearAllLocalCachePaths(updatedAt: Long = System.currentTimeMillis())

  @Query("UPDATE webdav_tracks SET localCachedPath = NULL, cachedFileSizeBytes = 0, updatedAt = :updatedAt WHERE localCachedPath IS NOT NULL")
  fun clearAllLocalCachePathsBlocking(updatedAt: Long = System.currentTimeMillis())

  @Transaction
  suspend fun applySyncTransaction(
    serverId: String,
    entitiesToUpsert: List<CloudTrackEntity>,
    urlsToDelete: List<String>
  ) {
    if (entitiesToUpsert.isNotEmpty()) {
      upsertTracks(entitiesToUpsert)
    }
    if (urlsToDelete.isNotEmpty()) {
      urlsToDelete.chunked(400).forEach { chunk ->
        deleteTracksByUrls(serverId, chunk)
      }
    }
  }

  @Transaction
  fun applySyncTransactionBlocking(
    serverId: String,
    entitiesToUpsert: List<CloudTrackEntity>,
    urlsToDelete: List<String>
  ) {
    if (entitiesToUpsert.isNotEmpty()) {
      upsertTracksBlocking(entitiesToUpsert)
    }
    if (urlsToDelete.isNotEmpty()) {
      urlsToDelete.chunked(400).forEach { chunk ->
        deleteTracksByUrlsBlocking(serverId, chunk)
      }
    }
  }
}

/**
 * 用户收藏曲目数据访问对象。
 */
@Dao
interface FavoriteTrackDao {
  @Query("SELECT trackId FROM favorite_tracks")
  fun observeAllFavoriteIds(): Flow<List<String>>

  @Query("SELECT trackId FROM favorite_tracks")
  fun getAllFavoriteIdsBlocking(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addFavorite(entity: FavoriteTrackEntity)

  @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
  suspend fun removeFavorite(trackId: String)

  @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE trackId = :trackId)")
  suspend fun isFavorite(trackId: String): Boolean
}

/**
 * 自定义歌单实体（如“高速提神”“带娃儿歌”）。
 */
@Entity(tableName = "custom_playlists")
data class CustomPlaylistEntity(
  @androidx.room.PrimaryKey val id: String,
  val name: String,
  val createdAt: Long = System.currentTimeMillis()
)

/**
 * 自定义歌单与曲目的关联实体。
 */
@Entity(
  tableName = "custom_playlist_tracks",
  primaryKeys = ["playlistId", "trackId"],
  indices = [Index(value = ["playlistId"])]
)
data class CustomPlaylistTrackEntity(
  val playlistId: String,
  val trackId: String,
  val addedAt: Long = System.currentTimeMillis()
)

/**
 * 播放历史记录数据访问对象。
 */
@Dao
interface PlayHistoryDao {
  @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC LIMIT :limit")
  fun observeRecentHistory(limit: Int = 60): Flow<List<PlayHistoryEntity>>

  @Query("SELECT * FROM play_history ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
  fun observeMostPlayed(limit: Int = 60): Flow<List<PlayHistoryEntity>>

  @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC LIMIT :limit")
  suspend fun getRecentHistory(limit: Int = 50): List<PlayHistoryEntity>

  @Query("SELECT * FROM play_history ORDER BY playCount DESC LIMIT :limit")
  suspend fun getMostPlayed(limit: Int = 50): List<PlayHistoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: PlayHistoryEntity)

  @Query("SELECT * FROM play_history WHERE trackId = :trackId")
  suspend fun getByTrackId(trackId: String): PlayHistoryEntity?

  @Query("DELETE FROM play_history")
  suspend fun clearAll()
}

/**
 * 自定义歌单数据访问对象。
 */
@Dao
interface CustomPlaylistDao {
  @Query("SELECT * FROM custom_playlists ORDER BY createdAt DESC")
  fun observeAllPlaylists(): Flow<List<CustomPlaylistEntity>>

  @Query("SELECT * FROM custom_playlist_tracks ORDER BY addedAt ASC")
  fun observeAllPlaylistTracks(): Flow<List<CustomPlaylistTrackEntity>>

  @Query("SELECT * FROM custom_playlists ORDER BY createdAt DESC")
  suspend fun getAllPlaylists(): List<CustomPlaylistEntity>

  @Query("SELECT * FROM custom_playlist_tracks ORDER BY addedAt ASC")
  suspend fun getAllPlaylistTracks(): List<CustomPlaylistTrackEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(entity: CustomPlaylistEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addTrack(entity: CustomPlaylistTrackEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addTracks(entities: List<CustomPlaylistTrackEntity>)

  @Query("DELETE FROM custom_playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun removeTrack(playlistId: String, trackId: String)

  @Query("DELETE FROM custom_playlist_tracks WHERE playlistId = :playlistId")
  suspend fun deleteTracksForPlaylist(playlistId: String)

  @Query("DELETE FROM custom_playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: String)

  @Transaction
  suspend fun deletePlaylistWithTracks(playlistId: String) {
    deleteTracksForPlaylist(playlistId)
    deletePlaylistById(playlistId)
  }
}

@Database(
  entities = [
    CloudTrackEntity::class,
    FavoriteTrackEntity::class,
    PlayHistoryEntity::class,
    CustomPlaylistEntity::class,
    CustomPlaylistTrackEntity::class
  ],
  version = 7,
  exportSchema = false
)
abstract class CarMusicDatabase : RoomDatabase() {
  abstract fun cloudTrackDao(): CloudTrackDao
  abstract fun favoriteTrackDao(): FavoriteTrackDao
  abstract fun playHistoryDao(): PlayHistoryDao
  abstract fun customPlaylistDao(): CustomPlaylistDao

  companion object {
    private const val DB_NAME = "sonpick_car_music.db"

    val MIGRATION_4_5 = object : Migration(4, 5) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS playlist_items")
      }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE webdav_tracks ADD COLUMN titleInitial TEXT NOT NULL DEFAULT '#'")
        db.execSQL("ALTER TABLE webdav_tracks ADD COLUMN artistInitial TEXT NOT NULL DEFAULT '#'")
        db.execSQL("ALTER TABLE webdav_tracks ADD COLUMN albumInitial TEXT NOT NULL DEFAULT '#'")
        db.execSQL("ALTER TABLE webdav_tracks ADD COLUMN titleSortKey TEXT NOT NULL DEFAULT ''")
      }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          "CREATE TABLE IF NOT EXISTS `custom_playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
          "CREATE TABLE IF NOT EXISTS `custom_playlist_tracks` (`playlistId` TEXT NOT NULL, `trackId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`))"
        )
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS `index_custom_playlist_tracks_playlistId` ON `custom_playlist_tracks` (`playlistId`)"
        )
      }
    }

    @Volatile
    private var instance: CarMusicDatabase? = null

    fun getInstance(context: Context): CarMusicDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          CarMusicDatabase::class.java,
          DB_NAME
        )
          .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
          .fallbackToDestructiveMigrationFrom(true, 1, 2, 3)
          .fallbackToDestructiveMigrationOnDowngrade(true)
          .build()
          .also { instance = it }
      }
    }
  }
}

/**
 * Summary of a 3-way WebDAV scan reconciliation against SQLite (`webdav_tracks`).
 */
data class CloudSyncDiffResult(
  val addedCount: Int = 0,
  val updatedCount: Int = 0,
  val deletedCount: Int = 0,
  val unchangedCount: Int = 0,
  val totalCount: Int = 0,
  val finalItems: List<MediaItem> = emptyList()
)

/**
 * Classification of a single scanned track against the pre-scan SQLite snapshot.
 */
enum class IncrementalTrackDiffType {
  ADDED,
  UPDATED,
  UNCHANGED
}

data class IncrementalTrackCheckResult(
  val diffType: IncrementalTrackDiffType,
  val mergedItem: MediaItem
)

/**
 * Repository abstracting SQLite access and 3-way diff reconciliation (Insert / Update / Delete)
 * for WebDAV music libraries.
 */
class CloudMusicRepository(private val dao: CloudTrackDao) {

  fun observeServerTracks(serverId: String): Flow<List<MediaItem>> {
    return dao.observeTracksByServer(serverId).map { list ->
      list.map { it.toMediaItem() }
    }
  }

  suspend fun getServerTracks(serverId: String): List<MediaItem> {
    return dao.getTracksByServer(serverId).map { it.toMediaItem() }
  }

  fun getServerTracksBlocking(serverId: String): List<MediaItem> {
    return dao.getTracksByServerBlocking(serverId).map { it.toMediaItem() }
  }

  suspend fun getExistingEntityMap(serverId: String): Map<String, CloudTrackEntity> {
    return dao.getTracksByServer(serverId).associateBy { it.mediaUrl }
  }

  /**
   * Evaluates a discovered track against the pre-scan SQLite entity snapshot.
   * Returns whether it is ADDED, UPDATED, or UNCHANGED along with its merged MediaItem
   * (preserving hardware-decoded durationSec and localCachedPath when the remote file itself hasn't changed).
   */
  fun classifyTrackAgainstSnapshot(
    existing: CloudTrackEntity?,
    scanned: MediaItem
  ): IncrementalTrackCheckResult {
    if (existing == null) {
      return IncrementalTrackCheckResult(
        diffType = IncrementalTrackDiffType.ADDED,
        mergedItem = scanned
      )
    }
    val merged = mergeWithExisting(existing, scanned)
    val changed = hasMetadataChanged(existing, merged)
    return IncrementalTrackCheckResult(
      diffType = if (changed) IncrementalTrackDiffType.UPDATED else IncrementalTrackDiffType.UNCHANGED,
      mergedItem = merged
    )
  }

  /**
   * Persists only genuinely new or updated tracks discovered by a worker thread during incremental scan.
   */
  suspend fun upsertChangedEntities(serverId: String, changedItems: List<MediaItem>) {
    if (changedItems.isEmpty()) return
    val now = System.currentTimeMillis()
    val entities = changedItems
      .filter { it.mediaUrl.isNotBlank() }
      .map { CloudTrackEntity.fromMediaItem(serverId, it, now) }
    if (entities.isNotEmpty()) {
      dao.upsertTracks(entities)
    }
  }

  /**
   * Incremental upsert during folder-by-folder traversal.
   * Preserves already-known hardware durationSec when a newly scanned track reports durationSec == 0.
   */
  suspend fun upsertIncrementalBatch(serverId: String, batch: List<MediaItem>) {
    if (batch.isEmpty()) return
    val existingByUrl = dao.getTracksByServer(serverId).associateBy { it.mediaUrl }
    val now = System.currentTimeMillis()
    val toUpsert = batch.mapNotNull { item ->
      if (item.mediaUrl.isBlank()) return@mapNotNull null
      val existing = existingByUrl[item.mediaUrl]
      val mergedItem = mergeWithExisting(existing, item)
      if (existing == null || hasMetadataChanged(existing, mergedItem)) {
        CloudTrackEntity.fromMediaItem(serverId, mergedItem, now)
      } else {
        null
      }
    }
    if (toUpsert.isNotEmpty()) {
      dao.upsertTracks(toUpsert)
    }
  }

  /**
   * Full 3-way reconciliation after a recursive scan finishes:
   * 1. 新增 (Added): Tracks present in `scannedItems` but not in `baselineSnapshot` -> INSERT.
   * 2. 自动更新 (Updated): Tracks present in both whose title, artist, album, format, coverUrl,
   *    lrcUrl, contentLength, lastModified, or etag changed -> UPDATE (while preserving resolved durationSec & local cache).
   * 3. 自动删除 (Deleted): Tracks present in SQLite for `serverId` that no longer exist in `scannedItems`
   *    (executed when `allowDeletions == true`, i.e., scan completed without network abort) -> DELETE.
   */
  suspend fun reconcileServerLibrary(
    serverId: String,
    scannedItems: List<MediaItem>,
    allowDeletions: Boolean = true,
    baselineSnapshot: Map<String, CloudTrackEntity>? = null
  ): CloudSyncDiffResult {
    val currentRows = dao.getTracksByServer(serverId)
    val referenceByUrl = baselineSnapshot ?: currentRows.associateBy { it.mediaUrl }
    val currentByUrl = currentRows.associateBy { it.mediaUrl }

    val deduplicatedScan = scannedItems
      .filter { it.mediaUrl.isNotBlank() }
      .distinctBy { it.mediaUrl }
    val scannedUrls = deduplicatedScan.map { it.mediaUrl }.toSet()

    val now = System.currentTimeMillis()
    val entitiesToUpsert = mutableListOf<CloudTrackEntity>()
    val finalMediaItems = mutableListOf<MediaItem>()

    var addedCount = 0
    var updatedCount = 0
    var unchangedCount = 0

    for (scanned in deduplicatedScan) {
      val baseline = referenceByUrl[scanned.mediaUrl]
      val latestInDb = currentByUrl[scanned.mediaUrl] ?: baseline
      val merged = mergeWithExisting(latestInDb, scanned)

      if (baseline == null) {
        addedCount++
      } else if (hasMetadataChanged(baseline, merged)) {
        updatedCount++
      } else {
        unchangedCount++
      }

      if (latestInDb == null || hasMetadataChanged(latestInDb, merged)) {
        entitiesToUpsert.add(CloudTrackEntity.fromMediaItem(serverId, merged, now))
      }
      finalMediaItems.add(merged)
    }

    // Compare against both baseline and current DB rows to ensure all missing tracks are deleted
    val allStoredUrls = (referenceByUrl.keys + currentByUrl.keys)
    val urlsToDelete = if (allowDeletions) {
      allStoredUrls.filterNot { scannedUrls.contains(it) }
    } else {
      val keptExisting = currentRows
        .filterNot { scannedUrls.contains(it.mediaUrl) }
        .map { it.toMediaItem() }
      finalMediaItems.addAll(keptExisting)
      emptyList()
    }

    // Clean up local cached audio files for tracks removed on the remote WebDAV server
    if (urlsToDelete.isNotEmpty()) {
      for (delUrl in urlsToDelete) {
        val stalePath = currentByUrl[delUrl]?.localCachedPath ?: referenceByUrl[delUrl]?.localCachedPath
        if (!stalePath.isNullOrBlank()) {
          try {
            File(stalePath).delete()
          } catch (_: Exception) {}
        }
      }
    }

    dao.applySyncTransaction(
      serverId = serverId,
      entitiesToUpsert = entitiesToUpsert,
      urlsToDelete = urlsToDelete
    )

    val sortedFinal = finalMediaItems.sortedWith(
      compareBy<MediaItem> { it.album }.thenBy { it.title }
    )

    return CloudSyncDiffResult(
      addedCount = addedCount,
      updatedCount = updatedCount,
      deletedCount = urlsToDelete.size,
      unchangedCount = unchangedCount,
      totalCount = sortedFinal.size,
      finalItems = sortedFinal
    )
  }

  fun reconcileServerLibraryBlocking(
    serverId: String,
    scannedItems: List<MediaItem>,
    allowDeletions: Boolean = true
  ): CloudSyncDiffResult {
    val existingRows = dao.getTracksByServerBlocking(serverId)
    val existingByUrl = existingRows.associateBy { it.mediaUrl }
    val deduplicatedScan = scannedItems
      .filter { it.mediaUrl.isNotBlank() }
      .distinctBy { it.mediaUrl }
    val scannedUrls = deduplicatedScan.map { it.mediaUrl }.toSet()

    val now = System.currentTimeMillis()
    val entitiesToUpsert = mutableListOf<CloudTrackEntity>()
    val finalMediaItems = mutableListOf<MediaItem>()

    var addedCount = 0
    var updatedCount = 0
    var unchangedCount = 0

    for (scanned in deduplicatedScan) {
      val existing = existingByUrl[scanned.mediaUrl]
      if (existing == null) {
        addedCount++
        entitiesToUpsert.add(CloudTrackEntity.fromMediaItem(serverId, scanned, now))
        finalMediaItems.add(scanned)
      } else {
        val merged = mergeWithExisting(existing, scanned)
        if (hasMetadataChanged(existing, merged)) {
          updatedCount++
          entitiesToUpsert.add(CloudTrackEntity.fromMediaItem(serverId, merged, now))
        } else {
          unchangedCount++
        }
        finalMediaItems.add(merged)
      }
    }

    val urlsToDelete = if (allowDeletions) {
      existingRows.map { it.mediaUrl }.filterNot { scannedUrls.contains(it) }
    } else {
      val keptExisting = existingRows
        .filterNot { scannedUrls.contains(it.mediaUrl) }
        .map { it.toMediaItem() }
      finalMediaItems.addAll(keptExisting)
      emptyList()
    }

    if (urlsToDelete.isNotEmpty()) {
      for (delUrl in urlsToDelete) {
        val stalePath = existingByUrl[delUrl]?.localCachedPath
        if (!stalePath.isNullOrBlank()) {
          try {
            File(stalePath).delete()
          } catch (_: Exception) {}
        }
      }
    }

    dao.applySyncTransactionBlocking(
      serverId = serverId,
      entitiesToUpsert = entitiesToUpsert,
      urlsToDelete = urlsToDelete
    )

    val sortedFinal = finalMediaItems.sortedWith(
      compareBy<MediaItem> { it.album }.thenBy { it.title }
    )

    return CloudSyncDiffResult(
      addedCount = addedCount,
      updatedCount = updatedCount,
      deletedCount = urlsToDelete.size,
      unchangedCount = unchangedCount,
      totalCount = sortedFinal.size,
      finalItems = sortedFinal
    )
  }

  suspend fun updateTrackDuration(trackId: String, durationSec: Int) {
    if (trackId.isNotBlank() && durationSec > 0) {
      dao.updateTrackDuration(trackId, durationSec)
    }
  }

  suspend fun updateTrackCoverUrl(trackId: String, coverUrl: String?) {
    if (trackId.isNotBlank() && !coverUrl.isNullOrBlank()) {
      dao.updateTrackCoverUrl(trackId, coverUrl)
    }
  }

  suspend fun updateTrackLocalCache(trackId: String, localPath: String?, sizeBytes: Long) {
    if (trackId.isNotBlank()) {
      dao.updateTrackLocalCache(trackId, localPath, sizeBytes)
    }
  }

  fun updateTrackLocalCacheBlocking(trackId: String, localPath: String?, sizeBytes: Long) {
    if (trackId.isNotBlank()) {
      dao.updateTrackLocalCacheBlocking(trackId, localPath, sizeBytes)
    }
  }

  suspend fun clearAllLocalCachePaths() {
    dao.clearAllLocalCachePaths()
  }

  fun clearAllLocalCachePathsBlocking() {
    dao.clearAllLocalCachePathsBlocking()
  }

  suspend fun deleteServerLibrary(serverId: String) {
    val existing = dao.getTracksByServer(serverId)
    for (row in existing) {
      row.localCachedPath?.takeIf { it.isNotBlank() }?.let { path ->
        try {
          File(path).delete()
        } catch (_: Exception) {}
      }
    }
    dao.deleteAllForServer(serverId)
  }

  fun deleteServerLibraryBlocking(serverId: String) {
    val existing = dao.getTracksByServerBlocking(serverId)
    for (row in existing) {
      row.localCachedPath?.takeIf { it.isNotBlank() }?.let { path ->
        try {
          File(path).delete()
        } catch (_: Exception) {}
      }
    }
    dao.deleteAllForServerBlocking(serverId)
  }

  suspend fun clearAllLibraries() {
    dao.clearAll()
  }

  fun mergeWithExisting(existing: CloudTrackEntity?, scanned: MediaItem): MediaItem {
    if (existing == null) return scanned
    val fileChanged =
      (scanned.contentLength > 0L && existing.contentLength > 0L && scanned.contentLength != existing.contentLength) ||
        (scanned.etag.isNotBlank() && existing.etag.isNotBlank() && scanned.etag != existing.etag) ||
        (scanned.lastModified.isNotBlank() && existing.lastModified.isNotBlank() && scanned.lastModified != existing.lastModified)

    // Preserve hardware-resolved duration unless the underlying audio file itself changed
    val resolvedDuration = when {
      scanned.durationSec > 0 -> scanned.durationSec
      !fileChanged && existing.durationSec > 0 -> existing.durationSec
      else -> 0
    }

    // Preserve local cached audio file unless the remote file itself changed
    val existingCacheValid = !existing.localCachedPath.isNullOrBlank() &&
      File(existing.localCachedPath).let { it.exists() && it.length() > 0L }
    val resolvedLocalPath = when {
      !scanned.localCachedPath.isNullOrBlank() -> scanned.localCachedPath
      !fileChanged && existingCacheValid -> existing.localCachedPath
      else -> null
    }
    val resolvedCachedBytes = when {
      scanned.cachedFileSizeBytes > 0L -> scanned.cachedFileSizeBytes
      resolvedLocalPath != null -> if (existing.cachedFileSizeBytes > 0L) existing.cachedFileSizeBytes else File(resolvedLocalPath).length()
      else -> 0L
    }

    // Preserve extracted local cover art file unless the remote file itself changed
    val existingLocalCoverValid = !existing.coverUrl.isNullOrBlank() &&
      !existing.coverUrl.startsWith("http://", ignoreCase = true) &&
      !existing.coverUrl.startsWith("https://", ignoreCase = true) &&
      File(existing.coverUrl.removePrefix("file://")).let { it.exists() && it.length() > 64L }
    val resolvedCoverUrl = when {
      !fileChanged && existingLocalCoverValid -> existing.coverUrl
      !scanned.coverUrl.isNullOrBlank() -> scanned.coverUrl
      else -> null
    }

    return scanned.copy(
      durationSec = resolvedDuration,
      coverUrl = resolvedCoverUrl,
      localCachedPath = resolvedLocalPath,
      cachedFileSizeBytes = resolvedCachedBytes
    )
  }

  fun hasMetadataChanged(existing: CloudTrackEntity, candidate: MediaItem): Boolean {
    val normCover = candidate.coverUrl?.takeIf { it.isNotBlank() }
    val normLrc = candidate.lrcUrl?.takeIf { it.isNotBlank() }
    val normLocalPath = candidate.localCachedPath?.takeIf { it.isNotBlank() }
    return existing.id != candidate.id ||
      existing.title != candidate.title ||
      existing.artist != candidate.artist ||
      existing.album != candidate.album ||
      existing.durationSec != candidate.durationSec ||
      existing.format != candidate.format ||
      existing.audioSpecs != candidate.audioSpecs ||
      existing.isVideo != candidate.isVideo ||
      existing.coverUrl != normCover ||
      existing.lrcUrl != normLrc ||
      existing.localCachedPath != normLocalPath ||
      (candidate.contentLength > 0L && existing.contentLength != candidate.contentLength) ||
      (candidate.lastModified.isNotBlank() && existing.lastModified != candidate.lastModified) ||
      (candidate.etag.isNotBlank() && existing.etag != candidate.etag)
  }

  companion object {
    @Volatile
    private var instance: CloudMusicRepository? = null

    fun getInstance(context: Context): CloudMusicRepository {
      return instance ?: synchronized(this) {
        instance ?: CloudMusicRepository(
          CarMusicDatabase.getInstance(context).cloudTrackDao()
        ).also { instance = it }
      }
    }
  }
}
