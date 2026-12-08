package com.ulfa.outfitku.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ulfa.outfitku.data.local.entity.CategoryCount
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.entity.WearLog
import com.ulfa.outfitku.data.local.entity.outfit.Outfit
import com.ulfa.outfitku.data.local.entity.outfit.OutfitItem
import com.ulfa.outfitku.data.local.outfit.OutfitDao
import kotlinx.coroutines.flow.Flow

/*
    FILE: AppDatabase.kt
    FUNGSI: Menyediakan DAO (ClothingDao, WearLogDao, OutfitDao) dan singleton RoomDatabase
    dengan migrasi aman dari versi 2 ke versi 3.

    PERBAIKAN DARI VERSI SEBELUM:
    - WearLogDao ditambah query "observeWearRowsInRange" untuk fitur
      "Sudah Dipakai (14 hari terakhir)" di Beranda.
    - Ditambah model WearRow (hasil query ringan: clothingId + dateKey + wornAt).
    - Tidak ada fungsi/DAO lama yang dihapus.
*/
@Dao
interface ClothingDao {

    @Query("""
        SELECT * FROM clothing
        WHERE userId = :uid
          AND (:q = '' OR name LIKE '%' || :q || '%' OR colorName LIKE '%' || :q || '%' OR IFNULL(fabric, '') LIKE '%' || :q || '%')
          AND (:cat IS NULL OR category = :cat)
          AND (:color IS NULL OR colorName = :color)
        ORDER BY createdAt DESC
    """)
    fun ambilSemua(
        uid: String,
        q: String = "",
        cat: String? = null,
        color: String? = null
    ): Flow<List<Clothing>>

    @Query("SELECT * FROM clothing WHERE userId = :uid ORDER BY wearCount DESC LIMIT 5")
    fun ambilPalingSeringDipakai(uid: String): Flow<List<Clothing>>

    @Query("""
        SELECT * FROM clothing
        WHERE userId = :uid
          AND (lastWornAt IS NULL OR lastWornAt < :threshold)
        ORDER BY lastWornAt ASC
        LIMIT 10
    """)
    fun ambilPakaianMenganggur(uid: String, threshold: Long): Flow<List<Clothing>>

    @Query("SELECT category, COUNT(*) AS total FROM clothing WHERE userId = :uid GROUP BY category")
    fun hitungPerKategori(uid: String): Flow<List<CategoryCount>>

    @Query("SELECT COUNT(*) FROM clothing WHERE userId = :uid")
    fun hitungTotal(uid: String): Flow<Int>

    @Query("SELECT * FROM clothing WHERE id = :id AND userId = :uid")
    fun ambilSatu(id: Long, uid: String): Flow<Clothing?>

    @Insert
    suspend fun tambahPakaian(clothing: Clothing): Long

    @Update
    suspend fun editPakaian(clothing: Clothing)

    @Delete
    suspend fun hapusPakaian(clothing: Clothing)

    @Query("""
        UPDATE clothing
        SET wearCount = wearCount + 1,
            lastWornAt = CASE
                WHEN lastWornAt IS NULL OR :now > lastWornAt THEN :now
                ELSE lastWornAt
            END
        WHERE id = :id AND userId = :uid
    """)
    suspend fun catatPemakaian(id: Long, uid: String, now: Long)

    @Query("UPDATE clothing SET isFavorite = :fav WHERE id = :id AND userId = :uid")
    suspend fun ubahFavorit(id: Long, uid: String, fav: Boolean)

    @Query("""
        SELECT * FROM clothing
        WHERE userId = :uid
          AND lastWornAt >= :start
          AND lastWornAt <= :end
        ORDER BY lastWornAt DESC
    """)
    fun ambilPakaianByTanggal(uid: String, start: Long, end: Long): Flow<List<Clothing>>

    @Query("SELECT * FROM clothing WHERE userId = :uid")
    suspend fun ambilSemuaSekali(uid: String): List<Clothing>
}

@Dao
interface WearLogDao {

