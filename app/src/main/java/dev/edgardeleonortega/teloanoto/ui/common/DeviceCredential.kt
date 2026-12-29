package dev.edgardeleonortega.teloanoto.ui.common

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** PIN, pattern or password. */
fun Context.hasScreenLock(): Boolean = getSystemService(KeyguardManager::class.java).isDeviceSecure

/** Opens Android's own PIN screen. We never see what's typed, only whether it was right. */
@Composable
fun rememberCredentialPrompt(title: String, onResult: (confirmed: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        currentOnResult(it.resultCode == Activity.RESULT_OK)
    }
    val cancel = remember { CancellationSignal() }
    DisposableEffect(Unit) { onDispose { cancel.cancel() } }

    return remember(context, title) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                showPrompt(context, title, cancel) { currentOnResult(it) }
            } else {
                val keyguard = context.getSystemService(KeyguardManager::class.java)
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent(title, null)
                if (intent != null) launcher.launch(intent) else currentOnResult(false)
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun showPrompt(context: Context, title: String, cancel: CancellationSignal, onResult: (Boolean) -> Unit) {
    BiometricPrompt.Builder(context)
        .setTitle(title)
        // PIN only, no fingerprint or face.
        .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(
            cancel,
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
            },
        )
}
