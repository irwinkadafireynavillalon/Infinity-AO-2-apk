package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InfinitySettings
import com.example.domain.model.CoreModuleId
import com.example.ui.theme.LocalInfinityTokens
import org.json.JSONObject

data class ModuleCustomOptionSpec(
    val key: String,
    val title: String,
    val subtitle: String,
    val defaultBool: Boolean = true,
    val choices: List<String> = emptyList(),
    val defaultChoice: String = ""
)

object ModuleSettingsCatalog {

    fun optionsFor(module: CoreModuleId): List<ModuleCustomOptionSpec> = when (module) {
        CoreModuleId.CHATBOT -> listOf(
            ModuleCustomOptionSpec("auto_memory_recall", "Inyectar memorias fijadas", "Aporta contexto guardado al iniciar respuesta", defaultBool = true),
            ModuleCustomOptionSpec("stream_tokens", "Respuesta en streaming", "Muestra tokens progresivamente en pantalla", defaultBool = true),
            ModuleCustomOptionSpec("voice_auto_send", "Auto-enviar tras dictado", "Envía al terminar transcripción por micrófono", defaultBool = false),
            ModuleCustomOptionSpec("response_tone", "Estilo de respuesta", "Define formato predominante del orquestador", choices = listOf("Técnico", "Conciso", "Detallado"), defaultChoice = "Técnico")
        )
        CoreModuleId.STUDIO -> listOf(
            ModuleCustomOptionSpec("auto_lint_ast", "Linter AST al guardar", "Valida sintaxis y llaves en tiempo real", defaultBool = true),
            ModuleCustomOptionSpec("autosave_snapshots", "Snapshots automáticos", "Crea respaldo antes de cada edición o parche", defaultBool = true),
            ModuleCustomOptionSpec("ai_codegen_preview", "Vista previa con IA Studio", "Permite pre-visualizar módulos generados", defaultBool = true),
            ModuleCustomOptionSpec("default_build_target", "Destino por defecto", "Plataforma principal al crear proyecto", choices = listOf("Android nativo", "Multiplataforma", "Web App"), defaultChoice = "Android nativo")
        )
        CoreModuleId.TOOLS -> listOf(
            ModuleCustomOptionSpec("usb_ttech_watchdog", "Detección continua USB TTech", "Mantiene búsqueda activa si se pierde señal OTG", defaultBool = false),
            ModuleCustomOptionSpec("usb_ttech_boot_resume", "Restaurar sesión tras reinicio", "Recupera último equipo OTG y estado al arrancar", defaultBool = true),
            ModuleCustomOptionSpec("critical_backup_guard", "Bloqueo sin backup crítico", "Exige copia verificada antes de particiones", defaultBool = true),
            ModuleCustomOptionSpec("usb_poll_rate", "Frecuencia de sondeo USB", "Intervalo de monitoreo activo OTG", choices = listOf("1.5s Rápido", "3s Balanceado", "5s Eco"), defaultChoice = "3s Balanceado")
        )
        CoreModuleId.SYSTEM -> listOf(
            ModuleCustomOptionSpec("shizuku_auto_probe", "Detectar Shizuku al abrir", "Verifica vínculo Binder UID 2000 automáticamente", defaultBool = true),
            ModuleCustomOptionSpec("protect_critical_pkgs", "Proteger paquetes de arranque", "Resalta apps críticas del sistema antes de operar", defaultBool = true),
            ModuleCustomOptionSpec("default_pkg_scope", "Filtro inicial", "Vista predeterminada al entrar a Sistema", choices = listOf("Usuario", "Todos", "Sistema"), defaultChoice = "Todos")
        )
        CoreModuleId.FILES -> listOf(
            ModuleCustomOptionSpec("coil_thumbnails", "Miniaturas reales de imagen", "Decodifica previews locales con Coil", defaultBool = true),
            ModuleCustomOptionSpec("show_hidden_dotfiles", "Mostrar archivos ocultos", "Lista elementos que comienzan con punto (.)", defaultBool = false),
            ModuleCustomOptionSpec("confirm_trash_delete", "Usar papelera antes de borrar", "Mueve archivos a .infinity_trash por seguridad", defaultBool = true),
            ModuleCustomOptionSpec("default_layout", "Vista predeterminada", "Diseño inicial de carpetas y archivos", choices = listOf("Lista", "Cuadrícula"), defaultChoice = "Lista")
        )
        CoreModuleId.BROWSER -> listOf(
            ModuleCustomOptionSpec("floating_bubble_on_exit", "Minimizar en burbuja flotante", "Mantiene página abierta en segundo plano al salir", defaultBool = true),
            ModuleCustomOptionSpec("https_upgrade", "Forzar HTTPS estricto", "Eleva conexiones http:// a https://", defaultBool = true),
            ModuleCustomOptionSpec("webrtc_ip_shield", "Protección WebRTC / Fingerprint", "Reduce exposición de red local y huella", defaultBool = true),
            ModuleCustomOptionSpec("adblock_preset", "Nivel AdBlock", "Filtro de rastreadores y anuncios", choices = listOf("Desactivado", "Estándar", "Estricto"), defaultChoice = "Estándar")
        )
        CoreModuleId.TERMINAL -> listOf(
            ModuleCustomOptionSpec("keep_command_history", "Guardar historial de comandos", "Mantiene registro entre sesiones locales", defaultBool = true),
            ModuleCustomOptionSpec("ansi_mono_wrap", "Ajuste de línea monoespaciada", "Evita cortes horizontales en salidas largas", defaultBool = true),
            ModuleCustomOptionSpec("sandbox_paths_only", "Restringir escritura a filesDir", "Evita comandos destructivos fuera del sandbox", defaultBool = true),
            ModuleCustomOptionSpec("prompt_style", "Estilo de prompt", "Formato visual de línea de comandos", choices = listOf("Compacto", "Completo", "POSIX"), defaultChoice = "Completo")
        )
        CoreModuleId.MCP_SKILLS -> listOf(
            ModuleCustomOptionSpec("github_sync_auto", "Verificar conectores GitHub/Supabase", "Comprueba estado de enlace sin exponer secretos", defaultBool = true),
            ModuleCustomOptionSpec("inprocess_mcp_only", "Ejecución MCP estricta en proceso", "Bloquea puertos locales y sockets HTTP", defaultBool = true),
            ModuleCustomOptionSpec("connector_audit_log", "Registrar auditoría de llamadas", "Guarda trazabilidad de herramientas ejecutadas", defaultBool = true)
        )
        CoreModuleId.SECURITY -> listOf(
            ModuleCustomOptionSpec("net_scan_alerts", "Detección de escaneo de red", "Supervisa interfaces locales, DNS y puertos TCP", defaultBool = true),
            ModuleCustomOptionSpec("web_mixed_block", "Bloquear contenido mixto HTTP", "Protege sesiones WebView y enlaces externos", defaultBool = true),
            ModuleCustomOptionSpec("apn_guard_notice", "Supervisar perfil APN activo", "Muestra alertas de cambios de ruta móvil", defaultBool = true),
            ModuleCustomOptionSpec("firewall_default_policy", "Política de firewall local", "Comportamiento base para reglas personalizadas", choices = listOf("Permitir conocidos", "Solo HTTPS", "Estricto"), defaultChoice = "Solo HTTPS")
        )
        CoreModuleId.MEDIA -> listOf(
            ModuleCustomOptionSpec("notif_cover_art", "Notificación con carátula", "Muestra controles y portada en barra Android", defaultBool = true),
            ModuleCustomOptionSpec("volume_skip_tracks", "Cambiar canción con volumen", "Subir=Siguiente / Bajar=Anterior en pantalla activa", defaultBool = false),
            ModuleCustomOptionSpec("persist_playlist", "Persistir lista de reproducción", "Guarda cola local MP3/MP4 en filesDir", defaultBool = true),
            ModuleCustomOptionSpec("repeat_mode", "Modo de repetición", "Comportamiento al terminar la cola", choices = listOf("Desactivado", "Lista", "Pista"), defaultChoice = "Lista")
        )
        CoreModuleId.PORTAL -> listOf(
            ModuleCustomOptionSpec("pending_badge_visible", "Mostrar etiqueta Pendiente", "Indica estado en desarrollo en menú y cabecera", defaultBool = true),
            ModuleCustomOptionSpec("offline_preview_export", "Permitir vista previa HTML5", "Habilita exportación local de prueba", defaultBool = true)
        )
        CoreModuleId.AUTOMATION -> listOf(
            ModuleCustomOptionSpec("workmanager_sync", "Sincronización WorkManager", "Ejecuta tareas diferidas con batería optimizada", defaultBool = true),
            ModuleCustomOptionSpec("boot_restore", "Reprogramar tras reinicio", "Reactiva reglas autorizadas con BootReceiver", defaultBool = false)
        )
        CoreModuleId.ALPHA -> listOf(
            ModuleCustomOptionSpec("verbose_probe_logs", "Salida extendida de sondas", "Incluye métricas de red y hashes en ALFA", defaultBool = true),
            ModuleCustomOptionSpec("safe_lab_only", "Modo laboratorio controlado", "Mantiene pruebas dentro del entorno local autorizado", defaultBool = true),
            ModuleCustomOptionSpec("alpha_export_fmt", "Formato de reporte", "Salida preferida al exportar hallazgos", choices = listOf("Markdown", "JSON"), defaultChoice = "Markdown")
        )
    }

