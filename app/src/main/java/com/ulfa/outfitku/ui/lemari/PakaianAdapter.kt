package com.ulfa.outfitku.ui.lemari

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.databinding.ItemPakaianBinding
import com.ulfa.outfitku.domain.ColorUtils
import java.io.File

/*
    FILE: PakaianAdapter.kt
    FUNGSI: Menampilkan katalog pakaian dalam grid dengan ubin pastel per kategori,
    indikator warna, lencana frekuensi pakai, dan tombol favorit.
*/
class PakaianAdapter(
    private val onKlikItem: (Clothing) -> Unit,
    private val onKlikFavorit: (Clothing) -> Unit
) : ListAdapter<Clothing, PakaianAdapter.ViewHolder>(Selisih) {

    private object Selisih : DiffUtil.ItemCallback<Clothing>() {
        override fun areItemsTheSame(lama: Clothing, baru: Clothing): Boolean = lama.id == baru.id
        override fun areContentsTheSame(lama: Clothing, baru: Clothing): Boolean = lama == baru
    }

    inner class ViewHolder(
        private val b: ItemPakaianBinding
    ) : RecyclerView.ViewHolder(b.root) {

        fun bind(pakaian: Clothing) {
            val ctx = b.root.context
            b.tvNama.text = pakaian.name
            b.tvKategori.text = "${ColorUtils.categoryDisplayName(pakaian.category)} · ${pakaian.colorName}"

            // Ubin pastel sesuai kategori pakaian
            val tileColor = ContextCompat.getColor(ctx, ColorUtils.categoryTileColorRes(pakaian.category))
            b.cardTile.setCardBackgroundColor(tileColor)

            // Titik warna pakaian
            val parsedColor = ColorUtils.parseHexColor(pakaian.colorHex)
            b.viewColorDot.backgroundTintList = ColorStateList.valueOf(parsedColor)

            // Badge jumlah pemakaian
            if (pakaian.wearCount > 0) {
                b.tvWearBadge.visibility = View.VISIBLE
                b.tvWearBadge.text = "${pakaian.wearCount}x"
            } else {
                b.tvWearBadge.visibility = View.GONE
            }

            // Muat foto dengan Coil
            val fileFoto = File(pakaian.photoPath)
            b.ivFoto.load(fileFoto) {
                placeholder(R.drawable.ic_hanger_logo)
                error(R.drawable.ic_hanger_logo)
                crossfade(true)
            }

            // Status favorit
            if (pakaian.isFavorite) {
                b.ivFavorit.setImageResource(R.drawable.ic_heart_filled)
                b.ivFavorit.setColorFilter(ContextCompat.getColor(ctx, R.color.favorite_red))
            } else {
                b.ivFavorit.setImageResource(R.drawable.ic_heart_outline)
                b.ivFavorit.setColorFilter(ContextCompat.getColor(ctx, R.color.text_secondary))
            }

            b.root.setOnClickListener { onKlikItem(pakaian) }
            b.cardFavorit.setOnClickListener { onKlikFavorit(pakaian) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPakaianBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}
