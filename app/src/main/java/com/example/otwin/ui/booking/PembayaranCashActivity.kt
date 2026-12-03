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
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.databinding.ActivityPembayaranCashBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.RentalBooking
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import kotlinx.coroutines.launch

class PembayaranCashActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPembayaranCashBinding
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

        bookingId = intent.getStringExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID).orEmpty()
        binding = ActivityPembayaranCashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerCash,
            title = getString(R.string.cash_title),
            onBackClick = { finish() }
        )

        binding.btnCashRefresh.setOnClickListener { refreshStatus() }
        binding.btnCashViewStatus.setOnClickListener {
            val intent = Intent(this, StatusPembayaranActivity::class.java).apply {
                putExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID, bookingId)
            }
            startActivity(intent)
        }

        observeBooking()
    }

    private fun observeBooking() {
        if (bookingId.isBlank()) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeBookingById(bookingId).collect { booking ->
                    if (booking != null) {
                        bindBooking(booking)
                        loadPoolDetails(booking)
                    }
                }
            }
        }
    }

    private fun bindBooking(booking: RentalBooking) {
        binding.tvCashBookingCode.text = booking.bookingCode
        binding.tvCashAmount.text = FormatUtils.formatRupiah(booking.totalAmount)
        binding.tvCashStatusBadge.text = booking.cashVerificationLabel

        when (booking.paymentStatus) {
            PaymentStatus.PAID -> {
                binding.tvCashStatusBadge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                binding.tvCashStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.otw_success))
                binding.tvCashAdminIndicator.text = "Di-ACC Admin"
                binding.tvCashAdminIndicator.setBackgroundResource(R.drawable.bg_badge_success_soft)
                binding.tvCashAdminIndicator.setTextColor(ContextCompat.getColor(this, R.color.otw_success))
            }
            PaymentStatus.REJECTED -> {
                binding.tvCashStatusBadge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                binding.tvCashStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.otw_error))
                binding.tvCashAdminIndicator.text = "Ditolak Admin"
                binding.tvCashAdminIndicator.setBackgroundResource(R.drawable.bg_badge_error_soft)
                binding.tvCashAdminIndicator.setTextColor(ContextCompat.getColor(this, R.color.otw_error))
            }
            else -> {
                binding.tvCashStatusBadge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                binding.tvCashStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.otw_warning))
                binding.tvCashAdminIndicator.text = "Menunggu Konfirmasi Admin"
                binding.tvCashAdminIndicator.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                binding.tvCashAdminIndicator.setTextColor(ContextCompat.getColor(this, R.color.otw_warning))
            }
        }

        binding.tvCashAdminNote.text = booking.adminDecisionNote.ifBlank {
            "Pembayaran tunai hanya dapat dikonfirmasi oleh petugas/admin resmi di pool OTW.in."
        }
        binding.tvCashPoolName.text = booking.poolLocation.ifBlank { "Pool belum ditentukan" }
    }

    private fun loadPoolDetails(booking: RentalBooking) {
        lifecycleScope.launch {
            val res = repository.getPoolForBooking(booking.poolId, booking.poolLocation)
            val pool = res.getOrNull()
            if (pool != null) {
                binding.tvCashPoolName.text = pool.name
                binding.tvCashPoolAddress.text = pool.address.ifBlank { "Alamat pool belum tersedia di database." }
                if (pool.operatingHours.isNotBlank()) {
                    binding.tvCashPoolHours.visibility = View.VISIBLE
                    binding.tvCashPoolHours.text = "Jam Operasional: ${pool.operatingHours}"
                } else {
                    binding.tvCashPoolHours.visibility = View.GONE
                }
            } else {
                binding.tvCashPoolAddress.text =
                    "Detail alamat pool belum tersedia di koleksi 'pools' Firebase."
                binding.tvCashPoolHours.visibility = View.GONE
            }
        }
    }

    private fun refreshStatus() {
        binding.btnCashRefresh.isEnabled = false
        lifecycleScope.launch {
            val res = repository.refreshBookingStatus(bookingId)
            binding.btnCashRefresh.isEnabled = true
            res.onSuccess { updated ->
                val msg = if (updated != null) {
                    "Status terkini: ${PaymentStatus.toIndonesianLabel(updated.paymentStatus)}"
                } else {
                    "Pesanan tidak ditemukan."
                }
                Toast.makeText(this@PembayaranCashActivity, msg, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@PembayaranCashActivity,
                    err.message ?: "Gagal memperbarui status.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
