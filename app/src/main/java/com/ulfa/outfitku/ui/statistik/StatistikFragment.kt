package com.ulfa.outfitku.ui.statistik

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.CategoryCount
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.repository.OutfitRepository
import com.ulfa.outfitku.databinding.FragmentStatistikBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/*
    FILE: StatistikFragment.kt
    FUNGSI: Otak halaman Statistik Detail.
    Menampilkan:
    1. Ringkasan: Total Pakaian, Total Pemakaian, Rating Rata-rata
    2. Distribusi kategori (progress bar)
    3. Top 5 pakaian paling sering dipakai
    4. Pakaian favorit (yang di-heart)

    CATATAN:
    - Data diambil dari ClothingRepository dan OutfitRepository.
    - Progress bar distribusi kategori dihitung manual dari total.
    - Top 5 dan Favorit pakai PakaianAdapter yang sama dengan Lemari.
*/
class StatistikFragment : Fragment() {

    private var _binding: FragmentStatistikBinding? = null
    private val binding get() = _binding!!

    private lateinit var clothingRepo: ClothingRepository
    private lateinit var outfitRepo: OutfitRepository
    private var userId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatistikBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        clothingRepo = ClothingRepository.dapatkan(requireContext())
        outfitRepo = OutfitRepository.dapatkan(requireContext())

        if (userId.isEmpty()) {
            findNavController().navigateUp()
            return
        }

        // Setup RecyclerView
        binding.rvKategori.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTopPakai.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFavorit.layoutManager = LinearLayoutManager(requireContext())

        // Muat data
        muatRingkasan()
        muatDistribusiKategori()
        muatTopPakai()
        muatFavorit()
    }

    /*
        RINGKASAN:
        - Total Pakaian: hitung dari ClothingRepository
        - Total Pemakaian: sum wearCount dari semua pakaian
        - Rating Rata-rata: dari OutfitRepository
    */
    private fun muatRingkasan() {
        // Total pakaian
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.hitungTotal(userId).collectLatest { total ->
                binding.tvTotalPakaian.text = total.toString()
            }
        }

        // Total pemakaian + rating rata-rata
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilSemua(userId).collectLatest { daftar ->
                val totalPakai = daftar.sumOf { it.wearCount }
                binding.tvTotalPakai.text = totalPakai.toString()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            outfitRepo.hitungRatingRataRata(userId).collectLatest { rating ->
                binding.tvRatingRata.text = String.format("%.1f", rating ?: 0.0)
            }
        }
    }

    /*
        DISTRIBUSI KATEGORI:
        Hitung jumlah pakaian per kategori, tampilkan sebagai progress bar.
    */
    private fun muatDistribusiKategori() {
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.hitungPerKategori(userId).collectLatest { daftar ->
                val adapter = KategoriAdapter(daftar)
                binding.rvKategori.adapter = adapter
            }
        }
    }

    /*
        TOP 5 PALING SERING DIPAKAI:
        Ambil 5 pakaian dengan wearCount tertinggi.
    */
    private fun muatTopPakai() {
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilPalingSeringDipakai(userId).collectLatest { daftar ->
                val adapter = PakaianStatistikAdapter(daftar)
                binding.rvTopPakai.adapter = adapter
            }
        }
    }

    /*
        PAKAIAN FAVORIT:
        Ambil semua pakaian dengan isFavorite = true.
    */
    private fun muatFavorit() {
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilSemua(userId).collectLatest { daftar ->
                val favorit = daftar.filter { it.isFavorite }
                val adapter = PakaianStatistikAdapter(favorit)
                binding.rvFavorit.adapter = adapter
            }
        }
    }

    // ===== ADAPTER DISTRIBUSI KATEGORI =====
    inner class KategoriAdapter(private val data: List<CategoryCount>) :
        RecyclerView.Adapter<KategoriAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNama: TextView = view.findViewById(R.id.tv_nama_kategori)
            val progress: ProgressBar = view.findViewById(R.id.progress_kategori)
            val tvJumlah: TextView = view.findViewById(R.id.tv_jumlah_kategori)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_kategori, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = data[position]
            holder.tvNama.text = ubahKeNama(item.category)
            holder.tvJumlah.text = item.total.toString()

            // Progress bar: hitung persentase dari total
            val total = data.sumOf { it.total }
            val persentase = if (total > 0) (item.total * 100 / total) else 0
            holder.progress.progress = persentase
        }

        override fun getItemCount() = data.size

        private fun ubahKeNama(kode: String): String = when (kode) {
            "TOP" -> "Atasan"
            "BOTTOM" -> "Bawahan"
            "OUTERWEAR" -> "Outer"
            "DRESS" -> "Dress"
            "SHOES" -> "Sepatu"
            "ACCESSORY" -> "Aksesoris"
            else -> kode
        }
    }

    // ===== ADAPTER PAKAIAN (untuk Top & Favorit) =====
    inner class PakaianStatistikAdapter(private val data: List<Clothing>) :
        RecyclerView.Adapter<PakaianStatistikAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvNama: TextView = view.findViewById(android.R.id.text1)
            val tvCount: TextView = view.findViewById(android.R.id.text2)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val pakaian = data[position]
            holder.tvNama.text = pakaian.name
            holder.tvCount.text = "${pakaian.wearCount}x dipakai"
        }

        override fun getItemCount() = data.size
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}