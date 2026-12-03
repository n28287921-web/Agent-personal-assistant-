package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class WhatsAppTextBody(
    val body: String
)

@JsonClass(generateAdapter = true)
data class WhatsAppCloudMessageRequest(
    @Json(name = "messaging_product") val messagingProduct: String = "whatsapp",
    val to: String,
    val type: String = "text",
    val text: WhatsAppTextBody
)

@JsonClass(generateAdapter = true)
data class MetaGraphResultResponse(
    val id: String? = null,
    @Json(name = "messaging_product") val messagingProduct: String? = null
)

interface MetaGraphApiService {
    @POST("{phoneNumberId}/messages")
    suspend fun sendWhatsAppTextMessage(
        @Path("phoneNumberId") phoneNumberId: String,
        @Header("Authorization") bearerToken: String,
        @Body body: WhatsAppCloudMessageRequest
    ): Response<MetaGraphResultResponse>

    @POST("{igUserId}/media")
    suspend fun createInstagramMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("image_url") imageUrl: String,
        @Query("caption") caption: String,
        @Query("access_token") accessToken: String
    ): Response<MetaGraphResultResponse>

    @POST("{igUserId}/media_publish")
    suspend fun publishInstagramMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("creation_id") creationId: String,
        @Query("access_token") accessToken: String
    ): Response<MetaGraphResultResponse>
}
