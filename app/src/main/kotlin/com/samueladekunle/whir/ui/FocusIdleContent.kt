package com.samueladekunle.whir.ui

import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.MAX_TASK_LENGTH
import com.samueladekunle.whir.physics.FocusDialMath

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TaskInputField(
    taskText: String,
    onTaskTextChange: (String) -> Unit,
    onClearTask: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            val wrapped =
                androidx.compose.ui.platform.PlatformTextInputMethodRequest { outAttributes ->
                    val ic = request.createInputConnection(outAttributes)
                    outAttributes.imeOptions =
                        outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                    ic
                }
            nextHandler.startInputMethod(wrapped)
        }
    ) {
        OutlinedTextField(
            value = taskText,
            onValueChange = { onTaskTextChange(it.replace('\n', ' ').take(MAX_TASK_LENGTH)) },
            singleLine = true,
            placeholder = { Text(text = stringResource(R.string.task_placeholder)) },
            trailingIcon = {
                if (taskText.isNotEmpty()) {
                    IconButton(onClick = onClearTask) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_clear_task),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = scheme.surfaceContainerHigh,
                    unfocusedContainerColor = scheme.surfaceContainerHigh,
                    focusedBorderColor = scheme.primary.copy(alpha = 0.6f),
                    unfocusedBorderColor = scheme.outlineVariant.copy(alpha = 0.25f),
                ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun FocusStepperRow(
    minutes: Int,
    onStepMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps =
        listOf(
            Triple(-5, R.string.stepper_minus_5, R.string.a11y_adjust_minus_5),
            Triple(-1, R.string.stepper_minus_1, R.string.a11y_adjust_minus_1),
            Triple(1, R.string.stepper_plus_1, R.string.a11y_adjust_plus_1),
            Triple(5, R.string.stepper_plus_5, R.string.a11y_adjust_plus_5),
        )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((delta, labelRes, a11yRes) in steps) {
            val enabled =
                if (delta < 0) minutes > FocusDialMath.MIN_MINUTES
                else minutes < FocusDialMath.MAX_MINUTES
            val a11y = stringResource(a11yRes)
            FilledTonalButton(
                onClick = { onStepMinutes(delta) },
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier =
                    Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                        contentDescription = a11y
                    },
            ) {
                Text(text = stringResource(labelRes), maxLines = 1)
            }
        }
    }
}
