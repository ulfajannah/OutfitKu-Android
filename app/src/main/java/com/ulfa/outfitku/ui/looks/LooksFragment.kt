package com.ulfa.outfitku.ui.looks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.repository.OutfitRepository
import com.ulfa.outfitku.databinding.FragmentLooksBinding
import com.ulfa.outfitku.databinding.ItemHariBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Calendar

/*
    FILE: LooksFragment.kt (REVISI - Tab Koleksi & Kalender)
    FUNGSI: Menampilkan kalender yang bisa ganti bulan dan tab koleksi outfit.
*/
class LooksFragment : Fragment() {

    private var _binding: FragmentLooksBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: ClothingRepository
    private var userId: String = ""
    private lateinit var outfitRepo: OutfitRepository // <-- Dari gambar

    // Bulan & tahun yang SEDANG ditampilkan (berubah saat panah diklik)
    private var tahunTampil = 0
    private var bulanTampil = 0

    // Tanggal "hari ini" yang sebenarnya (tidak berubah)
    private var tahunIni = 0
    private var bulanIni = 0
    private var hariIni = 0

    // Daftar pakaian (untuk menghitung titik outfit)
    private var daftarPakaian: List<Clothing> = emptyList()

    // Set tanggal (1..31) yang punya catatan outfit di bulan yang tampil
    private val setTanggalOutfit = mutableSetOf<Int>()

    private lateinit var adapter: KalenderAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLooksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        repo = ClothingRepository.dapatkan(requireContext())
        outfitRepo = OutfitRepository.dapatkan(requireContext()) // <-- Dari gambar

        // Simpan tanggal hari ini
        val cal = Calendar.getInstance()
        tahunIni = cal.get(Calendar.YEAR)
        bulanIni = cal.get(Calendar.MONTH)
        hariIni = cal.get(Calendar.DAY_OF_MONTH)

        // Mulai tampil bulan ini
        tahunTampil = tahunIni
        bulanTampil = bulanIni

        // Setup RecyclerView grid 7 kolom (Kalender)
        binding.rvKalender.layoutManager = GridLayoutManager(requireContext(), 7)
        adapter = KalenderAdapter()
        binding.rvKalender.adapter = adapter

        // Panah ganti bulan
        binding.btnPrev.setOnClickListener { geserBulan(-1) }
        binding.btnNext.setOnClickListener { geserBulan(1) }
        // Ikon pengaturan -> pindah ke halaman Pengaturan
        binding.ivPengaturan.setOnClickListener { findNavController().navigate(R.id.pengaturanFragment) }
        // ==========================================
        // ===== SETUP TAB LAYOUT ===================
        // ==========================================

