package com.example.vertex.feature.avatar.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.util.AppLanguage
import com.example.vertex.core.designsystem.component.VertexSecondaryButton

private val SuccessGreen = Color(0xFF16A34A)

@Composable
fun DraftRestoreDialog(
    savedAtMillis: Long,
    step: Int,
    onContinue: () -> Unit,
    onRestart: () -> Unit,
) {
    val label = remember(savedAtMillis) { DraftTimeLabel.of(savedAtMillis, System.currentTimeMillis(), locale = AppLanguage.locale()) }
    val saved = when (label) {
        DraftTimeLabel.Unknown -> stringResource(R.string.draft_saved_unknown, step)
        is DraftTimeLabel.Today -> stringResource(R.string.draft_saved, stringResource(R.string.draft_today, label.time), step)
        is DraftTimeLabel.Yesterday -> stringResource(R.string.draft_saved, stringResource(R.string.draft_yesterday, label.time), step)
        is DraftTimeLabel.OnDate -> stringResource(R.string.draft_saved, stringResource(R.string.draft_on_date, label.date, label.time), step)
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, shape)
                .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.2f), shape)
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(60.dp).background(colors.primary.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_save), null, tint = colors.primary, modifier = Modifier.size(28.dp))
            }
            Text(
                stringResource(R.string.draft_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, lineHeight = 26.sp),
                color = colors.onSurface, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.draft_message),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.background(colors.onSurfaceVariant.copy(alpha = 0.10f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(16.dp).background(SuccessGreen, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_check_badge), null, tint = Color.White, modifier = Modifier.size(10.dp))
                }
                Text(saved, style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VertexPrimaryButton(stringResource(R.string.draft_continue), onContinue, Modifier.fillMaxWidth())
                VertexSecondaryButton(stringResource(R.string.draft_restart), onRestart)
            }
        }
    }
}
