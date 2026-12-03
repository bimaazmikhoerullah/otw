package com.example.otwin.ui.booking

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import coil.load
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.databinding.ActivityKonfirmasiSewaBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PaymentMethod
import com.example.otwin.model.PricingCalculator
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StatusBadgeHelper
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class KonfirmasiSewaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKonfirmasiSewaBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var repository: FirestoreRepository

    private var userId: String = ""
    private var vehicleId: String = ""
    private var startDateIso: String = ""
    private var endDateIso: String = ""
    private var days: Int = 1
    private var selectedMethod: String = PaymentMethod.QRIS
    private var isSubmitting: Boolean = false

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
        userId = user.uid

        vehicleId = intent.getStringExtra(DetailArmadaActivity.EXTRA_VEHICLE_ID).orEmpty()
        startDateIso = intent.getStringExtra(DetailArmadaActivity.EXTRA_START_DATE).orEmpty()
        endDateIso = intent.getStringExtra(DetailArmadaActivity.EXTRA_END_DATE).orEmpty()
        days = intent.getIntExtra(DetailArmadaActivity.EXTRA_DAYS, 1).coerceIn(1, 30)

        binding = ActivityKonfirmasiSewaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerConfirm,
            title = getString(R.string.confirm_title),
            stepLabel = "Langkah 3/3",
            onBackClick = { finish() }
        )

        setupPaymentSelector()
        binding.btnProceedPayment.setOnClickListener { submitBooking() }

        loadSummaryData()
    }

    private fun setupPaymentSelector() {
        updatePaymentMethodUi()
        binding.cardMethodQris.setOnClickListener {
            selectedMethod = PaymentMethod.QRIS
            updatePaymentMethodUi()
        }
        binding.cardMethodCash.setOnClickListener {
            selectedMethod = PaymentMethod.CASH
            updatePaymentMethodUi()
        }
    }

    private fun updatePaymentMethodUi() {
        val isQris = selectedMethod == PaymentMethod.QRIS
        binding.cardMethodQris.isSelected = isQris
        binding.rbMethodQris.isChecked = isQris
        binding.cardMethodCash.isSelected = !isQris
        binding.rbMethodCash.isChecked = !isQris
    }

    private fun loadSummaryData() {
        binding.btnProceedPayment.isEnabled = false
        lifecycleScope.launch {
            val vehicleRes = repository.getVehicleById(vehicleId)
            val profile = runCatching { repository.observeUserProfile(userId).firstOrNull() }.getOrNull()

            val vehicle = vehicleRes.getOrNull()
            if (vehicle == null) {
                Toast.makeText(
                    this@KonfirmasiSewaActivity,
                    vehicleRes.exceptionOrNull()?.message ?: "Data kendaraan tidak ditemukan.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
                return@launch
            }

            bindSummary(vehicle, profile)
            binding.btnProceedPayment.isEnabled = true
        }
    }

    private fun bindSummary(vehicle: Vehicle, profile: UserProfile?) {
        binding.tvConfirmCarCategory.text = vehicle.displayCategory
        binding.tvConfirmCarName.text = vehicle.name
        binding.tvConfirmCarPlate.text = vehicle.yearAndPlate.ifBlank { "-" }
        if (vehicle.imageUrl.isNotBlank()) {
            binding.ivConfirmCarPhoto.load(vehicle.imageUrl) { crossfade(true) }
        }

        binding.tvConfirmDates.text = FormatUtils.formatShortDateRange(startDateIso, endDateIso)
        binding.tvConfirmDuration.text = "$days Hari"

        if (profile != null) {
            StatusBadgeHelper.applyDocumentStatus(binding.tvConfirmKtpStatus, profile.ktpStatus)
            StatusBadgeHelper.applyDocumentStatus(binding.tvConfirmSimStatus, profile.simStatus)
        }

        val subtotal = PricingCalculator.calculateSubtotal(vehicle.dailyRate, days)
        val total = PricingCalculator.calculateTotal(vehicle.dailyRate, days, additionalFee = 0L)
        binding.tvConfirmRateLabel.text = "Tarif sewa ($days hari)"
        binding.tvConfirmSubtotal.text = FormatUtils.formatRupiah(subtotal)
        binding.rowConfirmServiceFee.visibility = View.GONE
        binding.tvConfirmTotal.text = FormatUtils.formatRupiah(total)
    }

    private fun submitBooking() {
        if (isSubmitting) return
        isSubmitting = true
        binding.btnProceedPayment.isEnabled = false
        binding.progressConfirmBooking.visibility = View.VISIBLE

        val notes = binding.etConfirmNotes.text?.toString().orEmpty()
        lifecycleScope.launch {
            val res = repository.createBookingWithPayment(
                userId = userId,
                vehicleId = vehicleId,
                startDateIso = startDateIso,
                endDateIso = endDateIso,
                paymentMethod = selectedMethod,
                notes = notes,
                additionalFee = 0L
            )
            isSubmitting = false
            binding.progressConfirmBooking.visibility = View.GONE
            binding.btnProceedPayment.isEnabled = true

            res.onSuccess { booking ->
                val targetActivity = if (booking.paymentMethod == PaymentMethod.CASH) {
                    PembayaranCashActivity::class.java
                } else {
                    PembayaranQrisActivity::class.java
                }
                val nextIntent = Intent(this@KonfirmasiSewaActivity, targetActivity).apply {
                    putExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID, booking.id)
                }
                startActivity(nextIntent)
                finish()
            }.onFailure { err ->
                Toast.makeText(
                    this@KonfirmasiSewaActivity,
                    err.message ?: "Gagal membuat pesanan sewa.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
