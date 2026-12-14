package com.example.ui.screens.media

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.InfinitySettings
import com.example.data.media.AiMediaStudioEngine
import com.example.data.media.MediaPlaybackController
import com.example.service.InfinityNotificationHelper
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.InfinityWarningAmber
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaRootScreen(
    settings: InfinitySettings = InfinitySettings(),
    onUpdateMediaPrefs: (volumeSkip: Boolean?, showCoverNotif: Boolean?) -> Unit = { _, _ -> },
    onOpenModuleSettings: () -> Unit = {},
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Editor IA (Imágenes & Video)", "Reproductor & Cola", "Audio y Spotify", "Sanitizador EXIF", "Grabadora de Voz")

    val controller = remember { MediaPlaybackController.getInstance(context) }
    val mediaState by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(settings.mediaShowCoverNotification, settings.mediaVolumeSkipEnabled) {
        controller.syncPreferences(
            showCoverNotification = settings.mediaShowCoverNotification,
            volumeSkipEnabled = settings.mediaVolumeSkipEnabled
        )
    }

    val videoViewRef = remember { mutableStateOf<VideoView?>(null) }
    DisposableEffect(controller) {
        controller.attachVideoCallbacks(
            onSeekVideo = { target -> runCatching { videoViewRef.value?.seekTo(target) } },
            onToggleVideoPlay = { play ->
                val vv = videoViewRef.value
                if (vv != null) {
                    runCatching { if (play) vv.start() else vv.pause() }
                }
            }
        )
        onDispose {
            controller.detachVideoCallbacks()
        }
    }

    val activeTrack = mediaState.currentTrack
    LaunchedEffect(activeTrack?.id, mediaState.isPlaying) {
        while (activeTrack?.isVideo == true && mediaState.isPlaying) {
            val vv = videoViewRef.value
            if (vv != null && vv.isPlaying) {
                controller.updateVideoTelemetry(
                    positionMs = vv.currentPosition,
                    durationMs = vv.duration.coerceAtLeast(1),
                    isPlaying = true
                )
            }
            delay(350L)
        }
    }

    var notifPermissionDenied by remember { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notifPermissionDenied = false
            onUpdateMediaPrefs(null, true)
            controller.syncPreferences(true, settings.mediaVolumeSkipEnabled)
            controller.updateMediaNotification()
        } else {
            notifPermissionDenied = true
            onUpdateMediaPrefs(null, false)
        }
    }

    val mediaMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            controller.addTracksFromUris(uris)
        }
    }

    // Audio System & Spotify state
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var systemMusicActive by remember { mutableStateOf(audioManager.isMusicActive) }
    var currentVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var spotifyUrlInput by remember { mutableStateOf("") }
    var platformLaunchMsg by remember { mutableStateOf<String?>(null) }

    // EXIF Sanitizer state
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var exifStatus by remember { mutableStateOf("Selecciona una foto para auditar y eliminar metadatos EXIF/GPS reales.") }
    var exifSanitized by remember { mutableStateOf(false) }
    var sanitizedFile by remember { mutableStateOf<File?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            exifSanitized = false
            sanitizedFile = null
            exifStatus = inspectRealExif(context, uri)
        }
    }

    // Voice Recorder state
    val voiceDir = remember { File(context.filesDir, "voice_notes").apply { mkdirs() } }
    var voiceFiles by remember { mutableStateOf(voiceDir.listFiles()?.sortedByDescending { it.lastModified() }?.toList().orEmpty()) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var micPermissionDenied by remember { mutableStateOf(false) }
    val recorderRef = remember { mutableStateOf<MediaRecorder?>(null) }
    val activeRecordFileRef = remember { mutableStateOf<File?>(null) }
    val notePlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    var playingNotePath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording) {
                delay(1000L)
                recordSeconds += 1
            }
        }
    }

    fun startRealRecording() {
        runCatching {
            val outFile = File(voiceDir, "nota_${System.currentTimeMillis()}.m4a")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorderRef.value = rec
            activeRecordFileRef.value = outFile
            isRecording = true
            micPermissionDenied = false
        }.onFailure {
            isRecording = false
            activeRecordFileRef.value = null
            micPermissionDenied = true
        }
    }

    fun stopRealRecording() {
        runCatching { recorderRef.value?.stop() }
        runCatching { recorderRef.value?.release() }
        recorderRef.value = null
        isRecording = false
        voiceFiles = voiceDir.listFiles()?.sortedByDescending { it.lastModified() }?.toList().orEmpty()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorderRef.value?.stop() }
            runCatching { recorderRef.value?.release() }
            runCatching { notePlayer.value?.stop() }
            runCatching { notePlayer.value?.release() }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            micPermissionDenied = false
            startRealRecording()
        } else {
            micPermissionDenied = true
        }
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Media & Multimedia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            "Editor IA · Cola MP3/MP4 · Spotify · EXIF",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("media_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = cs.primary)
                    }
                },
                actions = {
                    Surface(
                        color = InfinityOnlineGreen.copy(alpha = 0.16f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, InfinityOnlineGreen)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(InfinityOnlineGreen))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                "IA Activa",
                                style = MaterialTheme.typography.labelSmall,
                                color = InfinityOnlineGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onOpenTerminal) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Terminal", tint = cs.primary)
                    }
                    IconButton(
                        onClick = onOpenModuleSettings,
                        modifier = Modifier.testTag("module_settings_btn_media")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes de Media", tint = cs.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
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
                                .testTag("media_tab_$index")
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
                            border = BorderStroke(1.2.dp, cs.primary.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Editor IA de Imagen & Video (Firebase AI Logic)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Edita fotos con gemini-nano-banana-2.1 o analiza videos y genera storyboards cinemáticos con gemini-4-hydrogen.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                var mediaTypeMode by remember { mutableStateOf("Imagen") }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = mediaTypeMode == "Imagen",
                                        onClick = { mediaTypeMode = "Imagen" },
                                        label = { Text("Imagen IA") }
                                    )
                                    FilterChip(
                                        selected = mediaTypeMode == "Video",
                                        onClick = { mediaTypeMode = "Video" },
                                        label = { Text("Video Storyboard") }
                                    )
                                }

                                var aiPrompt by remember { mutableStateOf("Transformar en estilo cyberpunk neón con contraste cinematográfico") }
                                OutlinedTextField(
                                    value = aiPrompt,
                                    onValueChange = { aiPrompt = it },
                                    label = { Text("Instrucción de edición IA") },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_edit_prompt_input")
                                )

                                var aiEditResult by remember { mutableStateOf<String?>(null) }
                                var isAiProcessing by remember { mutableStateOf(false) }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (mediaTypeMode == "Imagen") {
                                        Button(
                                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                            colors = ButtonDefaults.buttonColors(containerColor = tokens.cardColor, contentColor = cs.primary),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (selectedImageUri != null) "Imagen seleccionada ✓" else "Elegir foto")
                                        }
                                    } else {
                                        Button(
                                            onClick = { mediaMultiPicker.launch(arrayOf("video/*")) },
                                            colors = ButtonDefaults.buttonColors(containerColor = tokens.cardColor, contentColor = cs.primary),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Elegir video")
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            isAiProcessing = true
                                            aiEditResult = null
                                            scope.launch {
                                                val res = if (mediaTypeMode == "Imagen") {
                                                    AiMediaStudioEngine.processImageAiEdit(context, selectedImageUri, aiPrompt)
                                                } else {
                                                    val vidUri = mediaState.currentTrack?.uriString?.let { Uri.parse(it) }
                                                    AiMediaStudioEngine.processVideoAiAnalysis(context, vidUri, aiPrompt)
                                                }
                                                isAiProcessing = false
                                                aiEditResult = res.getOrElse { "Error en IA: ${it.localizedMessage}" }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.weight(1f).testTag("ai_edit_run_button")
                                    ) {
                                        if (isAiProcessing) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = cs.onPrimary)
                                        } else {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Ejecutar IA")
                                        }
                                    }
                                }

                                if (selectedImageUri != null && mediaTypeMode == "Imagen") {
                                    AsyncImage(
                                        model = selectedImageUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                }

                                aiEditResult?.let { output ->
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, cs.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Resultado de Edición / Análisis IA:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                            Text(output, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = cs.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, cs.primary.copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Reproductor Multimedia Persistente",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                    Text(
                                        text = "${mediaState.playbackSpeed}x",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = cs.primary
                                    )
                                }

                                Surface(
                                    color = Color.Black,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, tokens.borderColor),
                                    modifier = Modifier.fillMaxWidth().height(200.dp)
                                ) {
                                    if (activeTrack != null && activeTrack.isVideo) {
                                        val parsedUri = remember(activeTrack.uriString) { Uri.parse(activeTrack.uriString) }
                                        AndroidView(
                                            factory = { ctx ->
                                                VideoView(ctx).apply {
                                                    videoViewRef.value = this
                                                    setVideoURI(parsedUri)
                                                    setOnPreparedListener { mp ->
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                            runCatching { mp.playbackParams = PlaybackParams().setSpeed(mediaState.playbackSpeed) }
                                                        }
                                                        controller.updateVideoTelemetry(0, mp.duration.coerceAtLeast(1), true)
                                                        start()
                                                    }
                                                    setOnCompletionListener { controller.onVideoCompleted() }
                                                }
                                            },
                                            update = { vv ->
                                                videoViewRef.value = vv
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxSize().padding(16.dp)
                                        ) {
                                            Surface(
                                                color = cs.surface,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                                                modifier = Modifier.size(110.dp)
                                            ) {
                                                val bmp = mediaState.currentArtwork
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = "Carátula del álbum",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                        Icon(
                                                            imageVector = if (activeTrack != null) Icons.Rounded.Album else Icons.Rounded.MusicNote,
                                                            contentDescription = null,
                                                            tint = cs.primary,
                                                            modifier = Modifier.size(48.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = activeTrack?.title ?: "Sin pistas en cola",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = activeTrack?.artist ?: "Agrega MP3, M4A, WAV o MP4 locales",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.LightGray,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = mediaState.statusMessage,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.primary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                val durationSafe = mediaState.durationMs.coerceAtLeast(1)
                                val progress = (mediaState.positionMs.toFloat() / durationSafe.toFloat()).coerceIn(0f, 1f)
                                Column {
                                    Slider(
                                        value = progress,
                                        onValueChange = { frac ->
                                            controller.seekTo((frac * durationSafe).toInt())
                                        },
                                        enabled = activeTrack != null && mediaState.durationMs > 0,
                                        colors = SliderDefaults.colors(thumbColor = cs.primary, activeTrackColor = cs.primary)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(formatMediaTime(mediaState.positionMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                                        Text(formatMediaTime(mediaState.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = cs.onSurfaceVariant)
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(
                                        onClick = controller::skipPrevious,
                                        enabled = mediaState.playlist.isNotEmpty(),
                                        modifier = Modifier.testTag("media_prev_button")
                                    ) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = cs.primary, modifier = Modifier.size(30.dp))
                                    }
                                    IconButton(
                                        onClick = { controller.seekTo((mediaState.positionMs - 10_000).coerceAtLeast(0)) },
                                        enabled = activeTrack != null
                                    ) {
                                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = cs.primary, modifier = Modifier.size(26.dp))
                                    }
                                    IconButton(
                                        onClick = controller::togglePlayPause,
                                        enabled = activeTrack != null,
                                        modifier = Modifier.testTag("media_play_pause_button")
                                    ) {
                                        Icon(
                                            imageVector = if (mediaState.isPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                                            contentDescription = "Reproducir o pausar",
                                            tint = cs.primary,
                                            modifier = Modifier.size(48.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { controller.seekTo((mediaState.positionMs + 10_000).coerceAtMost(durationSafe)) },
                                        enabled = activeTrack != null
                                    ) {
                                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = cs.primary, modifier = Modifier.size(26.dp))
                                    }
                                    IconButton(
                                        onClick = controller::skipNext,
                                        enabled = mediaState.playlist.isNotEmpty(),
                                        modifier = Modifier.testTag("media_next_button")
                                    ) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = cs.primary, modifier = Modifier.size(30.dp))
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { mediaMultiPicker.launch(arrayOf("audio/*", "video/*")) },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.testTag("media_open_file_button")
                                    ) {
                                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Agregar Pistas")
                                    }
                                    FilterChip(
                                        selected = mediaState.shuffleEnabled,
                                        onClick = controller::toggleShuffle,
                                        label = { Text("Aleatorio") },
                                        leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("media_shuffle_button")
                                    )
                                    FilterChip(
                                        selected = mediaState.repeatMode.name != "OFF",
                                        onClick = controller::cycleRepeatMode,
                                        label = { Text(mediaState.repeatMode.label) },
                                        leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        modifier = Modifier.testTag("media_repeat_button")
                                    )
                                    OutlinedButton(
                                        onClick = controller::cyclePlaybackSpeed,
                                        border = BorderStroke(1.dp, cs.primary)
                                    ) {
                                        Text("Velocidad ${mediaState.playbackSpeed}x", color = cs.primary)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Notificación con Carátula y Botones Físicos",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Notificación MediaStyle con carátula", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        Text("Muestra portada y controles Anterior / Pausa / Siguiente en Android", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = settings.mediaShowCoverNotification,
                                        onCheckedChange = { enable ->
                                            if (enable && !InfinityNotificationHelper.hasNotificationPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                onUpdateMediaPrefs(null, enable)
                                                controller.syncPreferences(enable, settings.mediaVolumeSkipEnabled)
                                                controller.updateMediaNotification()
                                            }
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                                        modifier = Modifier.testTag("media_notif_cover_switch")
                                    )
                                }

                                if (notifPermissionDenied) {
                                    Surface(color = cs.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Text("Permiso de notificaciones denegado.", style = MaterialTheme.typography.labelSmall, color = cs.onErrorContainer, modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                                                }
                                            }) { Text("Ajustes") }
                                        }
                                    }
                                }

                                HorizontalDivider(color = tokens.borderColor)

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Cambiar canción con botones de volumen", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        Text("Volumen + = Siguiente pista · Volumen − = Pista anterior (con app activa)", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = settings.mediaVolumeSkipEnabled,
                                        onCheckedChange = { enable ->
                                            onUpdateMediaPrefs(enable, null)
                                            controller.syncPreferences(settings.mediaShowCoverNotification, enable)
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = cs.primary),
                                        modifier = Modifier.testTag("media_volume_skip_switch")
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, tokens.borderColor)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Cola Persistente (${mediaState.playlist.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                    if (mediaState.playlist.isNotEmpty()) {
                                        TextButton(
                                            onClick = controller::clearPlaylist,
                                            modifier = Modifier.testTag("media_clear_queue_button")
                                        ) {
                                            Text("Vaciar cola", color = cs.error)
                                        }
                                    }
                                }

                                if (mediaState.playlist.isEmpty()) {
                                    Text(
                                        "La lista de reproducción está vacía. Toca 'Agregar Pistas' para seleccionar canciones o videos MP4 locales.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                } else {
                                    mediaState.playlist.forEachIndexed { idx, track ->
                                        val isCurrent = idx == mediaState.currentIndex
                                        Surface(
                                            color = if (isCurrent) cs.primary.copy(alpha = 0.14f) else cs.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, if (isCurrent) cs.primary else tokens.borderColor),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { controller.playTrackAtIndex(idx) }
                                                .testTag("media_queue_item_$idx")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Icon(
                                                        imageVector = if (track.isVideo) Icons.Rounded.Movie else Icons.Rounded.AudioFile,
                                                        contentDescription = null,
                                                        tint = if (isCurrent) cs.primary else cs.onSurfaceVariant
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = track.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isCurrent) cs.primary else cs.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${if (track.isVideo) "VIDEO" else "AUDIO"} · ${track.artist}" +
                                                                if (track.durationMs > 0) " · ${formatMediaTime(track.durationMs)}" else "",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { controller.removeTrack(track.id) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar de cola", tint = cs.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF1DB954).copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFF1DB954), modifier = Modifier.size(24.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Control de Audio del Sistema", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                    }
                                    IconButton(onClick = {
                                        systemMusicActive = audioManager.isMusicActive
                                        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar estado", tint = cs.primary)
                                    }
                                }

                                Text(
                                    text = if (systemMusicActive) "Canal STREAM_MUSIC activo en este dispositivo." else "Sin reproducción multimedia externa activa en STREAM_MUSIC.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )

                                Text("Volumen Multimedia: $currentVolume / $maxVolume", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                                Slider(
                                    value = currentVolume.toFloat(),
                                    onValueChange = {
                                        val next = it.toInt().coerceIn(0, maxVolume)
                                        currentVolume = next
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    },
                                    valueRange = 0f..maxVolume.toFloat(),
                                    steps = (maxVolume - 1).coerceAtLeast(0)
                                )

                                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = {
                                        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
                                        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
                                    }) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior")
                                    }
                                    Button(
                                        onClick = {
                                            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                                            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                                            systemMusicActive = audioManager.isMusicActive
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954), contentColor = Color.White)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play/Pausa externo")
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Play / Pausa")
                                    }
                                    OutlinedButton(onClick = {
                                        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_NEXT))
                                        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_NEXT))
                                    }) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF1DB954).copy(alpha = 0.55f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Spotify & Plataformas Multimedia",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1DB954)
                                )
                                Text(
                                    "Consulta metadatos y carátula mediante Spotify oEmbed (Online sin claves) o abre plataformas multimedia instaladas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = spotifyUrlInput,
                                    onValueChange = { spotifyUrlInput = it },
                                    label = { Text("Enlace Spotify (https://open.spotify.com/track/... o spotify:track:...)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("media_spotify_url_input")
                                )

                                Button(
                                    onClick = {
                                        scope.launch {
                                            controller.fetchSpotifyOEmbedPreview(spotifyUrlInput, settings.isOfflineMode)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954), contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().testTag("media_spotify_preview_btn")
                                ) {
                                    Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Consultar Vista Previa Spotify", fontWeight = FontWeight.Bold)
                                }

                                if (mediaState.spotifyStatus.isNotBlank()) {
                                    Text(
                                        text = mediaState.spotifyStatus,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (settings.isOfflineMode) InfinityWarningAmber else cs.primary
                                    )
                                }

                                mediaState.spotifyPreview?.let { sp ->
                                    Surface(
                                        color = cs.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFF1DB954).copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            if (sp.thumbnailUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = sp.thumbnailUrl,
                                                    contentDescription = "Portada Spotify",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(sp.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${sp.authorName} · ${sp.providerName}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                            }
                                            OutlinedButton(onClick = {
                                                MediaPlaybackController.launchMediaPlatform(context, "com.spotify.music", sp.sourceUrl)
                                            }) {
                                                Text("Abrir")
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = tokens.borderColor)
                                Text("Lanzadores de Plataformas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val platforms = listOf(
                                        Triple("Spotify", "com.spotify.music", "https://open.spotify.com"),
                                        Triple("YouTube Music", "com.google.android.apps.youtube.music", "https://music.youtube.com"),
                                        Triple("VLC Player", "org.videolan.vlc", "https://www.videolan.org/vlc/"),
                                        Triple("SoundCloud", "com.soundcloud.android", "https://soundcloud.com")
                                    )
                                    platforms.forEach { (label, pkg, webUrl) ->
                                        OutlinedButton(
                                            onClick = {
                                                val ok = MediaPlaybackController.launchMediaPlatform(context, pkg, webUrl)
                                                platformLaunchMsg = if (ok) "Abriendo $label..." else "No se encontró navegador ni app para $label"
                                            },
                                            border = BorderStroke(1.dp, tokens.borderColor)
                                        ) {
                                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = cs.primary)
                                            Spacer(Modifier.width(4.dp))
                                            Text(label, color = cs.onSurface)
                                        }
                                    }
                                }
                                platformLaunchMsg?.let { msg ->
                                    Text(msg, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                Text(
                                    "Nota de plataforma: El streaming DRM completo dentro de terceros requiere app oficial o token OAuth configurado por el usuario en el panel de Secretos.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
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
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Sanitizador & Limpieza de Metadatos EXIF", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Lee encabezados EXIF reales con ExifInterface y re-codifica una copia JPEG limpia sin metadatos ni GPS en filesDir/media_sanitized/.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Elegir Imagen")
                                    }
                                    if (selectedImageUri != null && !exifSanitized) {
                                        Button(
                                            onClick = {
                                                val result = sanitizeImageToCleanFile(context, selectedImageUri!!)
                                                result.onSuccess { cleanFile ->
                                                    sanitizedFile = cleanFile
                                                    exifSanitized = true
                                                    exifStatus = "[✓] EXIF y GPS eliminados.\nArchivo limpio: media_sanitized/${cleanFile.name} (${cleanFile.length() / 1024} KB)"
                                                }.onFailure { err ->
                                                    exifStatus = "Error sanitizando imagen: ${err.localizedMessage}"
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = InfinityOnlineGreen, contentColor = Color.White),
                                            modifier = Modifier.weight(1f).testTag("media_sanitize_exif_button")
                                        ) {
                                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Sanitizar EXIF")
                                        }
                                    }
                                }

                                if (selectedImageUri != null) {
                                    AsyncImage(
                                        model = selectedImageUri,
                                        contentDescription = "Imagen seleccionada",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                }

                                Surface(
                                    color = cs.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, tokens.borderColor),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = exifStatus,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = if (exifSanitized) InfinityOnlineGreen else cs.onSurface,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }

                                sanitizedFile?.let { file ->
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/jpeg"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(share, "Compartir imagen limpia"))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Compartir imagen sanitizada", color = cs.primary)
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
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Grabadora de Voz AAC en Proceso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
                                Text("Graba audio real (.m4a) en filesDir/voice_notes/ solicitando permiso RECORD_AUDIO bajo demanda.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

                                if (micPermissionDenied) {
                                    Surface(color = cs.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Permiso de micrófono requerido para grabar audio.", style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer)
                                            OutlinedButton(onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                                                }
                                            }) { Text("Abrir Ajustes de la App") }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (isRecording) {
                                                stopRealRecording()
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                if (granted) startRealRecording() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) cs.error else cs.primary),
                                        shape = CircleShape,
                                        modifier = Modifier.size(68.dp).testTag("media_record_button")
                                    ) {
                                        Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = "Grabar o detener", tint = if (isRecording) cs.onError else cs.onPrimary, modifier = Modifier.size(32.dp))
                                    }
                                }

                                if (isRecording) {
                                    Text(
                                        text = "Grabando AAC · ${"%02d:%02d".format(recordSeconds / 60, recordSeconds % 60)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.error,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                HorizontalDivider(color = tokens.borderColor)
                                Text("Grabaciones en filesDir/voice_notes (${voiceFiles.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)

                                if (voiceFiles.isEmpty()) {
                                    Text("No hay notas de voz grabadas todavía.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                } else {
                                    voiceFiles.forEach { file ->
                                        val isPlayingThis = playingNotePath == file.absolutePath
                                        Surface(
                                            color = cs.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, if (isPlayingThis) cs.primary else tokens.borderColor),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = cs.primary)
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(file.name, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${file.length() / 1024} KB", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                                    }
                                                }
                                                IconButton(onClick = {
                                                    runCatching { notePlayer.value?.stop() }
                                                    runCatching { notePlayer.value?.release() }
                                                    notePlayer.value = null
                                                    if (isPlayingThis) {
                                                        playingNotePath = null
                                                    } else {
                                                        runCatching {
                                                            val mp = MediaPlayer().apply {
                                                                setDataSource(file.absolutePath)
                                                                prepare()
                                                                setOnCompletionListener { playingNotePath = null }
                                                                start()
                                                            }
                                                            notePlayer.value = mp
                                                            playingNotePath = file.absolutePath
                                                        }
                                                    }
                                                }) {
                                                    Icon(if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = "Reproducir nota", tint = cs.primary)
                                                }
                                                IconButton(onClick = {
                                                    if (isPlayingThis) {
                                                        runCatching { notePlayer.value?.stop() }
                                                        playingNotePath = null
                                                    }
                                                    file.delete()
                                                    voiceFiles = voiceDir.listFiles()?.sortedByDescending { it.lastModified() }?.toList().orEmpty()
                                                }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar nota", tint = cs.error)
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
    }
}

private fun formatMediaTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}

private fun inspectRealExif(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val tags = listOf(
                "Fabricante" to exif.getAttribute(ExifInterface.TAG_MAKE),
                "Modelo" to exif.getAttribute(ExifInterface.TAG_MODEL),
                "Fecha" to exif.getAttribute(ExifInterface.TAG_DATETIME),
                "GPS Lat" to exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE),
                "GPS Lon" to exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE),
                "Ancho" to exif.getAttribute(ExifInterface.TAG_IMAGE_WIDTH),
                "Alto" to exif.getAttribute(ExifInterface.TAG_IMAGE_LENGTH)
            ).filter { !it.second.isNullOrBlank() }

            if (tags.isEmpty()) {
                "Imagen cargada. No se detectaron etiquetas EXIF/GPS sensibles."
            } else {
                "Metadatos EXIF reales detectados:\n" + tags.joinToString("\n") { "• ${it.first}: ${it.second}" }
            }
        } ?: "No se pudo leer flujo de imagen."
    }.getOrElse { "Error leyendo EXIF: ${it.localizedMessage}" }
}

private fun sanitizeImageToCleanFile(context: Context, uri: Uri): Result<File> = runCatching {
    val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
    } ?: error("No se pudo decodificar la imagen seleccionada")

    val outDir = File(context.filesDir, "media_sanitized").apply { mkdirs() }
    val outFile = File(outDir, "clean_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos)
    }
    bmp.recycle()
    outFile
}
