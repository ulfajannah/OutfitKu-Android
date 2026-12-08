package com.ulfa.outfitku.ui.auth

import android.content.Context
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentRegisterBinding
import com.ulfa.outfitku.ui.MainActivity

/*
    FILE: RegisterFragment.kt
    FUNGSI: Registrasi akun baru dengan validasi lengkap, sinkronisasi displayName Firebase,
    dan pencegahan ketuk ganda.
*/
class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth

    private val prefsName = "outfitku_prefs"
    private val keyNamePrefix = "user_name_"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.tvLogin.setOnClickListener { findNavController().navigate(R.id.loginFragment) }

        binding.etConfirmPassword.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val pass = binding.etPassword.text.toString()
                val confirm = binding.etConfirmPassword.text.toString()
                binding.tilConfirmPassword.error =
                    if (confirm.isNotEmpty() && pass != confirm) getString(R.string.error_password_mismatch) else null
            }
        }

        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performRegister()
                true
            } else {
                false
            }
        }

        binding.btnRegister.setOnClickListener { performRegister() }
    }

    private fun performRegister() {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()
        val confirm = binding.etConfirmPassword.text.toString()

        if (name.isEmpty()) {
            binding.tilName.error = getString(R.string.error_name_empty)
            return
        }
        if (name.length < 2) {
            binding.tilName.error = getString(R.string.error_name_short)
            return
        }
        binding.tilName.error = null

        if (email.isEmpty()) {
            binding.tilEmail.error = getString(R.string.error_email_empty)
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = getString(R.string.error_email_invalid)
            return
        }
        binding.tilEmail.error = null

        if (password.isEmpty()) {
            binding.tilPassword.error = getString(R.string.error_password_empty)
            return
        }
        if (password.length < 6) {
            binding.tilPassword.error = getString(R.string.error_password_short)
            return
        }
        binding.tilPassword.error = null

        if (confirm.isEmpty()) {
            binding.tilConfirmPassword.error = getString(R.string.error_confirm_empty)
            return
        }
        if (password != confirm) {
            binding.tilConfirmPassword.error = getString(R.string.error_password_mismatch)
            return
        }
        binding.tilConfirmPassword.error = null

        setLoading(true)

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (!isAdded) return@addOnCompleteListener
                setLoading(false)
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val userId = user?.uid.orEmpty()
                    requireContext()
                        .getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                        .edit()
                        .putString(keyNamePrefix + userId, name)
                        .apply()

                    val profileUpdate = UserProfileChangeRequest.Builder()
                        .setDisplayName(name)
                        .build()
                    user?.updateProfile(profileUpdate)

                    (activity as? MainActivity)?.onLoginSuccess()
                } else {
                    val msg = when (task.exception) {
                        is FirebaseAuthUserCollisionException -> getString(R.string.error_email_exists)
                        is FirebaseAuthWeakPasswordException -> getString(R.string.error_password_short)
                        is FirebaseNetworkException -> getString(R.string.error_network)
                        else -> getString(R.string.error_unknown)
                    }
                    Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                }
            }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnRegister.alpha = if (isLoading) 0.5f else 1f
        binding.btnRegister.isEnabled = !isLoading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
