package com.ulfa.outfitku.ui.buat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.ulfa.outfitku.R
import java.io.File

/*
    FILE: KombinasiAdapter.kt
    FUNGSI: Adapter untuk menampilkan daftar kombinasi outfit di RecyclerView.
    Setiap item menampilkan foto, persentase, kategori, nama item, alasan,
    dan tombol "Pakai" + "Simpan".
*/
class KombinasiAdapter(
    private val onKlikPakai: (Kombinasi) -> Unit,
    private val onKlikSimpan: (Kombinasi) -> Unit
) : RecyclerView.Adapter<KombinasiAdapter.ViewHolder>() {

    private var data: List<Kombinasi> = emptyList()

    fun submitList(list: List<Kombinasi>) {
        data = list
        notifyDataSetChanged()
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivItem1: ImageView = view.findViewById(R.id.iv_item1)
        val ivItem2: ImageView = view.findViewById(R.id.iv_item2)
        val ivItem3: ImageView = view.findViewById(R.id.iv_item3)
        val ivItem4: ImageView = view.findViewById(R.id.iv_item4)
        val tvPersen: TextView = view.findViewById(R.id.tv_persen)
        val tvKategori: TextView = view.findViewById(R.id.tv_kategori)
        val tvNamaItem: TextView = view.findViewById(R.id.tv_nama_item)
        val tvAlasan: TextView = view.findViewById(R.id.tv_alasan)
        val btnPakai: MaterialButton = view.findViewById(R.id.btn_pakai)
        val btnSimpan: MaterialButton = view.findViewById(R.id.btn_simpan)
        val cardPersen: MaterialCardView = view.findViewById(R.id.card_persen)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_kombinasi, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val kombinasi = data[position]
        val items = kombinasi.items

        // Foto item (maks 4)
        holder.ivItem1.load(File(items[0].photoPath)) {
            placeholder(R.drawable.bg_hanger)
            error(R.drawable.bg_hanger)
            crossfade(true)
        }
        if (items.size > 1) {
            holder.ivItem2.load(File(items[1].photoPath)) {
                placeholder(R.drawable.bg_hanger)
                error(R.drawable.bg_hanger)
                crossfade(true)
            }
            holder.ivItem2.visibility = View.VISIBLE
        } else {
            holder.ivItem2.visibility = View.GONE
        }
        if (items.size > 2) {
            holder.ivItem3.load(File(items[2].photoPath)) {
                placeholder(R.drawable.bg_hanger)
                error(R.drawable.bg_hanger)
                crossfade(true)
            }
            holder.ivItem3.visibility = View.VISIBLE
        } else {
            holder.ivItem3.visibility = View.GONE
        }
        if (items.size > 3) {
            holder.ivItem4.load(File(items[3].photoPath)) {
                placeholder(R.drawable.bg_hanger)
                error(R.drawable.bg_hanger)
                crossfade(true)
            }
            holder.ivItem4.visibility = View.VISIBLE
        } else {
            holder.ivItem4.visibility = View.GONE
        }

        // Persentase dan kategori
        holder.tvPersen.text = "${kombinasi.skor}%"
        holder.tvKategori.text = kombinasi.kategori
        holder.cardPersen.setCardBackgroundColor(kombinasi.warnaBadge)

        // Nama item
        val namaItem = items.joinToString(" + ") { it.name }
        holder.tvNamaItem.text = namaItem

        // Alasan
        holder.tvAlasan.text = kombinasi.alasan

        // Tombol
        holder.btnPakai.setOnClickListener { onKlikPakai(kombinasi) }
        holder.btnSimpan.setOnClickListener { onKlikSimpan(kombinasi) }
    }

    override fun getItemCount() = data.size
}