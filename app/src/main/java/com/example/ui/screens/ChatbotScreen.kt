package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.orchestrator.AiRoutingMode
import com.example.core.orchestrator.OrchestratorLifecycleState
import com.example.core.orchestrator.TaskStatus
import com.example.data.local.AssistantMemoryEntity
import com.example.data.local.AssistantRuleEntity
import com.example.data.local.AssistantSkillEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConnectionAccountEntity
import com.example.data.local.InfinitySettings
import com.example.data.local.RagDocumentEntity
import com.example.data.local.RmeeRecordEntity
import com.example.data.rag.RagSearchHit
import com.example.domain.model.AttachmentType
import com.example.domain.model.ChatAttachment
import com.example.domain.model.ContextInjectionSource
import com.example.domain.model.CoreModuleId
import com.example.domain.model.OnDeviceModelEntry
import com.example.domain.model.OrchestratorMode
import com.example.domain.model.PendingAssistantAction
import com.example.ui.ChatStreamState
import com.example.ui.InfinityViewModel
import com.example.ui.components.ConnectionCenterSheet
import com.example.ui.components.MarkdownRichRenderer
import com.example.ui.screens.assistant.AssistantWorkbenchSheet
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    settings: InfinitySettings,
    messages: List<ChatMessageEntity>,
    streamState: ChatStreamState,
    composerText: String,
    stagedAttachments: List<ChatAttachment>,
    uiNotice: String?,
    memories: List<AssistantMemoryEntity> = emptyList(),
    rules: List<AssistantRuleEntity> = emptyList(),
    skills: List<AssistantSkillEntity> = emptyList(),
    onDeviceModels: List<OnDeviceModelEntry> = emptyList(),
    pendingAction: PendingAssistantAction? = null,
    onConfirmPendingAction: (Boolean) -> Unit = {},
    onClearNotice: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSelectMode: (OrchestratorMode) -> Unit,
    onComposerChange: (String) -> Unit,
    onAppendDictation: (String) -> Unit,
    onAttachMedia: (Uri, AttachmentType) -> Unit,
    onAttachTextDocuments: (List<Uri>) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendMessage: (String?) -> Unit,
    onCancelGeneration: () -> Unit = {},
    onRegenerate: () -> Unit,
    onBranchFromMessage: (String) -> Unit = {},
    onEditMessageAndRegenerate: (String, String) -> Unit = { _, _ -> },
    onExportSession: (Uri, String, Boolean) -> Unit = { _, _, _ -> },
    onInjectContext: (ContextInjectionSource) -> Unit = {},
    onSaveCodeAsRecipe: (String, String) -> Unit = { _, _ -> },
    onSendCodeToStudio: (String, String) -> Unit = { _, _ -> },
    onOpenModule: (CoreModuleId) -> Unit = {},
    onSendToTerminal: (String, Boolean) -> Unit = { _, _ -> },
    onSelectProfile: (String) -> Unit = {},
    onUpsertRule: (String?, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteRule: (String) -> Unit = {},
    onUpsertMemory: (String?, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteMemory: (String) -> Unit = {},
    ragDocuments: List<RagDocumentEntity> = emptyList(),
    rmeeRecords: List<RmeeRecordEntity> = emptyList(),
    ragSearchHits: List<RagSearchHit> = emptyList(),
    onIngestRagNote: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteRagDocument: (String) -> Unit = {},
    onSearchRag: (String) -> Unit = {},
    onRefreshRmee: () -> Unit = {},
    onUpsertSkill: (String?, String, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteSkill: (String) -> Unit = {},
    onExecuteSkill: (AssistantSkillEntity) -> Unit = {},
    onImportModel: (Uri) -> Unit = {},
    onSelectModel: (OnDeviceModelEntry) -> Unit = {},
    onDeleteModel: (OnDeviceModelEntry) -> Unit = {},
    onUpdateInference: (Int, Int, Int, Float, Float, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateAssistantPrefs: (String?, Boolean?, Float?, Boolean?) -> Unit = { _, _, _, _ -> },
    onOpenBootDiagnostics: () -> Unit = {},
    onOpenModuleSettings: () -> Unit = {},
    orchestratorStatus: TaskStatus? = null,
    connectionAccounts: List<ConnectionAccountEntity> = emptyList(),
    onSelectRoutingMode: (AiRoutingMode) -> Unit = {},
    onLinkConnection: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onTestConnection: (String) -> Unit = {},
    onRevokeConnection: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current

    var showModeMenu by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showWorkbenchSheet by remember { mutableStateOf(false) }
    var showConnectionCenter by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportFormat by remember { mutableStateOf("md") }
    var exportEncryptKeystore by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var editPromptDraft by remember { mutableStateOf("") }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var lastAutoSpokenId by remember { mutableStateOf<String?>(null) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.forLanguageTag(settings.ttsLocaleTag)
                ttsReady = true
            }
        }
        engine
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            if (settings.assistantHandsFree) {
                onSendMessage(spoken)
            } else {
                onAppendDictation(spoken)
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchVoiceDictation(context, speechLauncher) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Permiso de micrófono denegado. Habílitalo en Ajustes si deseas dictado por voz.") }
        }
    }

    DisposableEffect(tts, settings.assistantHandsFree) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                speakingMessageId = null
                if (settings.assistantHandsFree) {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        launchVoiceDictation(context, speechLauncher) {}
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { speakingMessageId = null }
        })
        onDispose {}
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(messages.lastOrNull()?.id, settings.assistantHandsFree, ttsReady) {
        val last = messages.lastOrNull()
        if (settings.assistantHandsFree && ttsReady && last != null && last.role == "model" && last.id != lastAutoSpokenId) {
            lastAutoSpokenId = last.id
            speakingMessageId = last.id
            tts.language = Locale.forLanguageTag(settings.ttsLocaleTag)
            tts.setPitch(settings.ttsPitch.coerceIn(0.6f, 1.6f))
            tts.setSpeechRate(settings.ttsRate.coerceIn(0.6f, 1.8f))
            tts.speak(last.text.take(1500), TextToSpeech.QUEUE_FLUSH, null, last.id)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAttachMedia(uri, AttachmentType.IMAGE)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAttachMedia(uri, AttachmentType.VIDEO)
    }
    val docsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onAttachTextDocuments(uris)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) onExportSession(uri, exportFormat, exportEncryptKeystore)
    }

    LaunchedEffect(uiNotice) {
        if (!uiNotice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(uiNotice)
            onClearNotice()
        }
    }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth().background(cs.surface.copy(alpha = tokens.glassAlpha)).statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 6.dp)
                ) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("top_bar_menu_button")) {
                        Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.cd_open_menu), tint = cs.onSurface)
                    }
                    Image(
                        painter = painterResource(id = R.drawable.infinity_logo),
                        contentDescription = stringResource(R.string.cd_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                        modifier = Modifier.weight(1f)
                    )

                    if (settings.assistantHandsFree) {
                        IconButton(onClick = { onUpdateAssistantPrefs(null, false, null, null) }) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = "Desactivar Manos Libres", tint = InfinityOnlineGreen, modifier = Modifier.size(19.dp))
                        }
                    }

                    IconButton(onClick = { showConnectionCenter = true }, modifier = Modifier.testTag("open_connection_center_button")) {
                        Icon(Icons.Rounded.Link, contentDescription = "Centro de Conexiones", tint = cs.primary, modifier = Modifier.size(20.dp))
                    }

                    IconButton(onClick = { showWorkbenchSheet = true }, modifier = Modifier.testTag("open_workbench_button")) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Workbench Asistente", tint = cs.primary, modifier = Modifier.size(20.dp))
                    }

                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { showExportDialog = true }, modifier = Modifier.testTag("export_chat_button")) {
                            Icon(Icons.Rounded.Download, contentDescription = "Exportar conversación", tint = cs.onSurface, modifier = Modifier.size(19.dp))
                        }
                    }

                    Box {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.65f)),
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { showModeMenu = true }.testTag("mode_selector_pill")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = cs.primary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(settings.activeMode.label, style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                            }
                        }
                        DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }, containerColor = cs.surface) {
                            OrchestratorMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (mode == settings.activeMode) cs.primary else cs.onSurface)
                                            Text(mode.subtitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                        }
                                    },
                                    onClick = { onSelectMode(mode); showModeMenu = false }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(if (settings.isOfflineMode) InfinityWarningAmber else InfinityOnlineGreen))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                HorizontalDivider(color = tokens.borderColor)
            }
        },
        bottomBar = {
            ChatComposerBar(
                composerText = composerText,
                stagedAttachments = stagedAttachments,
                isGenerating = streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming,
                onComposerChange = onComposerChange,
                onInjectContext = onInjectContext,
                onOpenAttachSheet = { showAttachmentSheet = true },
                onMicClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        launchVoiceDictation(context, speechLauncher) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onRemoveAttachment = onRemoveAttachment,
                onSendClick = { onSendMessage(null) },
                onCancelClick = onCancelGeneration
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (messages.isEmpty() && streamState is ChatStreamState.Idle) {
                EmptyInfinityLanding(
                    settings = settings,
                    onDeviceModels = onDeviceModels,
                    orchestratorStatus = orchestratorStatus,
                    onSelectRoutingMode = onSelectRoutingMode,
                    onQuickPrompt = { prompt -> onSendMessage(prompt) },
                    onOpenBootDiagnostics = onOpenBootDiagnostics
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        OrchestratorStatusBannerCard(
                            settings = settings,
                            onDeviceModels = onDeviceModels,
                            orchestratorStatus = orchestratorStatus,
                            onSelectRoutingMode = onSelectRoutingMode,
                            onOpenBootDiagnostics = onOpenBootDiagnostics
                        )
                    }
                    items(messages, key = { it.id }) { msg ->
                        if (msg.role == "user") {
                            UserMessageBubble(
                                msg = msg,
                                onEdit = {
                                    editingMessage = msg
                                    editPromptDraft = msg.text
                                }
                            )
                        } else {
                            AssistantMessageCard(
                                msg = msg,
                                isSpeaking = speakingMessageId == msg.id,
                                onToggleSpeak = {
                                    if (!ttsReady) {
                                        scope.launch { snackbarHostState.showSnackbar("TTS no disponible en este dispositivo") }
                                    } else if (speakingMessageId == msg.id) {
                                        tts.stop(); speakingMessageId = null
                                    } else {
                                        speakingMessageId = msg.id
                                        tts.language = Locale.forLanguageTag(settings.ttsLocaleTag)
                                        tts.setPitch(settings.ttsPitch.coerceIn(0.6f, 1.6f))
                                        tts.setSpeechRate(settings.ttsRate.coerceIn(0.6f, 1.8f))
                                        tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                    }
                                },
                                onCopy = { copyToClipboard(context, msg.text); scope.launch { snackbarHostState.showSnackbar("Respuesta copiada") } },
                                onCopyCode = { code -> copyToClipboard(context, code); scope.launch { snackbarHostState.showSnackbar("Código copiado") } },
                                onShare = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, msg.text)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Compartir respuesta de Infinity"))
                                },
                                onRegenerate = onRegenerate,
                                onBranch = { onBranchFromMessage(msg.id) },
                                onSendToTerminal = { cmd, shizuku -> onSendToTerminal(cmd, shizuku) },
                                onSendToStudio = onSendCodeToStudio,
                                onSaveRecipe = onSaveCodeAsRecipe
                            )
                        }
                    }

                    when (streamState) {
                        is ChatStreamState.Loading -> item {
                            Surface(color = cs.surface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        CircularProgressIndicator(color = cs.primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Orquestando respuesta en proceso…", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                    }
                                    TextButton(onClick = onCancelGeneration, modifier = Modifier.testTag("stream_cancel_button")) {
                                        Text("Detener", style = MaterialTheme.typography.labelMedium, color = cs.error)
                                    }
                                }
                            }
                        }
                        is ChatStreamState.Streaming -> item {
                            Surface(color = cs.surface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.6f))) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(streamState.modelBadge, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                        TextButton(onClick = onCancelGeneration, modifier = Modifier.testTag("stream_cancel_button")) {
                                            Text("Detener", style = MaterialTheme.typography.labelSmall, color = cs.error)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    MarkdownRichRenderer(
                                        markdown = streamState.text,
                                        onCopyCode = { copyToClipboard(context, it) },
                                        onRunInTerminal = { cmd, shizuku -> onSendToTerminal(cmd, shizuku) },
                                        onSendToStudio = onSendCodeToStudio,
                                        onSaveRecipe = onSaveCodeAsRecipe
                                    )
                                }
                            }
                        }
                        is ChatStreamState.Error -> item {
                            Surface(color = tokens.cardColor, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cs.error)) {
                                Text(streamState.message, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(12.dp))
                            }
                        }
                        ChatStreamState.Idle -> Unit
                    }
                }
            }
        }
    }

    if (showWorkbenchSheet) {
        AssistantWorkbenchSheet(
            settings = settings,
            memories = memories,
            rules = rules,
            skills = skills,
            onDeviceModels = onDeviceModels,
            ragDocuments = ragDocuments,
            rmeeRecords = rmeeRecords,
            ragSearchHits = ragSearchHits,
            onDismiss = { showWorkbenchSheet = false },
            onSelectProfile = onSelectProfile,
            onUpsertRule = onUpsertRule,
            onDeleteRule = onDeleteRule,
            onUpsertMemory = onUpsertMemory,
            onDeleteMemory = onDeleteMemory,
            onIngestRagNote = onIngestRagNote,
            onDeleteRagDocument = onDeleteRagDocument,
            onSearchRag = onSearchRag,
            onRefreshRmee = onRefreshRmee,
            onUpsertSkill = onUpsertSkill,
            onDeleteSkill = onDeleteSkill,
            onExecuteSkill = onExecuteSkill,
            onImportModel = onImportModel,
            onSelectModel = onSelectModel,
            onDeleteModel = onDeleteModel,
            onUpdateInference = onUpdateInference,
            onUpdateAssistantPrefs = onUpdateAssistantPrefs
        )
    }

    if (pendingAction != null) {
        AlertDialog(
            onDismissRequest = { onConfirmPendingAction(false) },
            containerColor = cs.surface,
            title = { Text(pendingAction.title, color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pendingAction.riskReason, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    Surface(color = cs.background, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, tokens.borderColor)) {
                        Text(pendingAction.commandOrPayload, style = MaterialTheme.typography.bodySmall, color = cs.onBackground, modifier = Modifier.padding(8.dp))
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onConfirmPendingAction(true) }, colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
                    Text("Autorizar y Continuar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { onConfirmPendingAction(false) }) { Text("Cancelar") }
            }
        )
    }

    if (editingMessage != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = cs.surface,
            title = { Text("Editar prompt y regenerar", color = cs.primary) },
            text = {
                OutlinedTextField(
                    value = editPromptDraft,
                    onValueChange = { editPromptDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = editingMessage
                        editingMessage = null
                        if (target != null && editPromptDraft.isNotBlank()) {
                            onEditMessageAndRegenerate(target.id, editPromptDraft)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Regenerar desde aquí") }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancelar") } }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = cs.surface,
            title = { Text("Exportar Sesión", color = cs.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("md" to "Markdown", "txt" to "TXT", "json" to "JSON").forEach { (fmt, lbl) ->
                            OutlinedButton(
                                onClick = { exportFormat = fmt },
                                border = BorderStroke(1.dp, if (exportFormat == fmt) cs.primary else tokens.borderColor)
                            ) { Text(lbl) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = exportEncryptKeystore, onCheckedChange = { exportEncryptKeystore = it })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cifrar con Android KeyStore AES-256-GCM", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        exportLauncher.launch("infinity_chat_${System.currentTimeMillis() % 10000}.$exportFormat")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
                ) { Text("Exportar") }
            },
            dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("Cerrar") } }
        )
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }, containerColor = cs.surface, contentColor = cs.onSurface) {
            val docCount = stagedAttachments.count { it.type == AttachmentType.TEXT_DOCUMENT }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Adjuntar al Orquestador", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                AttachmentSheetOption(Icons.Rounded.Image, "Imagen (Photo Picker)", "Selecciona una foto de tu dispositivo sin permisos extra") {
                    showAttachmentSheet = false
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                AttachmentSheetOption(Icons.Rounded.Videocam, "Video (Photo Picker)", "Adjunta un clip de video para análisis") {
                    showAttachmentSheet = false
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
                AttachmentSheetOption(Icons.Outlined.Description, "Documentos de texto ($docCount/${InfinityViewModel.MAX_TEXT_DOCUMENTS})", "Solo texto (.txt, .md, .kt, .py, .json, .csv, .log) · Máx. 5") {
                    showAttachmentSheet = false
                    docsPicker.launch(arrayOf("text/*", "application/json", "application/xml"))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showConnectionCenter) {
        ConnectionCenterSheet(
            accounts = connectionAccounts,
            settings = settings,
            onLinkConnection = onLinkConnection,
            onTestConnection = onTestConnection,
            onRevokeConnection = onRevokeConnection,
            onDismiss = { showConnectionCenter = false }
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Infinity", text))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyInfinityLanding(
    settings: InfinitySettings,
    onDeviceModels: List<OnDeviceModelEntry>,
    orchestratorStatus: TaskStatus?,
    onSelectRoutingMode: (AiRoutingMode) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onOpenBootDiagnostics: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val currentRouting = AiRoutingMode.entries.firstOrNull { it.name == settings.aiRoutingMode } ?: AiRoutingMode.AUTO
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(120.dp)
                .background(brush = Brush.radialGradient(colors = listOf(cs.primary.copy(alpha = 0.28f), Color.Transparent)), shape = CircleShape)
        ) {
            Image(
                painter = painterResource(id = R.drawable.infinity_logo),
                contentDescription = stringResource(R.string.cd_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp))
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = cs.primary)
        Spacer(modifier = Modifier.height(6.dp))
        Text("Hola Kadafi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = cs.primary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("orchestrator_state_badge")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Orquestador 14 Estados · ${orchestratorStatus?.state?.label ?: "Idle"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary
                )
                Text(
                    text = orchestratorStatus?.detail ?: "Router Híbrido (${currentRouting.label}) listo en proceso",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (orchestratorStatus != null && orchestratorStatus.state !in setOf(
                        OrchestratorLifecycleState.IDLE,
                        OrchestratorLifecycleState.COMPLETED,
                        OrchestratorLifecycleState.FAILED,
                        OrchestratorLifecycleState.CANCELLED
                    )
                ) {
                    LinearProgressIndicator(
                        progress = { orchestratorStatus.progressFraction },
                        color = cs.primary,
                        trackColor = cs.background,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AiRoutingMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == currentRouting,
                    onClick = { onSelectRoutingMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("routing_chip_${mode.name}")
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { onQuickPrompt("Envíame los rayos X de Infinity") },
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.7f)),
            modifier = Modifier.testTag("quick_xray_prompt_btn")
        ) {
            Text("Envíame los rayos X de Infinity", style = MaterialTheme.typography.labelMedium, color = cs.primary)
        }
        if (onDeviceModels.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onOpenBootDiagnostics, modifier = Modifier.testTag("empty_boot_diag_btn")) {
                Text("Sin pesos .gguf/.tflite importados · Ver estado e historial de arranque", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrchestratorStatusBannerCard(
    settings: InfinitySettings,
    onDeviceModels: List<OnDeviceModelEntry>,
    orchestratorStatus: TaskStatus?,
    onSelectRoutingMode: (AiRoutingMode) -> Unit,
    onOpenBootDiagnostics: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val loaded = onDeviceModels.firstOrNull { it.isLoadedInRam }
    val currentRouting = AiRoutingMode.entries.firstOrNull { it.name == settings.aiRoutingMode } ?: AiRoutingMode.AUTO
    val stateLabel = orchestratorStatus?.state?.label ?: "Idle"
    val statusText = if (loaded != null) {
        "[$stateLabel] Motor local: ${loaded.fileName} (${loaded.format.runtimeLabel}) · RAM ${loaded.estimatedRamMb} MB · ${currentRouting.label}"
    } else {
        "[$stateLabel] Orquestador (${settings.activeMode.label} · ${currentRouting.label}) · ${orchestratorStatus?.detail ?: "Router híbrido en proceso"}"
    }

    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, (if (loaded != null) InfinityOnlineGreen else InfinityWarningAmber).copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenBootDiagnostics)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            if (orchestratorStatus != null && orchestratorStatus.state !in setOf(
                    OrchestratorLifecycleState.IDLE,
                    OrchestratorLifecycleState.COMPLETED,
                    OrchestratorLifecycleState.FAILED,
                    OrchestratorLifecycleState.CANCELLED
                )
            ) {
                LinearProgressIndicator(
                    progress = { orchestratorStatus.progressFraction },
                    color = cs.primary,
                    trackColor = cs.background,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AiRoutingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == currentRouting,
                        onClick = { onSelectRoutingMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("banner_routing_chip_${mode.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(msg: ChatMessageEntity, onEdit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val mediaUris = remember(msg.attachmentUrisCsv) { msg.attachmentUrisCsv.split("|").filter { it.isNotBlank() } }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        Surface(color = tokens.cardColor, shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp), border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)), modifier = Modifier.widthIn(max = 320.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (mediaUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        items(mediaUris) { uriStr ->
                            AsyncImage(model = Uri.parse(uriStr), contentDescription = "Adjunto multimedia", contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)))
                        }
                    }
                }
                if (msg.attachmentsSummary.isNotBlank()) {
                    Text(msg.attachmentsSummary, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onEdit).padding(horizontal = 6.dp, vertical = 3.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar prompt", tint = cs.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Editar", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantMessageCard(
    msg: ChatMessageEntity,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit,
    onBranch: () -> Unit,
    onSendToTerminal: (String, Boolean) -> Unit,
    onSendToStudio: (String, String) -> Unit,
    onSaveRecipe: (String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(color = cs.surface, shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(msg.modelBadge, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                if (msg.isPlaceholderNotice) {
                    Text("Orquestador local", style = MaterialTheme.typography.labelSmall, color = InfinityWarningAmber)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            MarkdownRichRenderer(
                markdown = msg.text,
                onCopyCode = onCopyCode,
                onRunInTerminal = onSendToTerminal,
                onSendToStudio = onSendToStudio,
                onSaveRecipe = onSaveRecipe
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = tokens.borderColor)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MessageActionChip(if (isSpeaking) Icons.Rounded.Stop else Icons.Outlined.VolumeUp, if (isSpeaking) "Detener" else "Voz", if (isSpeaking) cs.primary else cs.onSurfaceVariant, onToggleSpeak, "msg_tts_${msg.id}")
                MessageActionChip(Icons.Outlined.ContentCopy, "Copiar", cs.onSurfaceVariant, onCopy, "msg_copy_${msg.id}")
                MessageActionChip(Icons.Outlined.Share, "Compartir", cs.onSurfaceVariant, onShare, "msg_share_${msg.id}")
                MessageActionChip(Icons.Outlined.Refresh, "Regenerar", cs.onSurfaceVariant, onRegenerate, "msg_regen_${msg.id}")
                MessageActionChip(Icons.Rounded.AltRoute, "Bifurcar", cs.primary, onBranch, "msg_branch_${msg.id}")
                MessageActionChip(Icons.Rounded.Terminal, "Terminal", cs.primary, {
                    val codeBlock = Regex("```(?:[a-zA-Z]+)?\\n([\\s\\S]*?)```").find(msg.text)?.groupValues?.getOrNull(1)?.trim()
                    val cmdPayload = codeBlock?.takeIf { it.isNotBlank() } ?: msg.text.lines().firstOrNull { it.trim().isNotBlank() }.orEmpty()
                    onSendToTerminal(cmdPayload, false)
                }, "msg_terminal_${msg.id}")
            }
        }
    }
}

@Composable
private fun MessageActionChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit, tag: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 7.dp, vertical = 5.dp).testTag(tag)) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun ChatComposerBar(
    composerText: String,
    stagedAttachments: List<ChatAttachment>,
    isGenerating: Boolean,
    onComposerChange: (String) -> Unit,
    onInjectContext: (ContextInjectionSource) -> Unit,
    onOpenAttachSheet: () -> Unit,
    onMicClick: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSendClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Column(modifier = Modifier.fillMaxWidth().background(cs.background.copy(alpha = 0.94f)).imePadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (stagedAttachments.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                items(stagedAttachments, key = { it.id }) { item ->
                    Surface(color = tokens.cardColor, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f))) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                            if (item.type == AttachmentType.IMAGE || item.type == AttachmentType.VIDEO) {
                                AsyncImage(model = Uri.parse(item.uriString), contentDescription = item.displayName, contentScale = ContentScale.Crop, modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)))
                            } else {
                                Icon(Icons.Outlined.Description, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(item.displayName, style = MaterialTheme.typography.labelMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                            IconButton(onClick = { onRemoveAttachment(item.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar adjunto", tint = cs.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }

        Surface(color = cs.surface, shape = RoundedCornerShape(26.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                IconButton(onClick = onOpenAttachSheet, modifier = Modifier.testTag("composer_attach_button")) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = stringResource(R.string.cd_attach), tint = cs.onSurfaceVariant)
                }
                IconButton(onClick = onMicClick, modifier = Modifier.testTag("composer_mic_button")) {
                    Icon(Icons.Rounded.Mic, contentDescription = stringResource(R.string.cd_mic), tint = cs.onSurfaceVariant)
                }
                Surface(color = cs.background, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        if (composerText.isEmpty()) {
                            Text(stringResource(R.string.input_placeholder), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicTextField(
                            value = composerText,
                            onValueChange = onComposerChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onBackground),
                            cursorBrush = SolidColor(cs.primary),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("composer_text_input")
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = if (isGenerating) cs.error else cs.primary,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable(onClick = if (isGenerating) onCancelClick else onSendClick)
                        .testTag(if (isGenerating) "composer_stop_button" else "composer_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isGenerating) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Detener generación", tint = cs.onError, modifier = Modifier.size(22.dp))
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.cd_send), tint = cs.onPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(stringResource(R.string.input_helper), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun AttachmentSheetOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    Surface(color = tokens.cardColor, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, tokens.borderColor), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            }
        }
    }
}

private fun launchVoiceDictation(context: Context, launcher: androidx.activity.result.ActivityResultLauncher<Intent>, onError: (String) -> Unit) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla para dictar a Infinity…")
    }
    try { launcher.launch(intent) } catch (_: Exception) { onError("Dictado por voz no disponible en este emulador/dispositivo") }
}
