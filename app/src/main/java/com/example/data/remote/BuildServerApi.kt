package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.io.File
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val ok: Boolean = false,
    val workerConnected: Boolean = false,
    val androidSdkAvailable: Boolean = false,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class RemoteBuildRequest(
    val projectId: String,
    val format: String,
    val configJson: String
)

@JsonClass(generateAdapter = true)
data class RemoteBuildResponse(
    val jobId: String,
    val status: String,
    val message: String = "",
    val logs: List<String> = emptyList(),
    val apkDownloadUrl: String? = null,
    val aabDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val signingFingerprint: String? = null,
    val error: String? = null
)

interface HtaBackendRetrofit {
    @GET("api/health")
    suspend fun health(): HealthResponse

    @POST("api/builds")
    suspend fun startBuild(@Body request: RemoteBuildRequest): RemoteBuildResponse

    @Multipart
    @POST("api/builds/{jobId}/source")
    suspend fun uploadSourceBundle(
        @Path("jobId") jobId: String,
        @Part file: MultipartBody.Part
    ): RemoteBuildResponse

    @GET("api/builds/{jobId}")
    suspend fun getBuildStatus(@Path("jobId") jobId: String): RemoteBuildResponse
}

data class UrlProbeResult(
    val reachable: Boolean,
    val httpCode: Int,
    val titleOrMessage: String,
    val latencyMs: Long
)

class BuildServerClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createApi(baseUrl: String): HtaBackendRetrofit {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(HtaBackendRetrofit::class.java)
    }

    fun probeUrl(url: String): UrlProbeResult {
        val start = System.currentTimeMillis()
        return try {
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "HTAPro-Inspector/1.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val elapsed = System.currentTimeMillis() - start
                val bodyPreview = res.body?.string()?.take(2048).orEmpty()
                val title = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
                    .find(bodyPreview)?.groupValues?.getOrNull(1)?.trim()
                UrlProbeResult(
                    reachable = res.isSuccessful,
                    httpCode = res.code,
                    titleOrMessage = title?.ifBlank { "HTTP ${res.code} OK" } ?: "HTTP ${res.code} ${res.message}",
                    latencyMs = elapsed
                )
            }
        } catch (e: Exception) {
            UrlProbeResult(
                reachable = false,
                httpCode = 0,
                titleOrMessage = e.localizedMessage ?: "Network probe failed",
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    fun createMultipartFile(fieldName: String, file: File): MultipartBody.Part {
        val mediaType = "application/zip".toMediaTypeOrNull()
        val body = file.asRequestBody(mediaType)
        return MultipartBody.Part.createFormData(fieldName, file.name, body)
    }

    fun downloadFile(url: String, destination: File): File {
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Download failed with HTTP ${res.code}")
            val bytes = res.body?.byteStream() ?: error("Empty response stream")
            destination.parentFile?.mkdirs()
            destination.outputStream().use { out -> bytes.copyTo(out) }
        }
        return destination
    }
}
