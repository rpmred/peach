package org.peach.mobile.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Real Android [BiometricPrompt] gate with `DEVICE_CREDENTIAL` fallback wired to `needs_presence`.
 * Fails closed when no biometric or device lock credential is enrolled on the device.
 */
object BiometricGate {
    private const val AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canAuthenticate(activity: FragmentActivity): Boolean =
        BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onVerified: () -> Unit,
        onDenied: (String) -> Unit,
    ) {
        if (!canAuthenticate(activity)) {
            onDenied("No screen lock or biometric credential is enrolled on this device.")
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onVerified()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onDenied(errString.toString())
                override fun onAuthenticationFailed() {}
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }
}
