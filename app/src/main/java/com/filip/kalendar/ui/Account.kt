package com.filip.kalendar.ui

import android.accounts.AccountManager
import android.app.Activity.RESULT_OK
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.filip.kalendar.sync.GoogleAuth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SyncButton(vm: AppViewModel, onClick: () -> Unit) {
    val state by vm.sync.collectAsStateWithLifecycle()
    val (icon, label) = when {
        state.email == null -> Icons.Default.CloudOff to "Nisi prijavljen na Google"
        state.syncing -> Icons.Default.CloudSync to "Sinkronizacija u tijeku"
        state.error != null -> Icons.Default.SyncProblem to "Problem sa sinkronizacijom"
        state.pending -> Icons.Default.CloudUpload to "Izmjene čekaju slanje"
        else -> Icons.Default.CloudDone to "Sve je sinkronizirano"
    }
    IconButton(onClick) { Icon(icon, label, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
fun AccountDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val state by vm.sync.collectAsStateWithLifecycle()

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        vm.consentResult(it.resultCode == RESULT_OK, it.data)
    }
    val accountPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.let(vm::signIn)
    }
    LaunchedEffect(vm.consent) {
        vm.consent?.let {
            vm.consentLaunched()
            consentLauncher.launch(IntentSenderRequest.Builder(it.intentSender).build())
        }
    }
    val pickAccount = {
        accountPicker.launch(
            AccountManager.newChooseAccountIntent(null, null, arrayOf(GoogleAuth.ACCOUNT_TYPE), null, null, null, null)
        )
    }

    vm.accountConflict?.let { (owner, email) ->
        AlertDialog(
            onDismissRequest = vm::cancelConflict,
            title = { Text("Drugi Google račun") },
            text = {
                Text(
                    "Na mobitelu su podaci računa $owner.\n\n" +
                        "Spoji ih s računom $email ili ih ukloni s mobitela i učitaj samo podatke računa $email. " +
                        "Izmjene koje još nisu poslane na $owner uklanjanjem se gube."
                )
            },
            confirmButton = { TextButton({ vm.resolveConflict(replaceLocal = false) }) { Text("Spoji") } },
            dismissButton = {
                TextButton({ vm.resolveConflict(replaceLocal = true) }) {
                    Text("Ukloni i učitaj", color = MaterialTheme.colorScheme.error)
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Google račun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val email = state.email
                if (email == null) {
                    Text("Prijavi se da kalendar bude spremljen na tvom Google računu i dostupan na svakom mobitelu. Bez prijave podaci ostaju samo na ovom uređaju.")
                } else {
                    Text(email, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            state.syncing -> "Sinkronizacija u tijeku…"
                            state.lastSync == 0L -> "Još nije sinkronizirano."
                            else -> "Zadnja sinkronizacija: ${formatTime(state.lastSync)}"
                        }
                    )
                    if (state.pending && !state.syncing) Text("Neke izmjene čekaju slanje. Poslat će se čim bude interneta.")
                }
                (vm.signInError ?: state.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (state.email == null || state.error != null) {
                TextButton(pickAccount, enabled = !vm.signingIn) { Text(if (vm.signingIn) "Prijava…" else "Prijavi se") }
            } else {
                TextButton(vm::syncNow, enabled = !state.syncing) { Text("Sinkroniziraj") }
            }
        },
        dismissButton = {
            if (state.email != null) TextButton(vm::signOut) { Text("Odjava") }
            TextButton(onDismiss) { Text("Zatvori") }
        },
    )
}

private fun formatTime(millis: Long): String =
    DateTimeFormatter.ofPattern("d. M. yyyy. HH:mm").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
