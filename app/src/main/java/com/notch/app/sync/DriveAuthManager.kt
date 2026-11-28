package com.notch.app.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed interface DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthResult
    data class Error(val message: String) : DriveAuthResult
}

/**
 * Requests least-privilege Google Drive access using ONLY the drive.file scope
 * via Google Play Services Identity AuthorizationClient (no hardcoded client secret in APK).
 */
class DriveAuthManager(private val context: Context) {

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    }

    private val authClient = Identity.getAuthorizationClient(context)

    suspend fun authorize(): DriveAuthResult {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = authClient.authorize(request).await()
            when {
                result.hasResolution() && result.pendingIntent != null -> {
                    DriveAuthResult.NeedsResolution(result.pendingIntent!!)
                }
                !result.accessToken.isNullOrBlank() -> {
                    DriveAuthResult.Authorized(result.accessToken!!)
                }
                else -> {
                    DriveAuthResult.Error("No Drive access token returned. Check Google Cloud OAuth setup.")
                }
            }
        } catch (e: Exception) {
            DriveAuthResult.Error(
                e.localizedMessage ?: "Google Drive sign-in failed. Verify OAuth client SHA-1 in Google Cloud Console."
            )
        }
    }

    fun extractTokenFromActivityResult(data: Intent?): DriveAuthResult {
        if (data == null) return DriveAuthResult.Error("Google Drive authorization was cancelled.")
        return try {
            val result = authClient.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                DriveAuthResult.Authorized(token)
            } else {
                DriveAuthResult.Error("Authorization succeeded without an access token.")
            }
        } catch (e: Exception) {
            DriveAuthResult.Error(e.localizedMessage ?: "Failed to complete Google Drive authorization.")
        }
    }
}
