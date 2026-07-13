package com.fiyatgor.mobile.data

/** Differentiated network outcomes so the UI can show a specific, user-friendly message. */
sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Timeout(val messageRes: String = "Sunucuya zamanında yanıt alınamadı") : NetworkResult<Nothing>()
    data class NoConnection(val messageRes: String = "Sunucuya ulaşılamıyor, bağlantınızı kontrol edin") : NetworkResult<Nothing>()
    data class ServerError(val code: Int, val messageRes: String = "Sunucu hatası oluştu") : NetworkResult<Nothing>()
    data class Unknown(val messageRes: String = "Beklenmeyen bir hata oluştu") : NetworkResult<Nothing>()
}
