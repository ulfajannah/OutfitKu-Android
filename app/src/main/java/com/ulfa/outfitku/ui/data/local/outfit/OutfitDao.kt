package com.ulfa.outfitku.data.local.outfit

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ulfa.outfitku.data.local.entity.outfit.Outfit
import com.ulfa.outfitku.data.local.entity.outfit.OutfitItem
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import kotlinx.coroutines.flow.Flow

/*
    FILE: OutfitDao.kt
    FUNGSI: Interface DAO untuk operasi database terkait Outfit/Look.
*/
@Dao
interface OutfitDao {

    @Transaction
    suspend fun simpanOutfitDenganItem(outfit: Outfit, itemIds: List<Long>): Long {
        val outfitId = insertOutfit(outfit)
        itemIds.distinct().forEach { clothingId ->
            insertOutfitItem(OutfitItem(outfitId = outfitId, clothingId = clothingId))
        }
        return outfitId
    }

    @Insert
    suspend fun insertOutfit(outfit: Outfit): Long

    @Insert
    suspend fun insertOutfitItem(item: OutfitItem)

    @Query("SELECT * FROM outfit WHERE userId = :uid ORDER BY createdAt DESC")
    fun observeSemuaOutfit(uid: String): Flow<List<Outfit>>

    @Transaction
    @Query("SELECT * FROM outfit WHERE id = :id AND userId = :uid")
    fun observeOutfitDenganPakaian(id: Long, uid: String): Flow<OutfitWithClothes?>

    @Transaction
    @Query("SELECT * FROM outfit WHERE userId = :uid ORDER BY createdAt DESC")
    fun observeSemuaOutfitDenganPakaian(uid: String): Flow<List<OutfitWithClothes>>

    @Transaction
    @Query("""
        SELECT * FROM outfit
        WHERE userId = :uid
          AND createdAt >= :start
          AND createdAt <= :end
        ORDER BY createdAt DESC
    """)
    fun observeOutfitByTanggal(uid: String, start: Long, end: Long): Flow<List<OutfitWithClothes>>

    @Transaction
    @Query("SELECT * FROM outfit WHERE userId = :uid AND rating >= 4 ORDER BY createdAt DESC")
    fun observeOutfitFavorit(uid: String): Flow<List<OutfitWithClothes>>

    @Update
    suspend fun updateOutfit(outfit: Outfit)

    @Query("UPDATE outfit SET rating = :rating WHERE id = :id AND userId = :uid")
    suspend fun updateRating(id: Long, uid: String, rating: Int)

    @Query("UPDATE outfit SET name = :name, note = :note WHERE id = :id AND userId = :uid")
    suspend fun updateNamaDanCatatan(id: Long, uid: String, name: String, note: String)

    @Query("DELETE FROM outfit WHERE id = :id AND userId = :uid")
    suspend fun deleteOutfit(id: Long, uid: String)

    @Query("""
        SELECT COUNT(*) FROM outfit_item oi
        INNER JOIN outfit o ON oi.outfitId = o.id
        WHERE oi.clothingId = :clothingId AND o.userId = :uid
    """)
    suspend fun hitungOutfitUntukPakaian(clothingId: Long, uid: String): Int

    @Query("SELECT COUNT(*) FROM outfit WHERE userId = :uid")
    fun hitungTotalOutfit(uid: String): Flow<Int>

    @Query("SELECT occasion, COUNT(*) AS total FROM outfit WHERE userId = :uid GROUP BY occasion")
    fun hitungOutfitPerAcara(uid: String): Flow<List<OutfitPerAcara>>

    @Query("SELECT AVG(rating) FROM outfit WHERE userId = :uid AND rating > 0")
    fun hitungRatingRataRata(uid: String): Flow<Double?>
}

data class OutfitPerAcara(
    val occasion: String,
    val total: Int
)
