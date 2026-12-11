package com.example.vertex.feature.avatar.wizard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.ErrorBanner
import com.example.vertex.core.designsystem.component.InfoBanner
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.WizardProgress
import com.example.vertex.core.designsystem.component.WizardTopBar
import com.example.vertex.core.designsystem.component.dashedBorder
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PhotoTestTags {
    const val GENERATE = "photo_generate"
    fun camera(kind: PhotoKind) = "photo_camera_${kind.apiValue}"
    fun gallery(kind: PhotoKind) = "photo_gallery_${kind.apiValue}"
    fun remove(kind: PhotoKind) = "photo_remove_${kind.apiValue}"
}

data class PhotoActions(
    val onCamera: (PhotoKind) -> Unit = {},
    val onGallery: (PhotoKind) -> Unit = {},
    val onRemove: (PhotoKind) -> Unit = {},
    val onGenerate: () -> Unit = {},
)

private val SuccessGreen = Color(0xFF16A34A)


@Composable
fun PhotoStep(state: AvatarWizardUiState, photo: PhotoActions, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val slots = state.photoSlots
    val rejected = slots.entries.firstOrNull { it.value is PhotoSlot.Rejected }?.value as? PhotoSlot.Rejected

    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding().imePadding()
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WizardTopBar(title = stringResource(R.string.wizard_step_counter, 4), onBack = onBack)
        WizardProgress(fraction = 1f, percentLabel = stringResource(R.string.wizard_percent, 100))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.step4_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.step4_subtitle),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FrontPhotoCard(slots[PhotoKind.FRONT], photo)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OptionalPhotoCard(PhotoKind.PROFILE_LEFT, R.string.photo_left_title, slots[PhotoKind.PROFILE_LEFT], photo, Modifier.weight(1f))
                OptionalPhotoCard(PhotoKind.PROFILE_RIGHT, R.string.photo_right_title, slots[PhotoKind.PROFILE_RIGHT], photo, Modifier.weight(1f))
            }
            if (rejected != null) {
                ErrorBanner(
                    title = stringResource(R.string.photo_banner_error_title),
                    message = rejected.issues.map { stringResource(issueAdviceRes(it)) }.joinToString(" "),
                )
            } else {
                InfoBanner(stringResource(R.string.photo_banner_title), stringResource(R.string.photo_banner_text))
            }
        }
        VertexPrimaryButton(
            text = stringResource(R.string.photo_generate),
            onClick = photo.onGenerate,
            enabled = state.canProceed(4),
            iconRes = R.drawable.ic_sparkle,
            modifier = Modifier.fillMaxWidth().testTag(PhotoTestTags.GENERATE),
        )
    }
}

@Composable
private fun FrontPhotoCard(slot: PhotoSlot?, photo: PhotoActions) {
    val colors = MaterialTheme.colorScheme
    val isRejected = slot is PhotoSlot.Rejected
    val borderColor = if (isRejected) colors.error else colors.primary
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(borderColor.copy(alpha = 0.06f), shape)
            .dashedBorder(borderColor, radius = 16.dp)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (slot) {
            PhotoSlot.Processing -> {
                CircularProgressIndicator(Modifier.size(52.dp), strokeWidth = 3.dp)
                CardTexts(stringResource(R.string.photo_front_title), stringResource(R.string.photo_front_checking), colors.onSurface)
            }
            is PhotoSlot.Accepted -> {
                Thumbnail(slot.path, size = 92, badge = Badge.Success)
                CardTexts(stringResource(R.string.photo_front_accepted_title), stringResource(R.string.photo_front_accepted_hint), colors.onSurface)
            }
            is PhotoSlot.Rejected -> {
                Thumbnail(slot.previewPath, size = 92, badge = Badge.Error)
                CardTexts(
                    stringResource(R.string.photo_front_rejected_title),
                    slot.issues.map { stringResource(issueShortRes(it)) }.joinToString(" • "),
                    colors.error,
                )
            }
            null -> {
                Box(Modifier.size(52.dp).background(colors.primary.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_user_face), null, tint = colors.primary, modifier = Modifier.size(26.dp))
                }
                CardTexts(stringResource(R.string.photo_front_title), stringResource(R.string.photo_front_hint), colors.onSurface)
            }
        }
        if (slot != PhotoSlot.Processing) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceChip(R.drawable.ic_camera, R.string.photo_camera, PhotoTestTags.camera(PhotoKind.FRONT)) { photo.onCamera(PhotoKind.FRONT) }
                SourceChip(R.drawable.ic_image, R.string.photo_gallery, PhotoTestTags.gallery(PhotoKind.FRONT)) { photo.onGallery(PhotoKind.FRONT) }
            }
        }
    }
}

