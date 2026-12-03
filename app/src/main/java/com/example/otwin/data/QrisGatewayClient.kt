package com.example.otwin.data

import android.graphics.Bitmap
import android.graphics.Color
import com.example.otwin.BuildConfig
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import androidx.core.graphics.createBitmap

data class CreateQrisRequest(
    val bookingId: String,
    val bookingCode: String,
    val userId: String,
    val amount: Long,
    val customerName: String,
    val customerEmail: String
)

data class CreateQrisResponse(
    val transactionId: String,
    val merchantName: String,
    val merchantNmid: String,
    val qrisPayload: String?,
    val qrisImageUrl: String?,
    val expiresAtMillis: Long,
    val status: String
)

data class QrisStatusResponse(
    val transactionId: String,
    val bookingId: String,
    val status: String,
    val paidAtMillis: Long?
)

interface QrisBackendApi {
    @POST("api/payments/qris/create")
    suspend fun createQrisPayment(@Body request: CreateQrisRequest): CreateQrisResponse

    @GET("api/payments/qris/status")
    suspend fun getQrisPaymentStatus(
        @Query("transactionId") transactionId: String,
        @Query("bookingId") bookingId: String
    ): QrisStatusResponse
}

class QrisGatewayClient {
    private val baseUrl: String = BuildConfig.PAYMENT_BACKEND_BASE_URL.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("http://") || baseUrl.startsWith("https://")

    private val api: QrisBackendApi? by lazy {
        if (!isConfigured) return@lazy null
        val normalizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(QrisBackendApi::class.java)
    }

    suspend fun createTransaction(request: CreateQrisRequest): Result<CreateQrisResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException(
                "Payment gateway QRIS belum dikonfigurasi (PAYMENT_BACKEND_BASE_URL dan kredensial merchant tidak tersedia)."
            )
        )
        return runCatching { service.createQrisPayment(request) }
    }

    suspend fun checkTransactionStatus(
        transactionId: String,
        bookingId: String
    ): Result<QrisStatusResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException(
                "Payment gateway QRIS belum dikonfigurasi. Status hanya dapat diverifikasi oleh server gateway."
            )
        )
        return runCatching { service.getQrisPaymentStatus(transactionId, bookingId) }
    }
}

object QrCodeBitmapGenerator {
    /**
     * Generates a QR Bitmap exclusively from a real EMVCo QRIS payload returned by the payment gateway.
     * Returns null if payload is blank.
     */
    fun generateFromGatewayPayload(payload: String, sizePx: Int = 600): Bitmap? {
        val clean = payload.trim()
        if (clean.isEmpty()) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = createBitmap(sizePx, sizePx)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        }.getOrNull()
    }
}
