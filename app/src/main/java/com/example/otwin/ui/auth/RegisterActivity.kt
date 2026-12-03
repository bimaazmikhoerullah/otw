package com.example.otwin.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.data.ValidationUtils
import com.example.otwin.databinding.ActivityRegisterBinding
import com.example.otwin.ui.common.HeaderHelper
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var firestoreRepository: FirestoreRepository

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
                else -> "Gagal mendaftar Google (Code ${e.statusCode}): ${e.localizedMessage ?: "Terjadi kesalahan."}"
            }
            showError(msg)
        } catch (e: Exception) {
            setLoading(false)
            showError("Pemilihan akun Google dibatalkan.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository(applicationContext)
        firestoreRepository = FirestoreRepository(applicationContext)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerRegister,
            title = getString(R.string.register_title),
            onBackClick = { finish() }
        )

        if (!authRepository.isFirebaseConfigured()) {
            showError(
                "Konfigurasi Firebase (google-services.json) belum ditemukan pada modul app/. Tambahkan google-services.json sebelum mendaftar."
            )
        }

        binding.btnRegisterSubmit.setOnClickListener { submitRegister() }
        binding.btnGoogleRegister.setOnClickListener { launchGoogleSignIn() }
        binding.btnGoToLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun launchGoogleSignIn() {
        setLoading(true)
        hideError()

        val webClientId = runCatching {
            getString(R.string.default_web_client_id).trim()
        }.getOrDefault("639129995825-m0ak50hs6vlt4dijb6k5e8nhqnt4c1eu.apps.googleusercontent.com")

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
                val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }.onFailure { err ->
                showError(err.message ?: "Gagal mendaftar dengan akun Google.")
            }
        }
    }

    private fun submitRegister() {
        val fullName = binding.etRegisterFullName.text?.toString().orEmpty().trim()
        val email = binding.etRegisterEmail.text?.toString().orEmpty().trim()
        val phone = binding.etRegisterPhone.text?.toString().orEmpty().trim()
        val password = binding.etRegisterPassword.text?.toString().orEmpty()
        val acceptedTerms = binding.cbRegisterTerms.isChecked

        val nameErr = ValidationUtils.validateFullName(fullName)
        val emailErr = ValidationUtils.validateEmail(email)
        val phoneErr = ValidationUtils.validatePhone(phone)
        val passErr = ValidationUtils.validatePassword(password, isRegistration = true)

        binding.tilRegisterFullName.error = nameErr
        binding.tilRegisterEmail.error = emailErr
        binding.tilRegisterPhone.error = phoneErr
        binding.tilRegisterPassword.error = passErr

        if (nameErr != null || emailErr != null || phoneErr != null || passErr != null) {
            return
        }
        if (!acceptedTerms) {
            showError("Setujui Syarat & Ketentuan serta Kebijakan Privasi OTW.in untuk melanjutkan.")
            return
        }

        setLoading(true)
        hideError()

        lifecycleScope.launch {
            val result = authRepository.registerWithEmail(
                fullName = fullName,
                email = email,
                phone = phone,
                password = password,
                firestoreRepository = firestoreRepository
            )
            setLoading(false)
            result.onSuccess {
                val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }.onFailure { err ->
                showError(err.message ?: "Pendaftaran gagal. Silakan coba lagi.")
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressRegister.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnRegisterSubmit.isEnabled = !loading
        binding.btnGoogleRegister.isEnabled = !loading
        binding.btnGoToLogin.isEnabled = !loading
    }

    private fun showError(message: String) {
        binding.bannerRegisterError.visibility = View.VISIBLE
        binding.tvRegisterError.text = message
    }

    private fun hideError() {
        binding.bannerRegisterError.visibility = View.GONE
    }
}
