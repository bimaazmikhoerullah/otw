package com.example.otwin.ui.booking

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.databinding.ActivityStatusPembayaranBinding
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PaymentMethod
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.RentalBooking
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StateOverlayHelper
import com.example.otwin.ui.common.StatusBadgeHelper
import kotlinx.coroutines.launch

class StatusPembayaranActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStatusPembayaranBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var repository: FirestoreRepository
    private var bookingId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        repository = FirestoreRepository(applicationContext)

        if (authRepository.currentUser() == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        bookingId = intent.getStringExtra(EXTRA_BOOKING_ID).orEmpty()
        binding = ActivityStatusPembayaranBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerStatus,
            title = getString(R.string.status_title),
            onBackClick = { finish() }
        )

        binding.btnRefreshTransactionStatus.setOnClickListener { refreshNow() }
        binding.btnGoToOrders.setOnClickListener { openOrdersList() }
        binding.btnReuploadDocs.setOnClickListener {
            startActivity(Intent(this, VerifikasiJaminanActivity::class.java))
        }

        observeBooking()
    }

    private fun observeBooking() {
        if (bookingId.isBlank()) {
            binding.scrollStatusContent.visibility = View.GONE
            binding.layoutStatusBottom.visibility = View.GONE
            StateOverlayHelper.showError(
                binding.stateStatusScreen,
                message = "ID pesanan tidak ditemukan."
            )
            return
        }

        binding.scrollStatusContent.visibility = View.GONE
        binding.layoutStatusBottom.visibility = View.GONE
        StateOverlayHelper.showLoading(binding.stateStatusScreen, "Memuat status transaksi...")

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeBookingById(bookingId).collect { booking ->
                    if (booking == null) {
                        StateOverlayHelper.showError(
                            binding.stateStatusScreen,
                            title = "Transaksi tidak ditemukan",
                            message = "Data transaksi tidak ditemukan di Firestore.",
                            onRetry = { refreshNow() }
                        )
                    } else {
                        StateOverlayHelper.hide(binding.stateStatusScreen)
                        binding.scrollStatusContent.visibility = View.VISIBLE
                        binding.layoutStatusBottom.visibility = View.VISIBLE
                        bindStatus(booking)
                    }
                }
            }
        }
    }

    private fun bindStatus(booking: RentalBooking) {
        binding.tvStatusBookingCode.text = booking.bookingCode
        binding.tvPaymentStatusHeadline.text = PaymentStatus.toIndonesianLabel(booking.paymentStatus)

        when (booking.paymentStatus) {
            PaymentStatus.PAID -> {
                binding.ivStatusIllustration.setImageResource(R.drawable.ic_check_circle)
                binding.ivStatusIllustration.setColorFilter(ContextCompat.getColor(this, R.color.otw_success))
                binding.tvPaymentStatusDesc.text =
                    "Pembayaran telah terkonfirmasi oleh sistem."
            }
            PaymentStatus.REJECTED, PaymentStatus.EXPIRED, PaymentStatus.CANCELLED -> {
                binding.ivStatusIllustration.setImageResource(R.drawable.ic_error_outline)
                binding.ivStatusIllustration.setColorFilter(ContextCompat.getColor(this, R.color.otw_error))
                binding.tvPaymentStatusDesc.text =
                    "Transaksi tidak dapat dilanjutkan dengan status saat ini."
            }
            PaymentStatus.WAITING_ADMIN -> {
                binding.ivStatusIllustration.setImageResource(R.drawable.ic_hourglass_top)
                binding.ivStatusIllustration.setColorFilter(ContextCompat.getColor(this, R.color.otw_warning))
                binding.tvPaymentStatusDesc.text =
                    "Menunggu verifikasi pembayaran dan dokumen jaminan oleh admin OTW.in."
            }
            else -> {
                binding.ivStatusIllustration.setImageResource(R.drawable.ic_hourglass_top)
                binding.ivStatusIllustration.setColorFilter(ContextCompat.getColor(this, R.color.otw_primary))
                binding.tvPaymentStatusDesc.text =
                    "Menunggu konfirmasi pembayaran dari penyedia layanan QRIS."
            }
        }

        // Separate KTP and SIM A verification statuses
        StatusBadgeHelper.applyDocumentStatus(binding.tvStatusKtpBadge, booking.ktpVerificationStatus)
        StatusBadgeHelper.applyDocumentStatus(binding.tvStatusSimBadge, booking.simVerificationStatus)

        if (booking.adminDecisionNote.isNotBlank()) {
            binding.tvAdminDecisionNote.visibility = View.VISIBLE
            binding.tvAdminDecisionNote.text = "Catatan Admin: ${booking.adminDecisionNote}"
        } else {
            binding.tvAdminDecisionNote.visibility = View.GONE
        }

        val hasRejected = booking.ktpVerificationStatus == DocumentVerificationStatus.REJECTED ||
            booking.simVerificationStatus == DocumentVerificationStatus.REJECTED
        binding.btnReuploadDocs.visibility = if (hasRejected) View.VISIBLE else View.GONE

        binding.tvStatusCarName.text = booking.vehicleName
        val period = FormatUtils.formatShortDateRange(booking.startDateIso, booking.endDateIso)
        binding.tvStatusDates.text = "$period (${booking.days} Hari)"
        binding.tvStatusMethod.text = PaymentMethod.displayName(booking.paymentMethod)
        val txTimestamp = if (booking.paidAtMillis > 0L) booking.paidAtMillis else booking.createdAtMillis
        binding.tvStatusDate.text = FormatUtils.formatTimestampIndo(txTimestamp)
        binding.tvStatusTotal.text = FormatUtils.formatRupiah(booking.totalAmount)
    }

    private fun refreshNow() {
        binding.btnRefreshTransactionStatus.isEnabled = false
        lifecycleScope.launch {
            val res = repository.refreshBookingStatus(bookingId)
            binding.btnRefreshTransactionStatus.isEnabled = true
            res.onFailure { err ->
                Toast.makeText(
                    this@StatusPembayaranActivity,
                    err.message ?: "Gagal memperbarui status transaksi.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openOrdersList() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TAB_ID, R.id.nav_pesanan)
        }
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_BOOKING_ID = "extra_booking_id"
    }
}
