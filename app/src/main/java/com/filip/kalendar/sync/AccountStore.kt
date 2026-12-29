package com.filip.kalendar.sync

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SyncState(
    val email: String?,
    val lastSync: Long,
    val pending: Boolean,
    val syncing: Boolean = false,
    val error: String? = null,
)

/** Prijavljeni račun i status sinkronizacije. Tokeni se ne spremaju; čuva ih Google Play Services. */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state = _state.asStateFlow()

    val email get() = prefs.getString("email", null)

    /** Račun kojem pripadaju lokalni podaci; ostaje zapisan i nakon odjave. */
    val owner get() = prefs.getString("owner", null)

    /** Broj lokalnih izmjena; usporedbom sa zadnjim sinkroniziranim znamo čeka li nešto slanje. */
    val changeSeq get() = prefs.getLong("changeSeq", 0)

    fun signIn(email: String) {
        prefs.edit {
            putString("email", email)
            putString("owner", email)
            putLong("lastSync", 0)
            putLong("syncedSeq", -1)
        }
        _state.value = read()
    }

    fun signOut() {
        prefs.edit { remove("email") }
        _state.value = read()
    }

    @Synchronized
    fun markChanged() {
        prefs.edit { putLong("changeSeq", changeSeq + 1) }
        _state.update { it.copy(pending = true) }
    }

    fun syncStarted() = _state.update { it.copy(syncing = true, error = null) }

    fun syncSucceeded(seq: Long) {
        prefs.edit {
            putLong("lastSync", System.currentTimeMillis())
            putLong("syncedSeq", seq)
        }
        _state.value = read()
    }

    fun syncStopped(error: String?) = _state.update { it.copy(syncing = false, error = error) }

    private fun read() = SyncState(
        email = prefs.getString("email", null),
        lastSync = prefs.getLong("lastSync", 0),
        pending = prefs.getLong("changeSeq", 0) != prefs.getLong("syncedSeq", 0),
    )
}
