package com.notch.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.notch.app.data.SyncState
import com.notch.app.ui.theme.NotchTheme

/**
 * Subtle doorframe ruler tick-marks motif reflecting the Notch name.
 */
@Composable
fun NotchRulerDivider(
    modifier: Modifier = Modifier,
    accentTickIndex: Int? = null
) {
    val hairline = NotchTheme.colors.hairline
    val sepia = NotchTheme.colors.sepia.copy(alpha = 0.45f)
    val accent = NotchTheme.colors.terracotta

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val baseY = size.height - 1f
        drawLine(
            color = hairline,
            start = Offset(0f, baseY),
            end = Offset(size.width, baseY),
            strokeWidth = 1.dp.toPx()
        )
        val stepPx = 10.dp.toPx()
        val count = (size.width / stepPx).toInt()
        for (i in 0..count) {
            val x = i * stepPx
            val isMajor = i % 5 == 0
            val isAccent = accentTickIndex != null && i == accentTickIndex
            val tickHeight = when {
                isAccent -> 8.dp.toPx()
                isMajor -> 6.dp.toPx()
                else -> 3.dp.toPx()
            }
            drawLine(
                color = if (isAccent) accent else if (isMajor) sepia else hairline,
                start = Offset(x, baseY),
                end = Offset(x, baseY - tickHeight),
                strokeWidth = if (isAccent) 1.8.dp.toPx() else 1.dp.toPx()
            )
        }
    }
}

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NotchTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = colors.card,
        border = BorderStroke(1.dp, colors.hairline),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NotchTheme.colors.sepia
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier
    )
}

@Composable
fun InfoPill(
    text: String,
    containerColor: Color = NotchTheme.colors.parchment,
    contentColor: Color = NotchTheme.colors.sepia,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}

@Composable
fun SyncStatusBadge(
    syncState: SyncState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors
    val (dotColor, bgColor, label) = when (syncState) {
        is SyncState.NotConnected -> Triple(colors.sepia.copy(alpha = 0.6f), colors.parchment, "Local only")
        is SyncState.Idle -> Triple(colors.sepia, colors.parchment, "Sheet ready")
        is SyncState.Syncing -> Triple(colors.terracotta, colors.terracottaSoft, "Syncing…")
        is SyncState.Synced -> Triple(colors.sage, colors.sageContainer, "Synced")
        is SyncState.Error -> Triple(colors.ochre, colors.ochreContainer, "Sync issue")
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.ink
        )
    }
}
