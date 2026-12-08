package com.ulfa.outfitku.ui.buat

import com.ulfa.outfitku.data.local.entity.Clothing

/*
    FILE: Kombinasi.kt
    FUNGSI: Data class untuk 1 kombinasi outfit.
    Menyimpan daftar pakaian + skor kecocokan + alasan.
*/
data class Kombinasi(
    val items: List<Clothing>,
    val skor: Int,
    val alasan: String
) {
    // Kategori berdasarkan skor
    val kategori: String
        get() = when {
            skor >= 80 -> "Sangat Cocok"
            skor >= 60 -> "Cocok"
            skor >= 40 -> "Cukup"
            else -> "Kurang Cocok"
        }

    // Warna badge berdasarkan kategori
    val warnaBadge: Int
        get() = when {
            skor >= 80 -> 0xFF4D6B3C.toInt() // hijau
            skor >= 60 -> 0xFFB5651D.toInt() // terakota
            skor >= 40 -> 0xFF888888.toInt() // abu-abu
            else -> 0xFFB3261E.toInt()       // merah
        }
}