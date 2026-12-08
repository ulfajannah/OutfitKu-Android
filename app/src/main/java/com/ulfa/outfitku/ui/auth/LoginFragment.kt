package com.ulfa.outfitku.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentLoginBinding
import com.ulfa.outfitku.ui.MainActivity

/*
    FILE: LoginFragment.kt
    FUNGSI: Layar autentikasi utama dengan Google Sign-In serta navigasi ke Login Email & Daftar.
*/
class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var googleClient: GoogleSignInClient
    private lateinit var googleLauncher: ActivityResultLauncher<Intent>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleClient = GoogleSignIn.getClient(requireContext(), gso)

        googleLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                handleGoogle(result.data)
            } else {
                setLoading(false)
            }
        }

        binding.btnGoogle.setOnClickListener {
            setLoading(true)
            googleLauncher.launch(googleClient.signInIntent)
        }

        binding.btnLoginEmail.setOnClickListener {
            findNavController().navigate(R.id.emailLoginFragment)
        }

        binding.tvRegister.setOnClickListener {
            findNavController().navigate(R.id.registerFragment)
        }
    }

    private fun handleGoogle(data: Intent?) {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val acc = task.getResult(ApiException::class.java)
            val token = acc.idToken
            if (token == null) {
                setLoading(false)
                Snackbar.make(binding.root, getString(R.string.error_google_failed), Snackbar.LENGTH_LONG).show()
                return
            }
            firebaseGoogle(token, acc.displayName)
        } catch (e: ApiException) {
            Log.e("OUTFITKU_AUTH", "ApiException ${e.statusCode}: ${e.message}", e)
            setLoading(false)
            Snackbar.make(binding.root, getString(R.string.error_google_failed), Snackbar.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.e("OUTFITKU_AUTH", "Unexpected auth error: ${e.message}", e)
            setLoading(false)
            Snackbar.make(binding.root, getString(R.string.error_unknown), Snackbar.LENGTH_LONG).show()
        }
    }

    private fun firebaseGoogle(idToken: String, displayName: String?) {
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(cred).addOnCompleteListener { task ->
            setLoading(false)
            if (task.isSuccessful) {
                val uid = auth.currentUser?.uid.orEmpty()
                val nama = displayName?.takeIf { it.isNotBlank() }
                    ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                if (uid.isNotEmpty() && nama != null) {
                    val prefs = requireContext().getSharedPreferences("outfitku_prefs", Context.MODE_PRIVATE)
                    if (prefs.getString("user_name_$uid", null).isNullOrBlank()) {
                        prefs.edit().putString("user_name_$uid", nama).apply()
                    }
                }
                (activity as? MainActivity)?.onLoginSuccess()
            } else {
                Snackbar.make(binding.root, getString(R.string.error_unknown), Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnGoogle.alpha = if (isLoading) 0.6f else 1f
        binding.btnGoogle.isEnabled = !isLoading
        binding.btnLoginEmail.isEnabled = !isLoading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
