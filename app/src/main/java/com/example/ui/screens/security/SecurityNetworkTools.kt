package com.example.ui.screens.security

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.data.network.InfinityEnvironmentObserver
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

data class LocalFirewallRule(
    val id: String = UUID.randomUUID().toString(),
    val target: String,
    val scope: String = "Dominio/Host",
    val portRange: String = "*",
    val blockTraffic: Boolean = true,
    val enabled: Boolean = true
)

data class NetworkInterfaceSnapshot(
    val name: String,
    val addresses: List<String>,
    val isUp: Boolean,
    val isLoopback: Boolean,
    val mtu: Int
)

data class SocketActivitySnapshot(
    val protocol: String,
    val localEndpoint: String,
    val remoteEndpoint: String,
    val stateLabel: String,
    val suspicious: Boolean
)

data class NetworkSecurityMonitorSnapshot(
    val interfaces: List<NetworkInterfaceSnapshot>,
    val sockets: List<SocketActivitySnapshot>,
    val scanAlerts: List<String>,
    val procNetAccessible: Boolean
)

object SecurityNetworkMonitorEngine {
    private const val FIREWALL_FILE = "security_firewall_rules.json"

    fun loadFirewallRules(context: Context): List<LocalFirewallRule> {
        val file = File(context.filesDir, FIREWALL_FILE)
        if (!file.exists()) {
            val defaults = listOf(
                LocalFirewallRule(target = "doubleclick.net", scope = "Dominio", portRange = "80,443", blockTraffic = true, enabled = true),
                LocalFirewallRule(target = "tracking-telemetry.*", scope = "Dominio", portRange = "*", blockTraffic = true, enabled = true)
            )
            saveFirewallRules(context, defaults)
            return defaults
        }
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        LocalFirewallRule(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            target = o.optString("target"),
                            scope = o.optString("scope", "Dominio"),
                            portRange = o.optString("portRange", "*"),
                            blockTraffic = o.optBoolean("blockTraffic", true),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveFirewallRules(context: Context, rules: List<LocalFirewallRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("target", r.target)
                    put("scope", r.scope)
                    put("portRange", r.portRange)
                    put("blockTraffic", r.blockTraffic)
                    put("enabled", r.enabled)
                }
            )
        }
        File(context.filesDir, FIREWALL_FILE).writeText(arr.toString(2), Charsets.UTF_8)
    }

    fun inspectLiveNetwork(settings: InfinitySettings): NetworkSecurityMonitorSnapshot {
        val ifaces = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .map { nif ->
                    val addrs = nif.inetAddresses.toList().mapNotNull { addr ->
                        val host = addr.hostAddress?.substringBefore('%') ?: return@mapNotNull null
                        if (addr is Inet4Address) "IPv4: $host" else "IPv6: $host"
                    }
                    NetworkInterfaceSnapshot(
                        name = nif.name,
                        addresses = addrs,
                        isUp = runCatching { nif.isUp }.getOrDefault(false),
                        isLoopback = runCatching { nif.isLoopback }.getOrDefault(false),
                        mtu = runCatching { nif.mtu }.getOrDefault(0)
                    )
                }
                .filter { it.isUp || it.addresses.isNotEmpty() }
                .sortedBy { it.isLoopback }
        }.getOrDefault(emptyList())

        val sockets = mutableListOf<SocketActivitySnapshot>()
        var procReadable = false

        fun parseProcNet(path: String, proto: String) {
            val f = File(path)
            if (!f.exists() || !f.canRead()) return
            runCatching {
                val lines = f.readLines().drop(1).take(25)
                procReadable = true
                lines.forEach { line ->
                    val cols = line.trim().split(Regex("\\s+"))
                    if (cols.size >= 4) {
                        val local = decodeHexEndpoint(cols[1])
                        val remote = decodeHexEndpoint(cols[2])
                        val st = decodeTcpState(cols[3])
                        val port = local.substringAfterLast(':').toIntOrNull() ?: 0
                        val suspicious = port in setOf(23, 2323, 4444, 5555, 6667, 31337)
                        sockets.add(
                            SocketActivitySnapshot(
                                protocol = proto,
                                localEndpoint = local,
                                remoteEndpoint = remote,
                                stateLabel = st,
                                suspicious = suspicious
                            )
                        )
                    }
                }
            }
        }

        parseProcNet("/proc/net/tcp", "TCP")
        parseProcNet("/proc/net/tcp6", "TCP6")
        parseProcNet("/proc/net/udp", "UDP")

        val alerts = mutableListOf<String>()
        if (settings.securityScanDetectionEnabled) {
            val suspectSockets = sockets.filter { it.suspicious }
            if (suspectSockets.isNotEmpty()) {
                alerts.add("Puerto sensible detectado en escucha: ${suspectSockets.joinToString { it.localEndpoint }}")
            }
            val externalIfaces = ifaces.filter { !it.isLoopback && it.isUp }
            if (externalIfaces.any { it.name.startsWith("tun") || it.name.startsWith("ppp") }) {
                alerts.add("Interfaz túnel VPN activa (${externalIfaces.first { it.name.startsWith("tun") || it.name.startsWith("ppp") }.name})")
            }
            if (externalIfaces.isEmpty() && !settings.isOfflineMode) {
                alerts.add("Sin interfaz física externa activa detectada")
            }
            if (settings.shieldAdbGuard) {
                if (sockets.any { it.localEndpoint.endsWith(":5555") }) {
                    alerts.add("Puerto ADB sobre TCP (:5555) expuesto")
                }
            }
        }

        return NetworkSecurityMonitorSnapshot(
            interfaces = ifaces,
            sockets = sockets,
            scanAlerts = alerts,
            procNetAccessible = procReadable
        )
    }

    private fun decodeHexEndpoint(hexPair: String): String {
        val parts = hexPair.split(":")
        if (parts.size != 2) return hexPair
        val ipHex = parts[0]
        val port = parts[1].toIntOrNull(16) ?: 0
        val ipLabel = if (ipHex.length == 8) {
            val bytes = ipHex.chunked(2).mapNotNull { it.toIntOrNull(16) }.reversed()
            if (bytes.size == 4) bytes.joinToString(".") else ipHex
        } else {
            "ipv6"
        }
        return "$ipLabel:$port"
    }

    private fun decodeTcpState(hexState: String): String = when (hexState.uppercase()) {
        "01" -> "ESTABLISHED"
        "02" -> "SYN_SENT"
        "03" -> "SYN_RECV"
        "06" -> "TIME_WAIT"
        "0A" -> "LISTEN"
        else -> "STATE_$hexState"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityFirewallAndNetworkTab(
    context: Context,
    settings: InfinitySettings,
    onUpdateNetworkAndShields: (String?, String?, String?, String?, Boolean?) -> Unit,
    onUpdateSecurityShieldPrefs: (Boolean?, Boolean?, Boolean?, Boolean?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val netEnv = InfinityEnvironmentObserver.getInstance(context).networkEnv.value

    var customApn by remember(settings.apnProfile) { mutableStateOf(settings.apnProfile) }
    var monitorSnapshot by remember { mutableStateOf(SecurityNetworkMonitorEngine.inspectLiveNetwork(settings)) }
    val firewallRules = remember {
        mutableStateListOf<LocalFirewallRule>().apply {
            addAll(SecurityNetworkMonitorEngine.loadFirewallRules(context))
        }
    }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. APN Configuration + Android APN Settings Bridge
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("security_apn_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Router, contentDescription = null, tint = cs.primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Configuración APN & Enrutamiento Celular", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                }
                Text("Perfil activo en Infinity: ${settings.apnProfile}", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Estándar", "IPv4 Only", "IPv6 Only", "IMS/VoLTE", "Privado Cifrado").forEach { preset ->
                        FilterChip(
                            selected = settings.apnProfile == preset,
                            onClick = {
                                customApn = preset
                                onUpdateNetworkAndShields(preset, null, null, null, null)
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customApn,
                        onValueChange = { customApn = it },
                        label = { Text("APN personalizado (ej. internet.isp)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (customApn.isNotBlank()) {
                                onUpdateNetworkAndShields(customApn.trim(), null, null, null, null)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                    ) { Text("Guardar") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_APN_SETTINGS)) }
                                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir APN del Sistema", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
                                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir VPN Android", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // 2. Web Security, Traffic Protection & Network Scan Detection
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Seguridad Web, Tráfico & Detección de Escaneo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                SecuritySwitchRow(
                    title = "Modo Web Estricto (Hardening)",
                    subtitle = "Bloquea JS peligroso y contenido mixto HTTP en páginas HTTPS",
                    checked = settings.securityWebStrictMode
                ) { onUpdateSecurityShieldPrefs(it, null, null, null) }
                SecuritySwitchRow(
                    title = "Bloquear Contenido Mixto en WebView",
                    subtitle = "MIXED_CONTENT_NEVER_ALLOW en Navegador integrado",
                    checked = settings.securityBlockMixedContent
                ) { onUpdateSecurityShieldPrefs(null, it, null, null) }
                SecuritySwitchRow(
                    title = "Escudo de Tráfico Saliente",
                    subtitle = "Valida reglas de firewall local y bloqueo Offline en peticiones de la app",
                    checked = settings.securityTrafficShield
                ) { onUpdateSecurityShieldPrefs(null, null, it, null) }
                SecuritySwitchRow(
                    title = "Detección de Escaneo de Red y Puertos",
                    subtitle = "Supervisa interfaces activas y puertos sensibles locales",
                    checked = settings.securityScanDetectionEnabled
                ) { onUpdateSecurityShieldPrefs(null, null, null, it) }
            }
        }

        // 3. Firewall Local CRUD
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("security_firewall_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = cs.primary, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Firewall Local de Reglas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text("${firewallRules.count { it.enabled }} reglas activas (bloqueo de tráfico en proceso / navegador)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = { showAddRuleDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier.testTag("security_firewall_add_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Regla")
                    }
                }
                firewallRules.forEach { rule ->
                    Surface(
                        color = cs.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (rule.blockTraffic) "BLOQUEAR" else "PERMITIR"} · ${rule.target}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (rule.blockTraffic) cs.error else InfinityOnlineGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("${rule.scope} · Puertos: ${rule.portRange}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { checked ->
                                    val idx = firewallRules.indexOfFirst { it.id == rule.id }
                                    if (idx >= 0) {
                                        firewallRules[idx] = rule.copy(enabled = checked)
                                        SecurityNetworkMonitorEngine.saveFirewallRules(context, firewallRules)
                                    }
                                }
                            )
                            IconButton(onClick = {
                                firewallRules.removeAll { it.id == rule.id }
                                SecurityNetworkMonitorEngine.saveFirewallRules(context, firewallRules)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar regla", tint = cs.error)
                            }
                        }
                    }
                }
            }
        }

        // 4. Live Connections & Activity Monitor
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, tokens.borderColor),
            modifier = Modifier.fillMaxWidth().testTag("security_network_monitor_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, tint = InfinityOnlineGreen, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Monitor de Conexiones y Actividad", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text("Transporte OS: ${netEnv.shortSummary()} · VPN=${netEnv.isVpnActive}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = { monitorSnapshot = SecurityNetworkMonitorEngine.inspectLiveNetwork(settings) },
                        modifier = Modifier.testTag("security_network_scan_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Escanear")
                    }
                }
                if (monitorSnapshot.scanAlerts.isNotEmpty()) {
                    monitorSnapshot.scanAlerts.forEach { alert ->
                        Surface(color = InfinityWarningAmber.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, InfinityWarningAmber)) {
                            Text("⚠ $alert", style = MaterialTheme.typography.labelSmall, color = InfinityWarningAmber, modifier = Modifier.fillMaxWidth().padding(8.dp))
                        }
                    }
                } else {
                    Text("Sin anomalías ni puertos expuestos detectados en el escaneo.", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen)
                }

                HorizontalDivider(color = tokens.borderColor)
                Text("Interfaces Activas (${monitorSnapshot.interfaces.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                monitorSnapshot.interfaces.take(6).forEach { nif ->
                    Text(
                        text = "• ${nif.name} (${if (nif.isUp) "UP" else "DOWN"}, MTU ${nif.mtu}): ${nif.addresses.joinToString(", ").ifBlank { "sin IP" }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = cs.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = tokens.borderColor)
                Text("Sockets / Conexiones /proc/net (${monitorSnapshot.sockets.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                if (!monitorSnapshot.procNetAccessible) {
                    Text(
                        text = "Acceso directo a /proc/net restringido por SELinux en esta compilación de Android; telemetría via ConnectivityManager activa (${netEnv.dnsServers.joinToString().ifBlank { "sin DNS activos" }}).",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                } else if (monitorSnapshot.sockets.isEmpty()) {
                    Text("0 sockets activos visibles en tabla.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                } else {
                    monitorSnapshot.sockets.take(10).forEach { s ->
                        Text(
                            text = "${s.protocol} ${s.localEndpoint} -> ${s.remoteEndpoint} [${s.stateLabel}]",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = if (s.suspicious) cs.error else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        var target by remember { mutableStateOf("") }
        var ports by remember { mutableStateOf("*") }
        var block by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text("Nueva Regla de Firewall", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Dominio, host o paquete") }, singleLine = true)
                    OutlinedTextField(value = ports, onValueChange = { ports = it }, label = { Text("Puertos (ej. 80,443 o *)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = block, onClick = { block = true }, label = { Text("Bloquear") })
                        FilterChip(selected = !block, onClick = { block = false }, label = { Text("Permitir") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (target.isNotBlank()) {
                        firewallRules.add(0, LocalFirewallRule(target = target.trim(), portRange = ports.ifBlank { "*" }, blockTraffic = block))
                        SecurityNetworkMonitorEngine.saveFirewallRules(context, firewallRules)
                        showAddRuleDialog = false
                    }
                }) { Text("Agregar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddRuleDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SecuritySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
        )
    }
}
