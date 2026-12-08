package com.ulfa.outfitku.data.local.repository

import com.ulfa.outfitku.data.local.AppDatabase
import com.ulfa.outfitku.data.local.ClothingDao
import com.ulfa.outfitku.data.local.WearLogDao
import com.ulfa.outfitku.data.local.entity.CategoryCount
import com.ulfa.outfitku.data.local.entity.Clothing
import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/*
    FILE: ClothingRepository.kt
    FUNGSI: Mengelola operasi baca/tulis pakaian dan riwayat pemakaian (WearLog).

    PERBAIKAN DARI VERSI SEBELUM:
    - SudahDipakaiItem dipindahkan ke sini (dari UI layer) agar repository
      tidak bergantung ke kelas UI. Adapter sekarang import dari sini.
    - Fungsi pakaianDipakai14Hari() diperbaiki: lambda sortedByDescending
      sekarang eksplisit tipe-nya.
*/

/*
    MODEL TAMPILAN: Sudah Dipakai (14 hari terakhir).
    Didefinisikan di repository layer karena ini adalah hasil query data,
    bukan murni UI concern. Adapter di UI layer import dari sini.
*/
data class SudahDipakaiItem(
    val clothing: Clothing,
    val tanggalPakai: List<Long>,
    val totalHari: Int
)

