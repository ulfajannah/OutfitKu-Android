package com.ulfa.outfitku.ui

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.ActivityMainBinding

/*
    FILE: MainActivity.kt (FINAL - tombol lingkaran Buat punya listener + tema SharedPreferences)
    FUNGSI:
    1. Mengatur mode tema (Light/Dark) dari SharedPreferences sebelum layout di-inflate.
    2. Menghubungkan Bottom Navigation dengan Peta Navigasi (nav_graph).
    3. Mengecek status Login Firebase (sesi tersimpan -> poin 3.1 UAS).
    4. Menyembunyikan Bottom Nav jika user belum login.
    5. Tombol lingkaran "Buat" (btn_nav_buat_circle) punya listener eksplisit
       agar area klik besar (tidak hanya teks "Buat" yang sempit).
    6. onLoginSuccess() dipanggil LoginFragment setelah login berhasil.
    CATATAN: ID wadah fragment = "fragment_container" (bukan "main").
*/
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        // ===== DEFAULT: Light Mode (terang) =====
        // Baca preferensi dark mode dari SharedPreferences.
        // Kalau belum pernah diset (pertama kali buka) -> pakai MODE_NIGHT_NO (terang).
        // Kalau user sudah ubah di Pengaturan -> ikuti preferensinya.
        val prefs = getSharedPreferences("outfitku_prefs", Context.MODE_PRIVATE)
        val darkModeAktif = prefs.getBoolean("dark_mode_enabled", false)
        AppCompatDelegate.setDefaultNightMode(
            if (darkModeAktif) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        // ==========================================

        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        // Ambil NavController dari FragmentContainerView (id: fragment_container)
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.fragment_container) as NavHostFragment
        val navController = navHostFragment.navController

        // Hubungkan Bottom Navigation dengan NavController
        binding.bottomNavigation.setupWithNavController(navController)

        // ==========================================================
        // TOMBOL LINGKARAN "BUAT" - Listener eksplisit
        // ==========================================================
        // Tombol lingkaran kustom (btn_nav_buat_circle) menutupi area
        // tab "Buat" di bottom nav. Karena icon tab "Buat" = transparent,
        // area klik tab sangat kecil. Listener ini memastikan klik di
        // lingkaran karamel langsung pindah ke halaman Buat.
        binding.btnNavBuatCircle.setOnClickListener {
            navController.navigate(R.id.nav_buat)
        }

        // ==========================================================
        // TAMPILKAN/SEMBUNYIKAN BOTTOM NAV BERDASARKAN DESTINATION
        // ==========================================================
        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.nav_home, R.id.nav_lemari, R.id.nav_buat,
                R.id.nav_looks, R.id.nav_profil -> {
                    binding.bottomNavWrapper.visibility = View.VISIBLE
                }
                else -> {
                    binding.bottomNavWrapper.visibility = View.GONE
                }
            }
        }

        // Cek status login saat aplikasi dibuka
        cekStatusLogin(navController)
    }

    // ==========================================================
    // FUNGSI CEK STATUS LOGIN
    // ==========================================================
    private fun cekStatusLogin(navController: androidx.navigation.NavController) {
        // Splash Fragment yang handle cek sesi
        // MainActivity hanya tampilkan/sembunyikan Bottom Nav
        // Karena startDestination = splashFragment, biarkan splash yang jalankan
        binding.bottomNavWrapper.visibility = View.GONE
    }

    /*
        Dipanggil LoginFragment setelah login sukses.
        Menampilkan Bottom Nav lalu pindah ke Home.
    */
    fun onLoginSuccess() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.fragment_container) as NavHostFragment
        val navController = navHostFragment.navController

        binding.bottomNavWrapper.visibility = View.VISIBLE
        navController.navigate(R.id.nav_home)
    }

    /*
        Dipanggil saat user logout.
        Menyembunyikan Bottom Navigation dan kembali ke Login.
    */
    fun onLogout() {
        binding.bottomNavWrapper.visibility = View.GONE
    }
}