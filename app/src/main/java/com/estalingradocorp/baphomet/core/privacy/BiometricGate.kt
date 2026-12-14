package com.estalingradocorp.baphomet.core.privacy

import android.app.Activity
import android.os.Build
import androidx.biometric.BiometricManager
import com.estalingradocorp.baphomet.R
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Gate biométrico para el modo privado.
 * - API 30+: acepta biometría débil/fuerte o credencial del dispositivo.
 * - API < 30: la combinación biometría + DEVICE_CREDENTIAL no está soportada,
 *   se pide biometría o, si no hay, credencial del dispositivo por separado.
 * - Fail-closed: si no se puede mostrar el prompt, NO se concede acceso.
 */
object BiometricGate {

    private var authenticated = false

    private const val AUTH_STRONG = BiometricManager.Authenticators.BIOMETRIC_STRONG
    private const val AUTH_WEAK = BiometricManager.Authenticators.BIOMETRIC_WEAK
    private const val AUTH_CREDENTIAL = BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private fun allowedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AUTH_STRONG or AUTH_WEAK or AUTH_CREDENTIAL
        } else {
            AUTH_STRONG or AUTH_WEAK
        }

    fun requireAuth(activity: Activity, onSuccess: () -> Unit) {
        if (authenticated) {
            onSuccess()
            return
        }

        val fragmentActivity = activity as? FragmentActivity
        if (fragmentActivity == null) {
            showUnavailable(activity)
            return
        }

        val manager = BiometricManager.from(activity)
        val hasBiometric = manager.canAuthenticate(allowedAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS

        if (!hasBiometric && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // API < 30 sin biometría: intentar solo la credencial del dispositivo.
            if (manager.canAuthenticate(AUTH_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
                // Sin segundo factor no se abre una sesión supuestamente protegida.
                showUnavailable(activity)
                return
            }
            showCredentialPrompt(activity, fragmentActivity, onSuccess)
            return
        }

        if (!hasBiometric && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Fail-closed también si no hay ningún autenticador configurado.
            showUnavailable(activity)
            return
        }

        showBiometricPrompt(activity, fragmentActivity, onSuccess)
    }

    private fun showBiometricPrompt(
        activity: Activity,
        fragmentActivity: FragmentActivity,
        onSuccess: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                authenticated = true
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                // Fail-closed: permanecer bloqueado.
            }
        }

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_private_title))
            .setSubtitle(activity.getString(R.string.biometric_private_subtitle))
            .setAllowedAuthenticators(allowedAuthenticators())

        // En API < 30 el prompt con biometría exige botón negativo.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            builder.setNegativeButtonText(activity.getString(R.string.biometric_cancel))
        }

        BiometricPrompt(fragmentActivity, executor, callback).authenticate(builder.build())
    }

    private fun showCredentialPrompt(
        activity: Activity,
        fragmentActivity: FragmentActivity,
        onSuccess: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                authenticated = true
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                // Fail-closed.
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_private_title))
            .setSubtitle(activity.getString(R.string.biometric_private_subtitle))
            .setAllowedAuthenticators(AUTH_CREDENTIAL)
            .build()

        BiometricPrompt(fragmentActivity, executor, callback).authenticate(promptInfo)
    }

    private fun showUnavailable(activity: Activity) {
        android.widget.Toast.makeText(
            activity,
            R.string.biometric_unavailable,
            android.widget.Toast.LENGTH_LONG
        ).show()
    }

    /** Libera el latch: se llama al cerrar todas las pestañas privadas. */
    fun reset() {
        authenticated = false
    }
}
