package com.example.vertex.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertex.core.designsystem.theme.Outfit
import com.example.vertex.core.designsystem.theme.VertexTheme

/**
 * OTP з Figma: [length] клітинок 56dp / радіус 12, проміжок 10dp.
 * Усередині ОДНЕ приховане текстове поле: так працюють вставка з буфера, видалення
 * і клавіатура без окремої логіки фокуса для кожної клітинки.
 */
@Composable
fun OtpInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    isError: Boolean = false,
    enabled: Boolean = true,
    onDone: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(length) { index ->
                    val active = index <= value.length && index < length // заповнені + поточна
                    val borderColor = when {
                        isError -> colors.error
                        active -> colors.primary
                        else -> VertexTheme.extraColors.inputBorder
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .background(colors.surface, RoundedCornerShape(12.dp))
                            .border(if (active || isError) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value.getOrNull(index)?.toString().orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = Outfit, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp,
                            ),
                            color = colors.onBackground,
                        )
                    }
                }
            }
            // Справжнє поле потрібне системі для вводу, але на екрані його не видно.
            Box(Modifier.size(1.dp).alpha(0f)) { innerTextField() }
        },
    )
}
