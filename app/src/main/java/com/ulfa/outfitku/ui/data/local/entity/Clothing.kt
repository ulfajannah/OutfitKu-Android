package com.ulfa.outfitku.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
    FILE: Clothing.kt
    FUNGSI: Entity Room untuk data pakaian (tabel "clothing").
    Setiap baris merepresentasikan 1 pakaian milik 1 user.
*/
@Entity(
    tableName = "clothing",
    indices = [Index(value = ["userId"])]
)
data class Clothing(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val userId: String,
    val name: String,
    val category: String,        // TOP, BOTTOM, OUTERWEAR, DRESS, SHOES, ACCESSORY
    val colorHex: String,        // Kode warna HEX (deteksi otomatis atau pilihan manual)
    val colorName: String,       // Nama warna dalam bahasa Indonesia
    val fabric: String? = null,  // Bahan pakaian (Katun, Denim, Linen, dll.)
    val occasions: String = "",  // CSV acara yang cocok (mis. "Kasual,Kampus,Kerja")
    val photoPath: String,       // Path absolut file foto di internal storage

    val wearCount: Int = 0,
    val lastWornAt: Long? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val notes: String = ""       // Catatan opsional dari pengguna
)

/*
    Data class hasil query agregasi jumlah pakaian per kategori.
*/
data class CategoryCount(
    val category: String,
    val total: Int
)
