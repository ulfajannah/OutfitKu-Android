package com.ulfa.outfitku.ui.looks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RatingBar
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.entity.outfit.OutfitWithClothes
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.data.local.repository.OutfitRepository
import com.ulfa.outfitku.data.local.util.ImageUtils
import com.ulfa.outfitku.databinding.FragmentDetailLookBinding
import com.ulfa.outfitku.ui.lemari.PakaianAdapter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
    FILE: DetailLookFragment.kt
    FUNGSI: Otak halaman Detail Look.
    Menampilkan semua pakaian di dalam 1 look tersimpan.

    TUGAS:
    1. Terima outfitId dari argumen navigasi.
    2. Ambil data look + daftar pakaian dari OutfitRepository.
    3. Tampilkan info (nama, acara, tanggal, alasan).
    4. Tampilkan grid foto pakaian (pakai PakaianAdapter yang sama dengan Lemari).
    5. Rating bintang: simpan perubahan rating ke database.
    6. Tombol "Pakai Hari Ini": catat pemakaian untuk SEMUA pakaian di look.
    7. Tombol Hapus: dialog konfirmasi → hapus look dari database.

    CATATAN RATING:
    RatingBar default 0 bintang = belum dinilai.
    User bisa klik 1-5 bintang. Perubahan langsung disimpan ke database
    via OutfitRepository.updateRating().

    CATATAN "PAKAI HARI INI":
    Berbeda dengan Detail Pakaian yang hanya 1 pakaian,
    di sini kita loop semua pakaian di look dan catat 1 per 1.
    Ini akan menambah wearCount untuk setiap pakaian.
*/
class DetailLookFragment : Fragment() {

    private var _binding: FragmentDetailLookBinding? = null
    private val binding get() = _binding!!

    private lateinit var clothingRepo: ClothingRepository
    private lateinit var outfitRepo: OutfitRepository
    private var userId: String = ""
    private var outfitId: Long = 0
    private var lookSaatIni: OutfitWithClothes? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDetailLookBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Ambil outfitId dari argumen navigasi
        outfitId = arguments?.getLong("outfitId", 0L) ?: 0L
        if (outfitId == 0L) {
            findNavController().navigateUp()
            return
        }

        // 2. Inisialisasi
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        clothingRepo = ClothingRepository.dapatkan(requireContext())
        outfitRepo = OutfitRepository.dapatkan(requireContext())

        if (userId.isEmpty()) {
            findNavController().navigateUp()
            return
        }

        // 3. Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // 4. Tombol hapus
        binding.btnHapus.setOnClickListener { tampilkanDialogHapus() }

        // 5. Tombol pakai semua
        binding.btnPakai.setOnClickListener { pakaiSemuaPakaian() }

        // 6. Rating bar - simpan perubahan rating
        binding.ratingBar.setOnRatingBarChangeListener { _, rating, _ ->
            val ratingInt = rating.toInt()
            viewLifecycleOwner.lifecycleScope.launch {
                outfitRepo.updateRating(outfitId, userId, ratingInt)
                Snackbar.make(
                    binding.root,
                    "Rating disimpan: $ratingInt bintang",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }

        // 7. Muat data look
        muatDataLook()
    }

    private fun muatDataLook() {
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            outfitRepo.observeOutfitDenganPakaian(outfitId, userId).collectLatest { look ->
                binding.progressBar.visibility = View.GONE

                if (look == null) {
                    // Look tidak ditemukan (mungkin sudah dihapus)
                    Snackbar.make(
                        binding.root,
                        "Look tidak ditemukan",
                        Snackbar.LENGTH_SHORT
                    ).show()
                    findNavController().navigateUp()
                    return@collectLatest
                }

                lookSaatIni = look
                tampilkanData(look)
            }
        }
    }

    private fun tampilkanData(look: OutfitWithClothes) {
        // Info look
        binding.tvNama.text = look.outfit.name.ifEmpty { "Look ${look.outfit.occasion}" }
        binding.tvAcara.text = look.outfit.occasion
        binding.tvAlasan.text = look.outfit.reason.ifEmpty { "Tidak ada alasan." }

        // Format tanggal
        val dateFormat = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("id", "ID"))
        val tanggal = Date(look.outfit.createdAt)
        binding.tvTanggal.text = "Dibuat pada ${dateFormat.format(tanggal)}"

        // Rating
        binding.ratingBar.rating = look.outfit.rating.toFloat()

        // Grid pakaian (pakai PakaianAdapter yang sama dengan Lemari)
        val adapter = PakaianAdapter(
            onKlikItem = { /* Tidak perlu aksi di sini */ },
            onKlikFavorit = { /* Tidak perlu aksi di sini */ }
        )
        binding.rvPakaian.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvPakaian.adapter = adapter
        adapter.submitList(look.clothes)
    }

    private fun tampilkanDialogHapus() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_konfirmasi_hapus)
            .setMessage("Look ini akan dihapus. Pakaian di lemari tetap tersimpan.")
            .setPositiveButton(R.string.btn_ya_hapus) { _, _ ->
                hapusLook()
            }
            .setNegativeButton(R.string.btn_tidak, null)
            .show()
    }

    private fun hapusLook() {
        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                outfitRepo.deleteOutfit(outfitId, userId)
                binding.progressBar.visibility = View.GONE
                Snackbar.make(binding.root, "Look dihapus", Snackbar.LENGTH_SHORT).show()
                findNavController().navigateUp()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Snackbar.make(
                    binding.root,
                    "Gagal menghapus: ${e.message}",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    /*
        PAKAI SEMUA PAKAIAN:
        Loop semua pakaian di look, catat pemakaian 1 per 1.
        Ini akan menambah wearCount untuk setiap pakaian.
    */
    private fun pakaiSemuaPakaian() {
        val look = lookSaatIni ?: return
        if (look.clothes.isEmpty()) {
            Snackbar.make(binding.root, "Tidak ada pakaian di look ini", Snackbar.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                for (pakaian in look.clothes) {
                    clothingRepo.catatPemakaian(pakaian.id, userId)
                }
                binding.progressBar.visibility = View.GONE
                Snackbar.make(
                    binding.root,
                    "${look.clothes.size} pakaian dicatat dipakai hari ini!",
                    Snackbar.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Snackbar.make(
                    binding.root,
                    "Gagal mencatat: ${e.message}",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}