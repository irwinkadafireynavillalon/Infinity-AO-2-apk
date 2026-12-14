package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StudioProjectEntity
import com.example.domain.model.CoreModuleId
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONObject
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingBubbleOverlay(
    currentRoute: String,
    activeProject: StudioProjectEntity?,
    activeModel: String,
    bubbleOpacity: Float,
    magneticSnap: Boolean,
    shieldActive: Boolean,
    onQuickPrompt: (String) -> Unit,
    onCaptureContext: () -> Unit,
    onCompileBuild: () -> Unit,
    onPurgeRam: () -> Unit,
    onToggleQuickShield: () -> Unit,
    onOpenTerminalShizuku: () -> Unit,
    onNavigateModule: (CoreModuleId) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var showComposePreview by remember { mutableStateOf(false) }
    var quickQuery by remember { mutableStateOf("") }
    var targetX by remember { mutableFloatStateOf(24f) }
    var targetY by remember { mutableFloatStateOf(420f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val animX by animateFloatAsState(targetValue = targetX, label = "bubble_x")
        val animY by animateFloatAsState(targetValue = targetY, label = "bubble_y")

        Box(
            modifier = Modifier
                .statusBarsPadding()
                .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                .alpha(if (expanded) 1f else bubbleOpacity.coerceIn(0.45f, 1f))
                .pointerInput(magneticSnap, maxW, maxH) {
                    detectDragGestures(
                        onDragEnd = {
                            if (magneticSnap && !expanded) {
                                val bubblePx = with(density) { 64.dp.toPx() }
                                targetX = if (targetX + bubblePx / 2f < maxW / 2f) 18f else (maxW - bubblePx - 18f).coerceAtLeast(18f)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            targetX = (targetX + dragAmount.x).coerceIn(8f, (maxW - 140f).coerceAtLeast(40f))
                            targetY = (targetY + dragAmount.y).coerceIn(24f, (maxH - 180f).coerceAtLeast(100f))
                        }
                    )
                }
                .testTag("floating_infinity_bubble")
        ) {
            if (!expanded) {
                Surface(
                    color = cs.surface.copy(alpha = tokens.glassAlpha),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, cs.primary),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable { expanded = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.infinity_logo),
                            contentDescription = "Burbuja flotante Infinity",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                        )
                    }
                }
            } else {
                Surface(
                    color = cs.surface.copy(alpha = 0.97f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.2.dp, cs.primary),
                    shadowElevation = 12.dp,
                    modifier = Modifier.widthIn(min = 280.dp, max = 330.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text("Infinity Overlay", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                                    Text("${activeProject?.name ?: "Ecosistema"} · $currentRoute", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { expanded = false }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Minimizar", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }

                        HorizontalDivider(color = tokens.borderColor)

                        OutlinedTextField(
                            value = quickQuery,
                            onValueChange = { quickQuery = it },
                            label = { Text("Mini-Chat ($activeModel)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val textToSend = quickQuery.ifBlank { "Asiste con $currentRoute" }
                                    quickQuery = ""
                                    expanded = false
                                    onQuickPrompt(textToSend)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.QuestionAnswer, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Consultar", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { expanded = false; onCaptureContext() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Capturar", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = onPurgeRam, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Purgar RAM", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = onToggleQuickShield, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (shieldActive) "Escudo ON" else "Escudo OFF", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { expanded = false; onOpenTerminalShizuku() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Shizuku", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = onCompileBuild, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Compilar", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = { showComposePreview = !showComposePreview }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("UI", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Text("Cambio rápido de módulo:", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                CoreModuleId.STUDIO to Icons.Rounded.Code,
                                CoreModuleId.TOOLS to Icons.Rounded.Build,
                                CoreModuleId.SYSTEM to Icons.Rounded.Security,
                                CoreModuleId.FILES to Icons.Rounded.FolderOpen,
                                CoreModuleId.BROWSER to Icons.Rounded.Public,
                                CoreModuleId.TERMINAL to Icons.Rounded.Terminal
                            ).forEach { (mod, icon) ->
                                FilterChip(
                                    selected = currentRoute == mod.route,
                                    onClick = { expanded = false; onNavigateModule(mod) },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(mod.title.substringBefore(" "), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        if (showComposePreview) {
                            val previewSummary = remember(activeProject?.schematicJson) {
                                runCatching {
                                    val root = JSONObject(activeProject?.schematicJson ?: "{}")
                                    val count = root.optJSONArray("screens")?.length() ?: 0
                                    "Esquemático Compose: $count pantallas · ${activeProject?.name ?: "N/D"}"
                                }.getOrDefault("Vista previa Compose en proceso lista")
                            }
                            Surface(
                                color = tokens.cardColor,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, tokens.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(previewSummary, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