@Composable
private fun CardTexts(title: String, subtitle: String, titleColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.6.sp),
            color = titleColor, textAlign = TextAlign.Center,
        )
        Text(subtitle, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SourceChip(iconRes: Int, textRes: Int, tag: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(primary.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(painterResource(iconRes), null, tint = primary, modifier = Modifier.size(16.dp))
        Text(stringResource(textRes), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = primary)
    }
}

@Composable
private fun OptionalPhotoCard(kind: PhotoKind, titleRes: Int, slot: PhotoSlot?, photo: PhotoActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val isRejected = slot is PhotoSlot.Rejected
    val borderColor = if (isRejected) colors.error else colors.onSurfaceVariant.copy(alpha = 0.45f)
    val title = stringResource(titleRes)
    Box(
        modifier = modifier.height(150.dp)
            .background(colors.surface, RoundedCornerShape(14.dp))
            .dashedBorder(borderColor, radius = 14.dp, width = 1.dp)
            .padding(10.dp),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
            when (slot) {
                PhotoSlot.Processing -> CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 2.5.dp)
                is PhotoSlot.Accepted -> Thumbnail(slot.path, size = 64, badge = Badge.Success)
                is PhotoSlot.Rejected -> Thumbnail(slot.previewPath, size = 64, badge = Badge.Error)
                null -> Box(Modifier.size(36.dp).background(colors.onSurfaceVariant.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_user_face), null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp), color = colors.onSurface, textAlign = TextAlign.Center)
            Text(
                when (slot) {
                    is PhotoSlot.Accepted -> stringResource(R.string.photo_added)
                    is PhotoSlot.Rejected -> stringResource(R.string.photo_rejected_short)
                    else -> stringResource(R.string.photo_optional)
                },
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                color = if (isRejected) colors.error else colors.onSurfaceVariant,
            )
            if (slot != PhotoSlot.Processing) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniAction(R.drawable.ic_camera, R.string.photo_camera, PhotoTestTags.camera(kind)) { photo.onCamera(kind) }
                    MiniAction(R.drawable.ic_image, R.string.photo_gallery, PhotoTestTags.gallery(kind)) { photo.onGallery(kind) }
                }
            }
        }
        if (slot is PhotoSlot.Accepted || slot is PhotoSlot.Rejected) {
            Box(
                Modifier.align(Alignment.TopEnd).size(24.dp).background(colors.onSurface.copy(alpha = 0.7f), CircleShape)
                    .clickable(role = Role.Button) { photo.onRemove(kind) }
                    .testTag(PhotoTestTags.remove(kind)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_close_small), stringResource(R.string.photo_remove_cd), tint = colors.surface, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun MiniAction(iconRes: Int, textRes: Int, tag: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(primary.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(iconRes), stringResource(textRes), tint = primary, modifier = Modifier.size(16.dp))
    }
}

private enum class Badge { Success, Error }

@Composable
private fun Thumbnail(path: String?, size: Int, badge: Badge) {
    val colors = MaterialTheme.colorScheme
    val bitmap by rememberFileBitmap(path, maxSide = size * 3)
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.size(size.dp)) {
        Box(Modifier.fillMaxSize().clip(shape).background(colors.onSurfaceVariant.copy(alpha = 0.15f))) {
            bitmap?.let {
                Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        val badgeColor = if (badge == Badge.Success) SuccessGreen else colors.error
        Box(
            Modifier.align(Alignment.BottomEnd).size(22.dp).background(badgeColor, CircleShape).border(2.dp, colors.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (badge == Badge.Success) {
                Icon(painterResource(R.drawable.ic_check_badge), null, tint = Color.White, modifier = Modifier.size(12.dp))
            } else {
                Text("!", color = Color.White, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun rememberFileBitmap(path: String?, maxSide: Int) = produceState<ImageBitmap?>(initialValue = null, path, maxSide) {
    value = if (path == null) null else withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }
}

internal fun issueShortRes(issue: PhotoIssue): Int = when (issue) {
    PhotoIssue.TOO_SMALL -> R.string.photo_issue_short_too_small
    PhotoIssue.BLURRY -> R.string.photo_issue_short_blurry
    PhotoIssue.TOO_DARK -> R.string.photo_issue_short_too_dark
    PhotoIssue.TOO_BRIGHT -> R.string.photo_issue_short_too_bright
    PhotoIssue.UNSUPPORTED -> R.string.photo_issue_short_unsupported
}

internal fun issueAdviceRes(issue: PhotoIssue): Int = when (issue) {
    PhotoIssue.TOO_SMALL -> R.string.photo_issue_too_small
    PhotoIssue.BLURRY -> R.string.photo_issue_blurry
    PhotoIssue.TOO_DARK -> R.string.photo_issue_too_dark
    PhotoIssue.TOO_BRIGHT -> R.string.photo_issue_too_bright
    PhotoIssue.UNSUPPORTED -> R.string.photo_issue_unsupported
}
