package com.ulfa.outfitku.ui.auth

import android.content.Context
import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.ulfa.outfitku.R
import com.ulfa.outfitku.databinding.FragmentEmailLoginBinding
import com.ulfa.outfitku.ui.MainActivity

/*
    FILE: EmailLoginFragment.kt
    FUNGSI: Halaman Login dengan Email & Password beserta fitur Ingat Saya & Lupa Password.
*/
class EmailLoginFragment : Fragment() {

    private var _binding: FragmentEmailLoginBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth

    private val prefsName = "outfitku_prefs"
    private val keyEmail = "saved_email"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEmailLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        muatEmailTersimpan()

        binding.etEmail.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) validasiEmail()
        }
        binding.etPassword.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) validasiPassword()
        }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (validasiSemua()) loginEmail()
                true
            } else {
                false
            }
        }

        binding.btnMasuk.setOnClickListener {
            if (validasiSemua()) {
                loginEmail()
            }
        }

        binding.tvLupaPassword.setOnClickListener { tampilkanDialogResetPassword() }

        binding.tvDaftar.setOnClickListener {
            findNavController().navigate(R.id.registerFragment)
        }
    }

    private fun muatEmailTersimpan() {
        val email = requireContext()
            .getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .getString(keyEmail, null)
        if (!email.isNullOrEmpty()) {
            binding.etEmail.setText(email)
            binding.cbIngat.isChecked = true
        }
    }

    private fun validasiEmail(): Boolean {
        val email = binding.etEmail.text.toString().trim()
        return when {
            email.isEmpty() -> {
                binding.tilEmail.error = getString(R.string.error_email_kosong)
                false
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.tilEmail.error = getString(R.string.error_email_tidak_valid)
                false
            }
            else -> {
                binding.tilEmail.error = null
                true
            }
        }
    }

    private fun validasiPassword(): Boolean {
        val password = binding.etPassword.text.toString()
        return when {
            password.isEmpty() -> {
                binding.tilPassword.error = getString(R.string.error_password_kosong)
                false
            }
            password.length < 6 -> {
                binding.tilPassword.error = getString(R.string.error_password_terlalu_pendek)
                false
            }
            else -> {
                binding.tilPassword.error = null
                true
            }
        }
    }

    private fun validasiSemua(): Boolean {
        val emailOk = validasiEmail()
        val passwordOk = validasiPassword()
        return emailOk && passwordOk
    }

    private fun loginEmail() {
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString()

        setLoading(true)

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (!isAdded) return@addOnCompleteListener
                setLoading(false)
                if (task.isSuccessful) {
                    val prefs = requireContext().getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        if (binding.cbIngat.isChecked) putString(keyEmail, email) else remove(keyEmail)
                        val uid = auth.currentUser?.uid.orEmpty()
                        val displayName = auth.currentUser?.displayName
                        if (uid.isNotEmpty() && !displayName.isNullOrBlank() &&
                            prefs.getString("user_name_$uid", null).isNullOrBlank()
                        ) {
                            putString("user_name_$uid", displayName)
                        }
                        apply()
                    }
                    (activity as? MainActivity)?.onLoginSuccess()
                } else {
                    val pesan = petaPesanError(task.exception)
                    Snackbar.make(binding.root, pesan, Snackbar.LENGTH_LONG).show()
                }
            }
    }

    private fun petaPesanError(e: Exception?): String {
        return when (e) {
            is FirebaseAuthInvalidUserException -> getString(R.string.error_email_belum_terdaftar)
            is FirebaseAuthInvalidCredentialsException -> getString(R.string.error_email_atau_password_salah)
            is FirebaseNetworkException -> getString(R.string.error_tidak_ada_internet)
            else -> getString(R.string.error_tidak_diketahui)
        }
    }

    private fun tampilkanDialogResetPassword() {
        val container = FrameLayout(requireContext()).apply {
            setPadding(56, 24, 56, 8)
        }
        val til = TextInputLayout(requireContext()).apply {
            hint = getString(R.string.hint_email)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val input = TextInputEditText(til.context).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(binding.etEmail.text)
        }
        til.addView(input)
        container.addView(til)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_reset_password)
            .setMessage(R.string.desc_reset_password)
            .setView(container)
            .setPositiveButton(R.string.btn_kirim_reset) { _, _ ->
                val email = input.text.toString().trim()
                if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Snackbar.make(binding.root, getString(R.string.error_email_tidak_valid), Snackbar.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                kirimResetPassword(email)
            }
            .setNegativeButton(R.string.btn_batal, null)
            .show()
    }

    private fun kirimResetPassword(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (!isAdded) return@addOnCompleteListener
                if (task.isSuccessful) {
                    Snackbar.make(binding.root, getString(R.string.msg_reset_terkirim, email), Snackbar.LENGTH_LONG).show()
                } else {
                    Snackbar.make(binding.root, petaPesanError(task.exception), Snackbar.LENGTH_LONG).show()
                }
            }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnMasuk.alpha = if (isLoading) 0.5f else 1f
        binding.btnMasuk.isEnabled = !isLoading
        binding.etEmail.isEnabled = !isLoading
        binding.etPassword.isEnabled = !isLoading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
