package com.samueladekunle.whir.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.samueladekunle.whir.R
import com.samueladekunle.whir.haptics.HapticCapabilities
import java.security.MessageDigest

data class DebugDiagnostics(
    val versionName: String,
    val versionCode: Long,
    val certSha256: String,
    val hapticTier: String,
    val envelopeSupported: Boolean,
    val exactAlarmsGranted: Boolean,
    val notificationsGranted: Boolean,
    val promotedLiveUpdatesEligible: Boolean,
)

fun buildDebugInfoText(diag: DebugDiagnostics): String = buildString {
    appendLine("Whir ${diag.versionName} (${diag.versionCode})")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
    appendLine("Cert SHA-256: ${diag.certSha256}")
    appendLine("Haptic tier: ${diag.hapticTier} (PWLE=${diag.envelopeSupported})")
    appendLine("Exact alarms: ${diag.exactAlarmsGranted}")
    appendLine("Notifications: ${diag.notificationsGranted}")
    appendLine("Promoted Live Updates: ${diag.promotedLiveUpdatesEligible}")
}
    .trimEnd()

fun readSigningCertSha256(context: Context): String =
    try {
        val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(
                        PackageManager.GET_SIGNING_CERTIFICATES.toLong()
                    ),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
            }
        val certBytes = info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        if (certBytes == null) {
            "unavailable"
        } else {
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString("") { "%02X".format(it) }
        }
    } catch (_: Throwable) {
        "unavailable"
    }

fun buildDiagnostics(
    versionName: String,
    versionCode: Long,
    certSha256: String,
    hapticCapabilities: HapticCapabilities,
    exactAlarmsGranted: Boolean,
    notificationsGranted: Boolean,
    promotedLiveUpdatesEligible: Boolean,
): DebugDiagnostics =
    DebugDiagnostics(
        versionName = versionName,
        versionCode = versionCode,
        certSha256 = certSha256,
        hapticTier = hapticCapabilities.tier.name,
        envelopeSupported = hapticCapabilities.supportsEnvelopeEffects,
        exactAlarmsGranted = exactAlarmsGranted,
        notificationsGranted = notificationsGranted,
        promotedLiveUpdatesEligible = promotedLiveUpdatesEligible,
    )

@Composable
fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.about_licenses)) },
        text = {
            Text(
                text = stringResource(R.string.licenses_body),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.licenses_close))
            }
        },
    )
}
