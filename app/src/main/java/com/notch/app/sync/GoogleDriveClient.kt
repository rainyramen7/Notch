package com.notch.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class DriveFileMetadata(
    val id: String,
    val name: String,
    val modifiedTime: String? = null,
    val folderId: String? = null
)

@Serializable
private data class DriveFileListResponse(
    val files: List<DriveFileItem> = emptyList()
)

@Serializable
private data class DriveFileItem(
    val id: String,
    val name: String,
    val trashed: Boolean = false,
    val modifiedTime: String? = null,
    val parents: List<String> = emptyList()
)

/**
 * Lightweight Google Drive REST API v3 client using OkHttp.
 * Operates exclusively under the least-privilege `drive.file` scope on a single human-readable `notch.json` file.
 */
class GoogleDriveClient {

    companion object {
        const val SYNC_FOLDER_NAME = "Notch"
        const val SYNC_FILE_NAME = "notch.json"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val JSON_MIME = "application/json"
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun findExistingSyncFile(
        accessToken: String,
        preferredFileId: String? = null
    ): DriveFileMetadata? = withContext(Dispatchers.IO) {
        if (!preferredFileId.isNullOrBlank()) {
            val verified = getFileMetadata(accessToken, preferredFileId)
            if (verified != null) return@withContext verified
        }

        val url = DRIVE_FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "name = '$SYNC_FILE_NAME' and trashed = false and mimeType != '$FOLDER_MIME'")
            .addQueryParameter("fields", "files(id,name,trashed,modifiedTime,parents)")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "5")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive search failed (HTTP ${response.code}): ${extractApiError(body)}")
            }
            val parsed = json.decodeFromString(DriveFileListResponse.serializer(), body)
            val match = parsed.files.firstOrNull { !it.trashed } ?: return@withContext null
            DriveFileMetadata(
                id = match.id,
                name = match.name,
                modifiedTime = match.modifiedTime,
                folderId = match.parents.firstOrNull()
            )
        }
    }

    suspend fun getFileMetadata(accessToken: String, fileId: String): DriveFileMetadata? =
        withContext(Dispatchers.IO) {
            val url = "$DRIVE_FILES_URL/$fileId".toHttpUrl().newBuilder()
                .addQueryParameter("fields", "id,name,trashed,modifiedTime,parents")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext null
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Could not verify Drive file (HTTP ${response.code}): ${extractApiError(body)}")
                }
                val item = json.decodeFromString(DriveFileItem.serializer(), body)
                if (item.trashed) return@withContext null
                DriveFileMetadata(
                    id = item.id,
                    name = item.name,
                    modifiedTime = item.modifiedTime,
                    folderId = item.parents.firstOrNull()
                )
            }
        }

    suspend fun createSyncFile(
        accessToken: String,
        initialJson: String
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        val folderId = findOrCreateNotchFolder(accessToken)
        val boundary = "notch_boundary_${System.currentTimeMillis()}"
        val metadataJson = """{"name":"$SYNC_FILE_NAME","mimeType":"$JSON_MIME","parents":["$folderId"]}"""

        val multipartBody = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(initialJson)
            append("\r\n--$boundary--")
        }

        val url = DRIVE_UPLOAD_URL.toHttpUrl().newBuilder()
            .addQueryParameter("uploadType", "multipart")
            .addQueryParameter("fields", "id,name,modifiedTime,parents")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Failed to create notch.json in Drive (HTTP ${response.code}): ${extractApiError(body)}")
            }
            val item = json.decodeFromString(DriveFileItem.serializer(), body)
            DriveFileMetadata(
                id = item.id,
                name = item.name,
                modifiedTime = item.modifiedTime,
                folderId = item.parents.firstOrNull() ?: folderId
            )
        }
    }

    suspend fun downloadFile(accessToken: String, fileId: String): String = withContext(Dispatchers.IO) {
        val url = "$DRIVE_FILES_URL/$fileId".toHttpUrl().newBuilder()
            .addQueryParameter("alt", "media")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive download failed (HTTP ${response.code}): ${extractApiError(body)}")
            }
            body
        }
    }

    suspend fun uploadFile(
        accessToken: String,
        fileId: String,
        jsonContent: String
    ): DriveFileMetadata = withContext(Dispatchers.IO) {
        val url = "$DRIVE_UPLOAD_URL/$fileId".toHttpUrl().newBuilder()
            .addQueryParameter("uploadType", "media")
            .addQueryParameter("fields", "id,name,modifiedTime,parents")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .patch(jsonContent.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Drive upload failed (HTTP ${response.code}): ${extractApiError(body)}")
            }
            val item = json.decodeFromString(DriveFileItem.serializer(), body)
            DriveFileMetadata(
                id = item.id,
                name = item.name,
                modifiedTime = item.modifiedTime,
                folderId = item.parents.firstOrNull()
            )
        }
    }

    private fun findOrCreateNotchFolder(accessToken: String): String {
        val searchUrl = DRIVE_FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "name = '$SYNC_FOLDER_NAME' and mimeType = '$FOLDER_MIME' and trashed = false")
            .addQueryParameter("fields", "files(id,name,trashed)")
            .addQueryParameter("pageSize", "1")
            .build()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(searchReq).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                val parsed = json.decodeFromString(DriveFileListResponse.serializer(), body)
                parsed.files.firstOrNull { !it.trashed }?.let { return it.id }
            }
        }

        val createBody = """{"name":"$SYNC_FOLDER_NAME","mimeType":"$FOLDER_MIME"}"""
        val createReq = Request.Builder()
            .url("$DRIVE_FILES_URL?fields=id,name")
            .header("Authorization", "Bearer $accessToken")
            .post(createBody.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .build()

        httpClient.newCall(createReq).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Failed to create Notch folder in Drive (HTTP ${response.code}): ${extractApiError(body)}")
            }
            val item = json.decodeFromString(DriveFileItem.serializer(), body)
            return item.id
        }
    }

    private fun extractApiError(body: String): String {
        val compact = body.replace(Regex("\\s+"), " ").trim()
        return if (compact.length > 180) compact.take(180) + "…" else compact.ifEmpty { "Unknown error" }
    }
}
