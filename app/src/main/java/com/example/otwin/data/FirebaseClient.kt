package com.example.otwin.data

import android.content.Context
import com.example.otwin.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.FirebaseStorage

class FirebaseNotConfiguredException(
    message: String = "Konfigurasi Firebase (google-services.json) belum tersedia pada proyek ini."
) : IllegalStateException(message)

object FirebaseClient {

    fun isConfigured(context: Context): Boolean {
        return runCatching {
            val appContext = context.applicationContext
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(appContext) != null
            }
        }.getOrDefault(false)
    }

    fun requireAuth(context: Context): FirebaseAuth {
        if (!isConfigured(context)) {
            throw FirebaseNotConfiguredException()
        }
        return FirebaseAuth.getInstance()
    }

    fun requireFirestore(context: Context): FirebaseFirestore {
        if (!isConfigured(context)) {
            throw FirebaseNotConfiguredException()
        }
        val app = FirebaseApp.getInstance()
        val configuredDbId = runCatching {
            context.applicationContext.getString(R.string.firestore_database_id).trim()
        }.getOrDefault("")
        return if (configuredDbId.isNotEmpty() && configuredDbId != "(default)") {
            FirebaseFirestore.getInstance(app, configuredDbId)
        } else {
            FirebaseFirestore.getInstance(app)
        }
    }

    fun requireStorage(context: Context): FirebaseStorage {
        if (!isConfigured(context)) {
            throw FirebaseNotConfiguredException()
        }
        return FirebaseStorage.getInstance(FirebaseApp.getInstance())
    }

    fun requireDatabase(context: Context): com.google.firebase.database.FirebaseDatabase {
        if (!isConfigured(context)) {
            throw FirebaseNotConfiguredException()
        }
        val url = runCatching {
            context.applicationContext.getString(R.string.rtdb_database_url).trim()
        }.getOrDefault("https://otwin-89dca-default-rtdb.asia-southeast1.firebasedatabase.app")
        return com.google.firebase.database.FirebaseDatabase.getInstance(url)
    }

    fun mapErrorMessage(error: Throwable, fallback: String): String {
        return when (error) {
            is FirebaseNotConfiguredException -> error.message
                ?: "Konfigurasi Firebase (google-services.json) belum tersedia."
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Akses Firestore ditolak oleh Security Rules. Pastikan akun Anda memiliki izin yang sesuai."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Layanan Firebase sedang tidak terjangkau. Periksa koneksi internet Anda."
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "Permintaan ke Firebase habis waktu. Silakan coba lagi."
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "Data tidak ditemukan di database Firebase."
                else -> error.localizedMessage ?: fallback
            }
            else -> {
                val msg = error.message.orEmpty()
                when {
                    msg.contains("network", ignoreCase = true) ||
                        msg.contains("unable to resolve host", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true) ->
                        "Koneksi internet bermasalah. Periksa jaringan Anda lalu coba lagi."
                    msg.isNotBlank() -> msg
                    else -> fallback
                }
            }
        }
    }
}
