package com.filip.kalendar.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.filip.kalendar.KalendarApp
import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Reminder
import com.filip.kalendar.sync.SyncEngine
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val app = app as KalendarApp
    private val repository = this.app.repository
    val sync = this.app.account.state

    fun activities(from: LocalDate, to: LocalDate) = repository.activities(from, to)
    fun reminders(from: LocalDate, to: LocalDate): Flow<Map<String, List<Reminder>>> = repository.reminders(from, to)

    fun save(activity: Activity) = launch { repository.save(activity) }
    fun save(reminder: Reminder) = launch { repository.save(reminder) }
    fun delete(activity: Activity) = launch { repository.delete(activity) }
    fun delete(reminder: Reminder) = launch { repository.delete(reminder) }

    // --- Google prijava ---

    var signingIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set

    /** Googleov ekran za dopuštenje koji UI treba pokrenuti. */
    var consent by mutableStateOf<PendingIntent?>(null)
        private set

    /** Na uređaju su podaci drugog računa: korisnik bira spajanje ili zamjenu. */
    var accountConflict by mutableStateOf<Pair<String, String>?>(null)
        private set
    private var pendingEmail: String? = null

    fun signIn(email: String) = launch {
        signingIn = true
        signInError = null
        pendingEmail = email
        try {
            val result = app.auth.authorize(email)
            if (result.hasResolution()) consent = result.pendingIntent else authorized(email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e)
        }
    }

    fun consentLaunched() {
        consent = null
    }

    fun consentResult(accepted: Boolean, data: Intent?) = launch {
        val email = pendingEmail
        if (!accepted || email == null) {
            signingIn = false
            signInError = "Prijava je prekinuta."
            return@launch
        }
        try {
            app.auth.resultFrom(data)
            authorized(email)
        } catch (e: Exception) {
            fail(e)
        }
    }

    fun resolveConflict(replaceLocal: Boolean) = launch {
        val (_, email) = accountConflict ?: return@launch
        accountConflict = null
        finish(email, replaceLocal)
    }

    fun cancelConflict() {
        accountConflict = null
        signingIn = false
    }

    fun signOut() = launch {
        app.scheduler.cancel()
        app.syncEngine.signOut()
    }

    fun syncNow() = app.scheduler.request()

    private suspend fun authorized(email: String) {
        val owner = app.account.owner
        if (owner != null && owner != email && app.syncEngine.hasLocalData()) {
            accountConflict = owner to email
        } else {
            finish(email, replaceLocal = false)
        }
    }

    private suspend fun finish(email: String, replaceLocal: Boolean) {
        app.syncEngine.signIn(email, replaceLocal)
        signingIn = false
        app.scheduler.request()
    }

    private fun fail(e: Exception) {
        signingIn = false
        signInError = SyncEngine.describe(e)
    }

    private fun launch(block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
        viewModelScope.launch(block = block)
    }
}
