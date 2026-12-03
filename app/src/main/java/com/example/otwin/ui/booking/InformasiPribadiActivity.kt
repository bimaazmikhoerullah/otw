package com.example.otwin.ui.booking

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.data.ValidationUtils
import com.example.otwin.databinding.ActivityInformasiPribadiBinding
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.UserProfile
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class InformasiPribadiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityInformasiPribadiBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var firestoreRepository: FirestoreRepository

    private var selectedKtpUri: Uri? = null
    private var selectedSimUri: Uri? = null
    private var selectedSelfieUri: Uri? = null

    private val pickKtpLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedKtpUri = uri
            binding.tvKtpStatus.text = "Foto KTP Dipilih ✓"
            binding.tvKtpStatus.setTextColor(getColor(R.color.color_success))
        }
    }

    private val pickSimLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedSimUri = uri
            binding.tvSimStatus.text = "Foto SIM A Dipilih ✓"
            binding.tvSimStatus.setTextColor(getColor(R.color.color_success))
        }
    }

    private val pickSelfieLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedSelfieUri = uri
            binding.tvSelfieStatus.text = "Foto Selfie Dipilih ✓"
            binding.tvSelfieStatus.setTextColor(getColor(R.color.color_success))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityInformasiPribadiBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository(applicationContext)
        firestoreRepository = FirestoreRepository(applicationContext)

        setupDropdowns()
        setupListeners()
        observeUserProfile()
    }

    private fun setupDropdowns() {
        val genders = listOf("Laki-laki", "Perempuan")
        val genderAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, genders)
        binding.actGender.setAdapter(genderAdapter)

        val cities = listOf(
            "Jakarta Selatan", "Jakarta Pusat", "Jakarta Barat", "Jakarta Timur", "Jakarta Utara",
            "Bogor", "Depok", "Tangerang", "Bekasi", "Bandung", "Surabaya", "Semarang", "Yogyakarta", "Bali"
        )
        val cityAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, cities)
        binding.actCity.setAdapter(cityAdapter)
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.etDob.setOnClickListener { showDatePicker() }

        binding.btnUploadKtp.setOnClickListener { pickKtpLauncher.launch("image/*") }
        binding.btnUploadSim.setOnClickListener { pickSimLauncher.launch("image/*") }
        binding.btnUploadSelfie.setOnClickListener { pickSelfieLauncher.launch("image/*") }

        binding.btnSaveData.setOnClickListener { submitForm() }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val dateStr = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month + 1, year)
                binding.etDob.setText(dateStr)
            },
            cal.get(Calendar.YEAR) - 20,
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        dialog.show()
    }

    private fun observeUserProfile() {
        val user = authRepository.currentUser() ?: return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                firestoreRepository.observeUserProfile(user.uid).collect { profile ->
                    if (profile != null) {
                        populateFields(profile)
                    }
                }
            }
        }
    }

    private fun populateFields(profile: UserProfile) {
        if (binding.etFullName.text.isNullOrBlank()) binding.etFullName.setText(profile.fullName)
        if (binding.etPhone.text.isNullOrBlank()) binding.etPhone.setText(profile.phone)
        if (binding.etEmail.text.isNullOrBlank()) binding.etEmail.setText(profile.email)
        if (binding.actCity.text.isNullOrBlank()) binding.actCity.setText(profile.city, false)
        if (binding.etNik.text.isNullOrBlank()) binding.etNik.setText(profile.nik)
        if (binding.etSim.text.isNullOrBlank()) binding.etSim.setText(profile.simNumber)

        if (profile.ktpStatus == DocumentVerificationStatus.APPROVED || profile.ktpStatus == DocumentVerificationStatus.PENDING) {
            binding.tvKtpStatus.text = "Dokumen KTP Terunggah ✓"
            binding.tvKtpStatus.setTextColor(getColor(R.color.color_success))
        }
        if (profile.simStatus == DocumentVerificationStatus.APPROVED || profile.simStatus == DocumentVerificationStatus.PENDING) {
            binding.tvSimStatus.text = "Dokumen SIM A Terunggah ✓"
            binding.tvSimStatus.setTextColor(getColor(R.color.color_success))
        }
    }

    private fun submitForm() {
        val user = authRepository.currentUser() ?: return
        val fullName = binding.etFullName.text?.toString().orEmpty().trim()
        val phone = binding.etPhone.text?.toString().orEmpty().trim()
        val city = binding.actCity.text?.toString().orEmpty().trim()
        val nik = binding.etNik.text?.toString().orEmpty().trim()
        val sim = binding.etSim.text?.toString().orEmpty().trim()

        val nameErr = ValidationUtils.validateFullName(fullName)
        val phoneErr = ValidationUtils.validatePhone(phone)
        val nikErr = if (nik.isNotBlank() && nik.length != 16) "NIK KTP harus 16 digit." else null

        binding.tilFullName.error = nameErr
        binding.tilPhone.error = phoneErr
        binding.tilNik.error = nikErr

        if (nameErr != null || phoneErr != null || nikErr != null) {
            Toast.makeText(this, "Periksa kembali isian formulir Anda.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnSaveData.isEnabled = false
        binding.btnSaveData.text = "Menyimpan Data..."

        lifecycleScope.launch {
            val updateRes = firestoreRepository.updatePersonalProfile(
                userId = user.uid,
                fullName = fullName,
                phone = phone,
                city = city,
                nik = nik,
                simNumber = sim
            )

            if (selectedKtpUri != null) {
                firestoreRepository.uploadGuaranteeDocument(
                    userId = user.uid,
                    docType = FirestoreRepository.DOC_TYPE_KTP,
                    uri = selectedKtpUri!!
                )
            }

            if (selectedSimUri != null) {
                firestoreRepository.uploadGuaranteeDocument(
                    userId = user.uid,
                    docType = FirestoreRepository.DOC_TYPE_SIM,
                    uri = selectedSimUri!!
                )
            }

            binding.btnSaveData.isEnabled = true
            binding.btnSaveData.text = "Simpan Data →"

            updateRes.onSuccess {
                Toast.makeText(this@InformasiPribadiActivity, "Informasi pribadi berhasil disimpan!", Toast.LENGTH_LONG).show()
                finish()
            }.onFailure { e ->
                Toast.makeText(this@InformasiPribadiActivity, e.message ?: "Gagal menyimpan data.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
