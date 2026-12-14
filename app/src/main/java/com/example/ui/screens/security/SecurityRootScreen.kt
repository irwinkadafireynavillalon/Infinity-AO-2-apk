package com.example.ui.screens.security

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.example.core.security.SecurityPolicyEngine
import com.example.data.local.InfinitySettings
import com.example.data.network.InfinityEnvironmentObserver
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class SecretCodeEntry(val brand: String, val code: String, val title: String, val description: String)
data class VaultCredential(val id: String, val title: String, val username: String, val secret: String, val category: String)
data class SecurityAuditFinding(val title: String, val detail: String, val isOk: Boolean)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SecurityRootScreen(
    settings: InfinitySettings,
    onUpdateNetworkAndShields: (String?, String?, String?, String?, Boolean?) -> Unit = { _, _, _, _, _ -> },
    onUpdateSecurityShieldPrefs: (Boolean?, Boolean?, Boolean?, Boolean?) -> Unit = { _, _, _, _ -> },
    onOpenPermissionsAudit: () -> Unit = {},
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Escudo de Red", "Firewall & Red", "Auditoría de Riesgo", "Bóveda Blindada", "Menús Secretos")

    var auditFindings by remember { mutableStateOf(runRealSecurityAudit(context, settings)) }
    val policyEngine = remember(context) { SecurityPolicyEngine(context) }
    var policySnapshot by remember(settings) { mutableStateOf(policyEngine.evaluatePolicySnapshot(settings)) }
    var lastAuditTime by remember { mutableStateOf(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())) }

    val credentials = remember {
        mutableStateListOf<VaultCredential>().apply {
            addAll(SecurityVaultStorage.load(context))
        }
    }
    var showAddDialog by remember { mutableStateOf(false) }

    val secretCodes = remember {
        listOf(
            SecretCodeEntry("Universal", "*#06#", "Consultar IMEI / SN", "Muestra el identificador único del hardware y número de serie"),
            SecretCodeEntry("Universal", "*#*#4636#*#*", "Información de Pruebas", "Menú de pruebas de telefonía, estadísticas de uso e información Wi-Fi"),
            SecretCodeEntry("Samsung", "*#0*#", "Menú de Servicio de Hardware", "Test completo de sensores, pantalla OLED, vibración y digitalizador"),
            SecretCodeEntry("Samsung", "*#0808#", "Ajustes de USB", "Configuración de modo MTP, RNDIS, ACM y puertos DM"),
            SecretCodeEntry("Xiaomi", "*#*#6484#*#*", "Menú CIT (Hardware Test)", "Testeo integral de componentes de hardware MIUI / HyperOS"),
            SecretCodeEntry("MediaTek", "*#*#3646633#*#*", "Engineer Mode MTK", "Calibración de bandas de radiofrecuencia, audio y telemetría SoC"),
            SecretCodeEntry("Qualcomm", "*#*#717717#*#*", "Modo Diagnóstico Qualcomm", "Habilita puerto DIAG para análisis de baseband y calibración QCN"),
            SecretCodeEntry("Motorola", "*#*#2486#*#*", "Modo CQA Motorola", "Menú de aseguramiento de calidad de hardware Motorola"),
            SecretCodeEntry("Google Pixel", "*#*#3424#*#*", "Diagnóstico de Dispositivo", "Pruebas de conectividad y sensores nativos de Google Pixel")
        )
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Seguridad & Blindaje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                        Text("Escudo de Red · Bóveda Cifrada · Opciones Dev", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("security_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = cs.primary)
                    }
                },
                actions = {
                    Surface(
                        color = InfinityOnlineGreen.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, InfinityOnlineGreen)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(InfinityOnlineGreen))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (settings.isOfflineMode) "Aislado" else "Blindado", style = MaterialTheme.typography.labelSmall, color = InfinityOnlineGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onOpenTerminal) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Terminal", tint = cs.primary)
                    }
                    IconButton(onClick = onOpenModuleSettings, modifier = Modifier.testTag("module_settings_btn_security")) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Seguridad", tint = cs.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs.size) { index ->
                        val selected = selectedTab == index
                        Surface(
                            color = if (selected) cs.primary else tokens.cardColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (selected) cs.primary else tokens.borderColor),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedTab = index }
                                .testTag("security_tab_$index")
                        ) {
                            Text(
                                text = tabs[index],
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) cs.onPrimary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Protocolos de Comunicación Segura", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Configuración persistente en DataStore sincronizada con el observador de red.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                HorizontalDivider(color = tokens.borderColor)

                                Text("DNS Cifrado (DoT / DoH)", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("dns.google", "cloudflare-dns.com", "dns.quad9.net").forEach { dns ->
                                        FilterChip(
                                            selected = settings.privateDnsMode.contains(dns),
                                            onClick = { onUpdateNetworkAndShields(null, null, "DoT ($dns)", null, null) },
                                            label = { Text(dns, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Protocolo VPN / Túnel", style = MaterialTheme.typography.labelLarge, color = cs.onSurface, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("WireGuard", "IKEv2 / IPsec", "OpenVPN Local").forEach { vpn ->
                                        FilterChip(
                                            selected = settings.vpnProtocol.contains(vpn),
                                            onClick = { onUpdateNetworkAndShields(null, vpn, null, null, null) },
                                            label = { Text(vpn, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(color = tokens.borderColor)
                                Text("Interruptores de Protección Activa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)

                                ShieldToggleRow("Anti-Tracking Bluetooth BLE", "Bloquea balizas y rastreo por proximidad", settings.shieldBleAntiTrack) {
                                    onUpdateNetworkAndShields(null, null, null, "ble", it)
                                }
                                ShieldToggleRow("Anti-Skimming NFC Guard", "Protege emulación de tarjetas contra lectores no autorizados", settings.shieldNfcAntiSkim) {
                                    onUpdateNetworkAndShields(null, null, null, "nfc", it)
                                }
                                ShieldToggleRow("Protección Wi-Fi Anti-ARP Spoofing", "Verifica pasarelas para prevenir ataques MITM", settings.shieldWifiArp) {
                                    onUpdateNetworkAndShields(null, null, null, "wifi", it)
                                }
                                ShieldToggleRow("Aislamiento Baseband Móvil", "Alerta sobre cambios de radio celular no confiables", settings.shieldBaseband) {
                                    onUpdateNetworkAndShields(null, null, null, "baseband", it)
                                }
                                ShieldToggleRow("ADB Authorization Shield", "Supervisa estado de depuración USB (adb)", settings.shieldAdbGuard) {
                                    onUpdateNetworkAndShields(null, null, null, "adb", it)
                                }
                                ShieldToggleRow("Protección Anti-BadUSB", "Controla eventos de dispositivos HID USB externos", settings.shieldAntiBadUsb) {
                                    onUpdateNetworkAndShields(null, null, null, "badusb", it)
                                }
                                ShieldToggleRow("Filtro Anti-Fuga WebRTC", "Mitiga exposición de IP al navegar en portales web", settings.shieldWebRtcLeak) {
                                    onUpdateNetworkAndShields(null, null, null, "webrtc", it)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        SecurityFirewallAndNetworkTab(
                            context = context,
                            settings = settings,
                            onUpdateNetworkAndShields = onUpdateNetworkAndShields,
                            onUpdateSecurityShieldPrefs = onUpdateSecurityShieldPrefs
                        )
                    }
                }
                2 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auditoría Real del Sistema", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                        Text("Última comprobación: $lastAuditTime", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = {
                                            auditFindings = runRealSecurityAudit(context, settings)
                                            policySnapshot = policyEngine.evaluatePolicySnapshot(settings)
                                            lastAuditTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.testTag("security_audit_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Auditar")
                                    }
                                }

                                Surface(
                                    color = cs.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = policySnapshot.sanitizedPolicySummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenPermissionsAudit,
                                    modifier = Modifier.fillMaxWidth().testTag("security_permissions_audit_button")
                                ) {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Abrir Centro de Permisos Android", color = cs.primary)
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                auditFindings.forEach { item ->
                                    AuditCheckRow(item.title, item.detail, item.isOk)
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Bóveda de Credenciales Cifrada", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                        Text("${credentials.size} secretos cifrados con AES-256-GCM en filesDir", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = { showAddDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.testTag("security_vault_add_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Nuevo")
                                    }
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                if (credentials.isEmpty()) {
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, tokens.borderColor),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Bóveda vacía. No se pre-cargan claves ficticias. Toca 'Nuevo' para guardar una credencial cifrada localmente.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                } else {
                                    credentials.forEach { cred ->
                                        var revealed by remember(cred.id) { mutableStateOf(false) }
                                        Surface(
                                            color = cs.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, tokens.borderColor)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(cred.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Surface(color = cs.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                            Text(cred.category, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                        }
                                                    }
                                                    if (cred.username.isNotBlank()) {
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(cred.username, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = if (revealed) cred.secret else "••••••••••••••••••••",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                                        color = if (revealed) InfinityOnlineGreen else cs.onSurfaceVariant
                                                    )
                                                }
                                                Row {
                                                    IconButton(onClick = { revealed = !revealed }) {
                                                        Icon(if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Mostrar", tint = cs.primary)
                                                    }
                                                    IconButton(onClick = {
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cm.setPrimaryClip(ClipData.newPlainText("Secreto", cred.secret))
                                                    }) {
                                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar", tint = cs.onSurfaceVariant)
                                                    }
                                                    IconButton(onClick = {
                                                        credentials.removeAll { it.id == cred.id }
                                                        SecurityVaultStorage.save(context, credentials)
                                                    }) {
                                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = cs.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Opciones de Desarrollador", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Acceso directo a la configuración del sistema Android.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                                        }.onFailure {
                                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Abrir Opciones de Desarrollador en Ajustes", fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                HorizontalDivider(color = tokens.borderColor)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("Códigos Secretos y Menús por Marca/SoC", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Toca un código para copiarlo o abrir el marcador telefónico.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                secretCodes.forEach { entry ->
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, tokens.borderColor),
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Código Secreto", entry.code))
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Surface(color = cs.primary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                        Text(entry.brand, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(entry.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(entry.code, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = InfinityOnlineGreen, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(onClick = {
                                                runCatching {
                                                    val dialUri = Uri.parse("tel:${Uri.encode(entry.code)}")
                                                    context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                                                }
                                            }) {
                                                Icon(Icons.Rounded.Phone, contentDescription = "Marcar", tint = cs.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newUsername by remember { mutableStateOf("") }
        var newSecret by remember { mutableStateOf("") }
        var newCategory by remember { mutableStateOf("API Key / Token") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = cs.surface,
            title = { Text("Agregar a la Bóveda Cifrada", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Título") }, singleLine = true)
                    OutlinedTextField(value = newUsername, onValueChange = { newUsername = it }, label = { Text("Usuario / Identificador") }, singleLine = true)
                    OutlinedTextField(value = newSecret, onValueChange = { newSecret = it }, label = { Text("Secreto / Clave") }, singleLine = true)
                    OutlinedTextField(value = newCategory, onValueChange = { newCategory = it }, label = { Text("Categoría") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newSecret.isNotBlank()) {
                            credentials.add(
                                VaultCredential(
                                    id = System.currentTimeMillis().toString(),
                                    title = newTitle.trim(),
                                    username = newUsername.trim(),
                                    secret = newSecret,
                                    category = newCategory.trim().ifBlank { "General" }
                                )
                            )
                            SecurityVaultStorage.save(context, credentials)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancelar", color = cs.onSurfaceVariant) }
            }
        )
    }
}

fun runRealSecurityAudit(context: Context, settings: InfinitySettings): List<SecurityAuditFinding> {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val accServices = runCatching {
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
    }.getOrDefault(emptyList())

    val canOverlay = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true
    }.getOrDefault(false)

    val notifListeners = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context)
    }.getOrDefault(emptySet())

    val adbEnabled = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
    }.getOrDefault(false)

    val isTestKeys = Build.TAGS.orEmpty().contains("test-keys", ignoreCase = true)
    val env = InfinityEnvironmentObserver.getInstance(context).networkEnv.value

    return listOf(
        SecurityAuditFinding(
            title = "Servicios de Accesibilidad activos",
            detail = if (accServices.isEmpty()) "0 servicios de terceros con control de accesibilidad" else "${accServices.size} servicios activos: ${accServices.joinToString { it.id }}",
            isOk = accServices.isEmpty()
        ),
        SecurityAuditFinding(
            title = "Superposición de Pantalla (Draw Overlays)",
            detail = if (canOverlay) "Infinity tiene permiso de superposición concedido" else "Sin permiso SYSTEM_ALERT_WINDOW activo en esta app",
            isOk = true
        ),
        SecurityAuditFinding(
            title = "Notification Listeners instalados",
            detail = if (notifListeners.isEmpty()) "0 apps leyendo notificaciones del sistema" else "${notifListeners.size} paquetes con acceso a notificaciones: ${notifListeners.take(3).joinToString()}",
            isOk = notifListeners.isEmpty()
        ),
        SecurityAuditFinding(
            title = "Depuración USB (ADB)",
            detail = if (adbEnabled) "ADB habilitado en Ajustes de Desarrollador (riesgo en puertos públicos)" else "ADB deshabilitado en este momento",
            isOk = !adbEnabled
        ),
        SecurityAuditFinding(
            title = "Integridad de compilación Android",
            detail = "Build: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Tags: ${Build.TAGS ?: "N/D"}",
            isOk = !isTestKeys
        ),
        SecurityAuditFinding(
            title = "Estado Red & Aislamiento",
            detail = "${env.shortSummary()} · Política: ${if (settings.isOfflineMode) "Offline Estricto" else "Online Controlado"} · DNS: ${settings.privateDnsMode}",
            isOk = settings.isOfflineMode || env.isVpnActive || settings.privateDnsMode.startsWith("DoT")
        )
    )
}

internal object SecurityVaultStorage {
    private const val VAULT_FILE = "security_vault.json.enc"
    private const val KEYSTORE_ALIAS = "infinity_vault_aes_key"
    private const val FALLBACK_KEY_FILE = ".vault_aes_fallback.bin"

    fun load(context: Context): List<VaultCredential> {
        val f = File(context.filesDir, VAULT_FILE)
        if (!f.exists() || f.length() == 0L) return emptyList()
        return runCatching {
            val payload = f.readText(Charsets.UTF_8)
            val jsonStr = decrypt(context, payload)
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VaultCredential(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            username = o.optString("username"),
                            secret = o.optString("secret"),
                            category = o.optString("category", "General")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, items: List<VaultCredential>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("title", it.title)
                    put("username", it.username)
                    put("secret", it.secret)
                    put("category", it.category)
                }
            )
        }
        val encrypted = encrypt(context, arr.toString())
        File(context.filesDir, VAULT_FILE).writeText(encrypted, Charsets.UTF_8)
    }

    private fun getOrCreateKey(context: Context): SecretKey {
        val ks = runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        }.getOrNull()
        if (ks != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
                if (existing != null) return existing
                val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                kg.init(
                    KeyGenParameterSpec.Builder(
                        KEYSTORE_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                return kg.generateKey()
            }
        }
        val keyFile = File(context.filesDir, FALLBACK_KEY_FILE)
        val raw = if (keyFile.exists() && keyFile.length() == 32L) {
            keyFile.readBytes()
        } else {
            ByteArray(32).apply { SecureRandom().nextBytes(this) }.also { keyFile.writeBytes(it) }
        }
        return SecretKeySpec(raw, "AES")
    }

    private fun encrypt(context: Context, plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(context))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun decrypt(context: Context, encoded: String): String {
        val parts = encoded.split(":", limit = 2)
        require(parts.size == 2)
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(context), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}

@Composable
private fun ShieldToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary)
        )
    }
}

@Composable
private fun AuditCheckRow(title: String, detail: String, isOk: Boolean) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tokens.borderColor),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = if (isOk) InfinityOnlineGreen else InfinityWarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                    Text(detail, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            Text(
                text = if (isOk) "Protegido" else "Revisar",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOk) InfinityOnlineGreen else InfinityWarningAmber
            )
        }
    }
}
