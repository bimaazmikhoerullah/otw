package com.example.otwin.ui.booking

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.data.ValidationUtils
import com.example.otwin.databinding.ActivityVerifikasiJaminanBinding
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.UserProfile
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StatusBadgeHelper
import kotlinx.coroutines.launch
import java.io.File

class VerifikasiJaminanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVerifikasiJaminanBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var repository: FirestoreRepository

    private var currentUserId: String = ""
    private var currentProfile: UserProfile? = null
    private var isBookingFlow: Boolean = false
    private var pendingCameraDocType: String = FirestoreRepository.DOC_TYPE_KTP
    private var pendingCameraUri: Uri? = null

    private val pickKtpGallery = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadDocument(FirestoreRepository.DOC_TYPE_KTP, uri)
    }

    private val pickSimGallery = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadDocument(FirestoreRepository.DOC_TYPE_SIM, uri)
    }

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            uploadDocument(pendingCameraDocType, uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        repository = FirestoreRepository(applicationContext)

        val user = authRepository.currentUser()
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        currentUserId = user.uid
        isBookingFlow = intent.getBooleanExtra(EXTRA_BOOKING_FLOW, false)

        binding = ActivityVerifikasiJaminanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerVerify,
            title = getString(R.string.verify_title),
            stepLabel = if (isBookingFlow) "Langkah 2/3" else null,
            onBackClick = { finish() }
        )

        binding.btnKtpGallery.setOnClickListener { pickKtpGallery.launch("image/*") }
        binding.btnSimGallery.setOnClickListener { pickSimGallery.launch("image/*") }
        binding.btnKtpCamera.setOnClickListener { launchCameraFor(FirestoreRepository.DOC_TYPE_KTP) }
        binding.btnSimCamera.setOnClickListener { launchCameraFor(FirestoreRepository.DOC_TYPE_SIM) }
        binding.btnSubmitVerification.setOnClickListener { submitVerification() }

        observeProfile()
    }

    private fun observeProfile() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeUserProfile(currentUserId).collect { profile ->
                    currentProfile = profile
                    bindProfileState(profile)
                }
            }
        }
    }

    private fun bindProfileState(profile: UserProfile?) {
        if (profile == null) return

        if (binding.etNik.text.isNullOrBlank() && profile.nik.isNotBlank()) {
            binding.etNik.setText(profile.nik)
        }
        if (binding.etSimNumber.text.isNullOrBlank() && profile.simNumber.isNotBlank()) {
            binding.etSimNumber.setText(profile.simNumber)
        }

        StatusBadgeHelper.applyDocumentStatus(binding.tvKtpStatusBadge, profile.ktpStatus)
        StatusBadgeHelper.applyDocumentStatus(binding.tvSimStatusBadge, profile.simStatus)

        val uploadedCount = listOf(profile.hasKtpUploaded, profile.hasSimUploaded).count { it }
        binding.tvVerifyCompleteness.text = "$uploadedCount/2 Dokumen terunggah"

        if (profile.hasKtpUploaded) {
            binding.layoutKtpPlaceholder.visibility = View.GONE
            binding.ivKtpPreview.visibility = View.VISIBLE
            binding.ivKtpPreview.load(profile.ktpImageUrl) { crossfade(true) }
            binding.tvKtpFileName.visibility = View.VISIBLE
            binding.tvKtpFileName.text = profile.ktpFileName.ifBlank { "Foto KTP terunggah" }
            binding.btnKtpGallery.text = "Ganti dari Galeri"
        } else {
            binding.layoutKtpPlaceholder.visibility = View.VISIBLE
            binding.ivKtpPreview.visibility = View.GONE
            binding.tvKtpFileName.visibility = View.GONE
            binding.btnKtpGallery.setText(R.string.action_choose_gallery)
        }

        if (profile.hasSimUploaded) {
            binding.layoutSimPlaceholder.visibility = View.GONE
            binding.ivSimPreview.visibility = View.VISIBLE
            binding.ivSimPreview.load(profile.simImageUrl) { crossfade(true) }
            binding.tvSimFileName.visibility = View.VISIBLE
            binding.tvSimFileName.text = profile.simFileName.ifBlank { "Foto SIM A terunggah" }
            binding.btnSimGallery.text = "Ganti dari Galeri"
        } else {
            binding.layoutSimPlaceholder.visibility = View.VISIBLE
            binding.ivSimPreview.visibility = View.GONE
            binding.tvSimFileName.visibility = View.GONE
            binding.btnSimGallery.setText(R.string.action_choose_gallery)
        }
    }

    private fun launchCameraFor(docType: String) {
        val file = File(cacheDir, "${docType}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        pendingCameraDocType = docType
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    private fun uploadDocument(docType: String, uri: Uri) {
        setDocUploading(docType, true)
        lifecycleScope.launch {
            val res = repository.uploadGuaranteeDocument(currentUserId, docType, uri)
            setDocUploading(docType, false)
            res.onSuccess { uploaded ->
                val label = if (docType == FirestoreRepository.DOC_TYPE_KTP) "KTP" else "SIM A"
                Toast.makeText(
                    this@VerifikasiJaminanActivity,
                    "$label berhasil diunggah (${uploaded.fileName}). Menunggu verifikasi admin.",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@VerifikasiJaminanActivity,
                    err.message ?: "Gagal mengunggah dokumen.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun setDocUploading(docType: String, uploading: Boolean) {
        if (docType == FirestoreRepository.DOC_TYPE_KTP) {
            binding.progressKtpUpload.visibility = if (uploading) View.VISIBLE else View.GONE
            binding.btnKtpGallery.isEnabled = !uploading
            binding.btnKtpCamera.isEnabled = !uploading
        } else {
            binding.progressSimUpload.visibility = if (uploading) View.VISIBLE else View.GONE
            binding.btnSimGallery.isEnabled = !uploading
            binding.btnSimCamera.isEnabled = !uploading
        }
    }

    private fun submitVerification() {
        val nik = binding.etNik.text?.toString().orEmpty().trim()
        val simNumber = binding.etSimNumber.text?.toString().orEmpty().trim()

        val nikErr = ValidationUtils.validateNik(nik)
        val simErr = ValidationUtils.validateSimNumber(simNumber)
        binding.tilNik.error = nikErr
        binding.tilSimNumber.error = simErr
        if (nikErr != null || simErr != null) return

        val profile = currentProfile
        if (profile == null || !profile.hasKtpUploaded || !profile.hasSimUploaded) {
            Toast.makeText(
                this,
                "Foto KTP dan foto SIM A wajib diunggah keduanya.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!binding.cbVerifyDeclaration.isChecked) {
            Toast.makeText(
                this,
                "Centang pernyataan keaslian dokumen terlebih dahulu.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        binding.btnSubmitVerification.isEnabled = false
        lifecycleScope.launch {
            val res = repository.submitGuaranteeVerification(currentUserId, nik, simNumber)
            binding.btnSubmitVerification.isEnabled = true
            res.onSuccess {
                if (isBookingFlow) {
                    val confirmIntent = Intent(
                        this@VerifikasiJaminanActivity,
                        KonfirmasiSewaActivity::class.java
                    ).apply {
                        putExtra(
                            DetailArmadaActivity.EXTRA_VEHICLE_ID,
                            intent.getStringExtra(DetailArmadaActivity.EXTRA_VEHICLE_ID)
                        )
                        putExtra(
                            DetailArmadaActivity.EXTRA_START_DATE,
                            intent.getStringExtra(DetailArmadaActivity.EXTRA_START_DATE)
                        )
                        putExtra(
                            DetailArmadaActivity.EXTRA_END_DATE,
                            intent.getStringExtra(DetailArmadaActivity.EXTRA_END_DATE)
                        )
                        putExtra(
                            DetailArmadaActivity.EXTRA_DAYS,
                            intent.getIntExtra(DetailArmadaActivity.EXTRA_DAYS, 1)
                        )
                    }
                    startActivity(confirmIntent)
                } else {
                    Toast.makeText(
                        this@VerifikasiJaminanActivity,
                        "Dokumen jaminan tersimpan dengan status Menunggu verifikasi admin.",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }
            }.onFailure { err ->
                Toast.makeText(
                    this@VerifikasiJaminanActivity,
                    err.message ?: "Gagal menyimpan data verifikasi.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    companion object {
        const val EXTRA_BOOKING_FLOW = "extra_booking_flow"
    }
}
