package com.ulfa.outfitku.ui.lemari

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.databinding.FragmentLemariBinding
import com.ulfa.outfitku.domain.ColorUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/*
    FILE: LemariFragment.kt
    FUNGSI: Mengelola tampilan katalog lemari pakaian dengan pencarian, filter kategori
    (dilengkapi jumlah item), filter warna dengan indikator titik warna, dan pengurutan.
*/
class LemariFragment : Fragment() {

    private enum class SortMode { TERBARU, SERING, JARANG, NAMA }

    private var _binding: FragmentLemariBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: ClothingRepository
    private lateinit var adapter: PakaianAdapter
    private var userId: String = ""

    private val query = MutableStateFlow("")
    private val kategori = MutableStateFlow<String?>(null)
    private val warna = MutableStateFlow<String?>(null)
    private var sortMode = SortMode.TERBARU

    private var allClothes: List<Clothing> = emptyList()
    private var jobMuat: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLemariBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (userId.isEmpty()) {
            tampilkanKosongLemari()
            return
        }

        repo = ClothingRepository.dapatkan(requireContext())

        adapter = PakaianAdapter(
            onKlikItem = { pakaian ->
                val bundle = Bundle().apply { putLong("clothingId", pakaian.id) }
                findNavController().navigate(R.id.detailFragment, bundle)
            },
            onKlikFavorit = { pakaian ->
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.ubahFavorit(pakaian.id, userId, !pakaian.isFavorite)
                }
            }
        )
        binding.rvPakaian.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvPakaian.adapter = adapter

        siapkanPencarian()
        siapkanFilterKategori()
        siapkanFilterWarna()
        pasangTitikWarnaDiChip()

        binding.fabTambah.setOnClickListener {
            findNavController().navigate(R.id.tambahFragment)
        }
        binding.btnTambahPertama.setOnClickListener {
            findNavController().navigate(R.id.tambahFragment)
        }
        binding.btnResetFilter.setOnClickListener {
            resetFilter()
        }
        binding.btnUrutkan.setOnClickListener {
            tampilkanDialogUrutkan()
        }
        binding.ivPengaturan.setOnClickListener {
            findNavController().navigate(R.id.pengaturanFragment)
        }

        amatiSemuaUntukRingkasan()
        muatData()
    }

    private fun amatiSemuaUntukRingkasan() {
        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSemua(userId).collectLatest { daftar ->
                allClothes = daftar
                perbaruiRingkasanDanHitunganChip(daftar)
            }
        }
    }

    private fun perbaruiRingkasanDanHitunganChip(daftar: List<Clothing>) {
        val total = daftar.size
        val fav = daftar.count { it.isFavorite }
        binding.tvTotal.text = if (fav > 0) {
            "${getString(R.string.text_total_pakaian, total)} · $fav favorit"
        } else {
            getString(R.string.text_total_pakaian, total)
        }

        // Progres visual keragaman kategori (maks 6 kategori)
        val kategoriTerisi = daftar.map { it.category }.distinct().size
        val progress = ((kategoriTerisi * 100) / 6).coerceIn(if (total > 0) 15 else 0, 100)
        binding.progressOverview.progress = progress

        // Perbarui badge jumlah di setiap chip kategori
        val byCat = daftar.groupingBy { it.category }.eachCount()
        binding.chipSemua.text = "${getString(R.string.filter_semua)} ($total)"
        binding.chipAtasan.text = formatChipLabel(R.string.filter_atasan, byCat["TOP"] ?: 0)
        binding.chipBawahan.text = formatChipLabel(R.string.filter_bawahan, byCat["BOTTOM"] ?: 0)
        binding.chipOuter.text = formatChipLabel(R.string.filter_outer, byCat["OUTERWEAR"] ?: 0)
        binding.chipDress.text = formatChipLabel(R.string.filter_dress, byCat["DRESS"] ?: 0)
        binding.chipSepatu.text = formatChipLabel(R.string.filter_sepatu, byCat["SHOES"] ?: 0)
        binding.chipAksesoris.text = formatChipLabel(R.string.filter_aksesoris, byCat["ACCESSORY"] ?: 0)
    }

    private fun formatChipLabel(resId: Int, count: Int): String {
        val base = getString(resId)
        return if (count > 0) "$base ($count)" else base
    }

    /*
     PASANG TITIK WARNA DI CHIP:
     Setiap chip warna diberi ikon titik kecil berwarna sesuai warna yang diwakili.
     Warna diambil dari curatedPalette() di ColorUtils.
 */
    private fun pasangTitikWarnaDiChip() {
        val chipColorMap = mapOf(
            binding.chipHitam to "Hitam",
            binding.chipPutih to "Putih",
            binding.chipAbu to "Abu-abu",
            binding.chipKrem to "Krem",
            binding.chipCokelat to "Cokelat",
            binding.chipNavy to "Navy",
            binding.chipBiru to "Biru",
            binding.chipHijau to "Hijau",
            binding.chipMerah to "Merah",
            binding.chipOranye to "Oranye",
            binding.chipKuning to "Kuning",
            binding.chipUngu to "Ungu",
            binding.chipPink to "Pink"
        )
        val sizePx = (14 * resources.displayMetrics.density).toInt()
        val strokeColor = ContextCompat.getColor(requireContext(), R.color.outline_soft)

        chipColorMap.forEach { (chip, colorName) ->
            // 1. Ambil warna Int dari curatedPalette berdasarkan nama
            val warnaInt: Int = ColorUtils.curatedPalette()
                .firstOrNull { it.first == colorName }
                ?.second ?: 0xFFE8DCC4.toInt()

            // 2. Buat drawable lingkaran dengan warna tersebut
            val dot = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(warnaInt)
                setStroke(2, strokeColor)
                setSize(sizePx, sizePx)
            }

            // 3. Pasang sebagai ikon chip
            chip.chipIcon = dot
            chip.isChipIconVisible = true
            chip.chipIconSize = sizePx.toFloat()
        }
    }

    private fun muatData() {
        jobMuat?.cancel()
        binding.progressBar.visibility = View.VISIBLE

        jobMuat = viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSemua(
                userId = userId,
                pencarian = query.value,
                kategori = kategori.value,
                warna = warna.value
            ).collectLatest { daftar ->
                binding.progressBar.visibility = View.GONE
                val terurut = urutkanDaftar(daftar)
                tampilkanHasil(terurut)
            }
        }
    }

    private fun urutkanDaftar(daftar: List<Clothing>): List<Clothing> = when (sortMode) {
        SortMode.TERBARU -> daftar.sortedByDescending { it.createdAt }
        SortMode.SERING -> daftar.sortedByDescending { it.wearCount }
        SortMode.JARANG -> daftar.sortedWith(compareBy<Clothing> { it.lastWornAt ?: 0L }.thenBy { it.wearCount })
        SortMode.NAMA -> daftar.sortedBy { it.name.lowercase() }
    }

    private fun tampilkanHasil(daftar: List<Clothing>) {
        if (daftar.isNotEmpty()) {
            adapter.submitList(daftar)
            binding.rvPakaian.visibility = View.VISIBLE
            binding.layoutKosong.visibility = View.GONE
        } else {
            val adaFilterAktif = query.value.isNotEmpty() || kategori.value != null || warna.value != null
            if (adaFilterAktif) {
                tampilkanTidakDitemukan()
            } else {
                tampilkanKosongLemari()
            }
            adapter.submitList(daftar)
        }
    }

    private fun tampilkanKosongLemari() {
        binding.rvPakaian.visibility = View.GONE
        binding.layoutKosong.visibility = View.VISIBLE
        binding.tvKosong.text = getString(R.string.empty_lemari_title)
        binding.tvKosongDesc.text = getString(R.string.empty_lemari_desc)
        binding.btnTambahPertama.visibility = View.VISIBLE
        binding.btnResetFilter.visibility = View.GONE
    }

    private fun tampilkanTidakDitemukan() {
        binding.rvPakaian.visibility = View.GONE
        binding.layoutKosong.visibility = View.VISIBLE
        binding.tvKosong.text = getString(R.string.text_tidak_ditemukan)
        binding.tvKosongDesc.text = ""
        binding.btnTambahPertama.visibility = View.GONE
        binding.btnResetFilter.visibility = View.VISIBLE
    }

    private fun resetFilter() {
        binding.searchView.setQuery("", false)
        binding.searchView.clearFocus()
        query.value = ""
        binding.chipSemua.isChecked = true
        binding.chipWarnaSemua.isChecked = true
        kategori.value = null
        warna.value = null
        muatData()
    }

    private fun tampilkanDialogUrutkan() {
        val options = arrayOf(
            getString(R.string.label_sort_terbaru),
            getString(R.string.label_sort_sering),
            getString(R.string.label_sort_jarang),
            getString(R.string.label_sort_nama)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.label_urutkan)
            .setSingleChoiceItems(options, sortMode.ordinal) { dialog, which ->
                sortMode = SortMode.entries[which]
                binding.btnUrutkan.text = options[which]
                muatData()
                dialog.dismiss()
            }
            .show()
    }

    private fun siapkanPencarian() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(teks: String?): Boolean = false

            override fun onQueryTextChange(teksBaru: String?): Boolean {
                query.value = teksBaru?.trim() ?: ""
                muatData()
                return true
            }
        })
    }

    private fun siapkanFilterKategori() {
        binding.chipGroupKategori.setOnCheckedStateChangeListener { _, idTerpilih ->
            val id = idTerpilih.firstOrNull()
            kategori.value = when (id) {
                R.id.chip_atasan -> "TOP"
                R.id.chip_bawahan -> "BOTTOM"
                R.id.chip_outer -> "OUTERWEAR"
                R.id.chip_dress -> "DRESS"
                R.id.chip_sepatu -> "SHOES"
                R.id.chip_aksesoris -> "ACCESSORY"
                else -> null
            }
            muatData()
        }
    }
    /*
        FILTER WARNA (16 warna, sinkron dengan curatedPalette):
        Mapping chip -> nama warna yang sama dengan hasil deteksi ColorUtils.
    */
    private fun siapkanFilterWarna() {
        binding.chipGroupWarna.setOnCheckedStateChangeListener { _, idTerpilih ->
            if (idTerpilih.isEmpty()) {
                warna.value = null
            } else {
                val chip = binding.root.findViewById<Chip>(idTerpilih.first())
                val teksChip = chip.text.toString()
                // Cari di curatedPalette — kalau ada, pakai namanya; kalau tidak, null
                warna.value = ColorUtils.curatedPalette()
                    .firstOrNull { it.first == teksChip }
                    ?.first
            }
            muatData()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        jobMuat?.cancel()
        _binding = null
    }
}
