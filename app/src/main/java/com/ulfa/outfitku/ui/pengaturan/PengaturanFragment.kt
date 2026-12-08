package com.ulfa.outfitku.ui.pengaturan

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentPengaturanBinding

/*
    FILE: PengaturanFragment.kt (VERSI LENGKAP)
    FUNGSI: Otak halaman Pengaturan.
    Menangani 3 fitur pengaturan:
    1. Dark Mode: switch ON/OFF, disimpan di SharedPreferences ("outfitku_prefs" -> "dark_mode_enabled"),
       berlaku global via AppCompatDelegate.setDefaultNightMode().
    2. Pengingat Harian: switch ON/OFF, disimpan di SharedPreferences ("outfitku_prefs" -> "pengingat_enabled").
       (Implementasi WorkManager untuk notifikasi akan dibuat di langkah berikutnya.)
    3. Tentang Aplikasi: klik -> tampilkan dialog info versi + deskripsi.

    CATATAN DARK MODE:
    - MODE_NIGHT_NO  = Terang (default)
    - MODE_NIGHT_YES = Gelap
    - Perubahan langsung berlaku tanpa restart aplikasi.
    - Status disimpan agar tetap sama saat aplikasi dibuka lagi.

    CATATAN PREFERENCES:
    - Pakai SharedPreferences sederhana (bukan DataStore) agar mudah dipahami pemula.
    - Kunci: "dark_mode_enabled", "pengingat_enabled".
    - Default: false (terang, pengingat mati).
*/
class PengaturanFragment : Fragment() {

    private var _binding: FragmentPengaturanBinding? = null
    private val binding get() = _binding!!

    private val PREFS = "outfitku_prefs"
    private val KEY_DARK_MODE = "dark_mode_enabled"
    private val KEY_PENGINGAT = "pengingat_enabled"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPengaturanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // Muat status dari SharedPreferences sebelum pasang listener
        muatStatusPengaturan()

        // Setup Dark Mode switch
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            simpanDarkMode(isChecked)
            terapkanDarkMode(isChecked)
        }

        // Setup Pengingat switch
        binding.switchPengingat.setOnCheckedChangeListener { _, isChecked ->
            simpanPengingat(isChecked)
            // TODO: Nanti di sini aktifkan/nonaktifkan WorkManager notifikasi
        }

        // Setup Tentang Aplikasi (klik -> dialog)
        binding.layoutTentang.setOnClickListener { tampilkanDialogTentang() }
    }

    /*
        MUAT STATUS:
        Baca dari SharedPreferences, set switch sesuai status tersimpan.
    */
    private fun muatStatusPengaturan() {
        val prefs = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val darkModeAktif = prefs.getBoolean(KEY_DARK_MODE, false)
        val pengingatAktif = prefs.getBoolean(KEY_PENGINGAT, false)

        binding.switchDarkMode.isChecked = darkModeAktif
        binding.switchPengingat.isChecked = pengingatAktif
    }

    /*
        SIMPAN DARK MODE:
        Simpan status ke SharedPreferences agar persisten.
    */
    private fun simpanDarkMode(aktif: Boolean) {
        requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, aktif)
            .apply()
    }

    /*
        SIMPAN PENGINGAT:
        Simpan status ke SharedPreferences.
    */
    private fun simpanPengingat(aktif: Boolean) {
        requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PENGINGAT, aktif)
            .apply()
    }

    /*
        TERAPKAN DARK MODE:
        Ubah tema aplikasi secara global via AppCompatDelegate.
        - MODE_NIGHT_YES = Gelap
        - MODE_NIGHT_NO  = Terang
    */
    private fun terapkanDarkMode(aktif: Boolean) {
        val mode = if (aktif) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    /*
        DIALOG TENTANG APLIKASI:
        Tampilkan info versi + deskripsi singkat aplikasi.
    */
    private fun tampilkanDialogTentang() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.label_tentang)
            .setMessage(R.string.desc_tentang)
            .setPositiveButton(R.string.btn_tutup, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}