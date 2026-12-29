package com.filip.kalendar

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import com.filip.kalendar.ui.KalendarRoot
import com.filip.kalendar.ui.KalendarTheme
import com.filip.kalendar.ui.LockScreen

/** Preživi rotaciju ekrana, ali ne i gašenje procesa: hladni start je uvijek zaključan. */
class LockViewModel : ViewModel() {
    var unlocked by mutableStateOf(false)
    var deviceSecured by mutableStateOf(true)
    var message by mutableStateOf<String?>(null)
    var prompting = false
    var autoPrompt = true
    var leftAt = 0L
}

class MainActivity : FragmentActivity() {
    private val lock: LockViewModel by viewModels()
    private lateinit var prompt: BiometricPrompt

    // Kombinacija STRONG + PIN nije podržana prije Androida 11
    private val authenticators =
        (if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG else BIOMETRIC_WEAK) or DEVICE_CREDENTIAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Sadržaj kalendara se ne vidi u popisu nedavnih aplikacija
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)

        prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                lock.prompting = false
                lock.message = null
                lock.unlocked = true
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                lock.prompting = false
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                lock.message = if (cancelled) null else errString.toString()
            }
        })

        setContent {
            KalendarTheme {
                val content = rememberSaveableStateHolder()
                if (lock.unlocked) {
                    // Započeti unos ostaje sačuvan i kad se aplikacija u međuvremenu zaključa
                    content.SaveableStateProvider("kalendar") { KalendarRoot() }
                } else {
                    LockScreen(
                        deviceSecured = lock.deviceSecured,
                        message = lock.message,
                        onUnlock = ::authenticate,
                        onOpenSettings = ::openSecuritySettings,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (lock.unlocked && lock.leftAt != 0L && SystemClock.elapsedRealtime() - lock.leftAt > LOCK_AFTER_MS) {
            lock.unlocked = false
            lock.autoPrompt = true
        }
        lock.leftAt = 0L
    }

    override fun onResume() {
        super.onResume()
        lock.deviceSecured =
            BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        if (!lock.unlocked) {
            if (lock.autoPrompt && lock.deviceSecured) authenticate()
        } else {
            (application as KalendarApp).scheduler.request()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lock.leftAt = SystemClock.elapsedRealtime()
    }

    private fun authenticate() {
        if (lock.prompting) return
        lock.prompting = true
        lock.autoPrompt = false // nakon odustajanja se ne nameće ponovno; korisnik ima gumb
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.app_name))
                .setSubtitle("Otključaj otiskom prsta")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    private fun openSecuritySettings() {
        lock.autoPrompt = true
        val intent = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                .putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, authenticators)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        runCatching { startActivity(intent) }
            .onFailure { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
    }

    private companion object {
        /** Kratki izlazak (npr. odabir Google računa) ne traži ponovno otisak. */
        const val LOCK_AFTER_MS = 30_000L
    }
}
