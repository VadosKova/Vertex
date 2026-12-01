package com.example.vertex.feature.status

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.centerGlow
import com.example.vertex.core.designsystem.component.screenGlow
import com.example.vertex.core.designsystem.theme.VertexTheme

/** 404: сторінку/річ не знайдено (видалений товар, застаріле посилання, 404 від API). */
@Composable
fun NotFoundScreen(
    onHomeClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusScaffold(
        modifier = modifier,
        illustration = { NotFoundIllustration() },
        title = stringResource(R.string.not_found_title),
        message = stringResource(R.string.not_found_message),
        primaryText = stringResource(R.string.not_found_home),
        primaryIcon = R.drawable.ic_home,
        onPrimaryClick = onHomeClick,
        secondaryText = stringResource(R.string.not_found_back),
        onSecondaryClick = onBackClick,
    )
}

/** Немає інтернету. «Продовжити офлайн» лишає користувача з даними на пристрої (заміри, чернетки). */
@Composable
fun NoNetworkScreen(
    onRetryClick: () -> Unit,
    onContinueOfflineClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusScaffold(
        modifier = modifier,
        illustration = { NoNetworkIllustration() },
        title = stringResource(R.string.no_network_title),
        message = stringResource(R.string.no_network_message),
        primaryText = stringResource(R.string.no_network_retry),
        primaryIcon = R.drawable.ic_retry,
        onPrimaryClick = onRetryClick,
        secondaryText = stringResource(R.string.no_network_offline),
        onSecondaryClick = onContinueOfflineClick,
    )
}

/** Спільний каркас обох екранів: ілюстрація → заголовок → опис → кнопка → посилання, по центру. */
@Composable
private fun StatusScaffold(
    illustration: @Composable () -> Unit,
    title: String,
    message: String,
    primaryText: String,
    primaryIcon: Int,
    onPrimaryClick: () -> Unit,
    secondaryText: String,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glow = VertexTheme.extraColors.screenGlow
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenGlow(glow, fromEnd = 102.dp)
            .centerGlow(glow.copy(alpha = glow.alpha * 0.8f)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                illustration()
                Spacer(Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(32.dp)) // 16 + 16 (Spacer у макеті)
                VertexPrimaryButton(
                    text = primaryText,
                    onClick = onPrimaryClick,
                    iconRes = primaryIcon,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp)) // 2 + 14 (padding лінка) = 16dp
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onSecondaryClick)
                        .padding(vertical = 14.dp),
                )
            }
        }
    }
}

/** «4 · футболка · 4»: Outfit Bold 104 + іконка 92dp, проміжок 6dp. */
@Composable
private fun NotFoundIllustration() {
    val primary = MaterialTheme.colorScheme.primary
    val digit = MaterialTheme.typography.headlineMedium.copy(fontSize = 104.sp, lineHeight = 112.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("4", style = digit, color = primary)
        Icon(
            painter = painterResource(R.drawable.ic_missing_garment),
            contentDescription = null,
            tint = primary.copy(alpha = 0.85f),
            modifier = Modifier.size(92.dp),
        )
        Text("4", style = digit, color = primary)
    }
}

/** Диск 170dp → пунктирне кільце 120dp → іконка Wi-Fi Off 64dp. */
@Composable
private fun NoNetworkIllustration() {
    val primary = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(170.dp).background(primary.copy(alpha = 0.14f), CircleShape))
        Canvas(Modifier.size(120.dp)) {
            drawCircle(
                color = primary.copy(alpha = 0.35f),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
                ),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_wifi_off),
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(64.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "404 / Light")
@Composable
private fun NotFoundPreview() = VertexTheme(false) { NotFoundScreen({}, {}) }

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "NoNetwork / Dark")
@Composable
private fun NoNetworkPreview() = VertexTheme(true) { NoNetworkScreen({}, {}) }
