package com.example.data.media

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.service.InfinityNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class MediaTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val uriString: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Int = 0,
    val artworkPath: String? = null
)

enum class MediaRepeatMode(val label: String) {
    OFF("Sin repetir"),
    ALL("Repetir lista"),
    ONE("Repetir pista")
}

data class SpotifyOEmbedPreview(
    val title: String,
    val authorName: String,
    val thumbnailUrl: String,
    val providerName: String,
    val sourceUrl: String
)

data class MediaControllerState(
    val playlist: List<MediaTrackItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: MediaRepeatMode = MediaRepeatMode.ALL,
    val currentArtwork: Bitmap? = null,
    val showCoverNotification: Boolean = true,
    val volumeSkipEnabled: Boolean = false,
    val statusMessage: String = "Selecciona archivos MP3, M4A, WAV o MP4 para reproducir en cola local.",
    val spotifyPreview: SpotifyOEmbedPreview? = null,
    val spotifyStatus: String = ""
) {
    val currentTrack: MediaTrackItem?
        get() = playlist.getOrNull(currentIndex)
}

class MediaPlaybackController private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val playlistFile = File(appContext.filesDir, "media_playlist.json")
    private val coversDir = File(appContext.filesDir, "media_covers").apply { mkdirs() }

    private val _state = MutableStateFlow(MediaControllerState())
    val state: StateFlow<MediaControllerState> = _state.asStateFlow()

    private var audioPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var videoSeekCallback: ((Int) -> Unit)? = null
    private var videoToggleCallback: ((Boolean) -> Unit)? = null

    private val mediaSession: MediaSession? = runCatching {
        MediaSession(appContext, "InfinityMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!_state.value.isPlaying) togglePlayPause()
                }

                override fun onPause() {
                    if (_state.value.isPlaying) togglePlayPause()
                }

                override fun onSkipToNext() {
                    skipNext()
                }

                override fun onSkipToPrevious() {
                    skipPrevious()
                }

                override fun onStop() {
                    stopPlayback()
                }

                override fun onSeekTo(pos: Long) {
                    seekTo(pos.toInt())
                }
            })
        }
    }.getOrNull()

    private val mediaActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_MEDIA_PREV -> skipPrevious()
                ACTION_MEDIA_PLAY_PAUSE -> togglePlayPause()
                ACTION_MEDIA_NEXT -> skipNext()
            }
        }
    }

    init {
        ensureMediaChannel()
        registerMediaActionReceiver()
        loadPersistedPlaylist()
    }

    private fun registerMediaActionReceiver() {
        val filter = IntentFilter().apply {
            addAction(ACTION_MEDIA_PREV)
            addAction(ACTION_MEDIA_PLAY_PAUSE)
            addAction(ACTION_MEDIA_NEXT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                mediaActionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    fun syncPreferences(showCoverNotification: Boolean, volumeSkipEnabled: Boolean) {
        val prevShow = _state.value.showCoverNotification
        _state.update {
            it.copy(
                showCoverNotification = showCoverNotification,
                volumeSkipEnabled = volumeSkipEnabled
            )
        }
        if (prevShow != showCoverNotification) {
            updateMediaNotification()
        }
    }

    fun attachVideoCallbacks(
        onSeekVideo: (Int) -> Unit,
        onToggleVideoPlay: (Boolean) -> Unit
    ) {
        videoSeekCallback = onSeekVideo
        videoToggleCallback = onToggleVideoPlay
    }

    fun detachVideoCallbacks() {
        videoSeekCallback = null
        videoToggleCallback = null
    }

    fun updateVideoTelemetry(positionMs: Int, durationMs: Int, isPlaying: Boolean) {
        _state.update {
            it.copy(
                positionMs = positionMs.coerceAtLeast(0),
                durationMs = durationMs.coerceAtLeast(1),
                isPlaying = isPlaying
            )
        }
        updateMediaSessionState()
    }

    fun onVideoCompleted() {
        handleTrackCompletion()
    }

    fun addTracksFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.map { uri -> extractTrackMetadata(uri) }
            }
            val currentList = _state.value.playlist
            val wasEmpty = currentList.isEmpty() || _state.value.currentIndex !in currentList.indices
            val merged = currentList + imported
            val nextIdx = if (wasEmpty) currentList.size else _state.value.currentIndex
            _state.update {
                it.copy(
                    playlist = merged,
                    currentIndex = nextIdx,
                    statusMessage = "Agregadas ${imported.size} pista(s) a la cola persistente."
                )
            }
            persistPlaylist()
            if (wasEmpty && nextIdx in merged.indices) {
                playTrackAtIndex(nextIdx)
            } else {
                refreshArtworkForCurrentTrack()
                updateMediaNotification()
            }
        }
    }

    fun addTrack(track: MediaTrackItem, autoPlay: Boolean = false) {
        val currentList = _state.value.playlist
        val newList = currentList + track
        val targetIndex = if (autoPlay || _state.value.currentIndex !in newList.indices) newList.lastIndex else _state.value.currentIndex
        _state.update {
            it.copy(
                playlist = newList,
                currentIndex = targetIndex,
                statusMessage = "Pista añadida: ${track.title}"
            )
        }
        persistPlaylist()
        refreshArtworkForCurrentTrack()
        if (autoPlay) {
            playTrackAtIndex(targetIndex)
        } else {
            updateMediaNotification()
        }
    }

    fun playTrackAtIndex(index: Int) {
        val list = _state.value.playlist
        val track = list.getOrNull(index) ?: return
        releaseAudioPlayerOnly()

        _state.update {
            it.copy(
                currentIndex = index,
                positionMs = 0,
                durationMs = track.durationMs.coerceAtLeast(1),
                statusMessage = if (track.isVideo) "Reproduciendo video: ${track.title}" else "Reproduciendo audio: ${track.title}"
            )
        }
        persistPlaylist()
        refreshArtworkForCurrentTrack()

        if (track.isVideo) {
            _state.update { it.copy(isPlaying = true) }
            updateMediaSessionState()
            updateMediaNotification()
            return
        }

        val uri = runCatching { Uri.parse(track.uriString) }.getOrNull() ?: return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(appContext, uri)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = PlaybackParams().setSpeed(_state.value.playbackSpeed)
                }
                setOnCompletionListener { handleTrackCompletion() }
                start()
            }
            audioPlayer = mp
            _state.update {
                it.copy(
                    isPlaying = true,
                    durationMs = mp.duration.coerceAtLeast(1),
                    positionMs = 0,
                    statusMessage = "Reproduciendo ${track.title} · ${track.artist}"
                )
            }
            startProgressTicker()
            updateMediaSessionState()
            updateMediaNotification()
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isPlaying = false,
                    statusMessage = "Error reproduciendo ${track.title}: ${err.localizedMessage ?: "archivo no accesible"}"
                )
            }
            updateMediaSessionState()
            updateMediaNotification()
        }
    }

    fun togglePlayPause() {
        val current = _state.value.currentTrack ?: return
        if (current.isVideo) {
            val next = !_state.value.isPlaying
            _state.update { it.copy(isPlaying = next) }
            videoToggleCallback?.invoke(next)
            updateMediaSessionState()
            updateMediaNotification()
            return
        }
        val mp = audioPlayer
        if (mp == null) {
            playTrackAtIndex(_state.value.currentIndex)
            return
        }
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                stopProgressTicker()
                _state.update { it.copy(isPlaying = false, statusMessage = "En pausa: ${current.title}") }
            } else {
                mp.start()
                startProgressTicker()
                _state.update { it.copy(isPlaying = true, statusMessage = "Reproduciendo ${current.title}") }
            }
        }
        updateMediaSessionState()
        updateMediaNotification()
    }

    fun stopPlayback() {
        releaseAudioPlayerOnly()
        videoToggleCallback?.invoke(false)
        _state.update { it.copy(isPlaying = false, positionMs = 0) }
        updateMediaSessionState()
        updateMediaNotification()
    }

    fun seekTo(targetMs: Int) {
        val clamped = targetMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(1))
        val current = _state.value.currentTrack ?: return
        _state.update { it.copy(positionMs = clamped) }
        if (current.isVideo) {
            videoSeekCallback?.invoke(clamped)
        } else {
            runCatching { audioPlayer?.seekTo(clamped) }
        }
        updateMediaSessionState()
    }

    fun skipNext() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        val nextIndex = if (_state.value.shuffleEnabled && list.size > 1) {
            val candidates = list.indices.filter { it != _state.value.currentIndex }
            candidates.random()
        } else {
            val candidate = _state.value.currentIndex + 1
            if (candidate >= list.size) {
                if (_state.value.repeatMode == MediaRepeatMode.OFF) return else 0
            } else {
                candidate
            }
        }
        playTrackAtIndex(nextIndex)
    }

    fun skipPrevious() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        if (_state.value.positionMs > 4000 && audioPlayer != null) {
            seekTo(0)
            return
        }
        val prevIndex = if (_state.value.currentIndex <= 0) list.lastIndex else _state.value.currentIndex - 1
        playTrackAtIndex(prevIndex)
    }

    fun cyclePlaybackSpeed() {
        val next = when (_state.value.playbackSpeed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _state.update { it.copy(playbackSpeed = next) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && _state.value.currentTrack?.isVideo == false) {
            runCatching {
                audioPlayer?.let { it.playbackParams = PlaybackParams().setSpeed(next) }
            }
        }
        updateMediaSessionState()
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
        persistPlaylist()
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            MediaRepeatMode.OFF -> MediaRepeatMode.ALL
            MediaRepeatMode.ALL -> MediaRepeatMode.ONE
            MediaRepeatMode.ONE -> MediaRepeatMode.OFF
        }
        _state.update { it.copy(repeatMode = next) }
        persistPlaylist()
    }

    fun removeTrack(trackId: String) {
        val oldList = _state.value.playlist
        val removedIdx = oldList.indexOfFirst { it.id == trackId }
        if (removedIdx < 0) return

        val updatedList = oldList.filterNot { it.id == trackId }
        val wasCurrent = removedIdx == _state.value.currentIndex
        if (wasCurrent) releaseAudioPlayerOnly()

        val newIdx = when {
            updatedList.isEmpty() -> -1
            removedIdx < _state.value.currentIndex -> _state.value.currentIndex - 1
            wasCurrent -> removedIdx.coerceAtMost(updatedList.lastIndex)
            else -> _state.value.currentIndex
        }

        _state.update {
            it.copy(
                playlist = updatedList,
                currentIndex = newIdx,
                isPlaying = if (wasCurrent) false else it.isPlaying,
                positionMs = if (wasCurrent) 0 else it.positionMs
            )
        }
        persistPlaylist()
        refreshArtworkForCurrentTrack()
        if (updatedList.isEmpty()) {
            cancelMediaNotification()
        } else {
            updateMediaNotification()
        }
    }

    fun clearPlaylist() {
        releaseAudioPlayerOnly()
        _state.update {
            it.copy(
                playlist = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0,
                durationMs = 0,
                currentArtwork = null,
                statusMessage = "Lista de reproducción limpiada."
            )
        }
        persistPlaylist()
        cancelMediaNotification()
    }

    fun onHardwareVolumeKey(keyCode: Int, isEnabled: Boolean): Boolean {
        if (!isEnabled || _state.value.currentTrack == null) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                skipNext()
                true
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                skipPrevious()
                true
            }
            else -> false
        }
    }

    suspend fun fetchSpotifyOEmbedPreview(rawUrl: String, isOffline: Boolean) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            _state.update { it.copy(spotifyStatus = "Ingresa un enlace de canción, álbum o playlist de Spotify.") }
            return
        }
        if (isOffline) {
            _state.update {
                it.copy(spotifyStatus = "Modo Offline activo: cambia a Online para obtener metadatos públicos de Spotify.")
            }
            return
        }
        val normalizedUrl = normalizeSpotifyUrl(trimmed)
        if (normalizedUrl == null) {
            _state.update {
                it.copy(spotifyStatus = "URL no reconocida como enlace válido de Spotify (open.spotify.com o spotify:track:).")
            }
            return
        }

        _state.update { it.copy(spotifyStatus = "Consultando metadatos Spotify oEmbed...") }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(normalizedUrl, "UTF-8")
                val conn = (URL("https://open.spotify.com/oembed?url=$encoded").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code al consultar Spotify oEmbed")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                SpotifyOEmbedPreview(
                    title = json.optString("title", "Contenido Spotify"),
                    authorName = json.optString("author_name", "Spotify"),
                    thumbnailUrl = json.optString("thumbnail_url", ""),
                    providerName = json.optString("provider_name", "Spotify"),
                    sourceUrl = normalizedUrl
                )
            }
        }
        result.onSuccess { preview ->
            _state.update {
                it.copy(
                    spotifyPreview = preview,
                    spotifyStatus = "Vista previa cargada desde ${preview.providerName}."
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(spotifyStatus = "No se pudo consultar Spotify oEmbed: ${err.localizedMessage ?: "error de red"}")
            }
        }
    }

    private fun normalizeSpotifyUrl(raw: String): String? {
        if (raw.startsWith("spotify:", ignoreCase = true)) {
            val parts = raw.split(":")
            if (parts.size >= 3) {
                return "https://open.spotify.com/${parts[1]}/${parts[2]}"
            }
        }
        if (raw.contains("spotify.com/", ignoreCase = true) || raw.contains("spotify.link/", ignoreCase = true)) {
            return if (raw.startsWith("http", ignoreCase = true)) raw else "https://$raw"
        }
        return null
    }

    private fun handleTrackCompletion() {
        val list = _state.value.playlist
        when (_state.value.repeatMode) {
            MediaRepeatMode.ONE -> playTrackAtIndex(_state.value.currentIndex)
            MediaRepeatMode.ALL -> if (list.isNotEmpty()) skipNext() else stopPlayback()
            MediaRepeatMode.OFF -> {
                if (_state.value.currentIndex + 1 < list.size) {
                    skipNext()
                } else {
                    stopPlayback()
                }
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = audioPlayer
                if (mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
                    _state.update {
                        it.copy(
                            positionMs = mp.currentPosition.coerceAtLeast(0),
                            durationMs = mp.duration.coerceAtLeast(1)
                        )
                    }
                }
                delay(350L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releaseAudioPlayerOnly() {
        stopProgressTicker()
        runCatching { audioPlayer?.stop() }
        runCatching { audioPlayer?.release() }
        audioPlayer = null
    }

    private fun extractTrackMetadata(uri: Uri): MediaTrackItem {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val mime = runCatching { appContext.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
        val displayName = resolveDisplayName(uri)
        val isVideo = mime.startsWith("video/") ||
            displayName.endsWith(".mp4", true) ||
            displayName.endsWith(".mkv", true) ||
            displayName.endsWith(".webm", true)

        val id = UUID.randomUUID().toString().take(12)
        var metaTitle: String? = null
        var metaArtist: String? = null
        var duration = 0
        var artPath: String? = null

        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(appContext, uri)
            metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull() ?: 0
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                val coverFile = File(coversDir, "$id.jpg")
                FileOutputStream(coverFile).use { it.write(embedded) }
                artPath = coverFile.absolutePath
            }
        }
        runCatching { retriever.release() }

        return MediaTrackItem(
            id = id,
            title = metaTitle ?: displayName.substringBeforeLast(".").ifBlank { displayName },
            artist = metaArtist ?: if (isVideo) "Video local" else "Audio local",
            uriString = uri.toString(),
            mimeType = mime.ifBlank { if (isVideo) "video/*" else "audio/*" },
            isVideo = isVideo,
            durationMs = duration,
            artworkPath = artPath
        )
    }

    private fun resolveDisplayName(uri: Uri): String {
        runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast("/") ?: "Pista_Multimedia"
    }

    private fun refreshArtworkForCurrentTrack() {
        val artPath = _state.value.currentTrack?.artworkPath
        val bmp = if (!artPath.isNullOrBlank() && File(artPath).exists()) {
            runCatching { BitmapFactory.decodeFile(artPath) }.getOrNull()
        } else {
            null
        }
        _state.update { it.copy(currentArtwork = bmp) }
        updateMediaSessionMetadata()
    }

    private fun updateMediaSessionMetadata() {
        val track = _state.value.currentTrack
        val session = mediaSession ?: return
        if (track == null) {
            session.isActive = false
            return
        }
        val builder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, _state.value.durationMs.toLong().coerceAtLeast(0L))
        _state.value.currentArtwork?.let { bmp ->
            builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
        }
        session.setMetadata(builder.build())
        session.isActive = true
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        val st = _state.value
        val stateCode = if (st.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val pbState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_STOP or
                    PlaybackState.ACTION_SEEK_TO
            )
            .setState(stateCode, st.positionMs.toLong(), if (st.isPlaying) st.playbackSpeed else 0f)
            .build()
        session.setPlaybackState(pbState)
    }

    private fun ensureMediaChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_MEDIA_PLAYBACK,
                "Reproductor Multimedia Infinity",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles multimedia con carátula y salto de pistas"
                setShowBadge(false)
            }
            manager.createNotificationChannel(ch)
        }
    }

    @SuppressLint("MissingPermission")
    fun updateMediaNotification() {
        val st = _state.value
        val track = st.currentTrack
        if (!st.showCoverNotification || track == null || !InfinityNotificationHelper.hasNotificationPermission(appContext)) {
            if (!st.showCoverNotification || track == null) {
                cancelMediaNotification()
            }
            return
        }

        ensureMediaChannel()
        updateMediaSessionMetadata()
        updateMediaSessionState()

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            appContext,
            7700,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = PendingIntent.getBroadcast(
            appContext,
            7701,
            Intent(ACTION_MEDIA_PREV).setPackage(appContext.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPausePending = PendingIntent.getBroadcast(
            appContext,
            7702,
            Intent(ACTION_MEDIA_PLAY_PAUSE).setPackage(appContext.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextPending = PendingIntent.getBroadcast(
            appContext,
            7703,
            Intent(ACTION_MEDIA_NEXT).setPackage(appContext.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(appContext, CHANNEL_MEDIA_PLAYBACK)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(appContext)
        }

        val largeIcon = st.currentArtwork ?: runCatching {
            BitmapFactory.decodeResource(appContext.resources, R.mipmap.ic_launcher)
        }.getOrNull()

        builder.setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(track.title)
            .setContentText("${track.artist} · Pista ${st.currentIndex + 1}/${st.playlist.size}")
            .setContentIntent(contentPending)
            .setOngoing(st.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    "Anterior",
                    prevPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (st.isPlaying) "Pausar" else "Reproducir",
                    playPausePending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_next,
                    "Siguiente",
                    nextPending
                ).build()
            )

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        val mediaStyle = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }
        builder.style = mediaStyle

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_MEDIA_ID, builder.build())
        }
    }

    fun cancelMediaNotification() {
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(NOTIFICATION_MEDIA_ID)
        }
        mediaSession?.isActive = false
    }

    private fun persistPlaylist() {
        runCatching {
            val st = _state.value
            val arr = JSONArray()
            st.playlist.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("uriString", t.uriString)
                        put("mimeType", t.mimeType)
                        put("isVideo", t.isVideo)
                        put("durationMs", t.durationMs)
                        put("artworkPath", t.artworkPath ?: "")
                    }
                )
            }
            val root = JSONObject().apply {
                put("currentIndex", st.currentIndex)
                put("shuffleEnabled", st.shuffleEnabled)
                put("repeatMode", st.repeatMode.name)
                put("tracks", arr)
            }
            playlistFile.writeText(root.toString(2))
        }
    }

    private fun loadPersistedPlaylist() {
        if (!playlistFile.exists()) return
        runCatching {
            val root = JSONObject(playlistFile.readText())
            val arr = root.optJSONArray("tracks") ?: JSONArray()
            val tracks = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val art = o.optString("artworkPath", "").takeIf { it.isNotBlank() }
                    add(
                        MediaTrackItem(
                            id = o.optString("id", UUID.randomUUID().toString().take(8)),
                            title = o.optString("title", "Pista"),
                            artist = o.optString("artist", "Local"),
                            uriString = o.optString("uriString", ""),
                            mimeType = o.optString("mimeType", "audio/*"),
                            isVideo = o.optBoolean("isVideo", false),
                            durationMs = o.optInt("durationMs", 0),
                            artworkPath = art
                        )
                    )
                }
            }
            val idx = root.optInt("currentIndex", -1).let {
                if (it in tracks.indices) it else if (tracks.isNotEmpty()) 0 else -1
            }
            val shuffle = root.optBoolean("shuffleEnabled", false)
            val repeat = runCatching {
                MediaRepeatMode.valueOf(root.optString("repeatMode", MediaRepeatMode.ALL.name))
            }.getOrDefault(MediaRepeatMode.ALL)

            _state.update {
                it.copy(
                    playlist = tracks,
                    currentIndex = idx,
                    shuffleEnabled = shuffle,
                    repeatMode = repeat,
                    durationMs = tracks.getOrNull(idx)?.durationMs ?: 0
                )
            }
            refreshArtworkForCurrentTrack()
        }
    }

    companion object {
        const val CHANNEL_MEDIA_PLAYBACK = "infinity_media_playback"
        const val NOTIFICATION_MEDIA_ID = 7701
        const val ACTION_MEDIA_PREV = "com.example.infinity.MEDIA_PREV"
        const val ACTION_MEDIA_PLAY_PAUSE = "com.example.infinity.MEDIA_PLAY_PAUSE"
        const val ACTION_MEDIA_NEXT = "com.example.infinity.MEDIA_NEXT"

        @Volatile
        private var instance: MediaPlaybackController? = null

        fun getInstance(context: Context): MediaPlaybackController {
            return instance ?: synchronized(this) {
                instance ?: MediaPlaybackController(context).also { instance = it }
            }
        }

        fun launchMediaPlatform(context: Context, packageName: String, fallbackWebUrl: String): Boolean {
            return runCatching {
                val launch = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    true
                } else {
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackWebUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(web)
                    true
                }
            }.getOrDefault(false)
        }
    }
}
