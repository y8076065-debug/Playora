package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.GameEntity
import com.example.domain.time.TimeFormatter
import com.example.tracking.InstalledAppsScanner
import com.example.tracking.TrackingEngineStatus
import com.example.ui.theme.LocalPlayoraExtended

@Composable
fun PlayoraWordmark(
    modifier: Modifier = Modifier,
    showTagline: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Playora emblem",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = "PLAYORA",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            if (showTagline) {
                Text(
                    text = "YOUR GAMES. YOUR TIME. YOUR HISTORY.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TrackingStatusPill(
    status: TrackingEngineStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayoraExtended.current
    val (bg, fg, icon) = when (status) {
        TrackingEngineStatus.TRACKING -> Triple(ext.successContainer, ext.success, Icons.Rounded.CheckCircle)
        TrackingEngineStatus.PERMISSION_NEEDED -> Triple(ext.warningContainer, ext.warning, Icons.Rounded.WarningAmber)
        TrackingEngineStatus.PAUSED -> Triple(MaterialTheme.colorScheme.surfaceVariant, ext.secondaryText, Icons.Rounded.PauseCircle)
        TrackingEngineStatus.MANUAL_MODE -> Triple(ext.skyBlue, ext.blueAccent, Icons.Rounded.TouchApp)
    }

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.testTag("tracking_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Tracking status: ${status.label}",
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PlayoraCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    PlayoraGlassCard(
        modifier = modifier,
        containerColor = containerColor,
        onClick = onClick,
        content = content
    )
}

@Composable
fun GameAvatar(
    game: GameEntity,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = Color(game.accentColorHex.toInt())
    val appIconBitmap = remember(game.packageName, game.isInstalled) {
        if (!game.packageName.isNullOrBlank()) {
            InstalledAppsScanner.loadAppIcon(context, game.packageName)?.toSafeBitmap(128)
        } else null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        when {
            !game.coverUri.isNullOrBlank() -> {
                val modelData: Any = remember(game.coverUri) {
                    if (game.coverUri.startsWith("/")) java.io.File(game.coverUri)
                    else Uri.parse(game.coverUri)
                }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(modelData)
                        .size(256, 256)
                        .crossfade(false)
                        .build(),
                    contentDescription = "${game.name} cover image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            appIconBitmap != null -> {
                Image(
                    bitmap = appIconBitmap.asImageBitmap(),
                    contentDescription = "${game.name} app icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                val initials = game.name
                    .trim()
                    .split(" ")
                    .filter { it.isNotEmpty() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifEmpty { "G" }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }
    }
}

@Composable
fun DrawableAvatar(
    drawable: Drawable?,
    label: String,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val bmp = remember(drawable) { drawable?.toSafeBitmap(128) }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "$label icon",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = "$label icon",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun Drawable.toSafeBitmap(maxDim: Int): Bitmap? {
    return runCatching {
        if (this is BitmapDrawable && bitmap != null) {
            return@runCatching bitmap
        }
        val w = intrinsicWidth.takeIf { it > 0 } ?: maxDim
        val h = intrinsicHeight.takeIf { it > 0 } ?: maxDim
        val targetW = w.coerceAtMost(maxDim)
        val targetH = h.coerceAtMost(maxDim)
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    primaryButtonLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryButtonLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GlassEmptyState(
        icon = icon,
        title = title,
        message = message,
        primaryButtonLabel = primaryButtonLabel,
        onPrimaryClick = onPrimaryClick,
        secondaryButtonLabel = secondaryButtonLabel,
        onSecondaryClick = onSecondaryClick,
        modifier = modifier
    )
}

@Composable
fun MetricPillTile(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
    sublabel: String? = null
) {
    GlassMetricCard(
        label = label,
        value = value,
        tint = tint,
        modifier = modifier,
        sublabel = sublabel
    )
}

@Composable
fun DhmDurationEditor(
    daysText: String,
    onDaysChange: (String) -> Unit,
    hoursText: String,
    onHoursChange: (String) -> Unit,
    minutesText: String,
    onMinutesChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val d = daysText.toLongOrNull() ?: 0L
    val h = hoursText.toLongOrNull() ?: 0L
    val m = minutesText.toLongOrNull() ?: 0L
    val normalized = remember(d, h, m) {
        runCatching { TimeFormatter.normalizeDhm(d.coerceAtLeast(0), h.coerceAtLeast(0), m.coerceAtLeast(0)) }.getOrNull()
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = daysText,
                onValueChange = { input -> onDaysChange(input.filter { it.isDigit() }.take(4)) },
                label = { Text("Days") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("duration_days_input")
            )
            OutlinedTextField(
                value = hoursText,
                onValueChange = { input -> onHoursChange(input.filter { it.isDigit() }.take(4)) },
                label = { Text("Hours") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("duration_hours_input")
            )
            OutlinedTextField(
                value = minutesText,
                onValueChange = { input -> onMinutesChange(input.filter { it.isDigit() }.take(5)) },
                label = { Text("Min") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("duration_minutes_input")
            )
        }
        if (normalized != null && (h >= 24 || m >= 60)) {
            Text(
                text = "Normalized total: ${TimeFormatter.formatFull(normalized.totalSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun PlayoraConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
