package com.example.data.api

import com.example.util.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class ApiFetchResult {
    data class Success(val html: String, val httpCode: Int) : ApiFetchResult()
    data class Failure(
        val type: ApiErrorType,
        val detail: String
    ) : ApiFetchResult()
}

enum class ApiErrorType {
    OFFLINE,
    TIMEOUT,
    SERVER_ERROR,
    EMPTY_RESPONSE,
    UNEXPECTED
}

class BdPostApiClient(
    private val client: OkHttpClient = defaultOkHttpClient()
) {
    companion object {
        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(AppConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(AppConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(AppConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(AppConfig.API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }

    suspend fun fetchTrackingHtml(trackingId: String): ApiFetchResult = withContext(Dispatchers.IO) {
        val body = FormBody.Builder()
            .add("item_id", trackingId.trim().uppercase())
            .build()

        val request = Request.Builder()
            .url(AppConfig.TRACKING_ENDPOINT_URL)
            .post(body)
            .header("Origin", AppConfig.TRACKING_ORIGIN_HEADER)
            .header("Referer", AppConfig.TRACKING_REFERER_HEADER)
            .header("User-Agent", AppConfig.MOBILE_USER_AGENT)
            .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9,bn;q=0.8")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ApiFetchResult.Failure(
                        type = ApiErrorType.SERVER_ERROR,
                        detail = "HTTP ${response.code}"
                    )
                }
                if (rawBody.isBlank()) {
                    return@withContext ApiFetchResult.Failure(
                        type = ApiErrorType.EMPTY_RESPONSE,
                        detail = "Empty response body"
                    )
                }
                ApiFetchResult.Success(html = rawBody, httpCode = response.code)
            }
        } catch (_: UnknownHostException) {
            ApiFetchResult.Failure(
                type = ApiErrorType.OFFLINE,
                detail = "No internet connection"
            )
        } catch (_: SocketTimeoutException) {
            ApiFetchResult.Failure(
                type = ApiErrorType.TIMEOUT,
                detail = "Request timed out"
            )
        } catch (ioe: IOException) {
            ApiFetchResult.Failure(
                type = ApiErrorType.OFFLINE,
                detail = ioe.localizedMessage ?: "Network unavailable"
            )
        } catch (e: Exception) {
            ApiFetchResult.Failure(
                type = ApiErrorType.UNEXPECTED,
                detail = e.localizedMessage ?: "Unexpected error"
            )
        }
    }
}