    fun readBool(settings: InfinitySettings, module: CoreModuleId, key: String, defaultVal: Boolean): Boolean {
        val root = runCatching { JSONObject(settings.moduleSettingsJson) }.getOrNull() ?: return defaultVal
        val mod = root.optJSONObject(module.name) ?: return defaultVal
        return if (mod.has(key)) mod.optBoolean(key, defaultVal) else defaultVal
    }

    fun readString(settings: InfinitySettings, module: CoreModuleId, key: String, defaultVal: String): String {
        val root = runCatching { JSONObject(settings.moduleSettingsJson) }.getOrNull() ?: return defaultVal
        val mod = root.optJSONObject(module.name) ?: return defaultVal
        return mod.optString(key, defaultVal).ifBlank { defaultVal }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModuleSettingsSheet(
    module: CoreModuleId,
    settings: InfinitySettings,
    onUpdateModuleOnline: (Boolean) -> Unit,
    onUpdateCustomSetting: (key: String, value: Any) -> Unit,
    onResetModule: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val options = ModuleSettingsCatalog.optionsFor(module)
    val isModuleOnline = when (module) {
        CoreModuleId.CHATBOT -> !settings.isOfflineMode
        CoreModuleId.STUDIO -> settings.moduleStudioOnline
        CoreModuleId.TOOLS -> settings.moduleToolsOnline
        CoreModuleId.SYSTEM -> settings.moduleSystemOnline
        CoreModuleId.FILES -> settings.moduleFilesOnline
        CoreModuleId.BROWSER -> settings.moduleBrowserOnline
        CoreModuleId.TERMINAL -> settings.moduleTerminalOnline
        CoreModuleId.MCP_SKILLS -> settings.moduleMcpSkillsOnline
        CoreModuleId.SECURITY -> settings.moduleSecurityOnline
        CoreModuleId.MEDIA -> settings.moduleMediaOnline
        CoreModuleId.PORTAL -> settings.modulePortalOnline
        CoreModuleId.AUTOMATION -> settings.moduleAutomationOnline
        CoreModuleId.ALPHA -> true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        modifier = Modifier.testTag("module_settings_sheet_${module.route}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Ajustes · ${module.title}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            text = "Configuración individual independiente de este módulo",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onResetModule) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restablecer")
                }
            }

            HorizontalDivider(color = tokens.borderColor)

            if (module != CoreModuleId.ALPHA) {
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Conectividad de ${module.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface
                            )
                            Text(
                                text = if (isModuleOnline) "Operando con soporte Online permitido" else "Aislado en modo Offline estricto",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isModuleOnline,
                            onCheckedChange = onUpdateModuleOnline,
                            colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                            modifier = Modifier.testTag("module_online_switch_${module.route}")
                        )
                    }
                }
            }

            options.forEach { spec ->
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (spec.choices.isEmpty()) {
                            val currentVal = ModuleSettingsCatalog.readBool(settings, module, spec.key, spec.defaultBool)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(spec.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                    Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                Switch(
                                    checked = currentVal,
                                    onCheckedChange = { onUpdateCustomSetting(spec.key, it) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                                    modifier = Modifier.testTag("mod_opt_${module.route}_${spec.key}")
                                )
                            }
                        } else {
                            val currentChoice = ModuleSettingsCatalog.readString(settings, module, spec.key, spec.defaultChoice)
                            Text(spec.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                spec.choices.forEach { choice ->
                                    FilterChip(
                                        selected = currentChoice == choice,
                                        onClick = { onUpdateCustomSetting(spec.key, choice) },
                                        label = { Text(choice, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, cs.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Listo", color = cs.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
