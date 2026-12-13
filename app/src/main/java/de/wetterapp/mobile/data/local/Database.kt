package de.wetterapp.mobile.data.local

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
import androidx.room.Transaction
import de.wetterapp.mobile.data.provider.RawCache
import de.wetterapp.mobile.data.provider.RawEntry
import de.wetterapp.mobile.domain.Place
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String?,
    val country: String?,
    val countryCode: String?,
    val lat: Double,
    val lon: Double,
    val elevation: Double?,
    val timezone: String?,
    val postcode: String?,
    val sortOrder: Int,
    val addedAt: Long,
    val district: String? = null,
) {
    fun toPlace() = Place(id, name, region, country, countryCode, lat, lon, elevation, timezone, postcode, district = district)

    companion object {
        fun from(p: Place, order: Int) = SavedPlaceEntity(
            p.id, p.name, p.region, p.country, p.countryCode, p.lat, p.lon, p.elevation, p.timezone, p.postcode,
            order, System.currentTimeMillis(), p.district,
        )
    }
}

/** Zwischengespeicherte, bereits normalisierte Daten (JSON) für Offline-Anzeige. */
@Entity(tableName = "cache")
data class CacheEntity(
    @PrimaryKey val key: String,
    val payload: String,
    val fetchedAt: Long,
    val provider: String?,
    val lastModified: String?,
    val expiresAt: Long?,
)

@Dao
interface PlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY sortOrder ASC, addedAt ASC")
    fun observeAll(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places ORDER BY sortOrder ASC, addedAt ASC")
    suspend fun all(): List<SavedPlaceEntity>

    @Query("SELECT * FROM saved_places WHERE id = :id")
    suspend fun byId(id: String): SavedPlaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedPlaceEntity)

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM saved_places")
    suspend fun maxOrder(): Int

    @Query("UPDATE saved_places SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: String, order: Int)

    @Transaction
    suspend fun reorder(ids: List<String>) {
        ids.forEachIndexed { index, id -> setOrder(id, index) }
    }
}

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE `key` = :key")
    suspend fun get(key: String): CacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CacheEntity)

    @Query("DELETE FROM cache WHERE fetchedAt < :olderThan")
    suspend fun prune(olderThan: Long)

    @Query("DELETE FROM cache")
    suspend fun clear()
}

@Database(entities = [SavedPlaceEntity::class, CacheEntity::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun places(): PlaceDao
    abstract fun cache(): CacheDao

    companion object {
        /**
         * Hinweis für Updates: Schemaänderungen immer mit Migrationen ausliefern
         * (addMigrations), niemals destruktiv – sonst gehen Favoriten verloren.
         */
        /** 1 → 2: Landkreis zu gespeicherten Orten (Favoriten bleiben erhalten). */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_places ADD COLUMN district TEXT")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "wetterapp.db").addMigrations(MIGRATION_1_2).build()
    }
}

class RoomRawCache(private val dao: CacheDao) : RawCache {
    override suspend fun get(key: String): RawEntry? = dao.get("raw:$key")?.let {
        RawEntry(it.payload, it.lastModified, it.expiresAt, it.fetchedAt)
    }

    override suspend fun put(key: String, entry: RawEntry) {
        dao.put(CacheEntity("raw:$key", entry.body, entry.fetchedAt, null, entry.lastModified, entry.expiresAt))
    }
}
