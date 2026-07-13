package com.fiyatgor.mobile.data

import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import java.net.SocketTimeoutException

/** Runs [call] and maps Retrofit/OkHttp exceptions to a [NetworkResult] the UI can render directly. */
suspend fun <T> safeApiCall(call: suspend () -> T): NetworkResult<T> {
    return try {
        NetworkResult.Success(call())
    } catch (e: SocketTimeoutException) {
        Timber.w(e, "Request timed out")
        NetworkResult.Timeout()
    } catch (e: HttpException) {
        Timber.w(e, "Server returned HTTP ${e.code()}")
        NetworkResult.ServerError(e.code())
    } catch (e: IOException) {
        Timber.w(e, "No connection")
        NetworkResult.NoConnection()
    } catch (e: Exception) {
        Timber.e(e, "Unexpected error")
        NetworkResult.Unknown()
    }
}
