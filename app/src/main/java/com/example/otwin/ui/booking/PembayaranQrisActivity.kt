package com.example.otwin.ui.booking

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.data.QrCodeBitmapGenerator
import com.example.otwin.data.QrisGatewayClient
import com.example.otwin.databinding.ActivityPembayaranQrisBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.RentalBooking
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PembayaranQrisActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPembayaranQrisBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var repository: FirestoreRepository
    private val qrisGatewayClient = QrisGatewayClient()

    private var bookingId: String = ""
    private var currentBooking: RentalBooking? = null
    private var renderedQrBitmap: Bitmap? = null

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
        binding = ActivityPembayaranQrisBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerQris,
            title = getString(R.string.qris_title),
            onBackClick = { finish() }
        )

        binding.btnDownloadQris.setOnClickListener { downloadQrisImage() }
        binding.btnCheckQrisStatus.setOnClickListener { checkStatus() }

        observeBooking()
        startCountdownLoop()
    }

    private fun observeBooking() {
        if (bookingId.isBlank()) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeBookingById(bookingId).collect { booking ->
                    if (booking == null) return@collect
                    currentBooking = booking
                    bindBooking(booking)
                    if (booking.paymentStatus == PaymentStatus.PAID ||
                        booking.paymentStatus == PaymentStatus.REJECTED ||
                        booking.paymentStatus == PaymentStatus.EXPIRED ||
                        booking.paymentStatus == PaymentStatus.CANCELLED
                    ) {
                        openStatusScreen(booking.id)
                    }
                }
            }
        }
    }

    private fun bindBooking(booking: RentalBooking) {
        binding.tvQrisBookingCode.text = booking.bookingCode
        binding.tvQrisAmount.text = FormatUtils.formatRupiah(booking.totalAmount)
        binding.tvQrisMerchantName.text = booking.qrisMerchantName.ifBlank { "Merchant QRIS OTW.in" }
        binding.tvQrisNmid.text = if (booking.qrisMerchantNmid.isNotBlank()) {
            "NMID: ${booking.qrisMerchantNmid}"
        } else {
            "NMID: Belum terkonfigurasi"
        }
        binding.tvQrisRef.text = if (booking.qrisTransactionId.isNotBlank()) {
            "Ref: ${booking.qrisTransactionId}"
        } else {
            "Ref: Menunggu payment gateway"
        }

        when {
            booking.qrisImageUrl.isNotBlank() -> {
                binding.layoutQrisUnavailable.visibility = View.GONE
                binding.ivQrisCode.visibility = View.VISIBLE
                binding.ivQrisCode.load(booking.qrisImageUrl) {
                    crossfade(true)
                    listener(onSuccess = { _, result ->
                        renderedQrBitmap = (result.drawable as? BitmapDrawable)?.bitmap
                    })
                }
                binding.btnDownloadQris.isEnabled = true
            }
            booking.qrisPayload.isNotBlank() -> {
                val bmp = QrCodeBitmapGenerator.generateFromGatewayPayload(booking.qrisPayload)
                if (bmp != null) {
                    renderedQrBitmap = bmp
                    binding.layoutQrisUnavailable.visibility = View.GONE
                    binding.ivQrisCode.visibility = View.VISIBLE
                    binding.ivQrisCode.setImageBitmap(bmp)
                    binding.btnDownloadQris.isEnabled = true
                } else {
                    showMissingGatewayUi("Payload QRIS dari gateway tidak dapat dirender.")
                }
            }
            !qrisGatewayClient.isConfigured -> {
                showMissingGatewayUi(
                    "Integrasi payment gateway QRIS (PAYMENT_BACKEND_BASE_URL) & kredensial merchant (NMID) belum dikonfigurasi."
                )
            }
            else -> {
                showMissingGatewayUi("Kode QRIS transaksi sedang tidak tersedia dari payment gateway.")
            }
        }
    }

    private fun showMissingGatewayUi(reason: String) {
        renderedQrBitmap = null
        binding.ivQrisCode.visibility = View.GONE
        binding.layoutQrisUnavailable.visibility = View.VISIBLE
        binding.tvQrisUnavailableReason.text = reason
        binding.btnDownloadQris.isEnabled = false
    }

    private fun startCountdownLoop() {
        lifecycleScope.launch {
            while (true) {
                val expiresAt = currentBooking?.qrisExpiresAtMillis ?: 0L
                if (expiresAt > 0L) {
                    val remainingSec = ((expiresAt - System.currentTimeMillis()) / 1000L)
                        .coerceAtLeast(0L)
                    val mins = remainingSec / 60L
                    val secs = remainingSec % 60L
                    binding.tvQrisCountdown.text = "%02d:%02d".format(mins, secs)
                } else {
                    binding.tvQrisCountdown.text = "--:--"
                }
                delay(1000L)
            }
        }
    }

    private fun checkStatus() {
        val booking = currentBooking ?: return
        binding.btnCheckQrisStatus.isEnabled = false
        lifecycleScope.launch {
            val res = repository.refreshBookingStatus(booking.id)
            binding.btnCheckQrisStatus.isEnabled = true
            res.onSuccess { updated ->
                if (updated == null) {
                    Toast.makeText(
                        this@PembayaranQrisActivity,
                        "Pesanan tidak ditemukan.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (updated.paymentStatus == PaymentStatus.PAID) {
                    openStatusScreen(updated.id)
                } else {
                    Toast.makeText(
                        this@PembayaranQrisActivity,
                        "Status saat ini: ${PaymentStatus.toIndonesianLabel(updated.paymentStatus)}.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }.onFailure { err ->
                Toast.makeText(
                    this@PembayaranQrisActivity,
                    err.message ?: "Belum dapat memverifikasi status pembayaran.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun downloadQrisImage() {
        val bitmap = renderedQrBitmap
        if (bitmap == null) {
            Toast.makeText(
                this,
                "Gambar QRIS resmi belum tersedia untuk diunduh.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val code = currentBooking?.bookingCode ?: "OTW_QRIS"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "QRIS_${code}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/OTW.in")
            }
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "Gagal menyimpan gambar QRIS.", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }.onSuccess {
            Toast.makeText(this, "Kode QRIS berhasil disimpan ke Galeri.", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Gagal menyimpan kode QRIS.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openStatusScreen(id: String) {
        val intent = Intent(this, StatusPembayaranActivity::class.java).apply {
            putExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID, id)
        }
        startActivity(intent)
        finish()
    }
}
