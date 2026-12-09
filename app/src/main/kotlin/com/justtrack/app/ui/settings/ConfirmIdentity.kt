package com.justtrack.app.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Asks for a fingerprint or the phone's screen lock, then runs [onConfirmed]. A phone with no lock
 * set up at all can't be asked, so it goes ahead, the same as the lock screen does on open.
 */
internal fun confirmIdentity(context: Context, title: String, subtitle: String, onConfirmed: () -> Unit) {
    val activity = context.findFragmentActivity()
    if (activity == null) {
        Toast.makeText(context, "Couldn't ask for your fingerprint", Toast.LENGTH_SHORT).show()
        return
    }
    val manager = BiometricManager.from(activity)
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onConfirmed()
        },
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) return onConfirmed()
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
                .build(),
        )
    } else {
        @Suppress("DEPRECATION")
        if (manager.canAuthenticate() != BiometricManager.BIOMETRIC_SUCCESS) return onConfirmed()
        @Suppress("DEPRECATION")
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setDeviceCredentialAllowed(true)
                .build(),
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
