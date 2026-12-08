package com.ulfa.outfitku.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentSplashBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
    FILE: SplashFragment.kt
    FUNGSI: Menampilkan layar pembuka editorial lalu mengecek sesi Firebase secara aman
    memakai viewLifecycleOwner.lifecycleScope agar tidak terjadi kebocoran memori.
*/
class SplashFragment : Fragment() {

    private var _binding: FragmentSplashBinding? = null
    private val binding get() = _binding!!

    private val durasiSplashMs = 1200L
    private lateinit var auth: FirebaseAuth

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSplashBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()

        viewLifecycleOwner.lifecycleScope.launch {
            delay(durasiSplashMs)
            cekDanNavigasi()
        }
    }

    private fun cekDanNavigasi() {
        if (!isAdded) return
        val navController = findNavController()
        val tujuan = if (auth.currentUser != null) R.id.nav_home else R.id.loginFragment
        val navOptions = NavOptions.Builder()
            .setPopUpTo(R.id.splashFragment, inclusive = true)
            .build()
        navController.navigate(tujuan, null, navOptions)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