        // Tambah 2 tab: Koleksi dan Kalender
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText(R.string.tab_koleksi))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText(R.string.tab_kalender))

        // Setup adapter untuk tab Koleksi
        val koleksiAdapter = KoleksiAdapter(
            onKlikItem = { look ->
                val bundle = android.os.Bundle().apply {
                    putLong("outfitId", look.outfit.id)
                }
                findNavController().navigate(R.id.detailLookFragment, bundle)
            },
            onKlikHapus = { look ->
                // Hapus look (sementara tampilkan pesan)
                Snackbar.make(binding.root, "Hapus look dibuat di langkah berikutnya", Snackbar.LENGTH_SHORT).show()
            }
        )
        binding.rvKoleksi.layoutManager = LinearLayoutManager(requireContext())
        binding.rvKoleksi.adapter = koleksiAdapter

        // Muat data koleksi dari database
        if (userId.isNotEmpty()) {
            viewLifecycleOwner.lifecycleScope.launch {
                // collectLatest diambil dari import di gambar
                outfitRepo.observeSemuaOutfitDenganPakaian(userId).collectLatest { daftarLook ->
                    if (daftarLook.isEmpty()) {
                        binding.rvKoleksi.visibility = View.GONE
                        binding.layoutKosongKoleksi.visibility = View.VISIBLE
                    } else {
                        binding.rvKoleksi.visibility = View.VISIBLE
                        binding.layoutKosongKoleksi.visibility = View.GONE
                        koleksiAdapter.submitList(daftarLook)
                    }
                }
            }
        }

        // Listener saat tab diganti
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> {
                        // Tab Koleksi aktif
                        binding.rvKoleksi.visibility = View.VISIBLE
                        binding.layoutKosongKoleksi.visibility =
                            if (koleksiAdapter.itemCount == 0) View.VISIBLE else View.GONE
                        binding.layoutKalender.visibility = View.GONE
                    }
                    1 -> {
                        // Tab Kalender aktif
                        binding.rvKoleksi.visibility = View.GONE
                        binding.layoutKosongKoleksi.visibility = View.GONE
                        binding.layoutKalender.visibility = View.VISIBLE
                    }
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // Default: tampilkan tab Koleksi di awal
        binding.rvKoleksi.visibility = View.VISIBLE
        binding.layoutKalender.visibility = View.GONE

        // ==========================================

        // Muat daftar pakaian (untuk titik kalender), lalu render
        muatPakaian()
    }

    /*
        GESER BULAN:
        delta -1 = mundur sebulan, +1 = maju sebulan.
        Pakai Calendar agar akhir/tahun berganti otomatis (Des -> Jan).
    */
    private fun geserBulan(delta: Int) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, tahunTampil)
        cal.set(Calendar.MONTH, bulanTampil)
        cal.add(Calendar.MONTH, delta)
        tahunTampil = cal.get(Calendar.YEAR)
        bulanTampil = cal.get(Calendar.MONTH)
        renderKalender()
    }

    /*
        MUAT PAKAIAN:
        Ambil semua pakaian user, lalu hitung tanggal mana saja yang
        pernah dipakai (lastWornAt) -> untuk titik indikator.
    */
    private fun muatPakaian() {
        if (userId.isEmpty()) { renderKalender(); return }
        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSemua(userId).collectLatest { daftar ->
                daftarPakaian = daftar
                renderKalender()
            }
        }
    }

    /*
        RENDER KALENDER:
        1. Update judul bulan.
        2. Hitung ulang setTanggalOutfit untuk bulan yang tampil.
        3. Generate daftar hari (dengan offset) -> submit ke adapter.
    */
    private fun renderKalender() {
        // Judul bulan
        val namaBulan = arrayOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )
        binding.tvBulanTahun.text = "${namaBulan[bulanTampil]} $tahunTampil"

        // Hitung titik outfit untuk bulan ini
        hitungTitikOutfit()

        // Generate hari
        binding.rvKalender.adapter = adapter
        adapter.submitList(generateHari())
    }

    /*
        HITUNG TITIK:
        Untuk tiap pakaian yang punya lastWornAt, cek apakah tanggal itu
        jatuh di bulan/tahun yang sedang tampil. Kalau ya, catat harinya.
    */
    private fun hitungTitikOutfit() {
        setTanggalOutfit.clear()
        val cal = Calendar.getInstance()
        for (p in daftarPakaian) {
            val w = p.lastWornAt ?: continue
            cal.timeInMillis = w
            if (cal.get(Calendar.YEAR) == tahunTampil &&
                cal.get(Calendar.MONTH) == bulanTampil) {
                setTanggalOutfit.add(cal.get(Calendar.DAY_OF_MONTH))
            }
        }
    }

    /*
        GENERATE HARI:
        Hasil: [0,0,...,1,2,3,...,jumlahHari]
        0 = kotak kosong sebelum tanggal 1 (offset).
    */
    private fun generateHari(): List<Int> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, tahunTampil)
        cal.set(Calendar.MONTH, bulanTampil)
        cal.set(Calendar.DAY_OF_MONTH, 1)

        val hariPertama = cal.get(Calendar.DAY_OF_WEEK)
        val offset = (hariPertama + 5) % 7   // kalender mulai Senin
        val jumlahHari = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val hasil = mutableListOf<Int>()
        repeat(offset) { hasil.add(0) }
        for (h in 1..jumlahHari) hasil.add(h)
        return hasil
    }

    // ===== ADAPTER =====
    inner class KalenderAdapter :
        RecyclerView.Adapter<KalenderAdapter.ViewHolder>() {

        private var data: List<Int> = emptyList()

        fun submitList(list: List<Int>) {
            data = list
            notifyDataSetChanged()
        }

        inner class ViewHolder(val b: ItemHariBinding) :
            RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val b = ItemHariBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(b)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val hari = data[position]

            if (hari == 0) {
                // Kotak kosong -> hilangkan lingkaran
                holder.b.tvAngkaHari.text = ""
                holder.b.tvAngkaHari.background = null
                holder.b.viewTitik.visibility = View.GONE
                holder.b.root.isClickable = false
            } else {
                holder.b.tvAngkaHari.text = hari.toString()
                holder.b.root.isClickable = true

                // Highlight HARI INI (hanya jika bulan yang tampil = bulan sekarang)
                val adalahHariIni = (hari == hariIni &&
                        bulanTampil == bulanIni && tahunTampil == tahunIni)
                if (adalahHariIni) {
                    holder.b.tvAngkaHari.setTextColor(
                        resources.getColor(R.color.white_surface, null))
                    holder.b.tvAngkaHari.backgroundTintList =
                        android.content.res.ColorStateList.valueOf(
                            resources.getColor(R.color.brown_primary, null))
                } else {
                    holder.b.tvAngkaHari.setTextColor(
                        resources.getColor(R.color.text_main, null))
                    holder.b.tvAngkaHari.backgroundTintList =
                        android.content.res.ColorStateList.valueOf(
                            resources.getColor(R.color.white_surface, null))
                }

                // Titik outfit (hari pernah dipakai)
                holder.b.viewTitik.visibility =
                    if (setTanggalOutfit.contains(hari)) View.VISIBLE else View.GONE

                // Klik tanggal -> Bottom Sheet detail
                holder.b.root.setOnClickListener {
                    val c = Calendar.getInstance()
                    c.set(Calendar.YEAR, tahunTampil)
                    c.set(Calendar.MONTH, bulanTampil)
                    c.set(Calendar.DAY_OF_MONTH, hari)
                    c.set(Calendar.HOUR_OF_DAY, 12)
                    val timestamp = c.timeInMillis
                    DetailTanggalBottomSheet.newInstance(timestamp)
                        .show(parentFragmentManager, "DetailTanggal")
                }
            }
        }

        override fun getItemCount() = data.size
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}