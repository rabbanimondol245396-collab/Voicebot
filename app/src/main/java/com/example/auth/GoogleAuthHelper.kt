package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.network.NetworkConnectivityHelper
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.credentialRequestContext(): Context {
    val activity = findActivity() ?: return this
    return MutableContextWrapper(activity)
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    if (!NetworkConnectivityHelper.checkInternetStatus(context).isConnected) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val response = withTimeoutOrNull(4500L) {
                credentialManager.getCredential(MutableContextWrapper(activity), request)
            }
            val cred = response?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    onInternetRequired: () -> Unit = {}
) {
    if (!NetworkConnectivityHelper.checkInternetStatus(context).isConnected) {
        onInternetRequired()
        return
    }

    val activity = context.findActivity()
    val playServicesStatus = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
    if (playServicesStatus != ConnectionResult.SUCCESS) {
        if (activity != null && GoogleApiAvailability.getInstance().isUserResolvableError(playServicesStatus)) {
            GoogleApiAvailability.getInstance().getErrorDialog(activity, playServicesStatus, 9001)?.show()
        }
        onAuthError("এই ফোনে Google Play Services আপডেট বা সক্রিয় করা প্রয়োজন। Play Store থেকে Google Play Services আপডেট করে আবার চেষ্টা করুন।")
        return
    }

    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In কনফিগারেশন পাওয়া যায়নি (default_web_client_id)।")
        return
    }

    val requestContext = context.credentialRequestContext()
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val response = try {
                credentialManager.getCredential(requestContext, primaryRequest)
            } catch (primaryEx: Exception) {
                if (shouldRetryWithGoogleIdOption(primaryEx)) {
                    Log.w(
                        "Auth",
                        "Primary SIWG flow failed (${primaryEx::class.simpleName}: ${primaryEx.message}), retrying with GetGoogleIdOption",
                        primaryEx
                    )
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(requestContext, fallbackRequest)
                } else {
                    throw primaryEx
                }
            }

            completeFirebaseSignIn(response, onAuthSuccess, onAuthError)
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials found: ${e.message}", e)
            onAuthError(
                "এই ফোনে কোনো সক্রিয় Google অ্যাকাউন্ট পাওয়া যায়নি অথবা Google Settings > Sign in with Google বন্ধ আছে। ফোনের সেটিংস থেকে Google অ্যাকাউন্ট যোগ করে আবার চেষ্টা করুন।"
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e("Auth", "Credential provider configuration missing", e)
            onAuthError(
                "ফোনে Google Credential Provider পাওয়া যায়নি। Google Play Services আপডেট করে আবার চেষ্টা করুন।"
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.e("Auth", "Credential Manager unsupported on device", e)
            onAuthError(
                "এই ডিভাইসে Google Play Services বা Credential Manager সাপোর্ট আপডেট করা প্রয়োজন।"
            )
        } catch (e: GetCredentialInterruptedException) {
            Log.w("Auth", "Google Sign-In interrupted", e)
            onAuthError("সাইন-ইন প্রক্রিয়া মাঝপথে বাধাগ্রস্ত হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।")
        } catch (e: FirebaseNetworkException) {
            Log.w("Auth", "Firebase network error during sign-in", e)
            onInternetRequired()
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Firebase Auth failed [${e.errorCode}]", e)
            onAuthError("Firebase লগইন ব্যর্থ হয়েছে (${e.errorCode}): ${e.localizedMessage ?: "আবার চেষ্টা করুন।"}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google সাইন-ইন ব্যর্থ হয়েছে। আবার চেষ্টা করুন।")
        }
    }
}

private fun shouldRetryWithGoogleIdOption(error: Exception): Boolean {
    return error is NoCredentialException ||
        error is GetCredentialUnsupportedException ||
        error is GetCredentialCustomException ||
        error is GetCredentialUnknownException
}

private suspend fun completeFirebaseSignIn(
    response: GetCredentialResponse,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val cred = response.credential
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
    } else {
        onAuthError("অপ্রত্যাশিত ক্রেডেনশিয়াল পাওয়া গেছে।")
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeFirebaseSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeFirebaseSignOut()
            } catch (e: Exception) {
                Log.w("Auth", "Cleanup before sign-out failed: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
