package com.ulfa.outfitku.domain

import android.graphics.Bitmap
import android.graphics.Color
import androidx.palette.graphics.Palette
import com.ulfa.outfitku.R

/*
    FILE: ColorUtils.kt (REVISI - perbanyak warna + akurasi deteksi)
    FUNGSI: Utilitas warna untuk deteksi dominan, nama warna, harmoni, dan
    tampilan kategori.

    PERBAIKAN DARI VERSI LAMA:
    1. named map diperbanyak (~34 warna) -> nama hasil deteksi lebih akurat,
       tidak lagi "tidak mengenali" warna yang sebenarnya ada.
    2. dominant() tidak asal ambil tengah, tapi memilih SWATCH PALING BERWARNA
       (saturasi tinggi). Ini mencegah background putih/abu foto mendominasi,
       yang dulu bikin warna terbaca salah.
    3. nameOf() membandingkan jarak RGB ke semua anchor -> makin banyak anchor,
       makin kecil error. Nama yang tampil = warna yang tersimpan (konsisten).
    4. TAMBAHAN: dominantTanpaBackground() untuk mendeteksi warna kain dengan
       mengabaikan warna background (putih/ramai) pada foto.
*/
object ColorUtils {

    // ===== 1. DAFTAR WARNA NAMED (diperbanyak) =====
    private val named = mapOf(
        "Hitam" to 0x1A1A1A, "Putih" to 0xF5F5F5, "Abu-abu" to 0x888888,
        "Abu Gelap" to 0x444444, "Silver" to 0xC0C0C0,
        "Krem" to 0xE8DCC4, "Ivory" to 0xFFFFF0, "Beige" to 0xD8C4A0,
        "Cokelat" to 0x6B4A2F, "Cokelat Muda" to 0xA0785A, "Tan" to 0xC8A165,
        "Khaki" to 0xBDB76B, "Navy" to 0x1F2A44, "Biru" to 0x2F6FDE,
        "Biru Muda" to 0x7FB3E8, "Biru Langit" to 0x87CEEB, "Cyan" to 0x00BCD4,
        "Turquoise" to 0x40E0D0, "Teal" to 0x008080, "Hijau" to 0x2E8B57,
        "Hijau Muda" to 0x90EE90, "Olive" to 0x808000, "Sage" to 0x9CAF88,
        "Kuning" to 0xF1C40F, "Mustard" to 0xD4A017, "Oranye" to 0xE67E22,
        "Coral" to 0xFF7F50, "Peach" to 0xFFCBA4, "Merah" to 0xC0392B,
        "Maroon" to 0x800000, "Burgundy" to 0x800020, "Pink" to 0xE98BAE,
        "Rose" to 0xFF007F, "Magenta" to 0xFF00FF, "Ungu" to 0x7D4FA8,
        "Lavender" to 0xE6E6FA, "Mauve" to 0xC089C0, "Indigo" to 0x4B0082,
        "Emas" to 0xD4AF37, "Perak" to 0xC0C0C0
    )

    // ===== 2. DETEKSI WARNA DOMINAN (lebih akurat) =====
    /*
        Strategi: crop 50% tengah (buang tepi), lalu ambil beberapa swatch.
        Pilih swatch dengan SATURASI tertinggi (paling "berwarna") agar
        background putih/abu tidak menang. Kalau semua pucat, pakai tengah.
    */
    fun dominant(src: Bitmap): Int {
        val w = src.width; val h = src.height
        val crop = Bitmap.createBitmap(src, w / 4, h / 4, w / 2, h / 2)
        val palette = Palette.from(crop).maximumColorCount(24).generate()

        // Kumpulkan kandidat swatch
        val kandidat = listOfNotNull(
            palette.vibrantSwatch, palette.lightVibrantSwatch,
            palette.darkVibrantSwatch, palette.mutedSwatch,
            palette.lightMutedSwatch, palette.darkMutedSwatch,
            palette.dominantSwatch
        )

        // Pilih yang paling berwarna (saturasi tinggi), kecuali terlalu gelap/terang
        val terbaik = kandidat
            .filter { sw ->
                val hsv = FloatArray(3)
                Color.colorToHSV(sw.rgb, hsv)
                hsv[2] > 0.12f && hsv[2] < 0.97f // buang hitam pekat & putih pekat
            }
            .maxByOrNull { sw ->
                val hsv = FloatArray(3)
                Color.colorToHSV(sw.rgb, hsv)
                hsv[1] // saturasi
            }

        return terbaik?.rgb
            ?: palette.getDominantColor(0xFF888888.toInt())
    }

