package com.example.otwin.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class AuthRepository(private val context: Context) {

    fun isFirebaseConfigured(): Boolean = FirebaseClient.isConfigured(context)

    fun currentUser(): FirebaseUser? {
        if (!isFirebaseConfigured()) return null
        return runCatching { FirebaseClient.requireAuth(context).currentUser }.getOrNull()
    }

    suspend fun loginWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val auth = FirebaseClient.requireAuth(context)
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Akun tidak ditemukan."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(mapAuthError(e)))
        }
    }

    suspend fun registerWithEmail(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        firestoreRepository: FirestoreRepository
    ): Result<FirebaseUser> {
        return try {
            val auth = FirebaseClient.requireAuth(context)
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Gagal membuat akun pengguna."))

            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(fullName.trim())
                .build()
            runCatching { user.updateProfile(profileUpdate).await() }

            val profileResult = firestoreRepository.createInitialProfile(
                userId = user.uid,
                fullName = fullName.trim(),
                email = email.trim(),
                phone = ValidationUtils.normalizeIndonesianPhone(phone)
            )
            if (profileResult.isFailure) {
                return Result.failure(
                    profileResult.exceptionOrNull()
                        ?: IllegalStateException("Akun dibuat, namun gagal menyimpan profil ke Firestore.")
                )
            }
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(mapAuthError(e)))
        }
    }

    suspend fun signInWithGoogleCredential(
        idToken: String,
        firestoreRepository: FirestoreRepository
    ): Result<FirebaseUser> {
        return try {
            val auth = FirebaseClient.requireAuth(context)
            val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Gagal masuk dengan akun Google."))

            firestoreRepository.ensureUserProfileExists(user)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(mapAuthError(e)))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            val auth = FirebaseClient.requireAuth(context)
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(mapAuthError(e)))
        }
    }

    fun signOut() {
        if (!isFirebaseConfigured()) return
        runCatching { FirebaseClient.requireAuth(context).signOut() }
    }

    private fun mapAuthError(error: Exception): String {
        return when (error) {
            is FirebaseNotConfiguredException -> error.message
                ?: "Konfigurasi Firebase (google-services.json) belum tersedia."
            is FirebaseAuthUserCollisionException ->
                "Email ini sudah terdaftar. Silakan masuk atau gunakan email lain."
            is FirebaseAuthWeakPasswordException ->
                "Kata sandi terlalu lemah. Gunakan minimal 8 karakter dengan kombinasi huruf dan angka."
            is FirebaseAuthInvalidUserException ->
                "Akun dengan email tersebut tidak ditemukan atau telah dinonaktifkan."
            is FirebaseAuthInvalidCredentialsException ->
                "Email atau kata sandi salah. Periksa kembali data masuk Anda."
            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Metode masuk dengan Google belum diaktifkan pada Firebase Console -> Authentication -> Sign-in method -> Google (Ubah ke Enabled)."
                "ERROR_TOO_MANY_REQUESTS" ->
                    "Terlalu banyak percobaan gagal. Tunggu beberapa saat sebelum mencoba lagi."
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    "Tidak ada koneksi internet. Periksa jaringan Anda."
                else -> error.localizedMessage ?: "Autentikasi Firebase gagal."
            }
            else -> FirebaseClient.mapErrorMessage(error, "Autentikasi gagal. Silakan coba lagi.")
        }
    }
}