    @Insert
    suspend fun insertLog(log: WearLog): Long

    @Insert
    suspend fun insertLogs(logs: List<WearLog>)

    @Query("""
        SELECT DISTINCT dateKey FROM wear_log
        WHERE userId = :uid AND dateKey LIKE :monthPrefix || '%'
    """)
    fun observeDateKeysInMonth(uid: String, monthPrefix: String): Flow<List<String>>

    @Query("""
        SELECT c.* FROM clothing c
        INNER JOIN wear_log w ON c.id = w.clothingId
        WHERE w.userId = :uid AND w.dateKey = :dateKey
        GROUP BY c.id
        ORDER BY MAX(w.wornAt) DESC
    """)
    fun observeClothesByDateKey(uid: String, dateKey: String): Flow<List<Clothing>>

    @Query("""
        SELECT COUNT(DISTINCT dateKey) FROM wear_log
        WHERE userId = :uid AND dateKey LIKE :monthPrefix || '%'
    """)
    fun countActiveDaysInMonth(uid: String, monthPrefix: String): Flow<Int>

    @Query("DELETE FROM wear_log WHERE userId = :uid AND dateKey = :dateKey AND clothingId = :clothingId")
    suspend fun deleteLogForDateAndClothing(uid: String, dateKey: String, clothingId: Long)

    /*
        BARU: Ambil semua baris pemakaian dalam rentang dateKey (14 hari terakhir).
        dateKey format "yyyy-MM-dd" -> perbandingan string >=/<= sudah urut kronologis,
        jadi tidak perlu konversi timestamp. Hasil dibungkus WearRow (ringan),
        lalu di repository kita group per clothingId.
    */
    @Query("""
        SELECT clothingId, dateKey, wornAt FROM wear_log
        WHERE userId = :uid
          AND dateKey >= :startKey
          AND dateKey <= :endKey
        ORDER BY dateKey DESC, wornAt DESC
    """)
    fun observeWearRowsInRange(uid: String, startKey: String, endKey: String): Flow<List<WearRow>>
}

/*
    MODEL HASIL QUERY "Sudah Dipakai".
    Satu baris = satu kejadian pakai (pakaian X pada tanggal Y).
    Repository akan group baris-baris ini per clothingId untuk membentuk
    SudahDipakaiItem (pakaian + daftar tanggal berbeda).
*/
data class WearRow(
    val clothingId: Long,
    val dateKey: String,
    val wornAt: Long
)

@Database(
    entities = [
        Clothing::class,
        Outfit::class,
        OutfitItem::class,
        WearLog::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun clothingDao(): ClothingDao
    abstract fun outfitDao(): OutfitDao
    abstract fun wearLogDao(): WearLogDao

    @Transaction
    open suspend fun catatPemakaianTransaksi(
        userId: String,
        clothingIds: List<Long>,
        outfitId: Long?,
        wornAt: Long,
        dateKey: String
    ) {
        val cDao = clothingDao()
        val wDao = wearLogDao()
        clothingIds.distinct().forEach { clothingId ->
            cDao.catatPemakaian(clothingId, userId, wornAt)
            wDao.insertLog(
                WearLog(
                    userId = userId,
                    clothingId = clothingId,
                    outfitId = outfitId,
                    dateKey = dateKey,
                    wornAt = wornAt
                )
            )
        }
    }

    companion object {
        const val NAMA_DATABASE = "outfitku_db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clothing ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wear_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        userId TEXT NOT NULL,
                        clothingId INTEGER NOT NULL,
                        outfitId INTEGER,
                        dateKey TEXT NOT NULL,
                        wornAt INTEGER NOT NULL,
                        FOREIGN KEY(clothingId) REFERENCES clothing(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wear_log_userId ON wear_log(userId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wear_log_dateKey ON wear_log(dateKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wear_log_clothingId ON wear_log(clothingId)")
            }
        }

        fun dapatkan(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    NAMA_DATABASE
                )
                    .addMigrations(MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}