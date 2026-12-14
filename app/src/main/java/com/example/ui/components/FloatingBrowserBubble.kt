package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.model.BrowserTabState
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import kotlin.math.roundToInt

/**
 * Burbuja flotante en proceso para volver directamente a la sesion del navegador
 * abierta en segundo plano o cerrarla explicitamente (Area 6).
 */
@Composable
fun FloatingBrowserBubbleOverlay(
    activeTab: BrowserTabState,
    tabsCount: Int,
    onRestoreBrowser: () -> Unit,
    onCloseBrowserCompletely: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var offsetX by remember { mutableFloatStateOf(16f) }
    var offsetY by remember { mutableFloatStateOf(260f) }

    val hostLabel = remember(activeTab.url, activeTab.title) {
        val host = runCatching { Uri.parse(activeTab.url).host.orEmpty() }.getOrDefault("")
        when {
            host.isNotBlank() -> host
            activeTab.url == "about:blank" -> "Portal Web"
            else -> activeTab.title.ifBlank { "Navegador" }
        }
    }

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .testTag("browser_floating_bubble")
    ) {
        Surface(
            color = cs.surface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.5.dp, if (activeTab.isIncognito) Color(0xFFA855F7) else cs.primary),
            modifier = Modifier
                .shadow(12.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .clickable(onClick = onRestoreBrowser)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (activeTab.isIncognito) Color(0xFFA855F7).copy(alpha = 0.22f)
                            else cs.primary.copy(alpha = 0.18f)
                        )
                ) {
                    Icon(
                        imageVector = if (activeTab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                        contentDescription = "Burbuja del Navegador",
                        tint = if (activeTab.isIncognito) Color(0xFFC084FC) else cs.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.width(104.dp)) {
                    Text(
                        text = hostLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$tabsCount pest. · En vivo",
                        style = MaterialTheme.typography.labelSmall,
                        color = InfinityOnlineGreen,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(2.dp))
                IconButton(
                    onClick = onCloseBrowserCompletely,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(tokens.cardColor)
                        .testTag("browser_bubble_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar navegador",
                        tint = cs.error,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
