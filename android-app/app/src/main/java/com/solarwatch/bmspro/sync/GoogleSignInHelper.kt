package com.solarwatch.bmspro.sync

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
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

enum class CredentialErrorCategory {
    CONFIGURATION,
    NETWORK,
    THROTTLED,
    PROVIDER_UNAVAILABLE,
    INTERRUPTED,
    NO_USABLE_CREDENTIAL,
    OTHER
}

data class CredentialFailureInfo(
    val category: CredentialErrorCategory,
    val typeName: String?,
    val rawMessage: String?,
    val userMessage: String
)

/**
 * Pure-Kotlin helper for validating OAuth configuration and producing accurate operator messages.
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

    fun classifyCredentialError(typeName: String?, rawMessage: String?): CredentialErrorCategory {
        val lower = rawMessage?.lowercase().orEmpty()
        val type = typeName.orEmpty()

        // Check specific configuration / Play Services codes FIRST, because Play Services
        // frequently wraps [28444] developer console errors and [10] errors inside NoCredentialException.
        if (
            lower.contains("28444") ||
            lower.contains("developer console") ||
            lower.contains("developer_error") ||
            lower.contains("10:") ||
            lower.contains("not authorized") ||
            lower.contains("sha-1") ||
            lower.contains("sha1") ||
            lower.contains("fingerprint") ||
            lower.contains("signature") ||
            lower.contains("unregistered") ||
            lower.contains("invalid client") ||
            lower.contains("audience")
        ) {
            return CredentialErrorCategory.CONFIGURATION
        }

        if (
            lower.contains("network") ||
            lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("offline") ||
            lower.contains("unable to resolve") ||
            lower.contains("no internet") ||
            lower.contains("unreachable") ||
            lower.contains("connection") ||
            Regex("""\b7:\s""").containsMatchIn(lower)
        ) {
            return CredentialErrorCategory.NETWORK
        }

        if (
            lower.contains("28436") ||
            lower.contains("temporarily blocked") ||
            lower.contains("cooldown") ||
            lower.contains("too many") ||
            lower.contains("rate limit") ||
            lower.contains("opted out") ||
            lower.contains("disabled the feature") ||
            lower.contains("sign-in prompts") ||
            lower.contains("reauth failed")
        ) {
            return CredentialErrorCategory.THROTTLED
        }

        if (
            type == "GetCredentialInterruptedException" ||
            lower.contains("interrupted")
        ) {
            return CredentialErrorCategory.INTERRUPTED
        }

        if (
            type == "GetCredentialUnsupportedException" ||
            type == "GetCredentialProviderConfigurationException" ||
            lower.contains("credential provider") ||
            lower.contains("play services") ||
            lower.contains("google play") ||
            lower.contains("not supported") ||
            lower.contains("provider configuration")
        ) {
            return CredentialErrorCategory.PROVIDER_UNAVAILABLE
        }

        if (type == "NoCredentialException" || lower.contains("no credential")) {
            return CredentialErrorCategory.NO_USABLE_CREDENTIAL
        }

        return CredentialErrorCategory.OTHER
    }

    fun shouldAttemptFallback(typeName: String?, rawMessage: String?): Boolean {
        return when (classifyCredentialError(typeName, rawMessage)) {
            CredentialErrorCategory.NO_USABLE_CREDENTIAL,
            CredentialErrorCategory.PROVIDER_UNAVAILABLE,
            CredentialErrorCategory.OTHER -> true
            CredentialErrorCategory.CONFIGURATION,
            CredentialErrorCategory.NETWORK,
            CredentialErrorCategory.THROTTLED,
            CredentialErrorCategory.INTERRUPTED -> false
        }
    }

    fun mapAuthError(errorCode: String?, rawMessage: String?): String {
        val cleanMsg = rawMessage?.trim().orEmpty()
        return when (errorCode) {
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                "Google credential could not be verified by Firebase Auth. Check SHA-1 fingerprint and OAuth configuration for com.solarwatch.bmspro."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network unavailable during Google Sign-In. Check internet connectivity and retry."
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

    fun buildCredentialFailure(typeName: String?, rawMessage: String?): CredentialFailureInfo {
        val category = classifyCredentialError(typeName, rawMessage)
        val detail = rawMessage?.trim()?.takeIf { it.isNotEmpty() }?.let { " (Details: $it)" }.orEmpty()
        val message = when (category) {
            CredentialErrorCategory.CONFIGURATION ->
                "Google Sign-In configuration error for com.solarwatch.bmspro. Verify that this APK's signing SHA-1 fingerprint and Web OAuth client ID are registered in Firebase Console.$detail"
            CredentialErrorCategory.NETWORK ->
                "Network unavailable during Google Sign-In. Check internet connectivity and try again.$detail"
            CredentialErrorCategory.THROTTLED ->
                "Google Sign-In prompts are temporarily blocked or disabled in Google Settings. Check Settings > Google > Google Account sign-in prompts, or retry shortly.$detail"
            CredentialErrorCategory.PROVIDER_UNAVAILABLE ->
                "Android Credential Manager / Google Play Services sign-in provider is unavailable or outdated on this device. Update Google Play Services and retry.$detail"
            CredentialErrorCategory.INTERRUPTED ->
                "Google Sign-In was interrupted before completing. Please try again.$detail"
            CredentialErrorCategory.NO_USABLE_CREDENTIAL ->
                "Android Credential Manager returned no selectable Google credential for com.solarwatch.bmspro. If a Google account is already synced in Android Settings, verify Google Play Services updates, enable Google Account sign-in prompts, and confirm this APK's signing SHA-1 is registered in Firebase Console.$detail"
            CredentialErrorCategory.OTHER -> if (detail.isNotEmpty()) {
                "Google Sign-In unavailable (${typeName ?: "CredentialError"})$detail"
            } else {
                "Google Sign-In failed to retrieve a credential from Android Credential Manager."
            }
        }
        return CredentialFailureInfo(
            category = category,
            typeName = typeName,
            rawMessage = rawMessage,
            userMessage = message
        )
    }

    fun mapCredentialError(typeName: String?, rawMessage: String?): String =
        buildCredentialFailure(typeName, rawMessage).userMessage

    private fun categoryPriority(category: CredentialErrorCategory): Int = when (category) {
        CredentialErrorCategory.CONFIGURATION -> 6
        CredentialErrorCategory.NETWORK -> 5
        CredentialErrorCategory.THROTTLED -> 4
        CredentialErrorCategory.PROVIDER_UNAVAILABLE -> 3
        CredentialErrorCategory.INTERRUPTED -> 2
        CredentialErrorCategory.OTHER -> 1
        CredentialErrorCategory.NO_USABLE_CREDENTIAL -> 0
    }

    fun pickMostDiagnosticError(
        primary: CredentialFailureInfo,
        fallback: CredentialFailureInfo
    ): CredentialFailureInfo {
        return if (categoryPriority(fallback.category) > categoryPriority(primary.category)) {
            fallback
        } else {
            primary
        }
    }
}

/**
 * Genuine Android Google Sign-In using AndroidX Credential Manager + Google Identity Services + Firebase Auth.
 *
 * Uses `GetSignInWithGoogleOption` as the primary explicit account-picker flow for button taps so
 * synchronized Google accounts on the device remain selectable even when One Tap is cooled down.
 * Falls back to `GetGoogleIdOption(filterByAuthorizedAccounts = false)` when appropriate.
 * Completely independent of Bluetooth / BLE lifecycle.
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

    private sealed interface CredentialFetchResult {
        data class Retrieved(val response: GetCredentialResponse) : CredentialFetchResult
        data object Cancelled : CredentialFetchResult
        data class Failed(val info: CredentialFailureInfo) : CredentialFetchResult
    }

    private suspend fun fetchCredential(
        credentialManager: CredentialManager,
        activity: Activity,
        request: GetCredentialRequest,
        flowName: String
    ): CredentialFetchResult {
        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            CredentialFetchResult.Retrieved(response)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            CredentialFetchResult.Cancelled
        } catch (e: GetCredentialInterruptedException) {
            Log.w(TAG, "$flowName interrupted", e)
            CredentialFetchResult.Failed(
                GoogleSignInErrorMapper.buildCredentialFailure(
                    "GetCredentialInterruptedException",
                    e.message
                )
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "$flowName returned NoCredentialException: ${e.message}", e)
            CredentialFetchResult.Failed(
                GoogleSignInErrorMapper.buildCredentialFailure(
                    "NoCredentialException",
                    e.message
                )
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w(TAG, "$flowName provider configuration error: ${e.message}", e)
            CredentialFetchResult.Failed(
                GoogleSignInErrorMapper.buildCredentialFailure(
                    "GetCredentialProviderConfigurationException",
                    e.message
                )
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(TAG, "$flowName unsupported on device: ${e.message}", e)
            CredentialFetchResult.Failed(
                GoogleSignInErrorMapper.buildCredentialFailure(
                    "GetCredentialUnsupportedException",
                    e.message
                )
            )
        } catch (e: GetCredentialException) {
            Log.w(TAG, "$flowName failed (${e::class.simpleName}): ${e.message}", e)
            CredentialFetchResult.Failed(
                GoogleSignInErrorMapper.buildCredentialFailure(
                    e::class.simpleName,
                    e.message
                )
            )
        }
    }

    suspend fun signInWithGoogle(context: Context): GoogleSignInResult {
        if (!SolarWatchApplication.firebaseInitialized) {
            return GoogleSignInResult.Error(
                SolarWatchApplication.firebaseConfigError
                    ?: "Firebase is not initialized. Genuine google-services.json is required before signing in."
            )
        }

        val activity = context.findActivity()
            ?: return GoogleSignInResult.Error("Unable to open Google Sign-In sheet: Activity context unavailable.")
        if (activity.isFinishing || activity.isDestroyed) {
            return GoogleSignInResult.Error("Unable to open Google Sign-In sheet: screen is closing. Please retry.")
        }

        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        val clientIdError = GoogleSignInErrorMapper.validateWebClientId(webClientId)
        if (clientIdError != null) {
            return GoogleSignInResult.Error(clientIdError)
        }
        val trimmedWebClientId = webClientId!!.trim()

        return try {
            val credentialManager = CredentialManager.create(activity)

            // Primary flow: explicit "Sign in with Google" account-picker dialog (recommended by Google
            // for button-triggered sign-in; lists synchronized device accounts and avoids One Tap cooldown).
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(trimmedWebClientId)
                .build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val response = when (
                val primaryResult = fetchCredential(
                    credentialManager = credentialManager,
                    activity = activity,
                    request = primaryRequest,
                    flowName = "GetSignInWithGoogleOption"
                )
            ) {
                is CredentialFetchResult.Retrieved -> primaryResult.response
                is CredentialFetchResult.Cancelled -> return GoogleSignInResult.Cancelled
                is CredentialFetchResult.Failed -> {
                    val primaryFailure = primaryResult.info
                    if (!GoogleSignInErrorMapper.shouldAttemptFallback(
                            primaryFailure.typeName,
                            primaryFailure.rawMessage
                        )
                    ) {
                        return GoogleSignInResult.Error(primaryFailure.userMessage)
                    }

                    // Fallback flow: Credential Manager Google ID option showing all device accounts.
                    Log.i(TAG, "Primary Google account picker failed (${primaryFailure.category}); retrying with GetGoogleIdOption fallback.")
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setServerClientId(trimmedWebClientId)
                        .setFilterByAuthorizedAccounts(false)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()

                    when (
                        val fallbackResult = fetchCredential(
                            credentialManager = credentialManager,
                            activity = activity,
                            request = fallbackRequest,
                            flowName = "GetGoogleIdOption"
                        )
                    ) {
                        is CredentialFetchResult.Retrieved -> fallbackResult.response
                        is CredentialFetchResult.Cancelled -> return GoogleSignInResult.Cancelled
                        is CredentialFetchResult.Failed -> {
                            val bestFailure = GoogleSignInErrorMapper.pickMostDiagnosticError(
                                primary = primaryFailure,
                                fallback = fallbackResult.info
                            )
                            return GoogleSignInResult.Error(bestFailure.userMessage)
                        }
                    }
                }
            }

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
     * Next sign-in always presents a fresh account selection prompt.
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
