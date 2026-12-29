package com.samueladekunle.whir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.HapticStrength
import com.samueladekunle.whir.data.StillMode
import com.samueladekunle.whir.data.ThemeMode
import com.samueladekunle.whir.data.WhirSettings
import com.samueladekunle.whir.haptics.HapticSystemStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsModalSheet(
    settings: WhirSettings,
    status: HapticSystemStatus,
    diagnostics: DebugDiagnostics,
    onDismiss: () -> Unit,
    onHapticStrengthChange: (HapticStrength) -> Unit,
    onTestFeel: () -> Unit,
    onMicroClicksChange: (Boolean) -> Unit,
    onCompletionChimeChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPureBlackAmoledChange: (Boolean) -> Unit,
    onStillModeChange: (StillMode) -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        SettingsSheetContent(
            settings = settings,
            status = status,
            diagnostics = diagnostics,
            onHapticStrengthChange = onHapticStrengthChange,
            onTestFeel = onTestFeel,
            onMicroClicksChange = onMicroClicksChange,
            onCompletionChimeChange = onCompletionChimeChange,
            onKeepScreenOnChange = onKeepScreenOnChange,
            onThemeModeChange = onThemeModeChange,
            onPureBlackAmoledChange = onPureBlackAmoledChange,
            onStillModeChange = onStillModeChange,
        )
    }
}

@Composable
fun SettingsSheetContent(
    settings: WhirSettings,
    status: HapticSystemStatus,
    diagnostics: DebugDiagnostics,
    onHapticStrengthChange: (HapticStrength) -> Unit,
    onTestFeel: () -> Unit,
    onMicroClicksChange: (Boolean) -> Unit,
    onCompletionChimeChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPureBlackAmoledChange: (Boolean) -> Unit,
    onStillModeChange: (StillMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var showLicenses by remember { mutableStateOf(false) }
    var debugCopied by remember { mutableStateOf(false) }
    val sourceUrl = stringResource(R.string.url_source)
    val issuesUrl = stringResource(R.string.url_issues)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_haptic_strength),
                style = MaterialTheme.typography.titleSmall,
            )
            AssistChip(
                onClick = onTestFeel,
                label = { Text(text = stringResource(R.string.settings_test_feel)) },
            )
        }
        val strengths =
            listOf(
                HapticStrength.OFF to R.string.haptic_off,
                HapticStrength.SOFT to R.string.haptic_soft,
                HapticStrength.MEDIUM to R.string.haptic_medium,
                HapticStrength.CRISP to R.string.haptic_crisp,
            )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            strengths.forEachIndexed { index, (value, labelRes) ->
                SegmentedButton(
                    selected = settings.hapticStrength == value,
                    onClick = { onHapticStrengthChange(value) },
                    shape =
                        SegmentedButtonDefaults.itemShape(index = index, count = strengths.size),
                    label = { Text(text = stringResource(labelRes), maxLines = 1) },
                )
            }
        }

        if (status.osTouchHapticsDisabled) {
            WarningBanner(text = stringResource(R.string.settings_warning_os_haptics_off))
        }
        if (status.batterySaverActive) {
            WarningBanner(text = stringResource(R.string.settings_warning_battery_saver))
        }
        if (status.allCompletionOutputsMuted) {
            WarningBanner(text = stringResource(R.string.settings_warning_outputs_muted))
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

        SwitchRow(
            title = stringResource(R.string.settings_micro_clicks),
            summary = stringResource(R.string.settings_micro_clicks_summary),
            checked = settings.dialMicroClicksEnabled,
            onCheckedChange = onMicroClicksChange,
        )

        SwitchRow(
            title = stringResource(R.string.settings_completion_chime),
            summary = stringResource(R.string.settings_completion_chime_summary),
            checked = settings.completionChimeEnabled,
            onCheckedChange = onCompletionChimeChange,
        )

        SwitchRow(
            title = stringResource(R.string.settings_keep_screen_on),
            summary = null,
            checked = settings.keepScreenOn,
            onCheckedChange = onKeepScreenOnChange,
        )

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

        Text(
            text = stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.titleSmall,
        )
        val themes =
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            themes.forEachIndexed { index, (value, labelRes) ->
                SegmentedButton(
                    selected = settings.themeMode == value,
                    onClick = { onThemeModeChange(value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size),
                    label = { Text(text = stringResource(labelRes), maxLines = 1) },
                )
            }
        }

        SwitchRow(
            title = stringResource(R.string.settings_amoled),
            summary = null,
            checked = settings.pureBlackAmoled,
            onCheckedChange = onPureBlackAmoledChange,
        )

        Text(
            text = stringResource(R.string.settings_still_mode),
            style = MaterialTheme.typography.titleSmall,
        )
        val stillOptions =
            listOf(
                StillMode.AUTO to R.string.still_auto,
                StillMode.ON to R.string.still_on,
                StillMode.OFF to R.string.still_off,
            )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            stillOptions.forEachIndexed { index, (value, labelRes) ->
                SegmentedButton(
                    selected = settings.stillMode == value,
                    onClick = { onStillModeChange(value) },
                    shape =
                        SegmentedButtonDefaults.itemShape(index = index, count = stillOptions.size),
                    label = { Text(text = stringResource(labelRes), maxLines = 1) },
                )
            }
        }

        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.settings_about),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text =
                    stringResource(
                        R.string.settings_about_meta,
                        diagnostics.versionName,
                        diagnostics.versionCode,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_signing_cert),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            Text(
                text = diagnostics.certSha256,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = scheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { openExternalUrl(context, sourceUrl) },
                    label = { Text(text = stringResource(R.string.about_source)) },
                )
                AssistChip(
                    onClick = { openExternalUrl(context, issuesUrl) },
                    label = { Text(text = stringResource(R.string.about_issues)) },
                )
                AssistChip(
                    onClick = { showLicenses = true },
                    label = { Text(text = stringResource(R.string.about_licenses)) },
                )
            }
            AssistChip(
                onClick = {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("Whir debug info", buildDebugInfoText(diagnostics))
                    )
                    debugCopied = true
                },
                label = {
                    Text(
                        text =
                            stringResource(
                                if (debugCopied) R.string.about_debug_copied
                                else R.string.about_copy_debug
                            )
                    )
                },
            )

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.about_privacy_title),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.about_privacy_body),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showLicenses) {
        OpenSourceLicensesDialog(onDismiss = { showLicenses = false })
    }
}

private fun openExternalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: Throwable) {
        // No browser installed.
    }
}

@Composable
private fun SwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WarningBanner(text: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.errorContainer.copy(alpha = 0.55f),
        contentColor = scheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
