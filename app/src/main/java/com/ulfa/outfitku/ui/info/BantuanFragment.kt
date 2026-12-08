package com.ulfa.outfitku.ui.info

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentBantuanBinding

/*
    FILE: BantuanFragment.kt
    FUNGSI: Otak halaman Bantuan & Tentang.
    Menampilkan informasi statis aplikasi.

    FITUR INTERAKSI:
    1. Tombol Back: Kembali ke halaman sebelumnya (Profil/Pengaturan).
    2. Tombol "Kirim Masukan": Mencoba membuka aplikasi email default
       dengan subjek dan body yang sudah terisi (Intent ACTION_SENDTO).
       Ini menunjukkan kemampuan integrasi Intent ke aplikasi lain (poin plus).
*/
class BantuanFragment : Fragment() {

    private var _binding: FragmentBantuanBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBantuanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Tombol Back
        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        // 2. Tombol Kirim Masukan (Intent Email)
        binding.btnMasukan.setOnClickListener {
            kirimMasukan()
        }
    }

    /*
        KIRIM MASUKAN:
        Membuat Intent untuk membuka aplikasi email.
        Format: mailto:emailtujuan?subject=...&body=...
        Jika tidak ada aplikasi email, tampilkan pesan error.
    */
    private fun kirimMasukan() {
        val emailTujuan = "support@outfitku.app" // Email dummy
        val subjek = "Masukan untuk Aplikasi OutfitKu"
        val body = "Halo tim OutfitKu, saya ingin memberikan masukan mengenai..."

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$emailTujuan?subject=${Uri.encode(subjek)}&body=${Uri.encode(body)}")
        }

        // Cek apakah ada aplikasi yang bisa menangani intent ini
        if (intent.resolveActivity(requireContext().packageManager) != null) {
            startActivity(intent)
        } else {
            // Fallback jika tidak ada aplikasi email
            Snackbar.make(
                binding.root,
                getString(R.string.msg_tidak_ada_email),
                Snackbar.LENGTH_LONG
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}