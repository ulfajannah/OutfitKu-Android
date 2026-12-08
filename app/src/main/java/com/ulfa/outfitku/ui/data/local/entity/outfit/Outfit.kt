package com.ulfa.outfitku.data.local.entity.outfit

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.ulfa.outfitku.data.local.entity.Clothing

/*
    FILE: Outfit.kt
    FUNGSI: Menyimpan 3 class yang berhubungan dengan fitur "Simpan Look":

    1. Outfit (entity utama):
       - 1 look = 1 kombinasi pakaian untuk 1 acara tertentu.
       - Contoh: "Look Kampus Senin" = {Kemeja Putih, Celana Navy, Sepatu Sneakers}.
       - Atribut: id, userId, nama (opsional), acara, alasan (dari generator),
         tanggal dibuat, rating (1-5 bintang, default 0).

    2. OutfitItem (tabel penghubung many-to-many):
       - Menghubungkan 1 Outfit dengan banyak Clothing.
       - Primary key gabungan: (outfitId, clothingId) -> 1 pakaian hanya
         boleh muncul 1x di 1 outfit (tidak boleh duplikat).
       - Foreign key ke Outfit dan Clothing dengan CASCADE delete:
         jika outfit dihapus, semua item-nya ikut terhapus otomatis.

    3. OutfitWithClothes (bukan entity, hanya hasil query):
       - Digunakan di DAO untuk mengambil 1 outfit BESERTA daftar pakaian di dalamnya.
       - @Relation otomatis melakukan JOIN antara Outfit dan Clothing via OutfitItem.

    KENAPA MANY-TO-MANY?
    Karena 1 outfit bisa punya banyak pakaian, dan 1 pakaian bisa muncul
    di banyak outfit berbeda. Tabel penghubung (OutfitItem) adalah cara
    standar di database relasional untuk menangani ini.

    ERD SEDERHANA:
    Outfit 1---* OutfitItem *---1 Clothing
    (1 outfit punya banyak item, 1 item merujuk ke 1 pakaian)
*/

// ===== 1. ENTITY OUTFIT (tabel utama) =====
@Entity(
    tableName = "outfit",
    indices = [Index("userId"), Index("createdAt")]
)
data class Outfit(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val userId: String,
    val name: String = "",          // Nama look (opsional, bisa kosong)
    val occasion: String,           // Acara: Kasual, Kerja, Kencan, Formal
    val reason: String = "",        // Alasan dari generator (dinamis)
    val rating: Int = 0,            // Rating 0-5 (0 = belum dinilai)
    val note: String = "",          // Catatan user (opsional)
    val createdAt: Long = System.currentTimeMillis()
)

// ===== 2. ENTITY OUTFIT ITEM (tabel penghubung) =====
@Entity(
    tableName = "outfit_item",
    primaryKeys = ["outfitId", "clothingId"],
    foreignKeys = [
        ForeignKey(
            entity = Outfit::class,
            parentColumns = ["id"],
            childColumns = ["outfitId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Clothing::class,
            parentColumns = ["id"],
            childColumns = ["clothingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("outfitId"), Index("clothingId")]
)
data class OutfitItem(
    val outfitId: Long,
    val clothingId: Long
)

// ===== 3. DATA CLASS HASIL QUERY (bukan entity) =====
/*
    OutfitWithClothes:
    - Bukan tabel di database, hanya struktur data untuk hasil query.
    - @Relation otomatis mengambil daftar Clothing yang terhubung
      ke Outfit ini via tabel OutfitItem.
    - Digunakan di DAO saat kita ingin "ambil outfit ini + semua pakaiannya".
*/
data class OutfitWithClothes(
    @androidx.room.Embedded val outfit: Outfit,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = androidx.room.Junction(
            value = OutfitItem::class,
            parentColumn = "outfitId",
            entityColumn = "clothingId"
        )
    )
    val clothes: List<Clothing>
)