package com.samueladekunle.whir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.timer.TimerStateMachine
import com.samueladekunle.whir.ui.theme.withTabularNumbers

@Composable
fun WhirTopBar(
    mode: WhirMode,
    focusPillText: String?,
    focusRemainingMs: Long,
    onSelectMode: (WhirMode) -> Unit,
    onOpenDim: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val resources = LocalResources.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f, fill = false)) {
            val modes =
                listOf(
                    WhirMode.FOCUS to R.string.mode_focus,
                    WhirMode.FIDGET to R.string.mode_fidget,
                )
            modes.forEachIndexed { index, (item, labelRes) ->
                val isFocusWithPill =
                    item == WhirMode.FOCUS && mode == WhirMode.FIDGET && focusPillText != null
                val pillA11y =
                    if (isFocusWithPill) {
                        stringResource(
                            R.string.a11y_focus_running_pill,
                            TimerStateMachine.formatSpokenDuration(resources, focusRemainingMs),
                        )
                    } else {
                        null
                    }
                SegmentedButton(
                    selected = mode == item,
                    onClick = { onSelectMode(item) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    modifier =
                        if (pillA11y != null) {
                            Modifier.semantics { contentDescription = pillA11y }
                        } else {
                            Modifier
                        },
                    label = {
                        if (isFocusWithPill) {
                            Text(
                                text = focusPillText,
                                style = MaterialTheme.typography.labelLarge.withTabularNumbers(),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (mode == WhirMode.FIDGET) {
                IconButton(onClick = onOpenDim) {
                    Icon(
                        painter = painterResource(R.drawable.ic_dim),
                        contentDescription = stringResource(R.string.action_dim),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.action_settings),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun FocusCompleteBanner(
    onPlusFive: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.focus_complete),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPlusFive) {
                    Text(
                        text = stringResource(R.string.focus_plus_five),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onDone) {
                    Text(
                        text = stringResource(R.string.focus_done),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FidgetProfileBar(
    selectedProfile: FidgetProfile,
    onSelectProfile: (FidgetProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profiles =
        listOf(
            FidgetProfile.CLICK_DIAL to R.string.profile_click,
            FidgetProfile.HEAVY_RATCHET to R.string.profile_ratchet,
            FidgetProfile.FREEWHEEL to R.string.profile_freewheel,
        )
    val density = LocalDensity.current
    val showCheckIcon = density.fontScale < 1.5f
    val barDensity =
        Density(density = density.density, fontScale = density.fontScale.coerceAtMost(1.5f))
    CompositionLocalProvider(LocalDensity provides barDensity) {
        SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
            profiles.forEachIndexed { index, (profile, labelRes) ->
                SegmentedButton(
                    selected = selectedProfile == profile,
                    onClick = { onSelectProfile(profile) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = profiles.size),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    icon = {
                        if (showCheckIcon) {
                            SegmentedButtonDefaults.Icon(active = selectedProfile == profile)
                        }
                    },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}
