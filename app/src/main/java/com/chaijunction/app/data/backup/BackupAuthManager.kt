package com.chaijunction.app.data.backup

import android.content.Context
import android.content.Intent
import com.chaijunction.app.R
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.services.drive.DriveScopes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec Phase 6 / BK1-1 — Google Sign-In manager.
 *
 * Wraps `GoogleSignInClient` configured for the Drive `appdata` scope (per spec Section 6.1 step 5
 * which uploads to `appDataFolder`). The OAuth Web Client ID lives in
 * `res/values/strings.xml#oauth_web_client_id` — see BK1-1 setup note in that file.
 *
 * Usage from a screen / Activity:
 *   1. `signInIntent()` → start `ActivityResultContract` for the launcher.
 *   2. On RESULT_OK, call `handleSignInResult(data)` — if the result is non-null, persist the
 *      account email to `SettingsKeys.GOOGLE_ACCOUNT_EMAIL`.
 *   3. `signOut()` clears Google's local cache + the stored email.
 *
 * Why we keep `signInIntent` as a function instead of pre-building it: a fresh intent guarantees
 * the user always sees the account picker, which the spec onboarding flow depends on.
 */
@Singleton
class BackupAuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {

    /**
     * `requestEmail()` is needed for the email; `requestScopes(DRIVE_APPDATA)` is needed so that
     * `GoogleAccountCredential` can mint Drive tokens later without the user re-consenting.
     */
    private val signInOptions: GoogleSignInOptions =
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_APPDATA))
            .also { builder ->
                val webClientId = context.getString(R.string.oauth_web_client_id)
                if (webClientId.isNotBlank()) builder.requestIdToken(webClientId)
            }
            .build()

    private val client: GoogleSignInClient = GoogleSignIn.getClient(context, signInOptions)

    fun signInIntent(): Intent = client.signInIntent

    fun lastSignedInAccount(): GoogleSignInAccount? = GoogleSignIn.getLastSignedInAccount(context)

    /** Persists the signed-in account email; returns the email or null on cancel/failure. */
    suspend fun persistAccount(account: GoogleSignInAccount): String? {
        val email = account.email ?: return null
        settingsRepository.set(SettingsKeys.GOOGLE_ACCOUNT_EMAIL, email)
        return email
    }

    suspend fun signOut() {
        client.signOut()
        settingsRepository.set(SettingsKeys.GOOGLE_ACCOUNT_EMAIL, "")
    }

    /**
     * Builds the credential used by [DriveServiceHelper]. Returns null if no account is currently
     * signed in — callers should treat that as "backup not configured" and surface the sign-in CTA.
     */
    fun driveCredential(): GoogleAccountCredential? {
        val account = lastSignedInAccount() ?: return null
        val accountName = account.account?.name ?: account.email ?: return null
        return GoogleAccountCredential
            .usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            .apply { selectedAccountName = accountName }
    }
}
