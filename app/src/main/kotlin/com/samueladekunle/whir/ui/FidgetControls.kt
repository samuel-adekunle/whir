package com.samueladekunle.whir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.physics.FidgetProfile

@Composable
fun WhirTopBar(
    mode: WhirMode,
    onSelectMode: (WhirMode) -> Unit,
    onOpenDim: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SingleChoiceSegmentedButtonRow {
            val modes =
                listOf(
                    WhirMode.FOCUS to R.string.mode_focus,
                    WhirMode.FIDGET to R.string.mode_fidget,
                )
            modes.forEachIndexed { index, (item, labelRes) ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = { onSelectMode(item) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    label = { Text(text = stringResource(labelRes), maxLines = 1) },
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
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        profiles.forEachIndexed { index, (profile, labelRes) ->
            SegmentedButton(
                selected = selectedProfile == profile,
                onClick = { onSelectProfile(profile) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = profiles.size),
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
            )
        }
    }
}
