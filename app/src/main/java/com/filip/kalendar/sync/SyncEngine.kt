package com.filip.kalendar.sync

import android.util.Log
import androidx.room.withTransaction
import com.filip.kalendar.data.KalendarDb
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class SyncOutcome { DONE, RETRY, FAILED }

/**
 * Preuzmi → spoji → spremi lokalno → pošalji ako se razlikuje. Uvijek se spaja cijelo stanje, pa se
 * i izmjena koju je drugi uređaj u utrci prepisao na Driveu vrati pri sljedećoj sinkronizaciji.
 */
class SyncEngine(
    private val db: KalendarDb,
    private val account: AccountStore,
    private val auth: GoogleAuth,
) {
    private val mutex = Mutex()

    suspend fun sync(): SyncOutcome = mutex.withLock {
        val email = account.email ?: return SyncOutcome.DONE
        account.syncStarted()
        try {
            val seq = account.changeSeq
            withToken(email) { token -> exchange(DriveApi(token)) }
            account.syncSucceeded(seq)
            SyncOutcome.DONE
        } catch (e: CancellationException) {
            account.syncStopped(null)
            throw e
        } catch (e: NeedsSignIn) {
            account.syncStopped("Potrebna je ponovna prijava na Google račun.")
            SyncOutcome.FAILED
        } catch (e: Exception) {
            Log.w("Sync", "Sinkronizacija nije uspjela", e)
            account.syncStopped(describe(e))
            if (isTemporary(e)) SyncOutcome.RETRY else SyncOutcome.FAILED
        }
    }

    /** Prijava; uz [replaceLocal] se podaci prethodnog računa prvo uklone s uređaja. */
    suspend fun signIn(email: String, replaceLocal: Boolean) = mutex.withLock {
        if (replaceLocal) db.withTransaction {
            db.dao().clearActivities()
            db.dao().clearReminders()
        }
        account.signIn(email)
    }

    suspend fun signOut() = mutex.withLock { account.signOut() }

    suspend fun hasLocalData() = db.dao().allActivities().isNotEmpty() || db.dao().allReminders().isNotEmpty()

    private suspend fun exchange(drive: DriveApi) = withContext(Dispatchers.IO) {
        val files = drive.list()
        val copies = files.map { DriveApi.json.decodeFromString<Snapshot>(drive.read(it)) }
        if (copies.any { it.version > Snapshot.VERSION }) throw NewerVersion()
        val remote = copies.fold(Snapshot(), ::merge)

        val merged = db.withTransaction {
            val dao = db.dao()
            val local = Snapshot(activities = dao.allActivities(), reminders = dao.allReminders())
            val result = merge(local, remote)
            dao.upsertActivities(result.activities - local.activities.toSet())
            dao.upsertReminders(result.reminders - local.reminders.toSet())
            result
        }

        if (files.isEmpty()) {
            drive.create(DriveApi.json.encodeToString(merged))
        } else {
            if (merged != remote || files.size > 1) drive.update(files.first(), DriveApi.json.encodeToString(merged))
            files.drop(1).forEach(drive::delete)
        }
    }

    /** Google Play Services može vratiti istekli token iz cachea; tada ga odbacimo i probamo jednom ponovno. */
    private suspend fun withToken(email: String, block: suspend (String) -> Unit) {
        val token = silentToken(email)
        try {
            block(token)
        } catch (e: DriveException) {
            if (e.code != 401) throw e
            auth.discard(token)
            block(silentToken(email))
        }
    }

    private suspend fun silentToken(email: String): String {
        val result = auth.authorize(email)
        return result.accessToken?.takeUnless { result.hasResolution() } ?: throw NeedsSignIn()
    }

    private class NeedsSignIn : Exception()
    private class NewerVersion : Exception()

    companion object {
        private fun isTemporary(e: Exception) = when (e) {
            is DriveException -> e.code == 408 || e.code == 429 || e.code >= 500
            is IOException -> true
            is ApiException -> e.statusCode == CommonStatusCodes.NETWORK_ERROR || e.statusCode == CommonStatusCodes.TIMEOUT
            else -> false
        }

        fun describe(e: Exception): String = when {
            e is NewerVersion -> "Podaci na Googleu su iz novije verzije aplikacije. Ažuriraj aplikaciju."
            e is DriveException && e.code == 403 ->
                "Google Drive je odbio pristup. Provjeri je li Drive API uključen (upute u README.md)."
            isTemporary(e) -> "Nema veze s Googleom. Pokušat ću ponovno."
            e is ApiException -> "Google prijava nije uspjela (kod ${e.statusCode}). Provjeri postavke iz README.md."
            else -> "Sinkronizacija nije uspjela: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
