package com.ulfa.outfitku.data.local.repository

import android.content.Context
import com.ulfa.outfitku.data.local.AppDatabase
import com.ulfa.outfitku.data.local.entity.outfit.Outfit
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import com.ulfa.outfitku.data.local.outfit.OutfitDao
import com.ulfa.outfitku.data.local.outfit.OutfitPerAcara
import kotlinx.coroutines.flow.Flow

/*
    FILE: OutfitRepository.kt
    FUNGSI: Mengelola operasi database terkait Look/Outfit tersimpan.
*/
class OutfitRepository private constructor(
    private val dao: OutfitDao
) {

    suspend fun simpanOutfitDenganItem(outfit: Outfit, itemIds: List<Long>): Long {
        return dao.simpanOutfitDenganItem(outfit, itemIds)
    }

    fun observeSemuaOutfit(userId: String): Flow<List<Outfit>> {
        return dao.observeSemuaOutfit(userId)
    }

    fun observeOutfitDenganPakaian(outfitId: Long, userId: String): Flow<OutfitWithClothes?> {
        return dao.observeOutfitDenganPakaian(outfitId, userId)
    }

    fun observeSemuaOutfitDenganPakaian(userId: String): Flow<List<OutfitWithClothes>> {
        return dao.observeSemuaOutfitDenganPakaian(userId)
    }

    fun observeOutfitByTanggal(userId: String, start: Long, end: Long): Flow<List<OutfitWithClothes>> {
        return dao.observeOutfitByTanggal(userId, start, end)
    }

    fun observeOutfitFavorit(userId: String): Flow<List<OutfitWithClothes>> {
        return dao.observeOutfitFavorit(userId)
    }

    suspend fun updateOutfit(outfit: Outfit) {
        dao.updateOutfit(outfit)
    }

    suspend fun updateRating(outfitId: Long, userId: String, rating: Int) {
        dao.updateRating(outfitId, userId, rating)
    }

    suspend fun updateNamaDanCatatan(outfitId: Long, userId: String, name: String, note: String) {
        dao.updateNamaDanCatatan(outfitId, userId, name, note)
    }

    suspend fun deleteOutfit(outfitId: Long, userId: String) {
        dao.deleteOutfit(outfitId, userId)
    }

    suspend fun hitungOutfitUntukPakaian(clothingId: Long, userId: String): Int {
        return dao.hitungOutfitUntukPakaian(clothingId, userId)
    }

    fun hitungTotalOutfit(userId: String): Flow<Int> {
        return dao.hitungTotalOutfit(userId)
    }

    fun hitungOutfitPerAcara(userId: String): Flow<List<OutfitPerAcara>> {
        return dao.hitungOutfitPerAcara(userId)
    }

    fun hitungRatingRataRata(userId: String): Flow<Double?> {
        return dao.hitungRatingRataRata(userId)
    }

    companion object {
        @Volatile
        private var INSTANCE: OutfitRepository? = null

        fun dapatkan(context: Context): OutfitRepository {
            return INSTANCE ?: synchronized(this) {
                val database = AppDatabase.dapatkan(context)
                val repository = OutfitRepository(database.outfitDao())
                INSTANCE = repository
                repository
            }
        }
    }
}
