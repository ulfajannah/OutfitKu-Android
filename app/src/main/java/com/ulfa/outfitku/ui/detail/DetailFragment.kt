package com.ulfa.outfitku.ui.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.Clothing
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.databinding.FragmentDetailBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

/*
    FILE: DetailFragment.kt
    FUNGSI: Otak halaman Detail Pakaian.
    Tugasnya:
    1. Menerima ID pakaian dari Lemari (via Bundle arguments).
    2. Mengambil data pakaian dari Repository (Flow).
    3. Menampilkan data ke UI (foto, nama, atribut, statistik).
    4. Menangani tombol "Pakai Hari Ini" (increment counter).
    5. Menangani tombol Hapus (dialog konfirmasi + hapus file foto).
    6. Menangani toggle Favorit (ikon hati).

    CATATAN:
    - Kita pakai Bundle manual (bukan Safe Args) agar tidak perlu plugin tambahan.
    - Saat hapus, file foto juga dihapus dari internal storage.
*/
class DetailFragment : Fragment() {

    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: ClothingRepository
    private var userId: String = ""
    private var clothingId: Long = 0
    private var pakaianSaatIni: Clothing? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Ambil clothingId dari Bundle (cara manual, tanpa Safe Args)
        clothingId = arguments?.getLong("clothingId", 0L) ?: 0L
        if (clothingId == 0L) {
            findNavController().navigateUp()
            return
        }

        // 2. Ambil userId dari sesi Firebase
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (userId.isEmpty()) {
            findNavController().navigateUp()
            return
        }

        // 3. Siapkan Repository
        repo = ClothingRepository.dapatkan(requireContext())

        // 4. Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // 5. Tombol Edit -> buka Form Tambah dalam MODE EDIT (bawa clothingId)
        binding.btnEdit.setOnClickListener {
            val bundle = android.os.Bundle().apply {
                putLong("clothingId", clothingId)
            }
            findNavController().navigate(R.id.tambahFragment, bundle)
        }

        // 6. Tombol Hapus
        binding.btnHapus.setOnClickListener { tampilkanDialogHapus() }

        // 7. Toggle Favorit
        binding.ivFavorit.setOnClickListener {
            pakaianSaatIni?.let { p ->
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.ubahFavorit(p.id, userId, !p.isFavorite)
                }
            }
        }

        // 8. Tombol Pakai Hari Ini
        binding.btnPakai.setOnClickListener {
            pakaianSaatIni?.let { p ->
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.catatPemakaian(p.id, userId)
                    Snackbar.make(binding.root, "Pemakaian dicatat!", Snackbar.LENGTH_SHORT).show()
                }
            }
        }

        // 9. Muat data
        muatData()
    }

    private fun muatData() {
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSatu(clothingId, userId).collectLatest { data ->
                binding.progressBar.visibility = View.GONE

                if (data == null) {
                    findNavController().navigateUp()
                    return@collectLatest
                }

                pakaianSaatIni = data
                tampilkanData(data)
            }
        }
    }

    private fun tampilkanData(p: Clothing) {
        // Foto
        binding.ivFoto.load(File(p.photoPath)) {
            placeholder(R.drawable.bg_hanger)
            error(R.drawable.bg_hanger)
            crossfade(true)
        }

        // Teks
        binding.tvNama.text = p.name
        binding.chipKategori.text = ubahKeNama(p.category)
        binding.chipWarna.text = p.colorName
        binding.tvBahan.text = p.fabric ?: "-"
        binding.tvAcara.text = if (p.occasions.isEmpty()) "-" else p.occasions.replace(",", ", ")

        // Statistik
        binding.tvDipakai.text = "${p.wearCount}x"
        binding.tvTerakhir.text = hitungHariLalu(p.lastWornAt)

        // Favorit
        if (p.isFavorite) {
            binding.ivFavorit.alpha = 1.0f
            binding.ivFavorit.setColorFilter(requireContext().getColor(R.color.favorite_red))
        } else {
            binding.ivFavorit.alpha = 0.4f
            binding.ivFavorit.setColorFilter(requireContext().getColor(R.color.text_secondary))
        }
    }

    private fun tampilkanDialogHapus() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_konfirmasi_hapus)
            .setMessage(R.string.msg_konfirmasi_hapus)
            .setPositiveButton(R.string.btn_ya_hapus) { _, _ ->
                hapusPakaian()
            }
            .setNegativeButton(R.string.btn_tidak, null)
            .show()
    }

    private fun hapusPakaian() {
        val p = pakaianSaatIni ?: return
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Hapus file foto dari storage
                val fileFoto = File(p.photoPath)
                if (fileFoto.exists()) {
                    fileFoto.delete()
                }

                // Hapus data dari database
                repo.hapusPakaian(p)

                binding.progressBar.visibility = View.GONE
                Snackbar.make(binding.root, "Pakaian dihapus", Snackbar.LENGTH_SHORT).show()
                findNavController().navigateUp()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Snackbar.make(binding.root, "Gagal menghapus: ${e.message}", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun hitungHariLalu(timestamp: Long?): String {
        if (timestamp == null) return "Belum pernah"
        val selisihMs = System.currentTimeMillis() - timestamp
        val hari = selisihMs / (1000 * 60 * 60 * 24)
        return if (hari == 0L) "Hari ini" else "$hari hari lalu"
    }

    private fun ubahKeNama(kode: String): String = when (kode) {
        "TOP" -> "Atasan"
        "BOTTOM" -> "Bawahan"
        "OUTERWEAR" -> "Outer"
        "DRESS" -> "Dress"
        "SHOES" -> "Sepatu"
        "ACCESSORY" -> "Aksesoris"
        else -> kode
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}