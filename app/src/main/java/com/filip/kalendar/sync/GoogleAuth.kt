package com.filip.kalendar.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

/**
 * Traži samo `drive.appdata`: skriveni prostor ove aplikacije na korisnikovom Driveu.
 * Aplikacija ne vidi ni mailove ni ostale datoteke.
 */
class GoogleAuth(context: Context) {
    private val client = Identity.getAuthorizationClient(context)

    /** Ako rezultat ima `hasResolution()`, korisnik prvo mora potvrditi pristup na Googleovom ekranu. */
    suspend fun authorize(email: String): AuthorizationResult = client.authorize(
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
            .setAccount(Account(email, ACCOUNT_TYPE))
            .build()
    ).await()

    fun resultFrom(intent: Intent?): AuthorizationResult = client.getAuthorizationResultFromIntent(intent)

    suspend fun discard(token: String) {
        client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    }

    companion object {
        const val ACCOUNT_TYPE = "com.google"
    }
}
