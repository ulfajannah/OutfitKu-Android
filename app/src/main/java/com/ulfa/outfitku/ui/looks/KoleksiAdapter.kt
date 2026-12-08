package com.ulfa.outfitku.ui.looks

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import com.ulfa.outfitku.databinding.ItemKoleksiBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
    FILE: KoleksiAdapter.kt (FINAL - handle badge +N)
    FUNGSI: Adapter untuk menampilkan daftar look tersimpan di tab Koleksi.
    
    PERBAIKAN DARI VERSI SEBELUM:
    - Tambah badge "+N" saat pakaian > 3 (misal "+2" untuk 5 pakaian).
    - Nama look tidak lagi berisi skor (akan diperbaiki di BuatFragment).
    - Tanggal diformat sekali (tidak diulang tiap bind).
*/
class KoleksiAdapter(
    private val onKlikItem: (OutfitWithClothes) -> Unit,
    private val onKlikHapus: (OutfitWithClothes) -> Unit
) : ListAdapter<OutfitWithClothes, KoleksiAdapter.ViewHolder>(Selisih) {

    private object Selisih : DiffUtil.ItemCallback<OutfitWithClothes>() {
        override fun areItemsTheSame(lama: OutfitWithClothes, baru: OutfitWithClothes): Boolean {
            return lama.outfit.id == baru.outfit.id
        }

        override fun areContentsTheSame(lama: OutfitWithClothes, baru: OutfitWithClothes): Boolean {
            return lama == baru
        }
    }

    // Formatter dibuat sekali (hemat performa)
    private val dateFormat = SimpleDateFormat("d MMM yyyy", Locale("id", "ID"))

    inner class ViewHolder(
        private val b: ItemKoleksiBinding
    ) : RecyclerView.ViewHolder(b.root) {

        fun bind(look: OutfitWithClothes) {
            // 1. Nama look
            b.tvNamaLook.text = look.outfit.name.ifEmpty { "Look ${look.outfit.occasion}" }

            // 2. Tanggal dibuat
            val tanggal = Date(look.outfit.createdAt)
            b.tvTanggal.text = dateFormat.format(tanggal)

            // 3. Jumlah pakaian
            val jumlah = look.clothes.size
            b.tvJumlahPakaian.text = "$jumlah pakaian"

            // 4. Badge "+N" untuk pakaian > 3
            if (jumlah > 3) {
                b.tvBadgeTambahan.visibility = View.VISIBLE
                b.tvBadgeTambahan.text = "+${jumlah - 3}"
            } else {
                b.tvBadgeTambahan.visibility = View.GONE
            }

            // 5. Kolase foto (maks 3 foto)
            val fotoList = look.clothes.map { File(it.photoPath) }
            when {
                fotoList.isEmpty() -> {
                    b.ivFoto1.setImageResource(R.drawable.bg_hanger)
                    b.ivFoto2.visibility = View.GONE
                    b.ivFoto3.visibility = View.GONE
                }
                fotoList.size == 1 -> {
                    b.ivFoto1.load(fotoList[0]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto2.visibility = View.GONE
                    b.ivFoto3.visibility = View.GONE
                }
                fotoList.size == 2 -> {
                    b.ivFoto1.load(fotoList[0]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto2.load(fotoList[1]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto2.visibility = View.VISIBLE
                    b.ivFoto3.visibility = View.GONE
                }
                else -> {
                    // 3 foto atau lebih -> tampilkan 3 foto + badge "+N"
                    b.ivFoto1.load(fotoList[0]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto2.load(fotoList[1]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto3.load(fotoList[2]) {
                        crossfade(true)
                        placeholder(R.drawable.bg_hanger)
                        error(R.drawable.bg_hanger)
                    }
                    b.ivFoto2.visibility = View.VISIBLE
                    b.ivFoto3.visibility = View.VISIBLE
                }
            }

            // 6. Klik kartu -> buka Detail Look
            b.root.setOnClickListener { onKlikItem(look) }

            // 7. Klik ikon hapus -> hapus look
            b.ivHapus.setOnClickListener { onKlikHapus(look) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemKoleksiBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}