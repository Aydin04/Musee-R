package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.PathMeasure
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AiAccount
import com.example.ui.theme.ToneColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberUriImageBitmap(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        if (uriString.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                val maxSide = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                val sample = (maxSide / 384).coerceAtLeast(1)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

@Composable
fun MuseAvatarBox(
    label: String,
    accent: Color,
    avatarUri: String?,
    size: Dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val picked = rememberUriImageBitmap(avatarUri)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.22f),
                        accent.copy(alpha = 0.08f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (picked != null) {
            Image(
                bitmap = picked,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = label.take(2).uppercase(),
                style = if (size >= 48.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

/**
 * Reusable rounded-square container with remaining quota progress wrapping clockwise
 * around the full perimeter (100% = full closed square loop around the avatar).
 */
@Composable
fun QuotaPerimeterAvatarFrame(
    account: AiAccount,
    boxSize: Dp? = null,
    innerAvatarSize: Dp = 40.dp,
    cornerRadius: Dp = 14.dp,
    strokeWidth: Dp = 3.2.dp,
    modifier: Modifier = Modifier,
) {
    val quotaFraction = (account.quotaPercent.coerceIn(0, 100)) / 100f
    val ringColor = when {
        account.quotaPercent <= 25 -> ToneColors.Rose
        account.quotaPercent <= 50 -> ToneColors.Amber
        else -> account.platform.accent
    }
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val boxBgColor = MaterialTheme.colorScheme.surface

    val sizeModifier = if (boxSize != null) {
        modifier.size(boxSize)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    }

    Box(
        modifier = sizeModifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 1.dp.toPx()
            val radius = cornerRadius.toPx()
            val rect = RectF(inset, inset, size.width - inset, size.height - inset)

            val bgPath = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            drawPath(path = bgPath.asComposePath(), color = boxBgColor)

            val cx = (rect.left + rect.right) / 2f
            val r = radius.coerceAtMost(minOf(rect.width(), rect.height()) / 2f)
            val perimeter = android.graphics.Path().apply {
                moveTo(cx, rect.top)
                lineTo(rect.right - r, rect.top)
                arcTo(RectF(rect.right - 2 * r, rect.top, rect.right, rect.top + 2 * r), -90f, 90f, false)
                lineTo(rect.right, rect.bottom - r)
                arcTo(RectF(rect.right - 2 * r, rect.bottom - 2 * r, rect.right, rect.bottom), 0f, 90f, false)
                lineTo(rect.left + r, rect.bottom)
                arcTo(RectF(rect.left, rect.bottom - 2 * r, rect.left + 2 * r, rect.bottom), 90f, 90f, false)
                lineTo(rect.left, rect.top + r)
                arcTo(RectF(rect.left, rect.top, rect.left + 2 * r, rect.top + 2 * r), 180f, 90f, false)
                lineTo(cx, rect.top)
            }

            drawPath(
                path = perimeter.asComposePath(),
                color = trackColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            if (quotaFraction > 0f) {
                val pm = PathMeasure(perimeter, false)
                val segment = android.graphics.Path()
                pm.getSegment(0f, pm.length * quotaFraction, segment, true)
                drawPath(
                    path = segment.asComposePath(),
                    color = ringColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        MuseAvatarBox(
            label = account.name.ifBlank { account.platform.badge },
            accent = account.platform.accent,
            avatarUri = account.avatarUri,
            size = innerAvatarSize,
            cornerRadius = (cornerRadius - 4.dp).coerceAtLeast(8.dp),
            modifier = Modifier.padding(6.dp),
        )
    }
}

/**
 * Compact 5/6-column Grid Tile with perimeter quota ring around the avatar box.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuotaPerimeterContactTile(
    account: AiAccount,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        QuotaPerimeterAvatarFrame(
            account = account,
            boxSize = null,
            innerAvatarSize = 40.dp,
            cornerRadius = 14.dp,
            strokeWidth = 3.2.dp,
        )

        Text(
            text = account.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

val GroupAccentPalette = listOf(
    ToneColors.Indigo,
    ToneColors.Purple,
    ToneColors.Cyan,
    ToneColors.Emerald,
    ToneColors.Amber,
    ToneColors.Rose,
)
