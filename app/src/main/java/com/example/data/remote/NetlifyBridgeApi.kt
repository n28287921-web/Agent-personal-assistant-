package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class PermissionSummaryPayload(
    val microphone: Boolean,
    val camera: Boolean,
    val contacts: Boolean,
    val callPhone: Boolean,
    val postNotifications: Boolean,
    val notificationListener: Boolean,
    val accessibilityService: Boolean,
    val batteryUnrestricted: Boolean
)

@JsonClass(generateAdapter = true)
data class NotificationSnapshotPayload(
    val appLabel: String,
    val title: String,
    val text: String,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class AgentSyncRequest(
    val deviceModel: String,
    val androidVersion: String,
    val packageName: String,
    val activeTaskCount: Int,
    val activeForegroundApp: String,
    val permissions: PermissionSummaryPayload,
    val recentNotifications: List<NotificationSnapshotPayload>,
    val sentAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class RemoteCommandDto(
    val id: String,
    val commandText: String,
    val language: String = "auto",
    val createdAt: Long = 0L,
    val status: String = "pending"
)

@JsonClass(generateAdapter = true)
data class AgentSyncResponse(
    val ok: Boolean = false,
    val message: String = "",
    val serverTime: Long = 0L,
    val pendingCommands: List<RemoteCommandDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CommandAckRequest(
    val commandId: String,
    val status: String,
    val detail: String = ""
)

interface NetlifyBridgeService {
    @POST
    suspend fun syncAgentState(
        @Url fullEndpointUrl: String,
        @Header("Authorization") bearerHeader: String?,
        @Body payload: AgentSyncRequest
    ): Response<AgentSyncResponse>

    @GET
    suspend fun fetchPendingCommands(
        @Url fullEndpointUrl: String,
        @Header("Authorization") bearerHeader: String?,
        @Query("action") action: String = "commands"
    ): Response<AgentSyncResponse>

    @POST
    suspend fun acknowledgeCommand(
        @Url fullEndpointUrl: String,
        @Header("Authorization") bearerHeader: String?,
        @Query("action") action: String = "ack",
        @Body payload: CommandAckRequest
    ): Response<AgentSyncResponse>
}

object NetworkClientFactory {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    val netlifyBridgeService: NetlifyBridgeService by lazy {
        Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NetlifyBridgeService::class.java)
    }

    val metaGraphService: MetaGraphApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/v21.0/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MetaGraphApiService::class.java)
    }
}
