package com.nvllz.notifsy.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nvllz.notifsy.ui.theme.NotifsyTheme

@Composable
fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    prefix: String? = null,
    textAlign: TextAlign = TextAlign.Start,
    moveCursorToEndOnFocus: Boolean = false,
    moveCursorToEndOnFirstFocus: Boolean = false,
    focusRequester: FocusRequester? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
) {
    val prefixText = prefix
    val fieldTextStyle = LocalTextStyle.current.copy(textAlign = textAlign)
    val focusModifier = if (focusRequester != null) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }
    val placeholderContent: @Composable () -> Unit = {
        Text(
            placeholder,
            modifier = Modifier.fillMaxWidth(),
            textAlign = textAlign,
        )
    }
    val prefixContent: (@Composable () -> Unit)? = if (prefixText != null) {
        {
            Text(
                prefixText,
                color = NotifsyTheme.colors.accent,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
    } else {
        null
    }
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = NotifsyTheme.colors.accent.copy(alpha = 18f / 255f),
        unfocusedContainerColor = NotifsyTheme.colors.accent.copy(alpha = 18f / 255f),
        disabledContainerColor = NotifsyTheme.colors.accent.copy(alpha = 18f / 255f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        cursorColor = MaterialTheme.colorScheme.onSurface,
    )

    if (!moveCursorToEndOnFocus && !moveCursorToEndOnFirstFocus) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth().then(focusModifier),
            placeholder = placeholderContent,
            prefix = prefixContent,
            shape = RoundedCornerShape(16.dp),
            singleLine = singleLine,
            minLines = minLines,
            textStyle = fieldTextStyle,
            keyboardOptions = keyboardOptions,
            colors = fieldColors,
            visualTransformation = visualTransformation,
            enabled = enabled,
        )
        return
    }

    var fieldValueState by remember {
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }
    val fieldValue = fieldValueState.copy(text = value)
    SideEffect {
        if (fieldValue.selection != fieldValueState.selection ||
            fieldValue.composition != fieldValueState.composition
        ) {
            fieldValueState = fieldValue
        }
    }
    var focused by remember { mutableStateOf(false) }
    var movedToEndOnce by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        withFrameNanos { }
        if (moveCursorToEndOnFocus || !movedToEndOnce) {
            fieldValueState = fieldValueState.copy(selection = TextRange(value.length))
            movedToEndOnce = true
        }
    }
    TextField(
        value = fieldValue,
        onValueChange = { updated ->
            fieldValueState = updated
            onValueChange(updated.text)
        },
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .then(focusModifier),
        placeholder = placeholderContent,
        prefix = prefixContent,
        shape = RoundedCornerShape(16.dp),
        singleLine = singleLine,
        minLines = minLines,
        textStyle = fieldTextStyle,
        keyboardOptions = keyboardOptions,
        colors = fieldColors,
        visualTransformation = visualTransformation,
        enabled = enabled,
    )
}
