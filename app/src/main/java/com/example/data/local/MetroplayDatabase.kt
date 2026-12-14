package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val durationText: String,
    val artworkUrl: String?,
    val isLive: Boolean,
    val isPodcast: Boolean,
    val likedAtMs: Long
)

@Entity(tableName = "saved_collections")
data class SavedCollectionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val browseId: String?,
    val playlistId: String?,
    val kind: String, // "PLAYLIST", "ALBUM", "ARTIST"
    val savedAtMs: Long
)

@Entity(tableName = "recent_history")
data class HistoryTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val durationText: String,
    val artworkUrl: String?,
    val isLive: Boolean,
    val isPodcast: Boolean,
    val playedAtMs: Long,
    val playCount: Int = 1
)

@Entity(tableName = "recent_search_tracks")
data class RecentSearchTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val durationText: String,
    val artworkUrl: String?,
    val isLive: Boolean,
    val isPodcast: Boolean,
    val searchedAtMs: Long
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "videoId"]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val durationText: String,
    val artworkUrl: String?,
    val isLive: Boolean,
    val isPodcast: Boolean,
    val addedAtMs: Long
)

@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val durationText: String,
    val artworkUrl: String?,
    val filePath: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val downloadedAtMs: Long
)

@Dao
interface MetroplayDao {
    @Query("SELECT * FROM liked_tracks ORDER BY likedAtMs DESC")
    fun observeLikedTracks(): Flow<List<LikedTrackEntity>>

    @Query("SELECT id FROM liked_tracks")
    fun observeLikedIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_tracks WHERE id = :trackId)")
    suspend fun isLiked(trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiked(entity: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE id = :trackId")
    suspend fun deleteLiked(trackId: String)

    @Query("SELECT * FROM saved_collections ORDER BY savedAtMs DESC")
    fun observeSavedCollections(): Flow<List<SavedCollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(entity: SavedCollectionEntity)

    @Query("DELETE FROM saved_collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Query("SELECT * FROM recent_history ORDER BY playedAtMs DESC LIMIT 100")
    fun observeHistory(): Flow<List<HistoryTrackEntity>>

    @Query("SELECT * FROM recent_history ORDER BY playCount DESC, playedAtMs DESC LIMIT 100")
    fun observeTopPlayed(): Flow<List<HistoryTrackEntity>>

    @Query("SELECT playCount FROM recent_history WHERE id = :trackId")
    suspend fun getPlayCount(trackId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: HistoryTrackEntity)

    @Query("DELETE FROM recent_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM recent_search_tracks ORDER BY searchedAtMs DESC LIMIT 20")
    fun observeRecentSearchTracks(): Flow<List<RecentSearchTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentSearchTrack(entity: RecentSearchTrackEntity)

    @Query("DELETE FROM recent_search_tracks")
    suspend fun clearRecentSearchTracks()

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMs ASC")
    fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMs ASC")
    suspend fun getPlaylistTracks(playlistId: String): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(entity: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun deletePlaylistTrack(playlistId: String, videoId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteAllPlaylistTracks(playlistId: String)

    @Query("SELECT * FROM downloaded_tracks ORDER BY downloadedAtMs DESC")
    fun observeDownloadedTracks(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT id FROM downloaded_tracks")
    fun observeDownloadedIds(): Flow<List<String>>

    @Query("SELECT * FROM downloaded_tracks WHERE id = :trackId")
    suspend fun getDownloadedTrack(trackId: String): DownloadedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedTrack(entity: DownloadedTrackEntity)

    @Query("DELETE FROM downloaded_tracks WHERE id = :trackId")
    suspend fun deleteDownloadedTrack(trackId: String)
}

@Database(
    entities = [
        LikedTrackEntity::class,
        SavedCollectionEntity::class,
        HistoryTrackEntity::class,
        RecentSearchTrackEntity::class,
        PlaylistTrackEntity::class,
        DownloadedTrackEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MetroplayDatabase : RoomDatabase() {
    abstract fun dao(): MetroplayDao

    companion object {
        @Volatile
        private var instance: MetroplayDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recent_history ADD COLUMN playCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_search_tracks` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistId` TEXT,
                        `album` TEXT,
                        `albumId` TEXT,
                        `durationSec` INTEGER NOT NULL,
                        `durationText` TEXT NOT NULL,
                        `artworkUrl` TEXT,
                        `isLive` INTEGER NOT NULL,
                        `isPodcast` INTEGER NOT NULL,
                        `searchedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `playlistId` TEXT NOT NULL,
                        `videoId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistId` TEXT,
                        `album` TEXT,
                        `albumId` TEXT,
                        `durationSec` INTEGER NOT NULL,
                        `durationText` TEXT NOT NULL,
                        `artworkUrl` TEXT,
                        `isLive` INTEGER NOT NULL,
                        `isPodcast` INTEGER NOT NULL,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `videoId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloaded_tracks` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistId` TEXT,
                        `album` TEXT,
                        `albumId` TEXT,
                        `durationSec` INTEGER NOT NULL,
                        `durationText` TEXT NOT NULL,
                        `artworkUrl` TEXT,
                        `filePath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `downloadedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MetroplayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MetroplayDatabase::class.java,
                    "metroplay_library.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

fun LikedTrackEntity.toDomain() = MetroTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    isLiked = true
)

fun MetroTrack.toLikedEntity(nowMs: Long = System.currentTimeMillis()) = LikedTrackEntity(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    likedAtMs = nowMs
)

fun HistoryTrackEntity.toDomain(isLiked: Boolean = false) = MetroTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    isLiked = isLiked
)

fun MetroTrack.toHistoryEntity(
    nowMs: Long = System.currentTimeMillis(),
    playCount: Int = 1
) = HistoryTrackEntity(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    playedAtMs = nowMs,
    playCount = playCount
)

fun RecentSearchTrackEntity.toDomain(isLiked: Boolean = false) = MetroTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    isLiked = isLiked
)

fun MetroTrack.toRecentSearchEntity(nowMs: Long = System.currentTimeMillis()) = RecentSearchTrackEntity(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    searchedAtMs = nowMs
)

fun SavedCollectionEntity.toDomain() = MetroCardItem(
    id = id,
    title = title,
    subtitle = subtitle,
    artworkUrl = artworkUrl,
    browseId = browseId,
    playlistId = playlistId,
    isRoundAvatar = kind == "ARTIST",
    badgeText = kind.lowercase().replaceFirstChar { it.uppercase() }
)

fun PlaylistTrackEntity.toDomain(isLiked: Boolean = false) = MetroTrack(
    id = videoId,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    isLiked = isLiked
)

fun MetroTrack.toPlaylistEntity(
    playlistId: String,
    nowMs: Long = System.currentTimeMillis()
) = PlaylistTrackEntity(
    playlistId = playlistId,
    videoId = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = isLive,
    isPodcast = isPodcast,
    addedAtMs = nowMs
)

fun DownloadedTrackEntity.toDomain(isLiked: Boolean = false) = MetroTrack(
    id = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    durationText = durationText,
    artworkUrl = artworkUrl,
    isLive = false,
    isPodcast = false,
    isLiked = isLiked,
    badgeText = "Offline"
)
