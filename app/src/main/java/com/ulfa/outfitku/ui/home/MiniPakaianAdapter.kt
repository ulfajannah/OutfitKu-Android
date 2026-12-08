package com.ulfa.outfitku.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.databinding.ItemPakaianMiniBinding
import com.ulfa.outfitku.domain.ColorUtils
import java.io.File

/*
    FILE: MiniPakaianAdapter.kt
    FUNGSI: Adapter kartu horizontal untuk etalase "Baru Ditambahkan" dan "Lama Tidak Dipakai" di Home.
*/
class MiniPakaianAdapter(
    private val showIdleSubtitle: Boolean = false,
    private val onKlikItem: (Clothing) -> Unit
) : ListAdapter<Clothing, MiniPakaianAdapter.ViewHolder>(Selisih) {

    private object Selisih : DiffUtil.ItemCallback<Clothing>() {
        override fun areItemsTheSame(oldItem: Clothing, newItem: Clothing) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Clothing, newItem: Clothing) = oldItem == newItem
    }

    inner class ViewHolder(private val b: ItemPakaianMiniBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Clothing) {
            val ctx = b.root.context
            b.tvNama.text = item.name
            b.tvSub.text = if (showIdleSubtitle) {
                item.lastWornAt?.let {
                    val days = maxOf(0L, (System.currentTimeMillis() - it) / 86_400_000L)
                    if (days == 0L) "Dipakai hari ini" else "$days hari lalu"
                } ?: "Belum pernah dipakai"
            } else {
                "${ColorUtils.categoryDisplayName(item.category)} · ${item.colorName}"
            }

            b.cardTile.setCardBackgroundColor(
                ContextCompat.getColor(ctx, ColorUtils.categoryTileColorRes(item.category))
            )

            b.ivFoto.load(File(item.photoPath)) {
                placeholder(R.drawable.ic_hanger_logo)
                error(R.drawable.ic_hanger_logo)
                crossfade(true)
            }

            b.root.setOnClickListener { onKlikItem(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemPakaianMiniBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}
