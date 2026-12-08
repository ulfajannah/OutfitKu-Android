package com.ulfa.outfitku.ui.home

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.repository.OutfitRepository
import com.ulfa.outfitku.databinding.FragmentHomeBinding
import com.ulfa.outfitku.ui.home.SudahDipakaiAdapter
import com.ulfa.outfitku.data.local.repository.SudahDipakaiItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

/*
    FILE: HomeFragment.kt
    FUNGSI: Otak layar Beranda yang menampilkan sapaan dinamis, data real-time
    lemari & look hari ini, pita statistik, etalase baru ditambahkan,
    pakaian jarang dipakai, dan 14 hari terakhir (Sudah Dipakai).
*/
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var clothingRepo: ClothingRepository
    private lateinit var outfitRepo: OutfitRepository
    private var userId: String = ""

    private lateinit var terbaruAdapter: MiniPakaianAdapter
    private lateinit var menganggurAdapter: MiniPakaianAdapter
    private lateinit var sudahDipakaiAdapter: SudahDipakaiAdapter

    private var latestClothes: List<Clothing> = emptyList()
    private var latestLooks: List<OutfitWithClothes> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()
        userId = auth.currentUser?.uid ?: ""
        clothingRepo = ClothingRepository.dapatkan(requireContext())
        outfitRepo = OutfitRepository.dapatkan(requireContext())

        tampilkanSapaan()
        siapkanAdapterEtalase()
        siapkanAksi()
        amatiDataHome()
    }

    private fun resolveUserName(): String {
        val prefs = requireContext().getSharedPreferences("outfitku_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("user_name_$userId", null)?.takeIf { it.isNotBlank() }
        if (saved != null) return saved
        val display = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
        if (display != null) return display
        val emailPrefix = auth.currentUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        return emailPrefix ?: getString(R.string.default_name)
    }

    private fun tampilkanSapaan() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        binding.tvGreeting.text = when {
            hour in 4..10 -> getString(R.string.greeting_morning)
            hour in 11..17 -> getString(R.string.greeting_afternoon)
            else -> getString(R.string.greeting_evening)
        }
    }

    private fun siapkanAdapterEtalase() {
        val bukaDetail: (Clothing) -> Unit = { pakaian ->
            val bundle = Bundle().apply { putLong("clothingId", pakaian.id) }
            findNavController().navigate(R.id.detailFragment, bundle)
        }

        // 1. Etalase Baru Ditambahkan
        terbaruAdapter = MiniPakaianAdapter(showIdleSubtitle = false, onKlikItem = bukaDetail)
        binding.rvTerbaru.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvTerbaru.adapter = terbaruAdapter

        // 2. Etalase Jarang Dipakai
        menganggurAdapter = MiniPakaianAdapter(showIdleSubtitle = true, onKlikItem = bukaDetail)
        binding.rvMenganggur.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvMenganggur.adapter = menganggurAdapter

        // 3. Etalase Sudah Dipakai (14 Hari)
        // Catatan: Jika SudahDipakaiAdapter meminta SudahDipakaiItem, kita gunakan lambda untuk ambil clothing-nya
        sudahDipakaiAdapter = SudahDipakaiAdapter(onKlikItem = bukaDetail)
        binding.rvSudahDipakai.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvSudahDipakai.adapter = sudahDipakaiAdapter
    }

    private fun amatiDataHome() {
        if (userId.isEmpty()) {
            perbaruiRingkasan()
            return
        }

        // Observer: Baru Ditambahkan
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilSemua(userId).collectLatest { daftar ->
                latestClothes = daftar
                if (daftar.isEmpty()) {
                    binding.sectionTerbaru.visibility = View.GONE
                } else {
                    binding.sectionTerbaru.visibility = View.VISIBLE
                    terbaruAdapter.submitList(daftar.take(10))
                }
                perbaruiRingkasan()
            }
        }

        // Observer: Look Tersimpan
        viewLifecycleOwner.lifecycleScope.launch {
            outfitRepo.observeSemuaOutfitDenganPakaian(userId).collectLatest { looks ->
                latestLooks = looks
                perbaruiRingkasan()
            }
        }

        // Observer: Jarang Dipakai
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.ambilPakaianMenganggur(userId).collectLatest { idleList ->
                if (idleList.isEmpty()) {
                    binding.sectionMenganggur.visibility = View.GONE
                } else {
                    binding.sectionMenganggur.visibility = View.VISIBLE
                    menganggurAdapter.submitList(idleList)
                }
            }
        }

        // Observer: Sudah Dipakai 14 Hari Terakhir
        viewLifecycleOwner.lifecycleScope.launch {
            clothingRepo.pakaianDipakai14Hari(userId).collect { daftar ->
                if (daftar.isEmpty()) {
                    binding.tvSudahDipakaiTitle.visibility = View.GONE
                    binding.tvSudahDipakaiSubtitle.visibility = View.GONE
                    binding.layoutSudahDipakaiKosong.visibility = View.VISIBLE
                    binding.rvSudahDipakai.visibility = View.GONE
                } else {
                    binding.tvSudahDipakaiTitle.visibility = View.VISIBLE
                    binding.tvSudahDipakaiSubtitle.visibility = View.VISIBLE
                    binding.rvSudahDipakai.visibility = View.VISIBLE
                    binding.layoutSudahDipakaiKosong.visibility = View.GONE
                    sudahDipakaiAdapter.submitList(daftar)
                }
            }
        }
    }

    private fun perbaruiRingkasan() {
        val nama = resolveUserName()
        val totalPakaian = latestClothes.size
        val totalLooks = latestLooks.size
        val totalDipakai = latestClothes.sumOf { it.wearCount }

        binding.tvCount.text = getString(R.string.home_summary_format, nama, totalPakaian, totalLooks)
        binding.tvTickerStats.text =
            "✦  ${getString(R.string.home_ticker_format, totalPakaian, totalLooks, totalDipakai)}"

        val lookTerbaru = latestLooks.firstOrNull { it.clothes.isNotEmpty() }
        if (lookTerbaru != null) {
            tampilkanKartuLook(lookTerbaru)
        } else {
            tampilkanKartuKosong(totalPakaian)
        }
    }

    private fun tampilkanKartuLook(look: OutfitWithClothes) {
        binding.layoutLookFilled.visibility = View.VISIBLE
        binding.layoutLookEmpty.visibility = View.GONE

        binding.tvLookName.text = look.outfit.name.ifEmpty { "Look ${look.outfit.occasion}" }
        binding.tvLookOccasion.text = look.outfit.occasion
        binding.tvLookReason.text = look.outfit.reason.ifEmpty { getString(R.string.text_look_desc) }

        // ===== INFO TAMBAHAN: Wear Count, Favorit, Rating =====
        val totalWear = look.clothes.sumOf { it.wearCount }
        val totalFavorit = look.clothes.count { it.isFavorite }
        val rating = look.outfit.rating.toFloat()

        binding.tvLookWearCount.text = "${totalWear}x"
        binding.tvLookFavoritCount.text = totalFavorit.toString()
        binding.ratingBarLook.rating = rating

        val items = look.clothes
        val cards = listOf(binding.cardLookItem1, binding.cardLookItem2, binding.cardLookItem3)
        val images = listOf(binding.ivLookItem1, binding.ivLookItem2, binding.ivLookItem3)

        cards.forEachIndexed { idx, card ->
            val clothing = items.getOrNull(idx)
            if (clothing != null) {
                card.visibility = View.VISIBLE
                images[idx].load(File(clothing.photoPath)) {
                    placeholder(R.drawable.ic_hanger_logo)
                    error(R.drawable.ic_hanger_logo)
                    crossfade(true)
                }
            } else {
                card.visibility = View.GONE
            }
        }

        binding.btnLookDetail.setOnClickListener {
            val bundle = Bundle().apply { putLong("outfitId", look.outfit.id) }
            findNavController().navigate(R.id.detailLookFragment, bundle)
        }
        binding.btnLookrestyleOrFallback()
    }

    private fun FragmentHomeBinding.btnLookrestyleOrFallback() {
        btnLookRestyle.setOnClickListener {
            findNavController().navigate(R.id.nav_buat)
        }
    }

    private fun tampilkanKartuKosong(totalPakaian: Int) {
        binding.layoutLookFilled.visibility = View.GONE
        binding.layoutLookEmpty.visibility = View.VISIBLE

        if (totalPakaian > 0) {
            binding.tvLookEmptyTitle.text = getString(R.string.text_look_ready)
            binding.tvLookEmpty.text = getString(R.string.msg_ready_to_style, totalPakaian)
            binding.btnLookEmpty.text = getString(R.string.btn_buat_outfit)
            binding.btnLookEmpty.setOnClickListener {
                findNavController().navigate(R.id.nav_buat)
            }
        } else {
            binding.tvLookEmptyTitle.text = getString(R.string.text_look_ready)
            binding.tvLookEmpty.text = getString(R.string.msg_no_look_yet)
            binding.btnLookEmpty.text = getString(R.string.btn_tambah_pertama)
            binding.btnLookEmpty.setOnClickListener {
                findNavController().navigate(R.id.tambahFragment)
            }
        }
    }

    private fun siapkanAksi() {
        binding.btnQuickAdd.setOnClickListener { findNavController().navigate(R.id.tambahFragment) }
        binding.cardGreeting.setOnClickListener { findNavController().navigate(R.id.nav_lemari) }
        binding.scLemari.setOnClickListener { findNavController().navigate(R.id.nav_lemari) }
        binding.scBuat.setOnClickListener { findNavController().navigate(R.id.nav_buat) }
        binding.scSaved.setOnClickListener { findNavController().navigate(R.id.nav_looks) }
        binding.tvLihatSemua.setOnClickListener { findNavController().navigate(R.id.nav_looks) }
        binding.tvTerbaruSemua.setOnClickListener { findNavController().navigate(R.id.nav_lemari) }
        binding.ribbonStats.setOnClickListener { findNavController().navigate(R.id.statistikFragment) }
        binding.ivBell.setOnClickListener { findNavController().navigate(R.id.pengingatFragment) }
        binding.ivSettings.setOnClickListener { findNavController().navigate(R.id.pengaturanFragment) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}