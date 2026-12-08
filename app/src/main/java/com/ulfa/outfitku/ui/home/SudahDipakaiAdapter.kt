package com.ulfa.outfitku.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.chip.Chip
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.databinding.ItemSudahDipakaiBinding
import com.ulfa.outfitku.data.local.repository.SudahDipakaiItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/*
    FILE: SudahDipakaiAdapter.kt
    FUNGSI: Menampilkan daftar pakaian yang sudah dipakai dalam 14 hari terakhir.
    Setiap baris: foto + nama + kategori/warna + badge "Nx" (jumlah HARI berbeda)
    + chip tanggal pemakaian (maks 4, sisanya "+N").

    MODEL TAMPILAN (SudahDipakaiItem):
    Ini adalah KONTRAK antara UI dan data. UI TIDAK peduli apakah datanya dari
    WearLog, lastWornAt, atau sumber lain. Yang penting:
    - clothing: data pakaian (nama, kategori, warna, path foto)
    - tanggalPakai: daftar timestamp (tengah hari) per HARI berbeda, urut terbaru.
      Satu hari yang sama hanya muncul SEKALI (sudah di-distinct oleh repository).
    - totalHari: jumlah hari berbeda = tanggalPakai.size (untuk badge "Nx").

    ATURAN CHIP TANGGAL:
    - Hari ini  -> "Hari ini" (teks karamel, disorot)
    - Kemarin   -> "Kemarin"
    - Sisanya   -> "Sab 5 Des" (EEE d MMM)
    - Maksimal 4 chip tampil, sisanya jadi chip "+N" (misal "+2").

    CATATAN:
    - ListAdapter + DiffUtil -> scroll mulus, tidak flicker (konsisten dgn KoleksiAdapter).
    - Chip dibuat dinamis karena jumlahnya berubah-ubah per baris.
    - 0 gambar baru.
*/

// ===== MODEL TAMPILAN (didefinisikan di sini agar UI self-contained) =====


class SudahDipakaiAdapter(
    // Callback saat baris diketuk -> buka Detail Pakaian
    private val onKlikItem: (Clothing) -> Unit
) : ListAdapter<SudahDipakaiItem, SudahDipakaiAdapter.ViewHolder>(Selisih) {

    // ===== PERBANDINGAN DATA (DiffUtil) =====
    private object Selisih : DiffUtil.ItemCallback<SudahDipakaiItem>() {
        override fun areItemsTheSame(
            lama: SudahDipakaiItem,
            baru: SudahDipakaiItem
        ): Boolean = lama.clothing.id == baru.clothing.id

        override fun areContentsTheSame(
            lama: SudahDipakaiItem,
            baru: SudahDipakaiItem
        ): Boolean = lama == baru
    }

    // Formatter dibuat sekali (hemat performa)
    private val formatHari = SimpleDateFormat("EEE d MMM", Locale("id", "ID"))

    inner class ViewHolder(
        private val b: ItemSudahDipakaiBinding
    ) : RecyclerView.ViewHolder(b.root) {

        fun bind(item: SudahDipakaiItem) {
            val ctx = b.root.context
            val p = item.clothing

            // 1. Foto
            b.ivFoto.load(File(p.photoPath)) {
                crossfade(true)
                placeholder(R.drawable.bg_hanger)
                error(R.drawable.bg_hanger)
            }

            // 2. Nama
            b.tvNama.text = p.name

            // 3. Sub: kategori · warna
            b.tvSub.text = "${ColorUtilsKategori.displayName(p.category)} · ${p.colorName}"

            // 4. Badge jumlah hari berbeda
            b.tvBadgeHari.text = "${item.totalHari}x"

            // 5. Chip tanggal (dinamis)
            b.chipGroupTanggal.removeAllViews()
            val batas = 4
            val tampil = item.tanggalPakai.take(batas)
            val sisa = item.tanggalPakai.size - tampil.size

            tampil.forEach { ts ->
                val chip = Chip(ctx).apply {
                    text = labelTanggal(ts)
                    isClickable = false
                    isCheckable = false
                    setEnsureMinTouchTargetSize(false)
                    // "Hari ini" disorot karamel, sisanya netral
                    if (adalahHariIni(ts)) {
                        setTextColor(ContextCompat.getColor(ctx, R.color.brown_primary))
                    } else {
                        setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    }
                }
                b.chipGroupTanggal.addView(chip)
            }

            // Chip "+N" bila lebih dari batas
            if (sisa > 0) {
                val chipPlus = Chip(ctx).apply {
                    text = "+$sisa"
                    isClickable = false
                    isCheckable = false
                    setEnsureMinTouchTargetSize(false)
                    setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                }
                b.chipGroupTanggal.addView(chipPlus)
            }

            // 6. Klik baris -> buka Detail Pakaian
            b.root.setOnClickListener { onKlikItem(p) }
        }
    }

    /*
        LABEL TANGGAL:
        Hari ini -> "Hari ini", kemarin -> "Kemarin", sisanya -> "Sab 5 Des".
    */
    private fun labelTanggal(ts: Long): String {
        val hariIni = awalHari(Calendar.getInstance())
        val target = awalHari(Calendar.getInstance().apply { timeInMillis = ts })
        val selisihHari = ((hariIni - target) / 86_400_000L).toInt()
        return when (selisihHari) {
            0 -> "Hari ini"
            1 -> "Kemarin"
            else -> formatHari.format(ts)
        }
    }

    /*
        ADALAH HARI INI:
        Cek apakah timestamp jatuh di hari yang sama dengan sekarang.
    */
    private fun adalahHariIni(ts: Long): Boolean {
        val c1 = awalHari(Calendar.getInstance())
        val c2 = awalHari(Calendar.getInstance().apply { timeInMillis = ts })
        return c1 == c2
    }

    /*
        AWAL HARI:
        Normalisasi Calendar ke 00:00:00.000 agar perbandingan tanggal akurat.
    */
    private fun awalHari(cal: Calendar): Long {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSudahDipakaiBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}

/*
    HELPER KATEGORI:
    Mengubah kode kategori (TOP/BOTTOM/...) jadi nama Indonesia.
    Diletakkan di sini agar adapter tidak bergantung ke file lain.
*/
private object ColorUtilsKategori {
    fun displayName(kode: String): String = when (kode) {
        "TOP" -> "Atasan"
        "BOTTOM" -> "Bawahan"
        "OUTERWEAR" -> "Outer"
        "DRESS" -> "Dress"
        "SHOES" -> "Sepatu"
        "ACCESSORY" -> "Aksesoris"
        else -> kode
    }
}