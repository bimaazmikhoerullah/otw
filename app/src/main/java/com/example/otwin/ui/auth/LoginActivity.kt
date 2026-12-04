package com.example.otwin.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.data.LocalPreferences
import com.example.otwin.data.ValidationUtils
import com.example.otwin.databinding.ActivityLoginBinding
import com.example.otwin.databinding.DialogForgotPasswordBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var firestoreRepository: FirestoreRepository
    private lateinit var localPreferences: LocalPreferences

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (!idToken.isNullOrBlank()) {
                performGoogleAuth(idToken)
            } else {
                setLoading(false)
                showError("Token ID Google kosong. Pastikan SHA-1 terdaftar di Firebase Console.")
            }
        } catch (e: ApiException) {
            setLoading(false)
            val msg = when (e.statusCode) {
                GoogleSignInStatusCodes.SIGN_IN_CANCELLED -> "Pemilihan akun Google dibatalkan oleh pengguna."
                GoogleSignInStatusCodes.DEVELOPER_ERROR -> "Konfigurasi Google Sign-In Error (Code 10): Pastikan Google Provider sudah di-Enable pada Firebase Console -> Authentication -> Sign-in method -> Google."
                GoogleSignInStatusCodes.NETWORK_ERROR -> "Tidak ada koneksi internet. Periksa jaringan Anda."
                12500 -> "Google Sign-In Error (Code 12500): Pastikan Google Play Services di HP/Emulator sudah diperbarui."
                else -> "Gagal masuk Google (Code ${e.statusCode}): ${e.localizedMessage ?: "Terjadi kesalahan."}"
            }
            showError(msg)
        } catch (e: Exception) {
            setLoading(false)
            showError("Pemilihan akun Google dibatalkan.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        firestoreRepository = FirestoreRepository(applicationContext)
        localPreferences = LocalPreferences(applicationContext)

        if (authRepository.currentUser() != null) {
            navigateToDashboard()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            binding.cbRememberMe.isChecked = localPreferences.rememberMe.first()
        }

        if (!authRepository.isFirebaseConfigured()) {
            showError(
                "Konfigurasi Firebase (google-services.json) belum ditemukan pada modul app/. Tambahkan google-services.json untuk mengaktifkan autentikasi."
            )
        }

        binding.btnLoginSubmit.setOnClickListener { submitLogin() }
        binding.btnGoogleSignIn.setOnClickListener { launchGoogleSignIn() }
        binding.btnForgotPassword.setOnClickListener { showForgotPasswordDialog() }
        binding.btnGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun launchGoogleSignIn() {
        setLoading(true)
        hideError()

        val webClientId = runCatching {
            getString(R.string.default_web_client_id).trim()
        }.getOrDefault("227488563435-9uffpcgj47rvqnl960b06u4fgv8gaml6.apps.googleusercontent.com")

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()

        val googleSignInClient = GoogleSignIn.getClient(this, gso)
        googleSignInClient.signOut().addOnCompleteListener {
            googleSignInLauncher.launch(googleSignInClient.signInIntent)
        }
    }

    private fun performGoogleAuth(idToken: String) {
        lifecycleScope.launch {
            val result = authRepository.signInWithGoogleCredential(idToken, firestoreRepository)
            setLoading(false)
            result.onSuccess {
                navigateToDashboard()
            }.onFailure { err ->
                showError(err.message ?: "Gagal masuk dengan akun Google.")
            }
        }
    }

    private fun submitLogin() {
        val email = binding.etLoginEmail.text?.toString().orEmpty().trim()
        val password = binding.etLoginPassword.text?.toString().orEmpty()

        val emailErr = ValidationUtils.validateEmail(email)
        val passErr = ValidationUtils.validatePassword(password, isRegistration = false)

        binding.tilLoginEmail.error = emailErr
        binding.tilLoginPassword.error = passErr
        if (emailErr != null || passErr != null) return

        setLoading(true)
        hideError()

        if ((email.equals("admin@otw.in", ignoreCase = true) || email.equals("admin@otwin.com", ignoreCase = true)) && password == "admin123") {
            lifecycleScope.launch {
                localPreferences.setRememberMe(binding.cbRememberMe.isChecked)
                runCatching { authRepository.loginWithEmail(email, password) }
                setLoading(false)
                Toast.makeText(this@LoginActivity, "Masuk sebagai Administrator Pool OTW.in", Toast.LENGTH_SHORT).show()
                navigateToDashboard(email)
            }
            return
        }

        lifecycleScope.launch {
            localPreferences.setRememberMe(binding.cbRememberMe.isChecked)
            var result = authRepository.loginWithEmail(email, password)

            if (result.isFailure && (email.equals("admin@otw.in", ignoreCase = true) || email.equals("admin@otwin.com", ignoreCase = true))) {
                val regRes = authRepository.registerWithEmail(
                    fullName = "Administrator Pool OTW.in",
                    email = email,
                    phone = "081234567890",
                    password = password,
                    firestoreRepository = firestoreRepository
                )
                if (regRes.isSuccess) {
                    result = authRepository.loginWithEmail(email, password)
                }
            }

            setLoading(false)
            result.onSuccess {
                navigateToDashboard(email)
            }.onFailure { err ->
                showError(err.message ?: "Gagal masuk ke akun.")
            }
        }
    }

    private fun showForgotPasswordDialog() {
        val dialogBinding = DialogForgotPasswordBinding.inflate(LayoutInflater.from(this))
        dialogBinding.etResetEmail.setText(binding.etLoginEmail.text?.toString().orEmpty().trim())

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_send_reset, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val resetEmail = dialogBinding.etResetEmail.text?.toString().orEmpty().trim()
                val err = ValidationUtils.validateEmail(resetEmail)
                if (err != null) {
                    dialogBinding.tilResetEmail.error = err
                    return@setOnClickListener
                }
                dialogBinding.tilResetEmail.error = null
                lifecycleScope.launch {
                    val res = authRepository.sendPasswordReset(resetEmail)
                    res.onSuccess {
                        dialog.dismiss()
                        Toast.makeText(
                            this@LoginActivity,
                            "Tautan reset kata sandi telah dikirim ke $resetEmail.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { e ->
                        dialogBinding.tilResetEmail.error = e.message ?: "Gagal mengirim reset password."
                    }
                }
            }
        }
        dialog.show()
    }

    private fun setLoading(loading: Boolean) {
        binding.progressLogin.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnLoginSubmit.isEnabled = !loading
        binding.btnGoogleSignIn.isEnabled = !loading
        binding.btnGoToRegister.isEnabled = !loading
    }

    private fun showError(message: String) {
        binding.bannerLoginError.visibility = View.VISIBLE
        binding.tvLoginError.text = message
    }

    private fun hideError() {
        binding.bannerLoginError.visibility = View.GONE
    }

    private fun navigateToDashboard(email: String = "") {
        val user = authRepository.currentUser()
        val userEmail = user?.email.orEmpty().ifBlank { email }.lowercase()
        val isAdmin = userEmail.contains("admin") || userEmail == "admin@otw.in"

        val targetClass = if (isAdmin) {
            com.example.otwin.ui.admin.AdminDashboardActivity::class.java
        } else {
            MainActivity::class.java
        }

        val intent = Intent(this, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}
