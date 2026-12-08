package com.ulfa.outfitku.ui.profil

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentEditProfilBinding

/*
    FILE: EditProfilFragment.kt
    FUNGSI: Otak halaman Edit Profil.
    Memungkinkan user mengubah nama tampilannya.

    CATATAN PENTING:
    - Email TIDAK bisa diubah langsung dari sini karena Firebase
      memerlukan re-authentication (user harus login ulang dengan
      password lama). Untuk UAS ini, email hanya ditampilkan sebagai info.
    - Nama disimpan di SharedPreferences dengan kunci "user_name_<uid>".
    - Setelah nama berubah, semua layar yang membaca nama (Home, Profil)
      akan otomatis menampilkan nama baru saat dibuka kembali.

    VALIDASI:
    - Nama tidak boleh kosong.
    - Nama minimal 2 karakter.
    - Nama maksimal 30 karakter (agar tidak terlalu panjang di UI).

    ALUR:
    1. Fragment dibuka -> tampilkan email user + nama saat ini di form.
    2. User edit nama -> klik Simpan.
    3. Validasi -> jika gagal, tampilkan error di kolom.
    4. Jika lolos -> simpan ke SharedPreferences -> kembali ke Profil.
*/
class EditProfilFragment : Fragment() {

    private var _binding: FragmentEditProfilBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private var userId: String = ""

    private val PREFS = "outfitku_prefs"
    private val KEY_NAME_PREFIX = "user_name_"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditProfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        userId = auth.currentUser?.uid ?: ""

        if (userId.isEmpty()) {
            findNavController().navigateUp()
            return
        }

        // 1. Tombol back
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        // 2. Tampilkan email user (readonly)
        val email = auth.currentUser?.email ?: ""
        binding.tvEmail.text = email

        // 3. Isi form dengan nama saat ini (jika ada)
        val namaSaatIni = requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_NAME_PREFIX + userId, "") ?: ""
        binding.etNama.setText(namaSaatIni)

        // 4. Validasi real-time saat user mengetik
        binding.etNama.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                validasiNama()
            }
        }

        // 5. Tombol simpan
        binding.btnSimpan.setOnClickListener {
            if (validasiNama()) {
                simpanPerubahan()
            }
        }
    }

    /*
        VALIDASI NAMA:
        - Tidak boleh kosong
        - Minimal 2 karakter
        - Maksimal 30 karakter
        Return: true jika valid, false jika ada error
    */
    private fun validasiNama(): Boolean {
        val nama = binding.etNama.text.toString().trim()

        return when {
            nama.isEmpty() -> {
                binding.tilNama.error = getString(R.string.error_nama_kosong)
                false
            }
            nama.length < 2 -> {
                binding.tilNama.error = getString(R.string.error_nama_terlalu_pendek)
                false
            }
            nama.length > 30 -> {
                binding.tilNama.error = getString(R.string.error_nama_terlalu_panjang)
                false
            }
            else -> {
                binding.tilNama.error = null
                true
            }
        }
    }

    /*
        SIMPAN PERUBAHAN:
        1. Tampilkan loading.
        2. Simpan nama baru ke SharedPreferences.
        3. Tampilkan pesan sukses.
        4. Kembali ke halaman Profil.
    */
    private fun simpanPerubahan() {
        val namaBaru = binding.etNama.text.toString().trim()

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSimpan.isEnabled = false

        // Simpan ke SharedPreferences (sinkron agar langsung terbaca)
        requireContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAME_PREFIX + userId, namaBaru)
            .apply()

        // Simulasi delay singkat agar loading terlihat (UX)
        binding.root.postDelayed({
            binding.progressBar.visibility = View.GONE
            binding.btnSimpan.isEnabled = true

            Snackbar.make(
                binding.root,
                getString(R.string.msg_profil_disimpan),
                Snackbar.LENGTH_SHORT
            ).show()

            // Kembali ke Profil
            findNavController().navigateUp()
        }, 500)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}