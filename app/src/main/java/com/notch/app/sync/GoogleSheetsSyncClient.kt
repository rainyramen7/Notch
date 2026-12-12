package com.notch.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class PairingConfig(
    val webAppUrl: String,
    val secret: String
)

/**
 * Encodes/decodes compact `notch://pair?url=...&secret=...` links used by
 * the Pairing QR code and Copy/Paste setup link flow between Phone A and Phone B.
 */
object PairingLinkCodec {

    fun encode(webAppUrl: String, secret: String): String {
        val encUrl = URLEncoder.encode(webAppUrl.trim(), "UTF-8")
        val encSecret = URLEncoder.encode(secret.trim(), "UTF-8")
        return "notch://pair?url=$encUrl&secret=$encSecret"
    }

    fun decode(raw: String): PairingConfig? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("notch://pair", ignoreCase = true)) return null
        return runCatching {
            val uri = URI(trimmed)
            val query = uri.rawQuery ?: return null
            val params = query.split("&").mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else {
                    val key = URLDecoder.decode(part.substring(0, idx), "UTF-8")
                    val value = URLDecoder.decode(part.substring(idx + 1), "UTF-8")
                    key to value
                }
            }.toMap()
            val url = params["url"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val secret = params["secret"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            PairingConfig(webAppUrl = url, secret = secret)
        }.getOrNull()
    }
}

@Serializable
private data class SheetsPullRequest(
    val action: String = "pull",
    val secret: String
)

@Serializable
private data class SheetsPushRequest(
    val action: String = "push",
    val secret: String,
    val document: NotchDocument
)

@Serializable
private data class SheetsPullResponse(
    val ok: Boolean = false,
    val sheetName: String? = null,
    val document: NotchDocument? = null,
    val error: String? = null
)

@Serializable
private data class SheetsPushResponse(
    val ok: Boolean = false,
    val sheetName: String? = null,
    val updatedAtEpochMs: Long? = null,
    val error: String? = null
)

data class SheetPullResult(
    val sheetName: String,
    val document: NotchDocument
)

/**
 * Lightweight HTTPS client for syncing Notch with a personal Google Sheet
 * backed by `google-apps-script/Code.gs`.
 *
 * Requires zero Google Cloud Console setup, zero OAuth consent screens, and zero SHA-1 keys.
 */
class GoogleSheetsSyncClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun pullDocument(
        webAppUrl: String,
        secret: String
    ): SheetPullResult = withContext(Dispatchers.IO) {
        val cleanUrl = validateWebAppUrl(webAppUrl)
        val payload = json.encodeToString(SheetsPullRequest(action = "pull", secret = secret.trim()))
        val body = postToAppsScript(cleanUrl, payload)
        val parsed = parseResponse(body, SheetsPullResponse.serializer())
        if (!parsed.ok) {
            throw IOException(parsed.error ?: "Google Sheet rejected sync request.")
        }
        val doc = parsed.document
            ?: throw IOException("Google Sheet returned an empty sync document.")
        SheetPullResult(
            sheetName = parsed.sheetName?.takeIf { it.isNotBlank() } ?: "Google Sheet",
            document = doc
        )
    }

    suspend fun pushDocument(
        webAppUrl: String,
        secret: String,
        document: NotchDocument
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = validateWebAppUrl(webAppUrl)
        val payload = json.encodeToString(
            SheetsPushRequest(
                action = "push",
                secret = secret.trim(),
                document = document
            )
        )
        val body = postToAppsScript(cleanUrl, payload)
        val parsed = parseResponse(body, SheetsPushResponse.serializer())
        if (!parsed.ok) {
            throw IOException(parsed.error ?: "Failed to write updates to Google Sheet.")
        }
        parsed.sheetName?.takeIf { it.isNotBlank() } ?: "Google Sheet"
    }

    private fun validateWebAppUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://")) {
            throw IOException("Web App URL must start with https://")
        }
        if (!trimmed.contains("script.google.com") && !trimmed.contains("script.googleusercontent.com")) {
            throw IOException("Enter a Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec).")
        }
        return trimmed
    }

    private fun postToAppsScript(url: String, jsonPayload: String): String {
        val request = Request.Builder()
            .url(url)
            .post(jsonPayload.toRequestBody("text/plain; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Sheet sync HTTP ${response.code}: ${compactSnippet(responseBody)}")
            }
            if (responseBody.trimStart().startsWith("<")) {
                throw IOException(
                    "Google returned a web/login page instead of JSON. In Apps Script -> Deploy, set 'Who has access' to 'Anyone' and copy the /exec URL."
                )
            }
            return responseBody
        }
    }

    private fun <T> parseResponse(
        body: String,
        serializer: kotlinx.serialization.KSerializer<T>
    ): T {
        return try {
            json.decodeFromString(serializer, body)
        } catch (e: Exception) {
            throw IOException("Unexpected response from Google Sheet: ${compactSnippet(body)}", e)
        }
    }

    private fun compactSnippet(raw: String): String {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        return if (cleaned.length > 160) cleaned.take(160) + "…" else cleaned.ifEmpty { "Empty response" }
    }
}
