package com.ulfa.outfitku.data.local.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.ulfa.outfitku.domain.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/*
    FILE: ImageUtils.kt (REVISI - perbaiki deteksi warna)
    FUNGSI: Mengompres foto pakaian, mengoreksi orientasi EXIF,
    menyimpan aman di internal storage, dan mendeteksi warna dominan.

    PERBAIKAN DARI VERSI SEBELUM:
    1. deteksiWarnaDominan() sekarang pakai ColorUtils.dominant() + nameOf()
       yang lebih akurat (34 warna, pilih swatch paling berwarna).
    2. Fungsi cocokkanNamaWarna() yang lama dihapus karena redundan.
    3. curatedPalette dipanggil sebagai FUNGSI (pakai ()) bukan properti.
*/
object ImageUtils {

    private const val LEBAR_MAKS = 900
    private const val KUALITAS_JPEG = 84
    private const val NAMA_FOLDER = "pakaian"

    /*
        buatUriKameraSementara:
        Membuat URI sementara untuk foto kamera via FileProvider.
    */
    fun buatUriKameraSementara(context: Context): Pair<Uri, File> {
        val tempFile = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return Pair(uri, tempFile)
    }

    /*
        simpanFoto:
        Kompres + rotasi EXIF + simpan ke filesDir/pakaian/.
        Return: path absolut file yang tersimpan.
    */
    suspend fun simpanFoto(
        context: Context,
        uri: Uri,
        userId: String = ""
    ): String = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver

        // 1. Baca ukuran asli untuk hitung sampleSize
        val opsiUkuran = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opsiUkuran)
        }

        var sampleSize = 1
        while (opsiUkuran.outWidth / (sampleSize * 2) >= LEBAR_MAKS) {
            sampleSize *= 2
        }

        // 2. Decode dengan sampleSize
        val opsiLoad = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val bitmapMentah = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opsiLoad)
        } ?: throw IOException("Gagal membaca gambar dari galeri atau kamera")

        // 3. Koreksi rotasi EXIF
        val derajatRotasi = contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        val bitmapFinal = if (derajatRotasi != 0f) {
            val matriks = Matrix().apply { postRotate(derajatRotasi) }
            Bitmap.createBitmap(
                bitmapMentah, 0, 0,
                bitmapMentah.width, bitmapMentah.height,
                matriks, true
            )
        } else {
            bitmapMentah
        }

        // 4. Simpan ke folder internal
        val folder = File(context.filesDir, NAMA_FOLDER)
        if (!folder.exists()) {
            folder.mkdirs()
        }

        val prefix = if (userId.isNotBlank()) "${userId.take(6)}_" else ""
        val fileTujuan = File(folder, "$prefix${UUID.randomUUID()}.jpg")

        FileOutputStream(fileTujuan).use { outputStream ->
            bitmapFinal.compress(Bitmap.CompressFormat.JPEG, KUALITAS_JPEG, outputStream)
        }

        // 5. Hemat memori
        if (bitmapFinal != bitmapMentah) {
            bitmapMentah.recycle()
        }
        bitmapFinal.recycle()

        fileTujuan.absolutePath
    }

    /*
        deteksiWarnaDominan:
        Pakai ColorUtils.dominant() + nameOf() untuk hasil akurat.
        Return: Pair(warnaInt, namaWarna).
    */
    fun deteksiWarnaDominan(bitmap: Bitmap): Pair<Int, String> {
        val warnaInt = ColorUtils.dominantTanpaBackground(bitmap)
        val namaWarna = ColorUtils.nameOf(warnaInt)
        return Pair(warnaInt, namaWarna)
    }
}