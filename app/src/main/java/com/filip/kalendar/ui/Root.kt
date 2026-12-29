package com.filip.kalendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@Composable
fun KalendarRoot(vm: AppViewModel = viewModel()) {
    var showMonth by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val now by currentMinute()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (showMonth) {
            BackHandler { showMonth = false }
            MonthScreen(
                vm = vm,
                today = now.toLocalDate(),
                initial = selected,
                onBack = { showMonth = false },
                onDay = {
                    selected = it
                    showMonth = false
                },
            )
        } else {
            WeekScreen(
                vm = vm,
                now = now,
                selected = selected,
                onSelected = { selected = it },
                onOpenMonth = { showMonth = true },
            )
        }
    }
}

/** Osvježava se svake minute dok je aplikacija vidljiva: crta trenutnog vremena i prelazak u novi dan. */
@Composable
private fun currentMinute() = LocalLifecycleOwner.current.let { owner ->
    produceState(LocalDateTime.now(), owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
}

@Composable
fun LockScreen(deviceSecured: Boolean, message: String?, onUnlock: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Default.Fingerprint, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text("Moj kalendar", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    !deviceSecured -> "Na mobitelu nije postavljen otisak prsta ni zaključavanje zaslona. Postavi ga da bi kalendar bio zaštićen."
                    message != null -> message
                    else -> "Kalendar je zaključan."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            if (deviceSecured) {
                Button(onUnlock) { Text("Otključaj") }
            } else {
                Button(onOpenSettings) { Text("Otvori postavke") }
            }
        }
    }
}
