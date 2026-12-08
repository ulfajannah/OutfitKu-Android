package com.ulfa.outfitku.ui.profil

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.data.local.repository.ClothingRepository
import com.ulfa.outfitku.databinding.FragmentProfilBinding
import com.ulfa.outfitku.ui.MainActivity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/*
    FILE: ProfilFragment.kt
    FUNGSI: Otak halaman Profil.
    Tugasnya:
    1. Tampilkan nama & email user dari Firebase + SharedPreferences.
    2. Tampilkan avatar dengan inisial nama.
    3. Hitung & tampilkan statistik: Total Pakaian, Favorit, Total Pemakaian.
    4. Menu Statistik, Pengingat, Keamanan, Tentang.
    5. Tombol Logout: konfirmasi → hapus sesi Firebase → kembali ke Login.
*/
class ProfilFragment : Fragment() {

    private var _binding: FragmentProfilBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var repo: ClothingRepository
    private var userId: String = ""

    private val PREFS = "outfitku_prefs"
    private val KEY_NAME_PREFIX = "user_name_"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        userId = auth.currentUser?.uid ?: ""
        repo = ClothingRepository.dapatkan(requireContext())

        if (userId.isEmpty()) {
            findNavController().navigate(R.id.loginFragment)
            return
        }

        // 1. Tampilkan info profil
        tampilkanProfil()

        // 2. Klik kartu profil -> buka Edit Profil
        binding.cardProfil.setOnClickListener {
            findNavController().navigate(R.id.editProfilFragment)
        }

        // 3. Muat statistik
        muatStatistik()

        // 4. Menu Statistik -> halaman Statistik
        binding.menuStatistik.setOnClickListener {
            findNavController().navigate(R.id.statistikFragment)
        }

        // 5. Menu Pengaturan Notifikasi -> buka halaman Pengingat
        binding.menuNotifikasi.setOnClickListener {
            findNavController().navigate(R.id.pengingatFragment)
        }

        // 6. Menu Tentang Aplikasi -> halaman Bantuan
        binding.menuTentang.setOnClickListener {
            findNavController().navigate(R.id.bantuanFragment)
        }

        // 7. Menu Keamanan Akun -> dialog ubah password
        binding.menuKeamanan.setOnClickListener { tampilkanDialogUbahPassword() }

        // 8. Ikon pengaturan header -> halaman Pengaturan
        binding.ivPengaturan.setOnClickListener {
            findNavController().navigate(R.id.pengaturanFragment)
        }

        // 9. Tombol Logout
        binding.btnLogout.setOnClickListener { tampilkanDialogLogout() }
    }

    /*
        TAMPILKAN PROFIL:
        - Ambil nama dari SharedPreferences (disimpan saat Register).
        - Ambil email dari Firebase Auth.
        - Avatar = inisial nama (huruf pertama, uppercase).
        - Tambahkan info tanggal bergabung dari metadata Firebase.
    */
    private fun tampilkanProfil() {
        val nama = requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NAME_PREFIX + userId, "User") ?: "User"
        val email = auth.currentUser?.email ?: ""

        binding.tvNama.text = nama
        binding.tvEmail.text = email

        // Avatar: inisial nama (huruf pertama, uppercase)
        val inisial = nama.take(1).uppercase()
        binding.tvAvatar.text = inisial

        // Info tanggal bergabung dari metadata Firebase
        val metadata = auth.currentUser?.metadata
        val tanggalBergabung = metadata?.creationTimestamp
        if (tanggalBergabung != null && tanggalBergabung > 0) {
            val formatTanggal = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale("id", "ID"))
            val tanggal = java.util.Date(tanggalBergabung)
            binding.tvEmail.text = "$email\nBergabung sejak ${formatTanggal.format(tanggal)}"
        }
    }

    /*
        MUAT STATISTIK:
        - Total Pakaian: dari Repository.
        - Favorit & Total Pemakaian: hitung manual dari daftar pakaian.
    */
    private fun muatStatistik() {
        viewLifecycleOwner.lifecycleScope.launch {
            repo.hitungTotal(userId).collectLatest { total ->
                binding.tvTotalPakaian.text = total.toString()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repo.ambilSemua(userId).collectLatest { daftar ->
                val favorit = daftar.count { it.isFavorite }
                val totalPakai = daftar.sumOf { it.wearCount }

                binding.tvTotalFavorit.text = favorit.toString()
                binding.tvTotalPakai.text = totalPakai.toString()
            }
        }
    }

    /*
        DIALOG UBAH PASSWORD:
        Kirim email reset password via Firebase.
        Hanya muncul untuk akun email (bukan Google).
    */
    private fun tampilkanDialogUbahPassword() {
        val email = auth.currentUser?.email ?: ""
        if (email.isEmpty()) {
            Snackbar.make(binding.root, "Email tidak ditemukan", Snackbar.LENGTH_SHORT).show()
            return
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_ubah_password)
            .setMessage(getString(R.string.desc_ubah_password, email))
            .setPositiveButton(R.string.btn_kirim_reset) { _, _ ->
                auth.sendPasswordResetEmail(email)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Snackbar.make(
                                binding.root,
                                getString(R.string.msg_reset_terkirim, email),
                                Snackbar.LENGTH_LONG
                            ).show()
                        } else {
                            Snackbar.make(
                                binding.root,
                                "Gagal mengirim: ${task.exception?.message}",
                                Snackbar.LENGTH_LONG
                            ).show()
                        }
                    }
            }
            .setNegativeButton(R.string.btn_batal, null)
            .show()
    }

    /*
        DIALOG LOGOUT:
        Konfirmasi sebelum logout untuk mencegah klik tidak sengaja.
    */
    private fun tampilkanDialogLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_konfirmasi_logout)
            .setMessage(R.string.msg_konfirmasi_logout)
            .setPositiveButton(R.string.btn_ya_logout) { _, _ ->
                lakukanLogout()
            }
            .setNegativeButton(R.string.btn_tidak, null)
            .show()
    }

    /*
        LOGOUT:
        1. Hapus sesi Firebase.
        2. Sembunyikan Bottom Navigation (panggil fungsi di MainActivity).
        3. Navigasi ke LoginFragment dengan reset back stack via NavOptions.Builder.
        4. Tampilkan pesan "Sampai jumpa lagi!".
    */
    private fun lakukanLogout() {
        // 1. Hapus sesi Firebase
        auth.signOut()

        // 2. Sembunyikan Bottom Navigation di MainActivity
        (activity as? MainActivity)?.onLogout()

        // 3. Navigasi ke Login dengan reset back stack
        val navOptions = NavOptions.Builder()
            .setPopUpTo(R.id.nav_graph, inclusive = true)
            .build()
        findNavController().navigate(R.id.loginFragment, null, navOptions)

        // 4. Pesan sukses
        Snackbar.make(binding.root, getString(R.string.msg_logout), Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}