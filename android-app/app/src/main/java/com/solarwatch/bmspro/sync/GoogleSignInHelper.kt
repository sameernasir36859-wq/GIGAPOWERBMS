package com.solarwatch.bmspro.sync

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.solarwatch.bmspro.R
import com.solarwatch.bmspro.SolarWatchApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface GoogleSignInResult {
    data class Success(
        val uid: String,
        val email: String?,
        val emailVerified: Boolean
    ) : GoogleSignInResult

    data object Cancelled : GoogleSignInResult

    data class Error(val message: String) : GoogleSignInResult
}

/**
 * Pure-Kotlin helper for validating OAuth configuration and producing clear operator messages.
 * Contains zero Android/Firebase/Bluetooth dependencies so it can be unit-tested on the JVM.
 */
object GoogleSignInErrorMapper {
    const val EXPECTED_PROJECT_ID = "gen-lang-client-0588372091"

    fun validateWebClientId(rawClientId: String?): String? {
        val trimmed = rawClientId?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return "Missing default_web_client_id for project $EXPECTED_PROJECT_ID."
        }
        if (trimmed.contains("REPLACE_WITH_") || trimmed.contains("YOUR_")) {
            return "Invalid default_web_client_id placeholder detected. Set the genuine Web OAuth client ID from Firebase Console."
        }
        if (!trimmed.endsWith(".apps.googleusercontent.com")) {
            return "Invalid default_web_client_id format: expected a *.apps.googleusercontent.com OAuth client ID."
        }
        return null
    }

    fun mapAuthError(errorCode: String?, rawMessage: String?): String {
        val cleanMsg = rawMessage?.trim().orEmpty()
        return when (errorCode) {
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                "Google credential could not be verified by Firebase Auth. Check SHA-1 fingerprint and OAuth configuration for com.solarwatch.bmspro."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network unavailable during Google Sign-In. BLE stays connected and offline packets remain safely cached."
            "ERROR_USER_DISABLED" ->
                "This Google account has been disabled in Firebase Authentication."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Google Sign-In provider is disabled in Firebase Console Authentication settings."
            else -> if (cleanMsg.isNotEmpty()) {
                "Google Sign-In failed: $cleanMsg"
            } else {
                "Google Sign-In failed. Confirm google-services.json, SHA-1 fingerprint, and internet connectivity."
            }
        }
    }

    fun mapCredentialError(typeName: String?, rawMessage: String?): String {
        val lower = rawMessage?.lowercase().orEmpty()
        if (typeName == "NoCredentialException" || lower.contains("no credential")) {
            return "No Google account available on this device. Add a Google account in Android Settings and ensure SHA-1 is registered in Firebase Console."
        }
        if (lower.contains("developer_error") || lower.contains("10:") || lower.contains("sha")) {
            return "Google Sign-In configuration error (SHA-1 mismatch or missing OAuth client for com.solarwatch.bmspro)."
        }
        if (lower.contains("network")) {
            return "Network unavailable during Google Sign-In. BLE stays connected and offline packets remain cached."
        }
        return if (!rawMessage.isNullOrBlank()) {
            "Google Sign-In unavailable: ${rawMessage.trim()}"
        } else {
            "Google Sign-In failed to retrieve a credential from Android Credential Manager."
        }
    }
}

/**
 * Genuine Android Google Sign-In using AndroidX Credential Manager + Google ID + Firebase Auth.
 * Completely independent of Bluetooth / BLE lifecycle. Never clears or modifies Room offline telemetry.
 */
object GoogleSignInHelper {
    private const val TAG = "GoogleSignInHelper"

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    suspend fun signInWithGoogle(context: Context): GoogleSignInResult {
        if (!SolarWatchApplication.firebaseInitialized) {
            return GoogleSignInResult.Error(
                SolarWatchApplication.firebaseConfigError
                    ?: "Firebase is not initialized. Place genuine android-app/app/google-services.json before signing in."
            )
        }

        val activity = context.findActivity()
            ?: return GoogleSignInResult.Error("Unable to open Google Sign-In sheet: Activity context unavailable.")

        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        val clientIdError = GoogleSignInErrorMapper.validateWebClientId(webClientId)
        if (clientIdError != null) {
            return GoogleSignInResult.Error(clientIdError)
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId!!.trim())
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )

            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return GoogleSignInResult.Error(
                    "Unexpected credential type returned by Android Credential Manager."
                )
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            if (idToken.isBlank()) {
                return GoogleSignInResult.Error("Google ID token was empty. Please try signing in again.")
            }

            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = FirebaseAuth.getInstance()
                .signInWithCredential(firebaseCredential)
                .await()

            val user = authResult.user
                ?: return GoogleSignInResult.Error("Firebase Auth completed without returning an operator user.")

            GoogleSignInResult.Success(
                uid = user.uid,
                email = user.email,
                emailVerified = user.isEmailVerified
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available", e)
            GoogleSignInResult.Error(
                GoogleSignInErrorMapper.mapCredentialError("NoCredentialException", e.message)
            )
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager sign-in failed", e)
            GoogleSignInResult.Error(
                GoogleSignInErrorMapper.mapCredentialError(e::class.simpleName, e.message)
            )
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Failed to parse Google ID token", e)
            GoogleSignInResult.Error("Failed to parse Google ID token: ${e.message ?: "invalid payload"}")
        } catch (e: FirebaseAuthException) {
            Log.w(TAG, "FirebaseAuth Google sign-in rejected: ${e.errorCode}", e)
            GoogleSignInResult.Error(
                GoogleSignInErrorMapper.mapAuthError(e.errorCode, e.message)
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected Google Sign-In failure", t)
            GoogleSignInResult.Error(
                "Google Sign-In failed: ${t.message ?: t::class.simpleName ?: "unknown error"}"
            )
        }
    }

    /**
     * Signs out of Firebase Auth and clears Credential Manager active selection.
     * Does NOT disconnect BLE and does NOT clear or delete any Room offline telemetry packets.
     */
    suspend fun signOut(context: Context): String? {
        if (SolarWatchApplication.firebaseInitialized) {
            runCatching { FirebaseAuth.getInstance().signOut() }
                .onFailure { Log.w(TAG, "FirebaseAuth signOut warning", it) }
        }
        return try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Credential state clear warning", e)
            "Signed out of Firebase Auth; Android credential state could not be cleared."
        } catch (t: Throwable) {
            Log.w(TAG, "Unexpected sign-out credential warning", t)
            null
        }
    }
}
