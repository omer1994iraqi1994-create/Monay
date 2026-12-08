package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.BuildConfig
import com.example.security.SecurityValidators
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class TopUpOrderRequest(
    val referenceNumber: String,
    val carrier: String,
    val sku: String,
    val phoneNumber: String,
    val amountIqd: Long
)

@JsonClass(generateAdapter = true)
data class TopUpOrderResponse(
    val accepted: Boolean,
    val status: String, // Pending, Processing, Completed, Rejected
    val providerTransactionId: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class AdSsvVerifyRequest(
    val userId: String,
    val taskId: String,
    val adNetwork: String,
    val ssvTransactionId: String
)

@JsonClass(generateAdapter = true)
data class AdSsvVerifyResponse(
    val verified: Boolean,
    val pointsAwarded: Long = 0L,
    val verificationToken: String? = null,
    val reason: String? = null
)

@JsonClass(generateAdapter = true)
data class PushTokenRequest(
    val userId: String,
    val deviceHash: String,
    val fcmToken: String
)

/**
 * Retrofit contract for connecting Earn Iraq to an official HTTPS backend proxy.
 * Distributor secret keys (Asiacell / Zain Iraq / Korek), AdMob SSV keys, and FCM credentials
 * MUST stay strictly on that backend server — never inside the Android APK.
 */
interface EarnIraqRemoteApi {
    @POST("v1/topup/submit")
    suspend fun submitTopUp(@Body body: TopUpOrderRequest): Response<TopUpOrderResponse>

    @GET("v1/topup/status/{referenceNumber}")
    suspend fun checkTopUpStatus(@Path("referenceNumber") referenceNumber: String): Response<TopUpOrderResponse>

    @POST("v1/ads/verify-ssv")
    suspend fun verifyRewardedAdSsv(@Body body: AdSsvVerifyRequest): Response<AdSsvVerifyResponse>

    @POST("v1/notifications/register-token")
    suspend fun registerPushToken(@Body body: PushTokenRequest): Response<Unit>
}

class RemoteApiClientFactory {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    }
                )
            }
        }
        .build()

    fun createIfConfigured(rawBaseUrl: String): EarnIraqRemoteApi? {
        val clean = rawBaseUrl.trim()
        if (clean.isEmpty()) return null
        if (!SecurityValidators.isSafeExternalHttpsUrl(clean)) return null
        val normalized = if (clean.endsWith("/")) clean else "$clean/"
        return runCatching {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(EarnIraqRemoteApi::class.java)
        }.getOrNull()
    }
}

/**
 * Real-time Android connectivity observer using ConnectivityManager.NetworkCallback.
 */
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentlyOnline()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _isOnline.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    init {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(request, callback)
        }
    }

    private fun checkCurrentlyOnline(): Boolean {
        val network = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
