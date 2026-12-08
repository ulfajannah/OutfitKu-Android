package com.ulfa.outfitku.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
    FILE: WearLog.kt
    FUNGSI: Mencatat riwayat pemakaian pakaian/outfit berdasarkan tanggal (dateKey: yyyy-MM-dd).
    Memungkinkan kalender menampilkan seluruh riwayat pakaian di tanggal mana pun
    (termasuk mencatat untuk hari ini maupun tanggal lampau).
*/
@Entity(
    tableName = "wear_log",
    foreignKeys = [
        ForeignKey(
            entity = Clothing::class,
            parentColumns = ["id"],
            childColumns = ["clothingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["dateKey"]),
        Index(value = ["clothingId"])
    ]
)
data class WearLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val userId: String,
    val clothingId: Long,
    val outfitId: Long? = null,
    val dateKey: String,   // Format: "yyyy-MM-dd", misal "2026-12-05"
    val wornAt: Long
)
