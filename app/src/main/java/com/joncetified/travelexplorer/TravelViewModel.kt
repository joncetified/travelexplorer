package com.joncetified.travelexplorer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class TravelViewModel(app: Application) : AndroidViewModel(app) {
    val cloud = (app as TravelApplication).cloud
    val busy = MutableStateFlow(false)
    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()
    var page = "Jelajah"
    var detailId: String? = null
    var tripId: String? = null
    var query = ""
    var category = "Semua"
    fun action(success: String = "", after: () -> Unit = {}, work: suspend () -> Unit) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                withTimeout(20000) { work() }
                if (success.isNotEmpty()) messages.send(success)
                after()
            } catch (e: TimeoutCancellationException) {
                messages.send("Koneksi lambat. Periksa status sinkronisasi sebelum mencoba lagi.")
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                val message = when (e) {
                    is FirebaseNetworkException -> "Tidak dapat terhubung. Periksa koneksi internet."
                    is FirebaseAuthException -> when (e.errorCode) {
                        "ERROR_EMAIL_ALREADY_IN_USE" -> "Email sudah terdaftar. Masuk atau gunakan lupa kata sandi."
                        "ERROR_WEAK_PASSWORD" -> "Kata sandi belum memenuhi kebijakan akun."
                        "ERROR_TOO_MANY_REQUESTS" -> "Terlalu banyak percobaan. Coba kembali nanti."
                        else -> "Akun belum berhasil diproses. Periksa email dan kata sandi."
                    }
                    is IllegalArgumentException, is IllegalStateException -> e.message ?: "Periksa kembali isian Anda."
                    else -> "Data belum berhasil disimpan. Periksa koneksi dan coba lagi."
                }
                messages.send(message)
            } finally { busy.value = false }
        }
    }
}
