package com.ulfa.outfitku.ui.looks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import androidx.lifecycle.lifecycleScope
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.databinding.BottomSheetDetailTanggalBinding
import com.ulfa.outfitku.ui.lemari.PakaianAdapter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/*
    FILE: DetailTanggalBottomSheet.kt
    FUNGSI: Menampilkan detail pakaian yang dipakai pada tanggal tertentu.
    Dipanggil dari LooksFragment saat user mengklik salah satu kotak tanggal.

    CARA KERJA:
    1. Terima argumen 'timestampTanggal' (waktu tengah hari yang diklik).
    2. Hitung waktu 'Mulai Hari' (00:00:00) dan 'Akhir Hari' (23:59:59).
    3. Query database menggunakan rentang waktu tersebut.
    4. Tampilkan hasilnya di RecyclerView.
*/
class DetailTanggalBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetDetailTanggalBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: ClothingRepository
    private var userId: String = ""
    private var timestampTanggal: Long = 0L

    companion object {
        // Nama argumen untuk menerima data dari LooksFragment
        const val ARG_TIMESTAMP = "arg_timestamp"

        // Fungsi pabrik (factory) untuk membuat instance fragment ini dengan argumen
        fun newInstance(timestamp: Long): DetailTanggalBottomSheet {
            val fragment = DetailTanggalBottomSheet()
            val args = Bundle()
            args.putLong(ARG_TIMESTAMP, timestamp)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetDetailTanggalBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Inisialisasi
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        repo = ClothingRepository.dapatkan(requireContext())
        timestampTanggal = arguments?.getLong(ARG_TIMESTAMP, 0L) ?: 0L

        // 2. Setup RecyclerView (menggunakan PakaianAdapter yang sama dengan Lemari)
        val adapter = PakaianAdapter(
            onKlikItem = { /* Tidak perlu aksi klik di sini */ },
            onKlikFavorit = { /* Tidak perlu aksi favorit di sini */ }
        )
        binding.rvPakaianHariIni.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPakaianHariIni.adapter = adapter

        // 3. Tampilkan Judul Tanggal
        tampilkanJudulTanggal()

        // 4. Muat Data
        if (userId.isNotEmpty() && timestampTanggal > 0) {
            muatDataPakaian(adapter)
        } else {
            tampilkanKosong()
        }
    }

    private fun tampilkanJudulTanggal() {
        val dateFormat = SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID"))
        val tanggal = Date(timestampTanggal)
        binding.tvJudulTanggal.text = dateFormat.format(tanggal)
    }

    private fun muatDataPakaian(adapter: PakaianAdapter) {
        // Hitung rentang waktu untuk hari yang diklik (00:00:00 s/d 23:59:59)
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timestampTanggal

        // Set ke awal hari (00:00:00)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfDay = calendar.timeInMillis

        // Set ke akhir hari (23:59:59)
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val endOfDay = calendar.timeInMillis

        // Query Database
        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilPakaianByTanggal(userId, startOfDay, endOfDay).collectLatest { daftar ->
                if (daftar.isEmpty()) {
                    tampilkanKosong()
                } else {
                    binding.layoutKosong.visibility = View.GONE
                    binding.rvPakaianHariIni.visibility = View.VISIBLE
                    adapter.submitList(daftar)
                }
            }
        }
    }

    private fun tampilkanKosong() {
        binding.rvPakaianHariIni.visibility = View.GONE
        binding.layoutKosong.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}