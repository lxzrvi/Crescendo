package com.lxzrvi.crescendo.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Thin wrapper around Firebase Auth + Firestore + Credential Manager (Google Sign-In).
 *
 * Everything degrades gracefully when `google-services.json` is missing:
 * [isAvailable] is false and every call returns a readable error instead of crashing.
 *
 * Firestore layout (free Spark plan is plenty):
 *   users/{uid} { uid, email, displayName, photoUrl, provider, createdAt, lastLoginAt }
 */
object AuthManager {

    sealed class GoogleResult {
        data class Success(val user: FirebaseUser) : GoogleResult()
        data object Cancelled : GoogleResult()
        data class Error(val message: String) : GoogleResult()
    }

    val auth: FirebaseAuth? by lazy {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    }

    private val db: FirebaseFirestore? by lazy {
        runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    val isAvailable: Boolean get() = auth != null

    val currentUser: FirebaseUser? get() = auth?.currentUser

    /**
     * The Web client ID is generated into resources by the google-services plugin as
     * `default_web_client_id`. We look it up by name so the app still compiles without it.
     */
    private fun webClientId(context: Context): String? {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (id == 0) null else context.getString(id).takeIf { it.isNotBlank() }
    }

    /** One-tap style Google Sign-In via Credential Manager, then Firebase credential exchange. */
    suspend fun signInWithGoogle(context: Context): GoogleResult {
        val firebaseAuth = auth ?: return GoogleResult.Error("Authentication service is unavailable. Add google-services.json first.")
        val clientId = webClientId(context)
            ?: return GoogleResult.Error("Google Sign-In is not configured (missing Web client ID). Enable the Google provider in Firebase and re-download google-services.json.")

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)   // show all Google accounts on the device
            .setAutoSelectEnabled(false)
            .setServerClientId(clientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = CredentialManager.create(context).getCredential(context, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                val user = firebaseAuth.signInWithCredential(firebaseCred).await().user
                    ?: return GoogleResult.Error("Google sign-in returned no user.")
                GoogleResult.Success(user)   // caller saves the profile off the critical path
            } else {
                GoogleResult.Error("Unexpected credential type from Google.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleResult.Error("No Google account found on this device. Add one in Settings → Accounts.")
        } catch (e: GetCredentialException) {
            GoogleResult.Error(e.message ?: "Google sign-in failed.")
        } catch (e: Exception) {
            GoogleResult.Error(e.message ?: "Google sign-in failed.")
        }
    }

    /** Upserts the user's profile document. Safe to call on every login. */
    suspend fun saveUserProfile(user: FirebaseUser, provider: String) {
        val store = db ?: return
        val data = hashMapOf<String, Any?>(
            "uid" to user.uid,
            "email" to user.email,
            "displayName" to user.displayName,
            "photoUrl" to user.photoUrl?.toString(),
            "provider" to provider,
            "lastLoginAt" to FieldValue.serverTimestamp(),
        )
        runCatching {
            withTimeoutOrNull(10_000) {
                val ref = store.collection("users").document(user.uid)
                val exists = runCatching { ref.get().await().exists() }.getOrDefault(false)
                if (!exists) data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data, SetOptions.merge()).await()
            }
        }
    }

    suspend fun signOut(context: Context) {
        auth?.signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