class ClothingRepository private constructor(
    private val db: AppDatabase,
    private val dao: ClothingDao,
    private val wearLogDao: WearLogDao
) {

    fun ambilSemua(
        userId: String,
        pencarian: String = "",
        kategori: String? = null,
        warna: String? = null
    ): Flow<List<Clothing>> {
        return dao.ambilSemua(userId, pencarian, kategori, warna)
    }

    fun ambilPalingSeringDipakai(userId: String): Flow<List<Clothing>> {
        return dao.ambilPalingSeringDipakai(userId)
    }

    fun ambilPakaianMenganggur(userId: String): Flow<List<Clothing>> {
        val batasWaktu = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
        return dao.ambilPakaianMenganggur(userId, batasWaktu)
    }

    fun hitungPerKategori(userId: String): Flow<List<CategoryCount>> {
        return dao.hitungPerKategori(userId)
    }

    fun hitungTotal(userId: String): Flow<Int> {
        return dao.hitungTotal(userId)
    }

    fun ambilSatu(id: Long, userId: String): Flow<Clothing?> {
        return dao.ambilSatu(id, userId)
    }

    fun ambilPakaianByTanggal(userId: String, start: Long, end: Long): Flow<List<Clothing>> {
        return dao.ambilPakaianByTanggal(userId, start, end)
    }

    fun observeTanggalAktifBulan(userId: String, monthPrefix: String): Flow<List<String>> {
        return wearLogDao.observeDateKeysInMonth(userId, monthPrefix)
    }

    fun observePakaianByDateKey(userId: String, dateKey: String): Flow<List<Clothing>> {
        return wearLogDao.observeClothesByDateKey(userId, dateKey)
    }

    fun hitungHariAktifBulan(userId: String, monthPrefix: String): Flow<Int> {
        return wearLogDao.countActiveDaysInMonth(userId, monthPrefix)
    }

    suspend fun tambahPakaian(pakaian: Clothing): Long {
        return dao.tambahPakaian(pakaian)
    }

    suspend fun editPakaian(pakaian: Clothing) {
        dao.editPakaian(pakaian)
    }

    suspend fun hapusPakaian(pakaian: Clothing) {
        dao.hapusPakaian(pakaian)
    }

    suspend fun catatPemakaian(
        id: Long,
        userId: String,
        timestampHari: Long = System.currentTimeMillis(),
        outfitId: Long? = null
    ) {
        catatPemakaianBanyak(listOf(id), userId, timestampHari, outfitId)
    }

    suspend fun catatPemakaianBanyak(
        clothingIds: List<Long>,
        userId: String,
        timestampHari: Long = System.currentTimeMillis(),
        outfitId: Long? = null
    ) {
        if (clothingIds.isEmpty()) return
        val dateKey = formatDateKey(timestampHari)
        db.catatPemakaianTransaksi(userId, clothingIds, outfitId, timestampHari, dateKey)
    }

    suspend fun ubahFavorit(id: Long, userId: String, statusFavorit: Boolean) {
        dao.ubahFavorit(id, userId, statusFavorit)
    }

    fun hapusFileFoto(pathFoto: String) {
        val file = File(pathFoto)
        if (file.exists()) {
            file.delete()
        }
    }

    /*
        BARU: Ambil daftar pakaian yang dipakai dalam 14 hari terakhir.
        Return: Flow<List<SudahDipakaiItem>> untuk UI Beranda.

        Logika:
        1. Hitung rentang dateKey (14 hari terakhir, termasuk hari ini).
        2. Query WearLog untuk dapat semua baris pemakaian dalam rentang.
        3. Group per clothingId, distinct dateKey, urut terbaru.
        4. Ambil data Clothing untuk setiap clothingId.
        5. Buat SudahDipakaiItem (max 5 pakaian teratas).
    */
    fun pakaianDipakai14Hari(userId: String): Flow<List<SudahDipakaiItem>> {
        return flow {
            // Hitung rentang 14 hari
            val calendar = Calendar.getInstance()
            val endKey = formatDateKey(calendar.timeInMillis)
            calendar.add(Calendar.DAY_OF_MONTH, -13) // 14 hari termasuk hari ini
            val startKey = formatDateKey(calendar.timeInMillis)

            // Query WearLog
            wearLogDao.observeWearRowsInRange(userId, startKey, endKey)
                .collect { rows ->
                    if (rows.isEmpty()) {
                        emit(emptyList<SudahDipakaiItem>())
                        return@collect
                    }

                    // Group per clothingId
                    val grouped = rows.groupBy { it.clothingId }
                        .map { (clothingId, rowList) ->
                            // Distinct dateKey, urut terbaru
                            val tanggalUnik = rowList
                                .map { it.dateKey }
                                .distinct()
                                .sortedDescending()
                            clothingId to tanggalUnik
                        }

                    // Ambil data Clothing untuk setiap clothingId
                    val semuaPakaian = dao.ambilSemuaSekali(userId)
                    val pakaianMap = semuaPakaian.associateBy { it.id }

                    // Buat SudahDipakaiItem (max 5)
                    val hasil: List<SudahDipakaiItem> = grouped
                        .mapNotNull { (clothingId, tanggalList) ->
                            val pakaian = pakaianMap[clothingId]
                            if (pakaian != null) {
                                SudahDipakaiItem(
                                    clothing = pakaian,
                                    tanggalPakai = tanggalList.map { dateKey ->
                                        // Konversi dateKey ke timestamp (tengah hari)
                                        val parts = dateKey.split("-")
                                        val cal = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, parts[0].toInt())
                                            set(Calendar.MONTH, parts[1].toInt() - 1)
                                            set(Calendar.DAY_OF_MONTH, parts[2].toInt())
                                            set(Calendar.HOUR_OF_DAY, 12)
                                        }
                                        cal.timeInMillis
                                    },
                                    totalHari = tanggalList.size
                                )
                            } else null
                        }
                        .sortedByDescending { item: SudahDipakaiItem -> item.totalHari }
                        .take(5)

                    emit(hasil)
                }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ClothingRepository? = null

        fun formatDateKey(timestamp: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Date(timestamp))
        }

        fun formatMonthPrefix(year: Int, monthZeroBased: Int): String {
            return String.format(Locale.US, "%04d-%02d-", year, monthZeroBased + 1)
        }

        fun dapatkan(context: Context): ClothingRepository {
            return INSTANCE ?: synchronized(this) {
                val database = AppDatabase.dapatkan(context)
                val repository = ClothingRepository(
                    database,
                    database.clothingDao(),
                    database.wearLogDao()
                )
                INSTANCE = repository
                repository
            }
        }
    }
}