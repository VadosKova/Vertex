package com.example.vertex.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.vertex.core.util.NumberText


@Composable
fun NumberInput(
    value: Double?,
    onValueChange: (Double?) -> Unit,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    placeholder: String = "—",
    allowDecimal: Boolean = true,
    maxIntDigits: Int = 3,
    unit: String? = null,
    unitStyle: TextStyle? = null,
    unitColor: Color = Color.Unspecified,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    textColor: Color = Color.Unspecified,
    expand: Boolean = false,
) {
    var text by remember { mutableStateOf(NumberText.format(value)) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!focused && NumberText.parse(text) != value) text = NumberText.format(value)
    }

    val resolvedColor = if (textColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else textColor
    Row(
        modifier = if (expand) Modifier.fillMaxWidth() else Modifier,
        verticalAlignment = if (expand) Alignment.CenterVertically else Alignment.Bottom,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { input ->
                val clean = NumberText.sanitize(input, maxIntDigits, allowDecimal)
                text = clean
                onValueChange(NumberText.parse(clean))
            },
            singleLine = true,
            textStyle = textStyle.copy(color = resolvedColor),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = (if (expand) Modifier.weight(1f) else Modifier.widthIn(min = 24.dp).width(IntrinsicSize.Min))
                .then(modifier)
                .onFocusChanged { state ->
                    focused = state.isFocused
                    if (!state.isFocused) text = NumberText.format(NumberText.parse(text))
                },
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) {
                        Text(placeholder, style = textStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
        if (unit != null) {
            Text(
                text = unit,
                style = unitStyle ?: MaterialTheme.typography.labelMedium,
                color = if (unitColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else unitColor,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
            )
        }
    }
}
