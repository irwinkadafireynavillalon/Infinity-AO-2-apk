package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ToolExecutionProgress
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun ToolsSectionCard(
    title: String,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.surface.copy(alpha = tokens.glassAlpha),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(tokens.borderWidth, tokens.borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            content()
        }
    }
}

@Composable
fun ToolsMetricTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.borderColor),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
fun ToolsPipelineRunnerBanner(
    progress: ToolExecutionProgress
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = tokens.cardColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.2.dp, if (progress.isRunning) cs.primary else InfinityOnlineGreen),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (progress.isRunning) Icons.Rounded.Speed else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (progress.isRunning) cs.primary else InfinityOnlineGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = progress.toolName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                }
                Text(
                    text = "${"%.1f".format(progress.usbSpeedMbps)} MB/s · ${progress.blocksProcessed}/${progress.totalBlocks} blks",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = cs.primary
                )
            }
            LinearProgressIndicator(
                progress = { progress.progress.coerceIn(0f, 1f) },
                color = if (progress.isRunning) cs.primary else InfinityOnlineGreen,
                trackColor = cs.surface,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "${progress.currentStep} | CRC32 ${progress.crc32Hex} · SHA ${progress.sha256Hex.take(12)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = cs.onSurfaceVariant
            )
        }
    }
}