    // ===== 2B. DETEKSI WARNA DOMINAN TANPA BACKGROUND (BARU) =====
    /*
        DETEKSI WARNA DOMINAN TANPA BACKGROUND:
        1. Ambil piksel dari 4 tepi foto (atas, bawah, kiri, kanan).
        2. Hitung rata-rata warna tepi = "warna background".
        3. Saat sampling warna dominan, abaikan piksel yang mirip dengan background.
        4. Hasil: warna kain lebih akurat, tidak terpengaruh background foto.
    */
    fun dominantTanpaBackground(src: Bitmap): Int {
        val w = src.width
        val h = src.height

        // 1. Sampling tepi (10% dari setiap sisi)
        val tepiLebar = (w * 0.1).toInt().coerceAtLeast(1)
        val tepiTinggi = (h * 0.1).toInt().coerceAtLeast(1)

        var rTotal = 0.0
        var gTotal = 0.0
        var bTotal = 0.0
        var count = 0

        // Tepi atas
        for (x in 0 until w step 2) {
            for (y in 0 until tepiTinggi step 2) {
                val pixel = src.getPixel(x, y)
                rTotal += Color.red(pixel)
                gTotal += Color.green(pixel)
                bTotal += Color.blue(pixel)
                count++
            }
        }
        // Tepi bawah
        for (x in 0 until w step 2) {
            for (y in (h - tepiTinggi) until h step 2) {
                val pixel = src.getPixel(x, y)
                rTotal += Color.red(pixel)
                gTotal += Color.green(pixel)
                bTotal += Color.blue(pixel)
                count++
            }
        }
        // Tepi kiri
        for (y in tepiTinggi until (h - tepiTinggi) step 2) {
            for (x in 0 until tepiLebar step 2) {
                val pixel = src.getPixel(x, y)
                rTotal += Color.red(pixel)
                gTotal += Color.green(pixel)
                bTotal += Color.blue(pixel)
                count++
            }
        }
        // Tepi kanan
        for (y in tepiTinggi until (h - tepiTinggi) step 2) {
            for (x in (w - tepiLebar) until w step 2) {
                val pixel = src.getPixel(x, y)
                rTotal += Color.red(pixel)
                gTotal += Color.green(pixel)
                bTotal += Color.blue(pixel)
                count++
            }
        }

        val rBg = (rTotal / count).toInt()
        val gBg = (gTotal / count).toInt()
        val bBg = (bTotal / count).toInt()
        val warnaBackground = Color.rgb(rBg, gBg, bBg)

        // 2. Sampling area tengah, abaikan piksel yang mirip background
        val crop = Bitmap.createBitmap(src, w / 4, h / 4, w / 2, h / 2)
        val palette = Palette.from(crop).maximumColorCount(24).generate()

        val kandidat = listOfNotNull(
            palette.vibrantSwatch, palette.lightVibrantSwatch,
            palette.darkVibrantSwatch, palette.mutedSwatch,
            palette.lightMutedSwatch, palette.darkMutedSwatch
        )

        // Filter: abaikan swatch yang mirip background
        val toleransi = 60 // RGB distance
        val terbaik = kandidat.filter { sw ->
            val dr = Color.red(sw.rgb) - rBg
            val dg = Color.green(sw.rgb) - gBg
            val db = Color.blue(sw.rgb) - bBg
            val jarak = Math.sqrt((dr * dr + dg * dg + db * db).toDouble())
            jarak > toleransi // Bukan background
        }.maxByOrNull { sw ->
            val hsv = FloatArray(3)
            Color.colorToHSV(sw.rgb, hsv)
            hsv[1] // Saturasi tertinggi
        }

        crop.recycle()
        return terbaik?.rgb ?: warnaBackground
    }

    // ===== 3. NAMA WARNA TERDEKAT =====
    fun nameOf(color: Int): String = named.minByOrNull { (_, v) ->
        val dr = Color.red(color) - Color.red(v)
        val dg = Color.green(color) - Color.green(v)
        val db = Color.blue(color) - Color.blue(v)
        dr * dr + dg * dg + db * db
    }!!.key

    // ===== 4. HSL HELPER =====
    private fun hsl(color: Int): FloatArray {
        val a = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(color, a)
        return a // [hue 0..360, sat 0..1, light 0..1]
    }

    // ===== 5. NETRAL? =====
    fun isNeutral(color: Int): Boolean {
        val (_, s, l) = hsl(color).toList()
        return s < 0.15f || l < 0.15f || l > 0.9f
    }

    // ===== 6. HARMONI WARNA (untuk Generator) =====
    fun harmony(a: Int, b: Int): Int {
        if (isNeutral(a) || isNeutral(b)) return 3
        val d = kotlin.math.abs(hsl(a)[0] - hsl(b)[0]).let { if (it > 180) 360 - it else it }
        return when {
            d <= 30f -> 3          // analogus
            d >= 150f -> 2         // komplementer
            d in 90f..120f -> 1    // kontras lembut
            else -> -1             // tabrakan
        }
    }

    // ===== 7. NAMA KATEGORI (dipakai Home/MiniPakaianAdapter) =====
    fun categoryDisplayName(kode: String): String = when (kode) {
        "TOP" -> "Atasan"; "BOTTOM" -> "Bawahan"; "OUTERWEAR" -> "Outer"
        "DRESS" -> "Dress"; "SHOES" -> "Sepatu"; "ACCESSORY" -> "Aksesoris"
        else -> kode
    }

    // ===== 8. WARNA TILE KATEGORI (dipakai Home/MiniPakaianAdapter) =====
    fun categoryTileColorRes(kode: String): Int = when (kode) {
        "TOP" -> R.color.tile_top
        "BOTTOM" -> R.color.tile_bottom
        "OUTERWEAR" -> R.color.tile_outer
        "DRESS" -> R.color.tile_dress
        "SHOES" -> R.color.tile_shoes
        "ACCESSORY" -> R.color.tile_accessory
        else -> R.color.tile_top
    }

    // ===== FUNGSI TAMBAHAN (agar file lain tetap jalan) =====

    /*
        parseHexColor:
        Mengubah string hex ("#FF0000") jadi Int warna.
        Dipakai OutfitGenerator & PakaianAdapter.
    */
    fun parseHexColor(hex: String): Int {
        return try {
            android.graphics.Color.parseColor(hex)
        } catch (e: Exception) {
            0xFF888888.toInt() // abu-abu default kalau hex rusak
        }
    }

    /*
        harmonyScore:
        Alias untuk harmony() agar OutfitGenerator tetap jalan.
    */
    fun harmonyScore(a: Int, b: Int): Int = harmony(a, b)

    /*
        isNeutralName:
        Cek apakah NAMA warna (bukan kode) adalah warna netral.
        Dipakai OutfitGenerator saat bikin alasan.
    */
    fun isNeutralName(namaWarna: String): Boolean {
        val netral = setOf("Hitam", "Putih", "Abu-abu", "Abu Gelap", "Silver",
            "Krem", "Ivory", "Beige", "Navy", "Khaki")
        return netral.any { namaWarna.contains(it, ignoreCase = true) }
    }

    /*
        curatedPalette:
        Daftar warna yang dipakai di chip filter Lemari.
        Dipakai LemariFragment untuk mapping chip warna.
    */
    fun curatedPalette(): List<Pair<String, Int>> = listOf(
        "Hitam" to 0x1A1A1A,
        "Putih" to 0xF5F5F5,
        "Abu-abu" to 0x888888,
        "Krem" to 0xE8DCC4,
        "Navy" to 0x1F2A44,
        "Merah" to 0xC0392B,
        "Hijau" to 0x2E8B57,
        "Biru" to 0x2F6FDE,
        "Cokelat" to 0x6B4A2F,
        "Oranye" to 0xE67E22,
        "Kuning" to 0xF1C40F,
        "Ungu" to 0x7D4FA8,
        "Pink" to 0xE98BAE,
        "Tan" to 0xC8A165,
        "Olive" to 0x808000,
        "Teal" to 0x008080
    )
}