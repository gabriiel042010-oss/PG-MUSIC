package com.pgmusic.player

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.DocumentsContract
import android.media.MediaMetadataRetriever
import androidx.documentfile.provider.DocumentFile
import androidx.activity.ComponentActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.content.ComponentName
import com.google.common.util.concurrent.ListenableFuture
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.ensureActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

private var Bg by mutableStateOf(Color(0xFF09090D))
private var Panel by mutableStateOf(Color(0xFF171720))
private var Purple by mutableStateOf(Color(0xFFAA72FF))
private var Muted by mutableStateOf(Color(0xFFAAA5B8))

private fun applyAppAppearance(theme: String, accent: String) {
    when (theme) {
        "claro" -> { Bg = Color(0xFFF4F1F8); Panel = Color(0xFFFFFFFF); Muted = Color(0xFF6F6878) }
        "escuro" -> { Bg = Color(0xFF121019); Panel = Color(0xFF211B2B); Muted = Color(0xFFB8AEC6) }
        else -> { Bg = Color(0xFF09090D); Panel = Color(0xFF171720); Muted = Color(0xFFAAA5B8) }
    }
    Purple = when (accent) {
        "azul" -> Color(0xFF64B5F6)
        "verde" -> Color(0xFF66D6A5)
        "rosa" -> Color(0xFFFF79B8)
        "ciano" -> Color(0xFF55DDE0)
        "laranja" -> Color(0xFFFFA45B)
        "vermelho" -> Color(0xFFFF6B6B)
        "dourado" -> Color(0xFFE7C45A)
        else -> Color(0xFFAA72FF)
    }
}

data class AudioTrack(val uri: String, val title: String, val artist: String, val album: String, val genre: String = "Gênero desconhecido", val durationMs: Long = 0L)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PgMusicApp() }
    }
}

@Composable
private fun SplashScreen() {
    var showBrand by remember { mutableStateOf(false) }
    var showTagline by remember { mutableStateOf(false) }
    var showCredit by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(180L)
        showBrand = true
        delay(260L)
        showTagline = true
        delay(380L)
        showCredit = true
    }
    val logoMotion = androidx.compose.animation.core.rememberInfiniteTransition(label = "movimento-logo-intro")
    val logoScale by logoMotion.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.035f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(1500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "pulso-logo-intro"
    )
    val logoTilt by logoMotion.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(2100, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "inclinacao-logo-intro"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(Bg).padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Surface(
                modifier = Modifier.size(176.dp).graphicsLayer {
                    scaleX = logoScale
                    scaleY = logoScale
                    rotationZ = logoTilt
                },
                shape = RoundedCornerShape(42.dp),
                color = Color(0xFF171020),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Purple.copy(alpha = 0.9f)),
                shadowElevation = 18.dp + (logoScale * 5f).dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier.size(132.dp).background(
                            Brush.radialGradient(listOf(Color(0xFF59317E), Color(0xFF26143D))),
                            androidx.compose.foundation.shape.CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = "Símbolo PG MUSIC",
                            tint = Color(0xFFD9B8FF),
                            modifier = Modifier.size(88.dp).graphicsLayer { scaleX = logoScale; scaleY = logoScale }
                        )
                    }
                    Text(
                        "PG",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 19.dp)
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            androidx.compose.animation.AnimatedVisibility(
                visible = showBrand,
                enter = fadeIn(tween(650)) + androidx.compose.animation.slideInVertically(tween(650)) { it / 2 }
            ) {
                Text("PG MUSIC", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.animation.AnimatedVisibility(
                visible = showTagline,
                enter = fadeIn(tween(700)) + androidx.compose.animation.slideInVertically(tween(700)) { it / 2 }
            ) {
                Text("Sua música, seu ritmo", color = Purple, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(34.dp))
            androidx.compose.material3.LinearProgressIndicator(
                modifier = Modifier.width(132.dp),
                color = Purple,
                trackColor = Panel
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = showCredit,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            enter = fadeIn(tween(700)) + androidx.compose.animation.slideInVertically(tween(700)) { it / 2 }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Criado por", color = Muted, fontSize = 11.sp)
                Text("@gabriel257_", color = Purple, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PgMusicApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? ComponentActivity
    var appInForeground by remember(activity) {
        mutableStateOf(activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true)
    }
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> appInForeground = true
                Lifecycle.Event.ON_STOP -> appInForeground = false
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val savedSleepSeconds = remember(context) {
        val deadline = context.getSharedPreferences("pg_music_playback", android.content.Context.MODE_PRIVATE)
            .getLong("sleep_deadline_ms", 0L)
        ((deadline - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
    }
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(4000L)
        showSplash = false
    }
    if (showSplash) {
        SplashScreen()
        return
    }
    var appTheme by remember(context) { mutableStateOf(context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE).getString("app_theme", "amoled") ?: "amoled") }
    var appAccent by remember(context) { mutableStateOf(context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE).getString("app_accent", "roxo") ?: "roxo") }
    var compactMiniPlayer by remember(context) { mutableStateOf(context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE).getBoolean("compact_mini_player", false)) }
    var startScreen by remember(context) { mutableStateOf(context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE).getString("start_screen", "Início") ?: "Início") }
    LaunchedEffect(appTheme, appAccent) { applyAppAppearance(appTheme, appAccent) }
    var tab by remember { mutableStateOf(startScreen) }
    var searchQuery by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf(emptyList<AudioTrack>()) }
    var selectedSong by remember { mutableStateOf("Nenhuma música selecionada") }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var refreshVersion by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var sleepTimerMinutes by remember(context) { mutableIntStateOf(if (savedSleepSeconds > 0L) ((savedSleepSeconds + 59L) / 60L).toInt() else 0) }
    var sleepTimerRemaining by remember(context) { mutableLongStateOf(savedSleepSeconds) }
    val latestTracks by rememberUpdatedState(tracks)
    DisposableEffect(context) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val refreshTask = Runnable { refreshVersion++ }
        val observer = object : android.database.ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(refreshTask)
                handler.postDelayed(refreshTask, 700L)
            }
        }
        context.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        onDispose {
            handler.removeCallbacks(refreshTask)
            context.contentResolver.unregisterContentObserver(observer)
        }
    }
    var selectedFolder by remember(context) {
        mutableStateOf(context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE)
            .getString("music_folder_uri", null)?.let(Uri::parse))
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE)
                .edit().putString("music_folder_uri", uri.toString()).apply()
            selectedFolder = uri
        }
    }
    val audioManager = remember(context) { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val systemVolumeMax = remember(audioManager) { audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var systemVolume by remember(audioManager) { mutableFloatStateOf(audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()) }
    var audioLevelLeft by remember { mutableFloatStateOf(0f) }
    var audioLevelRight by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, appInForeground) {
        if (!appInForeground) {
            audioLevelLeft = 0f
            audioLevelRight = 0f
            return@LaunchedEffect
        }
        while (appInForeground) {
            val (leftPeak, rightPeak) = AudioDiagnosticMetrics.takeLivePeaks()
            audioLevelLeft = if (isPlaying) maxOf(leftPeak, audioLevelLeft * 0.78f) else audioLevelLeft * 0.68f
            audioLevelRight = if (isPlaying) maxOf(rightPeak, audioLevelRight * 0.78f) else audioLevelRight * 0.68f
            systemVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()
            delay(if (isPlaying) 100L else 1500L)
        }
    }
    var player by remember { mutableStateOf<MediaController?>(null) }
    // Keep a requested sequence until the asynchronous MediaController connection is ready.
    var pendingPlayback by remember { mutableStateOf<Pair<List<AudioTrack>, Int>?>(null) }
    val sessionToken = remember(context) {
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    }
    val controllerFuture = remember(context) {
        MediaController.Builder(context, sessionToken).buildAsync()
    }
    DisposableEffect(controllerFuture) {
        controllerFuture.addListener({
            runCatching { player = controllerFuture.get() }
        }, ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(controllerFuture) }
    }
    DisposableEffect(player) {
        val activePlayer = player ?: return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffleEnabled = shuffleModeEnabled
            }
            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val uri = mediaItem?.localConfiguration?.uri?.toString()
                val index = latestTracks.indexOfFirst { it.uri == uri }
                currentIndex = index
                selectedSong = mediaItem?.mediaMetadata?.title?.toString()
                    ?: latestTracks.getOrNull(index)?.title
                    ?: "Faixa indisponível"
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                selectedSong = "Erro ao reproduzir: ${error.errorCodeName}"
            }
        }
        activePlayer.addListener(listener)
        // A sessão pode já estar tocando quando a Activity reconecta.
        // Sincronizar o estado inicial evita que o botão mostre Play enquanto o áudio toca.
        isPlaying = activePlayer.isPlaying
        shuffleEnabled = activePlayer.shuffleModeEnabled
        repeatMode = activePlayer.repeatMode
        positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
        durationMs = activePlayer.duration.takeIf { it > 0L } ?: 0L
        activePlayer.currentMediaItem?.let { item ->
            val uri = item.localConfiguration?.uri?.toString()
            currentIndex = latestTracks.indexOfFirst { it.uri == uri }
            selectedSong = item.mediaMetadata.title?.toString() ?: "Faixa indisponível"
        }
        onDispose { activePlayer.removeListener(listener) }
    }
    LaunchedEffect(player, isPlaying, currentIndex, isSeeking, appInForeground) {
        if (!appInForeground) return@LaunchedEffect
        while (player != null && appInForeground) {
            if (!isSeeking) positionMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
            durationMs = player?.duration?.takeIf { it > 0L } ?: 0L
            delay(if (isPlaying) 150L else 500L)
        }
    }

    LaunchedEffect(sleepTimerMinutes, player) {
        if (sleepTimerMinutes > 0) {
            var remaining = if (sleepTimerRemaining > 0L) sleepTimerRemaining else sleepTimerMinutes * 60L
            sleepTimerRemaining = remaining
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                sleepTimerRemaining = remaining
            }
            player?.pause()
            sleepTimerMinutes = 0
        } else {
            sleepTimerRemaining = 0L
        }
    }

    fun addTracksToQueue(selected: List<AudioTrack>) {
        val activePlayer = player ?: return
        val queuedUris = (0 until activePlayer.mediaItemCount).mapNotNull {
            activePlayer.getMediaItemAt(it).localConfiguration?.uri?.toString()
        }.toHashSet()
        val uniqueTracks = selected.distinctBy { it.uri }.filterNot { it.uri in queuedUris }
        if (uniqueTracks.isEmpty()) return
        val items = uniqueTracks.map { track ->
            MediaItem.Builder().setUri(Uri.parse(track.uri)).setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build()
            ).build()
        }
        val wasEmpty = activePlayer.mediaItemCount == 0
        activePlayer.addMediaItems(items)
        if (wasEmpty) { activePlayer.prepare(); activePlayer.play() }
    }

    fun playTrackSequence(selected: List<AudioTrack>, startIndex: Int = 0) {
        val uniqueTracks = selected.distinctBy { it.uri }
        if (uniqueTracks.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, uniqueTracks.lastIndex)
        val activePlayer = player
        if (activePlayer == null) {
            // MediaController connects asynchronously. Do not silently discard a tap
            // made while the service session is still starting.
            pendingPlayback = uniqueTracks to safeStart
            selectedSong = uniqueTracks[safeStart].title
            return
        }
        pendingPlayback = null
        val items = uniqueTracks.map { track ->
            MediaItem.Builder().setUri(Uri.parse(track.uri)).setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build()
            ).build()
        }
        activePlayer.setMediaItems(items, safeStart, 0L)
        activePlayer.prepare()
        activePlayer.play()
        currentIndex = tracks.indexOfFirst { it.uri == uniqueTracks[safeStart].uri }
        selectedSong = uniqueTracks[safeStart].title
    }

    LaunchedEffect(player, pendingPlayback) {
        val pending = pendingPlayback
        if (player != null && pending != null) {
            playTrackSequence(pending.first, pending.second)
        }
    }

    fun startTrack(index: Int) {
        if (index !in tracks.indices) return
        playTrackSequence(tracks, index)
    }
    var permissionGranted by remember(context) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                else Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
    }

    LaunchedEffect(permissionGranted, selectedFolder, refreshVersion, player) {
        if (permissionGranted || selectedFolder != null) {
            isRefreshing = true
            libraryError = null
            try {
                tracks = loadAudioTracks(context, selectedFolder)
                val restoredItem = player?.currentMediaItem
                if (restoredItem != null) {
                    val restoredUri = restoredItem.localConfiguration?.uri?.toString()
                    currentIndex = tracks.indexOfFirst { it.uri == restoredUri }
                    selectedSong = restoredItem.mediaMetadata.title?.toString() ?: "Faixa indisponível"
                } else {
                    currentIndex = -1
                    selectedSong = "Nenhuma música selecionada"
                }
            } catch (error: Exception) {
                tracks = emptyList()
                currentIndex = -1
                libraryError = "Não foi possível atualizar a biblioteca. Verifique a permissão da pasta e tente novamente."
            } finally {
                isRefreshing = false
            }
        } else {
            tracks = emptyList()
            currentIndex = -1
            libraryError = null
            if (player?.currentMediaItem == null) selectedSong = "Nenhuma música selecionada"
        }
    }

    MaterialTheme(colorScheme = if (appTheme == "claro") lightColorScheme(primary = Purple, background = Bg, surface = Panel) else darkColorScheme(primary = Purple, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, bottomBar = {
            Column {
                if (player?.currentMediaItem != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compactMiniPlayer) 3.dp else 5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TrackArtwork(
                                    uri = player?.currentMediaItem?.localConfiguration?.uri?.toString(),
                                    contentDescription = "Capa da música atual",
                                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f).clickable { tab = "Início" }) {
                                    Text(selectedSong, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE))
                                    Text(player?.currentMediaItem?.mediaMetadata?.artist?.toString() ?: tracks.getOrNull(currentIndex)?.artist.orEmpty(), color = Muted, fontSize = 11.sp, maxLines = 1)
                                }
                                IconButton(onClick = { player?.seekToPreviousMediaItem(); player?.play() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.SkipPrevious, "Anterior", tint = Purple, modifier = Modifier.size(21.dp)) }
                                IconButton(onClick = { if (isPlaying) player?.pause() else player?.play() }, modifier = Modifier.size(40.dp)) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Reproduzir ou pausar", tint = Purple, modifier = Modifier.size(21.dp)) }
                                IconButton(onClick = { player?.seekToNextMediaItem(); player?.play() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.SkipNext, "Próxima", tint = Purple, modifier = Modifier.size(21.dp)) }
                                IconButton(onClick = { tab = "Fila" }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.QueueMusic, "Abrir fila", tint = Purple, modifier = Modifier.size(21.dp)) }
                            }
                            if (durationMs > 0L) {
                                Slider(
                                        value = positionMs.coerceIn(0L, durationMs).toFloat(),
                                        onValueChange = { value -> isSeeking = true; positionMs = value.toLong() },
                                        onValueChangeFinished = { player?.seekTo(positionMs); isSeeking = false },
                                        valueRange = 0f..durationMs.toFloat(),
                                        modifier = Modifier.fillMaxWidth().height(24.dp)
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatTime(positionMs), color = Muted, fontSize = 10.sp)
                                        Text(formatTime(durationMs), color = Muted, fontSize = 10.sp)
                                    }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Default.Shuffle, "Aleatório", tint = if (shuffleEnabled) Purple else Muted)
                                    }
                                    IconButton(onClick = {
                                        player?.let {
                                            it.repeatMode = when (it.repeatMode) {
                                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                                else -> Player.REPEAT_MODE_OFF
                                            }
                                        }
                                    }, modifier = Modifier.size(40.dp)) {
                                        Icon(
                                            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                            "Repetição",
                                            tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Purple
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            NavigationBar(containerColor = Panel, contentColor = Muted) {
                listOf("Início", "Pastas", "Sequência", "Fila", "Equalizador", "Ajustes").forEach { name ->
                    val icon = when(name) {
                        "Início" -> Icons.Default.Home
                        "Músicas" -> Icons.Default.LibraryMusic
                        "Pastas" -> Icons.Default.Folder
                        "Sequência" -> Icons.Default.QueueMusic
                        "Playlists" -> Icons.Default.QueueMusic
                        "Fila" -> Icons.Default.PlaylistPlay
                        "Equalizador" -> Icons.Default.GraphicEq
                        else -> Icons.Default.Settings
                    }
                    NavigationBarItem(selected = tab == name, onClick = { tab = name },
                        icon = { Icon(icon, contentDescription = name) }, label = { Text(name, fontSize = 10.sp) })
                }
            }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Purple, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.GraphicEq, null, tint = Bg, modifier = Modifier.size(25.dp)) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("PG MUSIC", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("Seu som. Do seu jeito.", color = Muted, fontSize = 12.sp)
                    }
                }
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(420)) +
                            slideInHorizontally(animationSpec = tween(420)) { fullWidth -> fullWidth / 3 }) togetherWith
                            (fadeOut(animationSpec = tween(260)) +
                                slideOutHorizontally(animationSpec = tween(260)) { fullWidth -> -fullWidth / 6 })
                    },
                    label = "transicao-de-telas"
                ) { activeTab ->
                when(activeTab) {
                    "Início" -> HomeScreen(
                        song = selectedSong,
                        artworkUri = player?.currentMediaItem?.localConfiguration?.uri?.toString()
                            ?: tracks.getOrNull(currentIndex)?.uri,
                        artist = player?.currentMediaItem?.mediaMetadata?.artist?.toString()
                            ?: tracks.getOrNull(currentIndex)?.artist
                            ?: "Escolha uma música da biblioteca",
                        isPlaying = isPlaying,
                        isAppForeground = appInForeground,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onPlayPause = { if (isPlaying) player?.pause() else player?.play() },
                        onPrevious = { player?.seekToPreviousMediaItem(); player?.play() },
                        onNext = { player?.seekToNextMediaItem(); player?.play() },
                        onSeek = { player?.seekTo(it) },
                        systemVolume = systemVolume,
                        systemVolumeMax = systemVolumeMax,
                        audioLevelLeft = audioLevelLeft,
                        audioLevelRight = audioLevelRight,
                        onSystemVolumeChange = { value ->
                            val target = value.toInt().coerceIn(0, systemVolumeMax)
                            systemVolume = target.toFloat()
                            runCatching { audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, target, 0) }
                        },
                        
                    )
                    "Pastas" -> FolderScreen(
                        selectedFolder = selectedFolder,
                        refreshVersion = refreshVersion,
                        onRefresh = { refreshVersion++ },
                        onSelectTrack = { folderTracks, index -> playTrackSequence(folderTracks, index) },
                        onAddTracksToQueue = { selected -> addTracksToQueue(selected) },
                        onChooseFolder = { folderPicker.launch(selectedFolder) },
                        onClearFolder = {
                            selectedFolder?.let { uri ->
                                runCatching { context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            }
                            context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE)
                                .edit().remove("music_folder_uri").apply()
                            selectedFolder = null
                        }
                    )
                    "Sequência" -> FolderSequenceScreen(
                        selectedFolder = selectedFolder,
                        onChooseFolder = { folderPicker.launch(selectedFolder) },
                        onPlaySequence = { selected -> playTrackSequence(selected, 0) }
                    )
                    "Fila" -> QueueScreen(player = player, tracks = tracks)
                    "Equalizador" -> EqualizerScreen(context)
                    else -> SettingsScreen(context, player, sleepTimerMinutes, sleepTimerRemaining, appTheme, appAccent, compactMiniPlayer, startScreen, { theme, accent ->
                        appTheme = theme
                        appAccent = accent
                        context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE).edit()
                            .putString("app_theme", theme).putString("app_accent", accent).apply()
                    }, { compact ->
                        compactMiniPlayer = compact
                        context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE)
                            .edit().putBoolean("compact_mini_player", compact).apply()
                    }, { screen ->
                        startScreen = screen
                        context.getSharedPreferences("pg_music_settings", android.content.Context.MODE_PRIVATE)
                            .edit().putString("start_screen", screen).apply()
                    }) { minutes ->
                        sleepTimerMinutes = minutes
                        sleepTimerRemaining = minutes * 60L
                        context.startService(Intent(context, PlaybackService::class.java)
                            .setAction("com.pgmusic.player.SET_SLEEP_TIMER")
                            .putExtra("minutes", minutes))
                    }
                }
                }
            }
        }
    }
}


@Composable
private fun FolderSequenceScreen(
    selectedFolder: Uri?,
    onChooseFolder: () -> Unit,
    onPlaySequence: (List<AudioTrack>) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context, selectedFolder) {
        context.getSharedPreferences("pg_music_folder_sequences", android.content.Context.MODE_PRIVATE)
    }
    var selectedPaths by rememberSaveable(selectedFolder?.toString()) {
        mutableStateOf(runCatching {
            val raw = prefs.getString(selectedFolder?.toString().orEmpty(), "[]") ?: "[]"
            val json = org.json.JSONArray(raw)
            (0 until json.length()).map { json.getString(it) }
        }.getOrDefault(emptyList()))
    }
    LaunchedEffect(selectedFolder, selectedPaths) {
        prefs.edit().putString(
            selectedFolder?.toString().orEmpty(),
            org.json.JSONArray().also { array -> selectedPaths.forEach(array::put) }.toString()
        ).apply()
    }
    val root = remember(context, selectedFolder) {
        selectedFolder?.let { runCatching { DocumentFile.fromTreeUri(context, it) }.getOrNull() }
    }
    var path by rememberSaveable(selectedFolder?.toString()) { mutableStateOf(emptyList<String>()) }
    var directory by remember(root, path) {
        mutableStateOf<DocumentFile?>(root)
    }
    var folders by remember { mutableStateOf(emptyList<DocumentFile>()) }
    var loading by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(root, path) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                var current = root ?: throw IllegalStateException("Selecione primeiro a pasta onde estão suas músicas.")
                for (segment in path) {
                    current = current.listFiles().firstOrNull { it.isDirectory && it.name == segment }
                        ?: throw IllegalStateException("Não foi possível localizar esta pasta.")
                }
                current to current.listFiles().filter { it.isDirectory && it.canRead() }
                    .sortedBy { it.name.orEmpty().lowercase() }
            }
        }
        result.onSuccess { (dir, children) ->
            directory = dir
            folders = children
        }.onFailure {
            directory = null
            folders = emptyList()
            error = it.message ?: "Não foi possível acessar esta pasta."
        }
        loading = false
    }

    fun folderPath(folder: DocumentFile): String =
        (path + (folder.name ?: "")).filter { it.isNotBlank() }.joinToString("/")

    Column(Modifier.fillMaxSize()) {
        Text("Sequência de cantores", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Escolha as pastas dos cantores e organize a ordem de reprodução.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        if (root == null) {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, null, tint = Purple, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Selecione a pasta principal de músicas.", color = Color.White)
                    Button(onClick = onChooseFolder) { Text("Selecionar pasta") }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (path.isNotEmpty()) path = path.dropLast(1) }, enabled = path.isNotEmpty()) {
                        Icon(Icons.Default.ArrowBack, "Voltar", tint = if (path.isNotEmpty()) Purple else Muted)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(directory?.name ?: "Armazenamento", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(if (path.isEmpty()) "PASTA PRINCIPAL" else path.joinToString(" / "), color = Muted, fontSize = 10.sp, maxLines = 1)
                    }
                    IconButton(onClick = { path = emptyList() }, enabled = path.isNotEmpty()) {
                        Icon(Icons.Default.Home, "Início", tint = Purple)
                    }
                    IconButton(onClick = onChooseFolder) {
                        Icon(Icons.Default.FolderOpen, "Trocar pasta principal", tint = Muted)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF241832)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("MINHA SEQUÊNCIA", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("${selectedPaths.size} cantor(es)/pasta(s) selecionados", color = Muted, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                if (!preparing) {
                                    preparing = true
                                    error = null
                                }
                            },
                            enabled = selectedPaths.isNotEmpty() && !preparing,
                            colors = ButtonDefaults.buttonColors(containerColor = Purple),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Bg)
                            Spacer(Modifier.width(4.dp))
                            Text("Tocar", color = Bg, fontSize = 12.sp)
                        }
                    }
                    selectedPaths.forEachIndexed { index, selectedPath ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}. ${selectedPath.substringAfterLast('/')}", color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                            IconButton(onClick = {
                                if (index > 0) {
                                    val updated = selectedPaths.toMutableList()
                                    val item = updated.removeAt(index)
                                    updated.add(index - 1, item)
                                    selectedPaths = updated
                                }
                            }, enabled = index > 0, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.KeyboardArrowUp, "Mover para cima", tint = if (index > 0) Purple else Muted)
                            }
                            IconButton(onClick = {
                                if (index < selectedPaths.lastIndex) {
                                    val updated = selectedPaths.toMutableList()
                                    val item = updated.removeAt(index)
                                    updated.add(index + 1, item)
                                    selectedPaths = updated
                                }
                            }, enabled = index < selectedPaths.lastIndex, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.KeyboardArrowDown, "Mover para baixo", tint = if (index < selectedPaths.lastIndex) Purple else Muted)
                            }
                            IconButton(onClick = { selectedPaths = selectedPaths - selectedPath }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, "Remover", tint = Muted)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, placeholder = { Text("Pesquisar cantor ou pasta", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Purple) },
                shape = RoundedCornerShape(12.dp)
            )
            Text("${folders.count { search.isBlank() || it.name.orEmpty().contains(search, true) }} subpastas", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(6.dp))
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple)
            if (error != null) Text(error!!, color = Color(0xFFFFB45C), fontSize = 12.sp)
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(folders.filter { search.isBlank() || it.name.orEmpty().contains(search, true) }, key = { it.uri.toString() }) { folder ->
                    val selected = folderPath(folder) in selectedPaths
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, null, tint = Purple)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp).clickable {
                                path = path + (folder.name ?: "")
                                search = ""
                            }) {
                                Text(folder.name ?: "Pasta sem nome", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("Abrir pasta", color = Muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = {
                                val key = folderPath(folder)
                                selectedPaths = if (key in selectedPaths) selectedPaths - key else selectedPaths + key
                            }) {
                                Icon(if (selected) Icons.Default.CheckCircle else Icons.Default.PlaylistAdd,
                                    if (selected) "Remover da sequência" else "Adicionar à sequência",
                                    tint = if (selected) Purple else Muted)
                            }
                        }
                    }
                }
                if (!loading && folders.isEmpty()) {
                    item { Text("Nenhuma subpasta encontrada neste diretório.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp)) }
                }
            }
        }
    }
    val sequenceCache = remember(root) { mutableMapOf<String, List<AudioTrack>>() }
    LaunchedEffect(preparing, selectedPaths, root) {
        if (!preparing) return@LaunchedEffect
        val pathsToPrepare = selectedPaths.toList()
        val rootToPrepare = root
        try {
            val orderedTracks = withContext(Dispatchers.IO) {
                val combined = ArrayList<AudioTrack>()
                val seenUris = HashSet<String>()
                for (selectedPath in pathsToPrepare) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val cached = sequenceCache[selectedPath]
                    val tracks = cached ?: run {
                        var current = rootToPrepare
                            ?: throw IllegalStateException("Pasta principal indisponível.")
                        for (segment in selectedPath.split('/').filter { it.isNotBlank() }) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            current = current.listFiles().firstOrNull {
                                it.isDirectory && it.name == segment && it.canRead()
                            } ?: throw IllegalStateException("A pasta $segment não está mais disponível.")
                        }
                        collectFolderAudioTracks(context, current).also {
                            sequenceCache[selectedPath] = it
                        }
                    }
                    for (track in tracks) {
                        if (seenUris.add(track.uri)) combined.add(track)
                    }
                }
                combined
            }
            if (orderedTracks.isEmpty()) error = "As pastas selecionadas não contêm músicas compatíveis."
            else onPlaySequence(orderedTracks)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            error = exception.message ?: "Não foi possível preparar a sequência."
        } finally {
            preparing = false
        }
    }
    if (preparing) {
        Text("Preparando sequência escolhida…", color = Purple, fontSize = 11.sp)
        LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple)
    }
}

@Composable
private fun LedLevelMeter(channel: String, level: Float) {
    val smoothLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "led-level-$channel"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(channel, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier.background(Color(0xFF191820), RoundedCornerShape(5.dp)).padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            for (segment in 11 downTo 0) {
                val active = segment < (smoothLevel * 12f)
                val ledColor = when {
                    segment >= 10 -> Color(0xFFFF4D5D)
                    segment >= 8 -> Color(0xFFFFC247)
                    else -> Color(0xFF71F58B)
                }
                Box(
                    Modifier.width(18.dp).height(9.dp)
                        .background(if (active) ledColor else Color(0xFF303039), RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun TrackArtwork(
    uri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val artwork by produceState<android.graphics.Bitmap?>(initialValue = null, uri) {
        value = if (uri.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uri))
                val bytes = retriever.embeddedPicture ?: return@withContext null
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 700) sampleSize *= 2
                val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(Color(0xFF39224F), Color(0xFF17111F)))),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = artwork
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Default.Album, contentDescription = "Capa indisponível", tint = Color(0xFFD7B5FF), modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun HomeScreen(
    song: String,
    artist: String,
    artworkUri: String?,
    isPlaying: Boolean,
    isAppForeground: Boolean,
    positionMs: Long,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    systemVolume: Float,
    systemVolumeMax: Int,
    audioLevelLeft: Float,
    audioLevelRight: Float,
    onSystemVolumeChange: (Float) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compactLayout = maxHeight < 660.dp || maxWidth < 360.dp
    val ringSize = if (compactLayout) 164.dp else 194.dp
    val artworkSize = if (compactLayout) 130.dp else 154.dp
    val cardPadding = if (compactLayout) 14.dp else 18.dp
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(positionMs.toFloat()) }
    val shownPosition = if (seeking) seekValue.toLong() else positionMs
    val albumScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.055f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "pulso-da-capa"
    )
    val animationActive = isPlaying && isAppForeground
    // Keep animation state stable across play/pause changes. Infinite transitions
    // are configured to settle when playback stops or the app goes to background.
    val discMotion = androidx.compose.animation.core.rememberInfiniteTransition(label = "disco-em-rotacao")
    val discRotation by discMotion.animateFloat(
        initialValue = 0f,
        targetValue = if (animationActive) 360f else 0f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(
                durationMillis = if (animationActive) 9000 else 260,
                easing = if (animationActive) androidx.compose.animation.core.LinearEasing else androidx.compose.animation.core.FastOutSlowInEasing
            ),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "rotacao-da-capa"
    )
    val glowPulse by discMotion.animateFloat(
        initialValue = 0.24f,
        targetValue = if (animationActive) 0.92f else 0.30f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = if (animationActive) 950 else 260),
            repeatMode = if (animationActive) androidx.compose.animation.core.RepeatMode.Reverse else androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "brilho-da-capa"
    )
    val playButtonScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.08f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "pulso-botao-play"
    )
    Text("BEM-VINDO", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
    Text("Sua música,\nsem limites.", color = Color.White, fontSize = if (compactLayout) 26.sp else 30.sp, fontWeight = FontWeight.Bold, lineHeight = if (compactLayout) 31.sp else 36.sp)
    Spacer(Modifier.height(if (compactLayout) 10.dp else 18.dp))
    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF17111F)),shape=RoundedCornerShape(26.dp),border=androidx.compose.foundation.BorderStroke(1.dp, Purple.copy(alpha=0.42f)), elevation=CardDefaults.cardElevation(defaultElevation=12.dp)) {
        Column(Modifier.fillMaxWidth().padding(cardPadding),horizontalAlignment=Alignment.CenterHorizontally) {
            Text("TOCANDO AGORA",color=Purple,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
            Spacer(Modifier.height(if (compactLayout) 8.dp else 14.dp))
            Box(
                modifier = Modifier.size(ringSize)
                    .graphicsLayer { scaleX = 0.96f + glowPulse * 0.10f; scaleY = 0.96f + glowPulse * 0.10f }
                    .background(
                        Brush.radialGradient(
                            listOf(Purple.copy(alpha = glowPulse * 0.72f), Color(0xFF7040A8).copy(alpha = glowPulse * 0.30f), Color.Transparent)
                        ),
                        androidx.compose.foundation.shape.CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                CircularPlaybackVisualizer(
                    leftLevel = audioLevelLeft,
                    rightLevel = audioLevelRight,
                    isActive = animationActive,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.size(artworkSize).graphicsLayer {
                        scaleX = albumScale
                        scaleY = albumScale
                        rotationZ = discRotation
                    }
                ) {
                    TrackArtwork(
                        uri = artworkUri,
                        contentDescription = "Capa de $song",
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(30.dp))
                    )
                }
            }
            Spacer(Modifier.height(if (compactLayout) 8.dp else 16.dp))
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (fadeIn(tween(240)) + androidx.compose.animation.scaleIn(initialScale = 0.94f, animationSpec = tween(240))) togetherWith
                        fadeOut(tween(160))
                },
                label = "animacao-titulo-faixa"
            ) { displayedSong ->
                Text(displayedSong,color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold,maxLines=1,modifier=Modifier.fillMaxWidth().basicMarquee(iterations=Int.MAX_VALUE))
            }
            AnimatedContent(
                targetState = artist,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "animacao-artista-faixa"
            ) { displayedArtist ->
                Text(displayedArtist,color=Muted,fontSize=12.sp,maxLines=1,modifier=Modifier.fillMaxWidth().basicMarquee(iterations=Int.MAX_VALUE))
            }
            Spacer(Modifier.height(10.dp))
            NeonEqualizer(isPlaying = animationActive)
            Spacer(Modifier.height(4.dp))
            Slider(
                value=if(durationMs>0) shownPosition.coerceIn(0L,durationMs).toFloat() else 0f,
                onValueChange={seeking=true;seekValue=it},
                onValueChangeFinished={onSeek(seekValue.toLong());seeking=false},
                valueRange=0f..durationMs.coerceAtLeast(1L).toFloat(),
                enabled=durationMs>0,
                modifier=Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(formatTime(shownPosition),color=Muted,fontSize=10.sp)
                Text(formatTime(durationMs),color=Muted,fontSize=10.sp)
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
                IconButton(onClick=onPrevious) { Icon(Icons.Default.SkipPrevious,null,tint=Color.White,modifier=Modifier.size(34.dp)) }
                FilledIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(62.dp).graphicsLayer {
                        scaleX = playButtonScale
                        scaleY = playButtonScale
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple, contentColor = Bg)
                ) {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = { fadeIn(tween(150)) + androidx.compose.animation.scaleIn(initialScale = 0.72f, animationSpec = tween(150)) togetherWith fadeOut(tween(100)) },
                        label = "animacao-icone-play"
                    ) { playing ->
                        Icon(
                            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) "Pausar" else "Reproduzir",
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                IconButton(onClick=onNext) { Icon(Icons.Default.SkipNext,null,tint=Color.White,modifier=Modifier.size(34.dp)) }
            }
        }
    }
    Spacer(Modifier.height(if (compactLayout) 10.dp else 16.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111019)),
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7040A8).copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(if (compactLayout) 12.dp else 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, null, tint = Purple, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("MESA DE SOM", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 1.2.sp)
                    Text("MASTER • CONTROLE DE SAÍDA", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                }
                Text("${(systemVolume / systemVolumeMax * 100f).toInt()}%", color = Color(0xFFB9FF8A), fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
            Spacer(Modifier.height(15.dp))
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF09090D), RoundedCornerShape(12.dp)).padding(vertical = if (compactLayout) 9.dp else 14.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    LedLevelMeter("L", audioLevelLeft)
                    Text("${if (audioLevelLeft > 0.0001f) "%.1f".format(20.0 * kotlin.math.log10(audioLevelLeft.toDouble())) else "−60.0"} dBFS", color = Muted, fontSize = 9.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("MASTER", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text("${if (systemVolume > 0f) "%.1f".format(20.0 * kotlin.math.log10(systemVolume / systemVolumeMax.toDouble())) else "−∞"} dB", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    VerticalMasterFader(
                        value = systemVolume / systemVolumeMax.toFloat(),
                        onValueChange = { onSystemVolumeChange(it * systemVolumeMax) }
                    )
                    Text("SAÍDA", color = Muted, fontSize = 8.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    LedLevelMeter("R", audioLevelRight)
                    Text("${if (audioLevelRight > 0.0001f) "%.1f".format(20.0 * kotlin.math.log10(audioLevelRight.toDouble())) else "−60.0"} dBFS", color = Muted, fontSize = 9.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("L • CANAL ESQUERDO", color = Muted, fontSize = 8.sp)
                Text("FADER VERTICAL • MASTER", color = Muted, fontSize = 8.sp)
                Text("R • CANAL DIREITO", color = Muted, fontSize = 8.sp)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    }
    }
}

@Composable
private fun CircularPlaybackVisualizer(
    leftLevel: Float,
    rightLevel: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val center = Offset(centerX, centerY)
        val innerRadius = 79.dp.toPx()
        val maxLength = 13.dp.toPx()
        val averageLevel = ((leftLevel.coerceIn(0f, 1f) + rightLevel.coerceIn(0f, 1f)) / 2f)
        val channelDifference = kotlin.math.abs(leftLevel - rightLevel).coerceIn(0f, 1f)
        val barCount = 64

        for (index in 0 until barCount) {
            val angle = (2.0 * Math.PI * index / barCount) - Math.PI / 2.0
            val wave = (0.5 + 0.5 * kotlin.math.sin(index * 0.72)).toFloat()
            val channelBias = if (index % 2 == 0) leftLevel else rightLevel
            val response = if (isActive) {
                (0.12f + averageLevel * 0.58f + channelBias * 0.42f + wave * channelDifference * 0.28f)
                    .coerceIn(0.08f, 1f)
            } else {
                0.12f + wave * 0.08f
            }
            val barLength = (maxLength * response).coerceAtLeast(2.dp.toPx())
            val startRadius = innerRadius
            val endRadius = innerRadius + barLength
            val start = Offset(
                centerX + kotlin.math.cos(angle).toFloat() * startRadius,
                centerY + kotlin.math.sin(angle).toFloat() * startRadius
            )
            val end = Offset(
                centerX + kotlin.math.cos(angle).toFloat() * endRadius,
                centerY + kotlin.math.sin(angle).toFloat() * endRadius
            )
            drawLine(
                color = Purple.copy(alpha = if (isActive) 0.62f + response * 0.38f else 0.34f),
                start = start,
                end = end,
                strokeWidth = if (index % 4 == 0) 3.dp.toPx() else 2.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
private fun NeonEqualizer(isPlaying: Boolean) {
    val heights = listOf(0.34f, 0.58f, 0.86f, 0.48f, 1.0f, 0.68f, 0.42f, 0.92f, 0.56f, 0.78f, 0.38f, 0.66f, 0.46f)
    if (isPlaying) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "neon-equalizer")
        Row(
            modifier = Modifier.height(44.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            heights.forEachIndexed { index, base ->
                val animated by transition.animateFloat(
                    initialValue = 0.10f,
                    targetValue = base,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        animation = tween(
                            durationMillis = 220 + (index % 5) * 75,
                            delayMillis = index * 38
                        ),
                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                    ),
                    label = "equalizer-bar-$index"
                )
                Box(
                    Modifier.padding(horizontal = 2.dp)
                        .width(6.dp)
                        .height((4f + animated * 36f).dp)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFFE9D7FF), Color(0xFFB45CFF), Color(0xFF6A20B5))),
                            RoundedCornerShape(5.dp)
                        )
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.height(44.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            heights.forEach { base ->
                Box(
                    Modifier.padding(horizontal = 2.dp)
                        .width(6.dp)
                        .height((4f + base * 0.18f * 36f).dp)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFFE9D7FF), Color(0xFFB45CFF), Color(0xFF6A20B5))),
                            RoundedCornerShape(5.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    tracks: List<AudioTrack>,
    permissionGranted: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean,
    libraryError: String?,
    onSelect: (AudioTrack) -> Unit,
    onAddToQueue: (List<AudioTrack>) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sortPrefs = remember(context) { context.getSharedPreferences("pg_music_library", android.content.Context.MODE_PRIVATE) }
    var libraryCategory by remember { mutableStateOf(sortPrefs.getString("category", "Músicas") ?: "Músicas") }
    var collapsedGroups by remember(libraryCategory) { mutableStateOf(emptySet<String>()) }
    var sortBy by remember { mutableStateOf(sortPrefs.getString("sort_by", "Título") ?: "Título") }
    var ascending by remember { mutableStateOf(sortPrefs.getBoolean("ascending", true)) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(tracks) {
        val availableUris = tracks.map { it.uri }.toSet()
        selectedUris = selectedUris.intersect(availableUris)
    }
    val filteredTracks = remember(tracks, searchQuery) {
        if (searchQuery.isBlank()) tracks
        else tracks.filter { track ->
            track.title.contains(searchQuery, ignoreCase = true) ||
                track.artist.contains(searchQuery, ignoreCase = true) ||
                track.album.contains(searchQuery, ignoreCase = true) ||
                track.genre.contains(searchQuery, ignoreCase = true)
        }
    }
    val sortedTracks = remember(filteredTracks, sortBy, ascending) {
        val sorted = when (sortBy) {
            "Artista" -> filteredTracks.sortedBy { it.artist.lowercase() }
            "Álbum" -> filteredTracks.sortedBy { it.album.lowercase() }
            "Gênero" -> filteredTracks.sortedBy { it.genre.lowercase() }
            "Duração" -> filteredTracks.sortedBy { it.durationMs }
            else -> filteredTracks.sortedBy { it.title.lowercase() }
        }
        if (ascending) sorted else sorted.reversed()
    }
    Text("Biblioteca", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text("Músicas encontradas no celular", color = Muted)
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Buscar música, artista ou álbum…", color = Muted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar", tint = Purple) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = Muted)
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Purple,
            unfocusedBorderColor = Panel,
            cursorColor = Purple
        )
    )
    Spacer(Modifier.height(14.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Músicas", "Artistas", "Álbuns", "Gêneros").forEach { category ->
            FilterChip(
                selected = libraryCategory == category,
                onClick = { libraryCategory = category; sortPrefs.edit().putString("category", category).apply() },
                label = { Text(category + " (" + when (category) {
                    "Artistas" -> tracks.map { it.artist.ifBlank { "Artista desconhecido" } }.distinct().size
                    "Álbuns" -> tracks.map { it.album.ifBlank { "Álbum desconhecido" } }.distinct().size
                    "Gêneros" -> tracks.map { it.genre.ifBlank { "Gênero desconhecido" } }.distinct().size
                    else -> tracks.size
                } + ")") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF34214F),
                    selectedLabelColor = Purple
                )
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            val visibleUris = sortedTracks.map { it.uri }.toSet()
            selectedUris = if (selectedUris.containsAll(visibleUris)) selectedUris - visibleUris else selectedUris + visibleUris
        }) { Text(if (sortedTracks.isNotEmpty() && selectedUris.containsAll(sortedTracks.map { it.uri })) "Desmarcar todas" else "Selecionar todas", color = Purple, fontSize = 11.sp) }
        Text("${selectedUris.size} selecionada(s)", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.weight(1f))
        Button(onClick = {
            val chosen = sortedTracks.filter { it.uri in selectedUris }
            onAddToQueue(chosen)
            selectedUris = emptySet()
        }, enabled = selectedUris.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = Purple), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
            Icon(Icons.Default.Queue, null, tint = Bg, modifier = Modifier.size(16.dp))
            Text("Fila", color = Bg, fontSize = 11.sp)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(sortedTracks.size.toString() + " faixas", color = Purple, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
            if (isRefreshing) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Purple, strokeWidth = 2.dp)
            else Icon(Icons.Default.Refresh, contentDescription = "Atualizar biblioteca", tint = Purple)
        }
        Box {
            TextButton(onClick = { sortMenuExpanded = true }) {
                Icon(Icons.Default.Sort, contentDescription = "Ordenar", tint = Purple)
                Text(" " + sortBy, color = Color.White)
            }
            DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                listOf("Título", "Artista", "Álbum", "Gênero", "Duração").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { sortBy = option; sortPrefs.edit().putString("sort_by", option).apply(); sortMenuExpanded = false })
                }
            }
        }
        IconButton(onClick = { ascending = !ascending; sortPrefs.edit().putBoolean("ascending", ascending).apply() }) {
            Icon(if (ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, contentDescription = "Inverter ordem", tint = Purple)
        }
    }
    if (libraryError != null) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(libraryError, color = Color(0xFFFFB45C), fontSize = 13.sp)
                TextButton(onClick = onRefresh) { Text("Tentar novamente", color = Purple) }
            }
        }
    }
    if (!permissionGranted) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(18.dp)) {
                Icon(Icons.Default.LibraryMusic, null, tint = Purple, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(8.dp))
                Text("Permita o acesso às músicas", color = Color.White, fontWeight = FontWeight.Bold)
                Text("O Android vai pedir autorização para o PG MUSIC localizar os arquivos de áudio.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                    Text("Permitir acesso", color = Bg)
                }
            }
        }
    } else if (tracks.isEmpty()) {
        Text("Nenhuma música encontrada. Adicione arquivos de áudio ao dispositivo e atualize a biblioteca.", color = Muted)
    } else if (sortedTracks.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Nenhuma música corresponde a “$searchQuery”.", color = Muted)
            Text("Tente outro título, artista, álbum ou gênero.", color = Muted, fontSize = 12.sp)
            TextButton(onClick = { onSearchChange(""); libraryCategory = "Músicas"; sortPrefs.edit().putString("category", "Músicas").apply() }) { Text("Limpar busca e filtros", color = Purple) }
        }
    } else {
        val groupedTracks = when (libraryCategory) {
            "Artistas" -> sortedTracks.groupBy { it.artist.ifBlank { "Artista desconhecido" } }.toSortedMap()
            "Álbuns" -> sortedTracks.groupBy { it.album.ifBlank { "Álbum desconhecido" } }.toSortedMap()
            "Gêneros" -> sortedTracks.groupBy { it.genre.ifBlank { "Gênero desconhecido" } }.toSortedMap()
            else -> mapOf("Todas as músicas" to sortedTracks)
        }
        val visibleCount = groupedTracks.values.sumOf { it.size }
        Text("$visibleCount de ${tracks.size} faixas", color = Purple, fontWeight = FontWeight.SemiBold)
        if (libraryCategory != "Músicas") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { collapsedGroups = emptySet() }) { Text("Expandir tudo", color = Purple, fontSize = 11.sp) }
                TextButton(onClick = { collapsedGroups = groupedTracks.keys }) { Text("Recolher tudo", color = Purple, fontSize = 11.sp) }
            }
        }
        LazyColumn(contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groupedTracks.forEach { (groupName, groupTracks) ->
                item(key = "group:$groupName") {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(groupName, color = Purple, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                            Text(groupTracks.size.toString() + " faixas", color = Muted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { onSelect(groupTracks.first()) }) {
                            Icon(Icons.Default.PlayArrow, "Reproduzir $groupName", tint = Purple)
                        }
                        IconButton(onClick = {
                            collapsedGroups = if (groupName in collapsedGroups) collapsedGroups - groupName else collapsedGroups + groupName
                        }) {
                            Icon(if (groupName in collapsedGroups) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                if (groupName in collapsedGroups) "Expandir $groupName" else "Recolher $groupName", tint = Muted)
                        }
                    }
                }
                if (groupName !in collapsedGroups) items(groupTracks, key = { it.uri }) { track ->
                    Card(colors = CardDefaults.cardColors(containerColor = if (track.uri in selectedUris) Color(0xFF292039) else Panel), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = track.uri in selectedUris, onCheckedChange = { checked ->
                                selectedUris = if (checked) selectedUris + track.uri else selectedUris - track.uri
                            }, colors = CheckboxDefaults.colors(checkedColor = Purple, uncheckedColor = Muted))
                            TrackArtwork(track.uri, "Capa de ${track.title}", Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text((when (libraryCategory) { "Álbuns" -> track.artist; "Gêneros" -> track.artist + " • " + track.album; else -> track.album }) + if (track.durationMs > 0L) " • ${formatTime(track.durationMs)}" else "", color = Muted, fontSize = 12.sp, maxLines = 1)
                            }
                            IconButton(onClick = { onSelect(track) }) { Icon(Icons.Default.PlayArrow, "Reproduzir", tint = Purple) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderScreen(
    selectedFolder: Uri?, refreshVersion: Int, onRefresh: () -> Unit,
    onSelectTrack: (List<AudioTrack>, Int) -> Unit, onAddTracksToQueue: (List<AudioTrack>) -> Unit,
    onChooseFolder: () -> Unit, onClearFolder: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var folderPath by androidx.compose.runtime.saveable.rememberSaveable(selectedFolder?.toString()) {
        mutableStateOf(emptyList<String>())
    }
    var folderStack by remember(selectedFolder) { mutableStateOf(emptyList<DocumentFile>()) }
    val rootDirectory = remember(context, selectedFolder) {
        selectedFolder?.let { uri -> runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() }
    }
    // Rebuild the folder navigation path after switching tabs or recreating the screen.
    LaunchedEffect(rootDirectory, folderPath) {
        val root = rootDirectory ?: run {
            folderStack = emptyList()
            return@LaunchedEffect
        }
        val restored = withContext(Dispatchers.IO) {
            val result = ArrayList<DocumentFile>()
            var directory = root
            for (folderName in folderPath) {
                val next = runCatching {
                    directory.listFiles().firstOrNull { it.isDirectory && it.name == folderName }
                }.getOrNull() ?: break
                result.add(next)
                directory = next
            }
            result
        }
        folderStack = restored
        if (restored.size != folderPath.size) folderPath = folderPath.take(restored.size)
    }
    val currentDirectory = folderStack.lastOrNull() ?: rootDirectory
    var childFolders by remember { mutableStateOf(emptyList<DocumentFile>()) }
    var folderTracks by remember { mutableStateOf(emptyList<AudioTrack>()) }
    var folderSearch by remember { mutableStateOf("") }
    var selectedFolderUris by remember(selectedFolder) { mutableStateOf(emptySet<String>()) }
    val folderSequencePrefs = remember(context, selectedFolder) {
        context.getSharedPreferences("pg_music_folder_sequences", android.content.Context.MODE_PRIVATE)
    }
    var selectedPlaybackFolderPaths by rememberSaveable(selectedFolder?.toString()) {
        mutableStateOf(
            runCatching {
                val raw = folderSequencePrefs.getString(selectedFolder?.toString().orEmpty(), "[]") ?: "[]"
                val json = org.json.JSONArray(raw)
                (0 until json.length()).map { json.getString(it) }
            }.getOrDefault(emptyList())
        )
    }
    LaunchedEffect(selectedFolder, selectedPlaybackFolderPaths) {
        folderSequencePrefs.edit().putString(
            selectedFolder?.toString().orEmpty(),
            org.json.JSONArray().also { array -> selectedPlaybackFolderPaths.forEach(array::put) }.toString()
        ).apply()
    }
    var loading by remember { mutableStateOf(false) }
    var folderError by remember { mutableStateOf<String?>(null) }
    var isPreparingFolderQueue by remember { mutableStateOf(false) }
    val folderPlaybackScope = rememberCoroutineScope()
    var folderPlaybackJob by remember { mutableStateOf<Job?>(null) }
    var folderSequenceCache by remember(selectedFolder, refreshVersion) {
        mutableStateOf<List<AudioTrack>?>(null)
    }
    var folderSequenceJob by remember(selectedFolder, refreshVersion) {
        mutableStateOf<Job?>(null)
    }

    // Prepare the complete folder order as soon as the folder screen opens.
    // The result is cached so later taps do not rescan the entire storage tree.
    LaunchedEffect(rootDirectory, refreshVersion) {
        folderSequenceCache = null
        folderSequenceJob = if (rootDirectory != null) {
            launch {
                runCatching {
                    withContext(Dispatchers.IO) { collectFolderAudioTracks(context, rootDirectory) }
                }.onSuccess { sequence -> folderSequenceCache = sequence }
            }
        } else null
    }

    fun playFromFolder(track: AudioTrack) {
        // Coloca imediatamente na fila todas as faixas do cantor/pasta atual.
        // A sequência das próximas pastas é anexada em segundo plano.
        folderPlaybackJob?.cancel()
        isPreparingFolderQueue = false
        val currentFolderTracks = folderTracks
        val selectedIndex = currentFolderTracks.indexOfFirst { it.uri == track.uri }
        onSelectTrack(
            if (selectedIndex >= 0) currentFolderTracks else listOf(track),
            if (selectedIndex >= 0) selectedIndex else 0
        )
        isPreparingFolderQueue = true
        folderError = null
        folderPlaybackJob = folderPlaybackScope.launch {
            try {
                folderSequenceJob?.join()
                val sequence = folderSequenceCache ?: withContext(Dispatchers.IO) {
                    val root = rootDirectory
                        ?: throw IllegalStateException("A pasta principal não está disponível.")
                    collectFolderAudioTracks(context, root)
                }.also { folderSequenceCache = it }
                val currentUris = currentFolderTracks.map { it.uri }.toHashSet()
                val lastCurrentFolderIndex = sequence.indexOfLast { it.uri in currentUris }
                if (lastCurrentFolderIndex < 0 || track.uri !in currentUris) {
                    folderError = "A música começou, mas não foi possível preparar as próximas pastas. Confira o acesso à pasta principal."
                } else {
                    val remainingTracks = sequence.drop(lastCurrentFolderIndex + 1)
                    if (remainingTracks.isNotEmpty()) onAddTracksToQueue(remainingTracks)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the selected track playing even if another folder cannot be read.
                folderError = "A música começou, mas houve uma falha ao ler as próximas pastas. Verifique a permissão do armazenamento."
            } finally {
                isPreparingFolderQueue = false
            }
        }
    }

    LaunchedEffect(currentDirectory?.uri?.toString(), refreshVersion) {
        selectedFolderUris = emptySet()
        loading = true
        folderError = null
        childFolders = emptyList()
        folderTracks = emptyList()
        val directory = currentDirectory
        if (directory == null) {
            folderError = if (selectedFolder == null) null else "A pasta salva não está mais disponível. Selecione-a novamente."
            loading = false
        } else {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val children = directory.listFiles().toList()
                    val folders = children.filter { item ->
                        runCatching { item.isDirectory && item.canRead() }.getOrDefault(false)
                    }.sortedBy { it.name.orEmpty().lowercase() }
                    val supported = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "3gp", "amr")
                    val audio = children.mapNotNull { file ->
                        runCatching {
                            if (!file.isFile || !file.canRead()) return@runCatching null
                            val name = file.name ?: return@runCatching null
                            val extension = name.substringAfterLast('.', "").lowercase()
                            val mime = file.type ?: context.contentResolver.getType(file.uri).orEmpty()
                            if (!mime.startsWith("audio/") && extension !in supported) return@runCatching null
                            val title = name.substringBeforeLast('.').ifBlank { name }
                            AudioTrack(file.uri.toString(), title, "Artista desconhecido", "Álbum desconhecido", "Gênero desconhecido", 0L)
                        }.getOrNull()
                    }.filterNotNull().distinctBy { it.uri }.sortedBy { it.title.lowercase() }
                    Pair(folders, audio)
                }
            }
            result.onSuccess { (folders, audio) ->
                childFolders = folders
                folderTracks = audio
            }.onFailure {
                folderError = "Não foi possível acessar este diretório. Verifique a permissão ou escolha a pasta novamente."
            }
            loading = false
        }
    }

    val currentFolderName = currentDirectory?.name ?: "Armazenamento"
    val visibleFolders = childFolders.filter { folderSearch.isBlank() || it.name.orEmpty().contains(folderSearch, true) }
    val visibleTracks = folderTracks.filter {
        folderSearch.isBlank() || it.title.contains(folderSearch, true) || it.artist.contains(folderSearch, true)
    }
    val selectedTracks = visibleTracks.filter { it.uri in selectedFolderUris }

    fun folderPathFor(folder: DocumentFile): String =
        (folderPath + (folder.name ?: "")).filter { it.isNotBlank() }.joinToString("/")

    fun resolvePlaybackFolder(path: String): DocumentFile? {
        var directory = rootDirectory ?: return null
        for (segment in path.split('/').filter { it.isNotBlank() }) {
            directory = directory.listFiles().firstOrNull { it.isDirectory && it.name == segment } ?: return null
        }
        return directory
    }

    fun playSelectedFolderSequence() {
        if (selectedPlaybackFolderPaths.isEmpty() || rootDirectory == null) return
        folderPlaybackJob?.cancel()
        folderPlaybackJob = folderPlaybackScope.launch {
            isPreparingFolderQueue = true
            folderError = null
            try {
                val orderedTracks = withContext(Dispatchers.IO) {
                    selectedPlaybackFolderPaths.flatMap { path ->
                        val directory = resolvePlaybackFolder(path)
                            ?: throw IllegalStateException("Uma das pastas selecionadas não está mais disponível.")
                        collectFolderAudioTracks(context, directory)
                    }.distinctBy { it.uri }
                }
                if (orderedTracks.isEmpty()) {
                    folderError = "As pastas escolhidas não contêm músicas compatíveis."
                } else {
                    onSelectTrack(orderedTracks, 0)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                folderError = "Não foi possível preparar as pastas escolhidas. Verifique o acesso ao armazenamento."
            } finally {
                isPreparingFolderQueue = false
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pastas", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Navegue e selecione suas músicas", color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh, enabled = selectedFolder != null && !loading) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Purple, strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, "Atualizar", tint = Purple)
            }
        }
        Spacer(Modifier.height(12.dp))

        if (selectedFolder == null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(76.dp).background(Color(0xFF2B1D3B), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = Purple, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Escolha onde estão suas músicas", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "Selecione o armazenamento ou uma pasta. O Android vai liberar acesso para o PG MUSIC.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onChooseFolder,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = Bg)
                        Spacer(Modifier.width(8.dp))
                        Text("Selecionar armazenamento", color = Bg, fontWeight = FontWeight.Bold)
                    }
                    Text("Você poderá navegar pelas subpastas e marcar faixas individualmente.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (folderStack.isNotEmpty()) {
                                    folderStack = folderStack.dropLast(1)
                                    folderPath = folderPath.dropLast(1)
                                }
                            },
                            enabled = folderStack.isNotEmpty()
                        ) {
                            Icon(Icons.Default.ArrowBack, "Voltar", tint = if (folderStack.isNotEmpty()) Purple else Muted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(currentFolderName, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                if (folderStack.isEmpty()) "ARMAZENAMENTO SELECIONADO"
                                else " / " + folderStack.joinToString(" / ") { it.name ?: "Pasta" },
                                color = Muted, fontSize = 10.sp, maxLines = 1
                            )
                        }
                        IconButton(onClick = { folderStack = emptyList(); folderPath = emptyList() }, enabled = folderStack.isNotEmpty()) {
                            Icon(Icons.Default.Home, "Início do armazenamento", tint = Purple)
                        }
                        IconButton(onClick = onChooseFolder) {
                            Icon(Icons.Default.FolderOpen, "Trocar armazenamento", tint = Muted)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = folderSearch,
                onValueChange = { folderSearch = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Pesquisar nesta pasta", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Purple) },
                trailingIcon = {
                    if (folderSearch.isNotEmpty()) IconButton(onClick = { folderSearch = "" }) {
                        Icon(Icons.Default.Close, "Limpar pesquisa", tint = Muted)
                    }
                },
                shape = RoundedCornerShape(12.dp)
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${visibleFolders.size} pastas  •  ${visibleTracks.size} músicas", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        selectedFolderUris = if (selectedFolderUris.containsAll(visibleTracks.map { it.uri }))
                            selectedFolderUris - visibleTracks.map { it.uri }.toSet()
                        else selectedFolderUris + visibleTracks.map { it.uri }
                    },
                    enabled = visibleTracks.isNotEmpty()
                ) {
                    Text(if (visibleTracks.isNotEmpty() && selectedFolderUris.containsAll(visibleTracks.map { it.uri })) "Desmarcar tudo" else "Selecionar tudo", color = Purple, fontSize = 11.sp)
                }
            }
            if (isPreparingFolderQueue) {
                Text("Preparando sequência escolhida…", color = Purple, fontSize = 11.sp)
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple)
            }
            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple)
            } else if (folderError != null) {
                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(folderError!!, color = Color(0xFFFFB45C), fontSize = 12.sp)
                        TextButton(onClick = onChooseFolder) { Text("Selecionar pasta novamente", color = Purple) }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 470.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    if (visibleFolders.isNotEmpty()) {
                        item {
                            Text("PASTAS", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 3.dp))
                        }
                        items(visibleFolders, key = { "folder:${it.uri}" }) { folder ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Panel),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    folderStack = folderStack + folder
                                    folderPath = folderPath + (folder.name ?: "")
                                    folderSearch = ""
                                }
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Folder, null, tint = Purple, modifier = Modifier.size(27.dp))
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(folder.name ?: "Pasta sem nome", color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text("Abrir pasta", color = Muted, fontSize = 10.sp)
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = Muted)
                                }
                            }
                        }
                    }
                    if (visibleTracks.isNotEmpty()) {
                        item {
                            Text("MÚSICAS", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 3.dp))
                        }
                        itemsIndexed(visibleTracks, key = { _, track -> "track:${track.uri}" }) { index, track ->
                            Card(colors = CardDefaults.cardColors(containerColor = if (track.uri in selectedFolderUris) Color(0xFF302044) else Panel), shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = track.uri in selectedFolderUris,
                                        onCheckedChange = { checked ->
                                            selectedFolderUris = if (checked) selectedFolderUris + track.uri else selectedFolderUris - track.uri
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Purple, uncheckedColor = Muted)
                                    )
                                    TrackArtwork(track.uri, "Capa de ${track.title}", Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)))
                                    Column(Modifier.weight(1f).clickable { playFromFolder(track) }.padding(start = 9.dp)) {
                                        Text(track.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                        Text("Artista desconhecido", color = Muted, fontSize = 10.sp, maxLines = 1)
                                    }
                                    IconButton(onClick = { playFromFolder(track) }) {
                                        Icon(Icons.Default.PlayArrow, "Reproduzir ${track.title}", tint = Purple)
                                    }
                                }
                            }
                        }
                    }
                    if (visibleFolders.isEmpty() && visibleTracks.isEmpty()) {
                        item {
                            Text(
                                if (folderSearch.isBlank()) "Esta pasta não contém subpastas ou músicas compatíveis."
                                else "Nenhum resultado encontrado.",
                                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }
            }
            if (selectedFolderUris.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF241832)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${selectedFolderUris.size} música(s) selecionada(s)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Adicione à fila ou reproduza a seleção", color = Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onSelectTrack(selectedTracks, 0); selectedFolderUris = emptySet() }, enabled = selectedTracks.isNotEmpty()) {
                            Icon(Icons.Default.PlayArrow, "Reproduzir selecionadas", tint = Purple)
                        }
                        IconButton(onClick = { onAddTracksToQueue(selectedTracks); selectedFolderUris = emptySet() }, enabled = selectedTracks.isNotEmpty()) {
                            Icon(Icons.Default.QueueMusic, "Adicionar à fila", tint = Purple)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onChooseFolder) { Text("Trocar armazenamento", color = Purple, fontSize = 11.sp) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClearFolder) { Text("Desvincular", color = Muted, fontSize = 11.sp) }
            }
        }
    }
}

private data class SavedPlaylist(val name: String, val uris: List<String>)
private fun readPlaylists(prefs: android.content.SharedPreferences): List<SavedPlaylist> {
    val raw = prefs.getString("items", null) ?: return emptyList()
    return runCatching { val a = org.json.JSONArray(raw); (0 until a.length()).map { i -> val o = a.getJSONObject(i); val u = o.getJSONArray("uris"); SavedPlaylist(o.getString("name"), (0 until u.length()).map { u.getString(it) }) } }.getOrDefault(emptyList())
}
private fun writePlaylists(prefs: android.content.SharedPreferences, lists: List<SavedPlaylist>) {
    val a = org.json.JSONArray(); lists.forEach { p -> val u = org.json.JSONArray(); p.uris.forEach { u.put(it) }; a.put(org.json.JSONObject().put("name",p.name).put("uris",u)) }; prefs.edit().putString("items",a.toString()).apply()
}
@Composable
private fun PlaylistScreen(
    tracks: List<AudioTrack>,
    onPlayPlaylist: (List<AudioTrack>, Int) -> Unit,
    onAddToQueue: (List<AudioTrack>) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("pg_music_playlists", android.content.Context.MODE_PRIVATE) }
    var lists by remember { mutableStateOf(readPlaylists(prefs)) }
    var name by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var renameValidationMessage by remember { mutableStateOf<String?>(null) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    var playlistSearch by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    fun save(next: List<SavedPlaylist>) { lists=next; writePlaylists(prefs,next) }
    val orderedLists = lists.filter { it.name.contains(playlistSearch,true) }.sortedBy { it.name.lowercase() }
    Text("Suas playlists",color=Color.White,fontSize=25.sp)
    Text("Listas salvas neste aparelho",color=Muted,fontSize=13.sp)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value=playlistSearch,onValueChange={playlistSearch=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Buscar playlist",color=Muted)},leadingIcon={Icon(Icons.Default.Search,null,tint=Purple)},trailingIcon={if(playlistSearch.isNotEmpty()) IconButton(onClick={playlistSearch=""}){Icon(Icons.Default.Close,"Limpar busca",tint=Muted)}},shape=RoundedCornerShape(12.dp))
    Spacer(Modifier.height(8.dp))
    Button(onClick={creating=true;validationMessage=null},colors=ButtonDefaults.buttonColors(containerColor=Purple)){ Icon(Icons.Default.Add,null,tint=Bg); Text("Criar playlist",color=Bg) }
    if(lists.isEmpty()) Text("Você ainda não criou playlists.",color=Muted)
    else if(orderedLists.isEmpty()) Text("Nenhuma playlist corresponde à busca.",color=Muted)
    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=18.dp)){ items(orderedLists,key={it.name}){ p ->
        val songs=p.uris.distinct().mapNotNull{u->tracks.firstOrNull{it.uri==u}}
        val unavailable=p.uris.size-songs.size
        Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp)){ Column(Modifier.fillMaxWidth().padding(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){ Column(Modifier.weight(1f)){
                Text(p.name,color=Color.White,fontWeight=FontWeight.Bold)
                Text(songs.size.toString()+" músicas disponíveis"+if(songs.any{it.durationMs>0L})" • "+formatTime(songs.sumOf{it.durationMs}) else "",color=Muted,fontSize=12.sp)
                if(unavailable>0) Text("$unavailable arquivos não encontrados",color=Color(0xFFFFB45C),fontSize=11.sp)
            }
                IconButton(onClick={adding=p.name}){Icon(Icons.Default.Add,"Adicionar",tint=Purple)}
                IconButton(onClick={renameText=p.name;renameValidationMessage=null;renaming=p.name}){Icon(Icons.Default.Edit,"Renomear",tint=Purple)}
                IconButton(onClick={deleteTarget=p.name}){Icon(Icons.Default.Delete,"Excluir",tint=Muted)}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick={onPlayPlaylist(songs,0)},enabled=songs.isNotEmpty(),modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=5.dp)) {
                    Icon(Icons.Default.PlayArrow,null); Text("Tocar lista",fontSize=11.sp)
                }
                OutlinedButton(onClick={onAddToQueue(songs)},enabled=songs.isNotEmpty(),modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=5.dp)) {
                    Icon(Icons.Default.QueueMusic,null); Text("Adicionar à fila",fontSize=11.sp)
                }
            }
            songs.forEachIndexed{songIndex,song->Row(verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={onPlayPlaylist(songs,songIndex)},modifier=Modifier.weight(1f)){Icon(Icons.Default.PlayArrow,null,tint=Purple);Column(Modifier.weight(1f)){Text(song.title,color=Color.White,maxLines=1);Text(song.artist,color=Muted,fontSize=11.sp)}}
                IconButton(onClick={save(lists.map{pl->if(pl.name==p.name)pl.copy(uris=pl.uris.filterNot{it==song.uri})else pl})}){Icon(Icons.Default.Close,"Remover da playlist",tint=Muted)}
            }}
            if(songs.isEmpty()) Text(if(unavailable>0)"Os arquivos salvos não estão disponíveis na biblioteca atual." else "Use + para adicionar músicas.",color=Muted,fontSize=12.sp)
        }}
    }}
    if(creating) AlertDialog(onDismissRequest={creating=false;validationMessage=null},title={Text("Nova playlist")},text={Column{
        OutlinedTextField(value=name,onValueChange={name=it;validationMessage=null},label={Text("Nome")},singleLine=true)
        validationMessage?.let{Text(it,color=Color(0xFFFFB45C),fontSize=12.sp)}
    }},confirmButton={TextButton(onClick={
        val n=name.trim()
        when { n.isEmpty()->validationMessage="Digite um nome para a playlist."; lists.any{it.name.equals(n,true)}->validationMessage="Já existe uma playlist com esse nome."; else->{save(lists+SavedPlaylist(n,emptyList()));name="";creating=false;validationMessage=null} }
    }){Text("Criar")}},dismissButton={TextButton(onClick={creating=false;validationMessage=null}){Text("Cancelar")}})
    renaming?.let{oldName->AlertDialog(onDismissRequest={renaming=null},title={Text("Renomear playlist")},text={Column {
        OutlinedTextField(value=renameText,onValueChange={renameText=it;renameValidationMessage=null},label={Text("Novo nome")},singleLine=true)
        renameValidationMessage?.let{Text(it,color=Color(0xFFFFB45C),fontSize=12.sp)}
    }},confirmButton={TextButton(onClick={
        val n=renameText.trim()
        when {
            n.isEmpty() -> renameValidationMessage="Digite um nome para a playlist."
            lists.any{it.name.equals(n,true)&&it.name!=oldName} -> renameValidationMessage="Já existe uma playlist com esse nome."
            else -> { save(lists.map{if(it.name==oldName)it.copy(name=n)else it}); renaming=null }
        }
    }){Text("Salvar")}},dismissButton={TextButton(onClick={renaming=null}){Text("Cancelar")}})}
    deleteTarget?.let { target ->
        AlertDialog(onDismissRequest={deleteTarget=null},title={Text("Excluir playlist?")},text={Text("A playlist \"$target\" será removida. Os arquivos de música não serão apagados.")},confirmButton={TextButton(onClick={save(lists.filterNot{it.name==target});deleteTarget=null}){Text("Excluir")}},dismissButton={TextButton(onClick={deleteTarget=null}){Text("Cancelar")}})
    }
    adding?.let{target->AlertDialog(onDismissRequest={adding=null},title={Text("Adicionar músicas")},text={LazyColumn(Modifier.heightIn(max=400.dp)){items(tracks,key={it.uri}){song->val has=lists.firstOrNull{it.name==target}?.uris?.contains(song.uri)==true;TextButton(enabled=!has,onClick={save(lists.map{p->if(p.name==target&&!p.uris.contains(song.uri))p.copy(uris=p.uris+song.uri)else p})},modifier=Modifier.fillMaxWidth()){Icon(if(has)Icons.Default.Check else Icons.Default.Add,null,tint=Purple);Text(song.title,color=Color.White,maxLines=1)}}}},confirmButton={TextButton(onClick={adding=null}){Text("Concluir")}})}
}
@Composable
private fun SettingsScreen(
    context: android.content.Context,
    player: MediaController?,
    timerMinutes: Int,
    timerRemaining: Long,
    currentTheme: String,
    currentAccent: String,
    compactMiniPlayer: Boolean,
    startScreen: String,
    onAppearanceChange: (String, String) -> Unit,
    onMiniPlayerCompactChange: (Boolean) -> Unit,
    onStartScreenChange: (String) -> Unit,
    onTimerChange: (Int) -> Unit
) {
    var playbackSpeed by remember(player) { mutableFloatStateOf(player?.playbackParameters?.speed ?: 1f) }
     var notifications by remember(context){mutableStateOf(Build.VERSION.SDK_INT<33||ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){notifications=it}
    var showTerms by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    Text("Configurações",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
    Text("Personalize o visual e o comportamento do PG MUSIC.", color=Muted, fontSize=12.sp)
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Palette, null, tint = Purple)
                Spacer(Modifier.width(8.dp))
                Text("Aparência", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Text("Tema do aplicativo", color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("amoled" to "AMOLED", "escuro" to "Escuro", "claro" to "Claro").forEach { (value, label) ->
                    OutlinedButton(onClick = { onAppearanceChange(value, currentAccent) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp)) {
                        Text(label, color = if (currentTheme == value) Purple else Color.White, fontSize = 11.sp)
                    }
                }
            }
            Text("Cor de destaque", color = Muted, fontSize = 12.sp)
            listOf(
                "roxo" to "Roxo", "azul" to "Azul", "verde" to "Verde", "rosa" to "Rosa",
                "ciano" to "Ciano", "laranja" to "Laranja", "vermelho" to "Vermelho", "dourado" to "Dourado"
            ).chunked(4).forEach { colorRow ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colorRow.forEach { (value, label) ->
                        OutlinedButton(onClick = { onAppearanceChange(currentTheme, value) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 1.dp)) {
                            Text(label, color = if (currentAccent == value) Purple else Color.White, fontSize = 10.sp)
                        }
                    }
                }
            }
            Text("As escolhas ficam salvas neste aparelho.", color = Muted, fontSize = 10.sp)
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tela inicial", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("Escolha qual seção abrir quando iniciar o aplicativo.", color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Início", "Pastas", "Fila").forEach { screen ->
                    OutlinedButton(onClick = { onStartScreenChange(screen) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp)) {
                        Text(screen, color = if (startScreen == screen) Purple else Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mini player compacto", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("Mostra capa, controles e uma barra fina de progresso para ocupar menos espaço.", color = Muted, fontSize = 12.sp)
            }
            Switch(checked = compactMiniPlayer, onCheckedChange = onMiniPlayerCompactChange)
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Temporizador de desligamento",color=Color.White,fontWeight=FontWeight.SemiBold)
            Text("Pausa a reprodução automaticamente ao terminar o tempo.",color=Muted,fontSize=12.sp)
            if (timerMinutes > 0) {
                Text("Tempo restante: ${formatTime(timerRemaining * 1000L)}",color=Purple,fontWeight=FontWeight.Bold)
                Text("Programado para ${timerMinutes} minutos",color=Muted,fontSize=11.sp)
            } else Text("Nenhum temporizador ativo",color=Muted,fontSize=12.sp)
            listOf(15,30,45,60,90,120).chunked(3).forEach { rowMinutes ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    rowMinutes.forEach { minutes ->
                        OutlinedButton(onClick={onTimerChange(minutes)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=2.dp)) {
                            Text(if(minutes>=60) "${minutes/60}h" else "${minutes}m",fontSize=11.sp)
                        }
                    }
                }
            }
            TextButton(onClick={onTimerChange(0)},enabled=timerMinutes>0) { Text("Cancelar temporizador",color=Purple) }
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Velocidade de reprodução",color=Color.White,fontWeight=FontWeight.SemiBold)
            Text("Ajuste a velocidade sem alterar a fila.",color=Muted,fontSize=12.sp)
            listOf(0.75f,1f,1.25f,1.5f,1.75f,2f).chunked(3).forEach { rowSpeeds ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    rowSpeeds.forEach { speed ->
                        val label = if(speed==1f) "1x" else "${speed}x"
                        OutlinedButton(onClick={playbackSpeed=speed;player?.setPlaybackSpeed(speed)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=2.dp)) {
                            Text(label,fontSize=11.sp,color=if(playbackSpeed==speed) Purple else Color.White)
                        }
                    }
                }
            }
            Text("Velocidade atual: ${playbackSpeed}x",color=Purple,fontSize=12.sp)
        }
    }
    val crossfadePrefs = remember(context) {
        context.getSharedPreferences("pg_music_crossfade", android.content.Context.MODE_PRIVATE)
    }
    var crossfadeEnabled by remember(context) {
        mutableStateOf(crossfadePrefs.getBoolean("enabled", false))
    }
    var crossfadeDurationMs by remember(context) {
        mutableFloatStateOf(crossfadePrefs.getInt("duration_ms", 5000).toFloat())
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Crossfade", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Mistura o final de uma música com o começo da próxima.", color = Muted, fontSize = 12.sp)
                }
                Switch(
                    checked = crossfadeEnabled,
                    onCheckedChange = {
                        crossfadeEnabled = it
                        crossfadePrefs.edit().putBoolean("enabled", it).apply()
                    }
                )
            }
            Text(
                "Duração da transição: ${(crossfadeDurationMs / 1000f).toInt()} segundos",
                color = Purple,
                fontSize = 12.sp
            )
            Slider(
                value = crossfadeDurationMs,
                onValueChange = { crossfadeDurationMs = it },
                onValueChangeFinished = {
                    crossfadePrefs.edit().putInt("duration_ms", crossfadeDurationMs.toInt()).apply()
                },
                valueRange = 3000f..10000f,
                steps = 6,
                enabled = crossfadeEnabled
            )
            Text(
                "Funciona na reprodução em sequência. Durante o uso aleatório ou repetição de uma faixa, a transição fica desativada para preservar a ordem da fila.",
                color = Muted,
                fontSize = 10.sp
            )
        }
    }

    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.height(12.dp)); Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text("Notificações",color=Color.White,fontWeight=FontWeight.SemiBold);Text("Permita notificações para facilitar o acesso aos controles.",color=Muted,fontSize=12.sp);if(notifications)Text("Permissão concedida",color=Purple) else if(Build.VERSION.SDK_INT>=33)Button(onClick={launcher.launch(Manifest.permission.POST_NOTIFICATIONS)},colors=ButtonDefaults.buttonColors(containerColor=Purple)){Text("Permitir notificações",color=Bg)}}}
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("PG MUSIC", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Sua música, seu ritmo.", color = Muted, fontSize = 12.sp)
            TextButton(onClick = { showTerms = true }) { Icon(Icons.Default.Description, null, tint = Purple); Spacer(Modifier.width(8.dp)); Text("Termos de Uso", color = Purple) }
            TextButton(onClick = { showPrivacy = true }) { Icon(Icons.Default.Security, null, tint = Purple); Spacer(Modifier.width(8.dp)); Text("Privacidade e Segurança", color = Purple) }
            Divider(color = Muted.copy(alpha = 0.2f))
            Text("Criado por", color = Muted, fontSize = 11.sp)
            Text("@gabriel257_", color = Purple, fontWeight = FontWeight.Bold)
            Text("PG MUSIC • versão 0.7.0", color = Muted, fontSize = 10.sp)
        }
    }
    }
    if (showTerms) AlertDialog(
        onDismissRequest = { showTerms = false },
        title = { Text("Termos de Uso") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text("1. Finalidade\nO PG MUSIC é um reprodutor de áudio para arquivos disponíveis no dispositivo Android.\n\n2. Uso permitido\nUse o aplicativo de forma legal e respeite os direitos autorais das músicas reproduzidas. O usuário é responsável pelos arquivos que escolhe acessar.\n\n3. Permissões\nO acesso à biblioteca de áudio e às pastas escolhidas é solicitado para localizar e reproduzir músicas. Você pode gerenciar as permissões nas configurações do Android.\n\n4. Armazenamento\nPlaylists, preferências e configurações são armazenadas localmente no aparelho. Desinstalar o aplicativo ou limpar seus dados pode apagar essas informações.\n\n5. Disponibilidade\nO aplicativo é fornecido como está. Compatibilidade de formatos e recursos de áudio pode variar conforme o dispositivo e a versão do Android.\n\n6. Atualizações\nEstes termos podem ser atualizados em versões futuras do PG MUSIC.")
            }
        },
        confirmButton = { TextButton(onClick = { showTerms = false }) { Text("Fechar", color = Purple) } }
    )
    if (showPrivacy) AlertDialog(
        onDismissRequest = { showPrivacy = false },
        title = { Text("Privacidade e Segurança") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text("1. Dados pessoais\nO PG MUSIC não exige cadastro e não solicita nome, e-mail ou telefone.\n\n2. Arquivos de áudio\nO aplicativo acessa os arquivos de áudio autorizados pelo usuário para exibir a biblioteca e reproduzir músicas.\n\n3. Dados locais\nPlaylists, pasta selecionada e preferências são guardadas no armazenamento privado do aplicativo no próprio aparelho.\n\n4. Compartilhamento\nO aplicativo não envia sua biblioteca musical, playlists ou configurações para servidores e não possui conta ou sincronização em nuvem.\n\n5. Segurança\nO acesso à biblioteca depende das permissões concedidas pelo Android. O seletor de pastas do sistema permite escolher quais pastas o aplicativo pode acessar. Proteja também o acesso ao seu aparelho.\n\n6. Limites\nA segurança do dispositivo, backups do Android e aplicativos de terceiros está fora do controle do PG MUSIC.\n\n7. Contato\nDúvidas e sugestões: Instagram @gabriel257_.")
            }
        },
        confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Fechar", color = Purple) } }
    )
}
@Composable
private fun EqualizerScreen(context: android.content.Context) {
    val prefs = remember(context) { context.getSharedPreferences("pg_music_equalizer", android.content.Context.MODE_PRIVATE) }
    val statusPrefs = remember(context) { context.getSharedPreferences("pg_music_equalizer_status", android.content.Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var effectAvailable by remember { mutableStateOf(statusPrefs.getBoolean("available", false)) }
    var effectBands by remember { mutableStateOf(statusPrefs.getInt("bands", 0)) }
    var effectMessage by remember { mutableStateOf(statusPrefs.getString("message", "Aguardando a sessão de áudio do player…") ?: "Aguardando a sessão de áudio do player…") }
    DisposableEffect(statusPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { shared, _ ->
            effectAvailable = shared.getBoolean("available", false)
            effectBands = shared.getInt("bands", 0)
            effectMessage = shared.getString("message", "Aguardando a sessão de áudio do player…") ?: "Aguardando a sessão de áudio do player…"
        }
        statusPrefs.registerOnSharedPreferenceChangeListener(listener)
        listener.onSharedPreferenceChanged(statusPrefs, null)
        onDispose { statusPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val bands = remember { mutableStateListOf<Float>().apply { repeat(10) { add(prefs.getFloat("band_" + it, 0f)) } } }
    val labels = listOf("31 Hz","62 Hz","125 Hz","250 Hz","500 Hz","1 kHz","2 kHz","4 kHz","8 kHz","16 kHz")
    val presets = listOf(
        "Flat" to listOf(0f,0f,0f,0f,0f,0f,0f,0f,0f,0f),
        "Graves" to listOf(5f,5f,4f,3f,1f,0f,0f,0f,0f,0f),
        "Agudos" to listOf(0f,0f,0f,0f,0f,1f,2f,4f,5f,5f),
        "Vocal" to listOf(-2f,-1f,0f,2f,4f,4f,3f,1f,-1f,-2f),
        "Rock" to listOf(4f,3f,1f,-1f,-2f,1f,3f,4f,4f,3f),
        "Pop" to listOf(-1f,1f,3f,4f,2f,0f,1f,2f,3f,2f),
        "Clássico" to listOf(3f,2f,1f,1f,-1f,-1f,0f,2f,3f,4f),
        "Jazz" to listOf(3f,2f,1f,2f,-1f,1f,2f,3f,3f,2f),
        "Eletrônica" to listOf(5f,4f,2f,0f,-2f,1f,3f,4f,4f,3f),
        "Dance" to listOf(5f,4f,1f,0f,0f,2f,4f,5f,5f,4f),
        "Acústico" to listOf(2f,3f,2f,1f,0f,1f,2f,3f,2f,1f),
        "Podcast" to listOf(-4f,-2f,0f,3f,4f,4f,3f,1f,0f,-1f),
        "Noturno" to listOf(2f,1f,0f,-1f,-2f,-1f,1f,2f,1f,0f),
        "Bass+" to listOf(7f,6f,4f,2f,0f,0f,0f,0f,-1f,-2f),
        "Treble+" to listOf(-2f,-1f,0f,0f,0f,1f,3f,5f,6f,6f)
    )
    fun saveBand(index: Int, value: Float) {
        bands[index] = value.coerceIn(-12f, 12f)
        prefs.edit().putFloat("band_" + index, bands[index]).putBoolean("enabled", true).apply()
        enabled = true
    }
    fun applyPreset(values: List<Float>) {
        values.forEachIndexed { index, value -> bands[index] = value }
        val edit = prefs.edit().putBoolean("enabled", true)
        values.forEachIndexed { index, value -> edit.putFloat("band_" + index, value) }
        edit.apply()
        enabled = true
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("MESA DE SOM", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Seu som sob controle.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
            Text("Faders verticais, LEDs de ganho e ajuste fino por frequência.", color = Muted, fontSize = 12.sp)
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17111F)), shape = RoundedCornerShape(22.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Purple.copy(alpha = 0.45f))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("CURVA DE FREQUÊNCIA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                        Text("Prévia dos seus ajustes", color = Muted, fontSize = 10.sp)
                    }
                    Text(
                        when {
                            !enabled -> "DESLIGADO"
                            effectAvailable -> "APLICADO"
                            else -> "AGUARDANDO"
                        },
                        color = when {
                            !enabled -> Muted
                            effectAvailable -> Color(0xFFB9FF8A)
                            else -> Color(0xFFFFB45C)
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    if (effectAvailable && effectBands > 0) "$effectMessage • $effectBands bandas disponíveis" else effectMessage,
                    color = if (effectAvailable) Color(0xFFB9FF8A) else Muted,
                    fontSize = 10.sp
                )
                Row(Modifier.fillMaxWidth().height(92.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                    bands.forEachIndexed { index, gain ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0D0B12), RoundedCornerShape(5.dp)), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth(0.62f).height(if (enabled) (12f + ((gain + 12f) / 24f) * 58f).dp else 12.dp).background(Brush.verticalGradient(listOf(Color(0xFFB58AFF), Purple, Color(0xFF54268A))), RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)))
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(listOf("31","62","125","250","500","1k","2k","4k","8k","16k")[index], color = Muted, fontSize = 7.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Purple.copy(alpha = 0.22f))) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Equalizador de 10 bandas", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Ajuste individual de −12 a +12 dB", color = Muted, fontSize = 12.sp)
                }
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    prefs.edit().putBoolean("enabled", it).apply()
                })
            }
            val activePreset = presets.firstOrNull { (_, values) -> values.indices.all { kotlin.math.abs(values[it] - bands[it]) < 0.05f } }?.first ?: "Personalizado"
            Text("Perfil: $activePreset", color = Muted, fontSize = 11.sp)
            Text("PERFIS DE SOM", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            presets.chunked(4).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    group.forEach { (name, values) ->
                        val selected = values.indices.all { kotlin.math.abs(values[it] - bands[it]) < 0.05f }
                        OutlinedButton(
                            onClick = { applyPreset(values) },
                            modifier = Modifier.weight(1f).height(38.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Purple else Muted.copy(alpha = 0.28f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (selected) Purple else Color.White),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                        ) { Text(name, fontSize = 10.sp, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
                    }
                    repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("GRAVES • MÉDIOS • AGUDOS", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            listOf("Graves" to (0..3), "Médios" to (4..6), "Agudos" to (7..9)).forEach { (name, range) ->
                val average = range.map { bands[it] }.average().toFloat()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = Muted, fontSize = 12.sp, modifier = Modifier.width(58.dp))
                    Slider(
                        value = average,
                        onValueChange = { value ->
                            range.forEach { bands[it] = value }
                            val edit = prefs.edit().putBoolean("enabled", true)
                            range.forEach { edit.putFloat("band_" + it, value) }
                            edit.apply()
                            enabled = true
                        },
                        valueRange = -12f..12f,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    )
                    Text("%+.0f dB".format(average), color = Purple, fontSize = 10.sp, modifier = Modifier.width(48.dp))
                }
            }
            val strongestBoost = bands.maxOrNull() ?: 0f
            if (enabled && strongestBoost >= 8f) {
                Text("Atenção: reforço elevado pode causar distorção. Reduza os ganhos se ouvir estalos ou som áspero.", color = Color(0xFFFFB45C), fontSize = 11.sp)
            }
            Divider(color = Muted.copy(alpha = 0.25f))
            // Mixing-console layout: one vertical fader and gain LEDs per frequency band.
            Text("CANAIS • FADERS DE 10 BANDAS", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("Arraste cada controle para cima ou para baixo. Os LEDs mostram o ganho definido.", color = Muted, fontSize = 10.sp)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Top
            ) {
                labels.forEachIndexed { index, label ->
                    val ledCount = (((bands[index] + 12f) / 24f) * 10f).toInt().coerceIn(0, 10)
                    Column(
                        Modifier.width(76.dp).background(Color(0xFF100D16), RoundedCornerShape(11.dp))
                            .border(1.dp, Purple.copy(alpha = 0.22f), RoundedCornerShape(11.dp))
                            .padding(horizontal = 5.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("%+.1f".format(bands[index]), color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Row(
                            Modifier.height(154.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier.height(132.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
                            ) {
                                repeat(10) { led ->
                                    val active = led < ledCount
                                    val ledColor = when {
                                        led >= 8 -> Color(0xFFFF5757)
                                        led >= 6 -> Color(0xFFFFC247)
                                        else -> Color(0xFF59F28A)
                                    }
                                    Box(
                                        Modifier.width(5.dp).height(9.dp)
                                            .background(if (active && enabled) ledColor else ledColor.copy(alpha = 0.13f), RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                            VerticalMasterFader(
                                value = (bands[index] + 12f) / 24f,
                                onValueChange = { saveBand(index, it * 24f - 12f) }
                            )
                        }
                        Text("GAIN", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("−12 dB", color = Muted, fontSize = 9.sp)
                Text("0 dB", color = Muted, fontSize = 9.sp)
                Text("+12 dB", color = Muted, fontSize = 9.sp)
            }
            Text("O ajuste é aplicado ao áudio do PG MUSIC quando o equalizador do Android é compatível. A quantidade de bandas pode variar por aparelho.", color = Muted, fontSize = 10.sp)
            TextButton(onClick = {
                for (i in 0 until 10) bands[i] = 0f
                val edit = prefs.edit().putBoolean("enabled", false)
                for (i in 0 until 10) edit.putFloat("band_" + i, 0f)
                edit.apply()
                enabled = false
            }) { Text("Redefinir equalizador", color = Purple) }
        }
        }
    }
}

@Composable
private fun VerticalMasterFader(value: Float, onValueChange: (Float) -> Unit) {
    val fraction = value.coerceIn(0f, 1f)
    androidx.compose.foundation.Canvas(
        modifier = Modifier.width(54.dp).height(150.dp).pointerInput(Unit) {
            fun update(y: Float) {
                onValueChange((1f - (y / size.height).coerceIn(0f, 1f)))
            }
            detectTapGestures { update(it.y) }
        }.pointerInput(Unit) {
            detectDragGestures { change, _ ->
                change.consume()
                onValueChange(1f - (change.position.y / size.height).coerceIn(0f, 1f))
            }
        }
    ) {
        val centerX = size.width / 2f
        val top = 8.dp.toPx()
        val bottom = size.height - 8.dp.toPx()
        drawLine(Color(0xFF51445F), Offset(centerX, top), Offset(centerX, bottom), strokeWidth = 7.dp.toPx())
        for (step in 0..10) {
            val y = bottom - (bottom - top) * step / 10f
            drawLine(Color(0xFF8D7A9E), Offset(centerX - 12.dp.toPx(), y), Offset(centerX - 7.dp.toPx(), y), strokeWidth = 1.dp.toPx())
        }
        val thumbY = bottom - (bottom - top) * fraction
        drawLine(Purple, Offset(centerX, thumbY), Offset(centerX, bottom), strokeWidth = 7.dp.toPx())
        drawRoundRect(Color(0xFFE8D8FF), Offset(centerX - 17.dp.toPx(), thumbY - 6.dp.toPx()), androidx.compose.ui.geometry.Size(34.dp.toPx(), 12.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        drawRoundRect(Purple, Offset(centerX - 17.dp.toPx(), thumbY - 6.dp.toPx()), androidx.compose.ui.geometry.Size(34.dp.toPx(), 12.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
    }
}
@Composable
private fun AudioDiagnosticScreen(context: android.content.Context, isPlaying: Boolean, audioLevelLeft: Float, audioLevelRight: Float) {
    val prefs = remember(context) { context.getSharedPreferences("pg_music_equalizer", android.content.Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var bands by remember { mutableStateOf((0 until 10).map { prefs.getFloat("band_" + it, 0f) }) }
    var snapshot by remember { mutableStateOf(AudioDiagnosticSnapshot(0f, 0f, 0L, 0L, 0L)) }
    var peakHold by remember { mutableFloatStateOf(0f) }
    var clippedTotal by remember { mutableLongStateOf(0L) }
    var nearLimitTotal by remember { mutableLongStateOf(0L) }
    var analyzedTotal by remember { mutableLongStateOf(0L) }
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            enabled = prefs.getBoolean("enabled", false)
            bands = (0 until 10).map { prefs.getFloat("band_" + it, 0f) }
            if (isPlaying) {
                snapshot = AudioDiagnosticMetrics.takeSnapshot()
                peakHold = maxOf(peakHold * 0.92f, snapshot.peak)
                clippedTotal += snapshot.clippedSamples
                nearLimitTotal += snapshot.nearLimitSamples
                analyzedTotal += snapshot.totalSamples
            }
            delay(if (isPlaying) 1500L else 3000L)
        }
    }
    val activeBands = if (enabled) bands else List(10) { 0f }
    val maxBoost = activeBands.maxOrNull() ?: 0f
    val boosted = activeBands.count { it >= 6f }
    val peakDb = if (snapshot.peak > 0f) 20.0 * kotlin.math.log10(snapshot.peak.toDouble()) else -60.0
    val rmsDb = if (snapshot.rms > 0f) 20.0 * kotlin.math.log10(snapshot.rms.toDouble()) else -60.0
    val clipping = snapshot.clippedSamples > 0
    val nearLimit = snapshot.nearLimitSamples > 0
    val eqRisk = maxBoost >= 9f || boosted >= 3
    Text("ANÁLISE DO SOM", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
    Text("Análise de áudio", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text("Monitore o sinal e acompanhe os níveis durante a reprodução.", color = Muted, fontSize = 13.sp)
    Spacer(Modifier.height(14.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF21172F)), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(12.dp), color = Purple.copy(alpha = 0.16f), modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.GraphicEq, null, tint = Purple, modifier = Modifier.size(27.dp)) }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("STATUS DO SINAL", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        when { clipping -> "Clipping digital detectado"; nearLimit -> "Sinal perto do limite"; eqRisk -> "Atenção ao equalizador"; isPlaying && snapshot.totalSamples > 0 -> "Sinal em análise"; isPlaying -> "Aguardando sinal"; else -> "Reprodução pausada" },
                        color = if (clipping) Color(0xFFFF7777) else if (eqRisk || nearLimit) Color(0xFFFFB45C) else Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(if (clipping || nearLimit || eqRisk) Icons.Default.Warning else Icons.Default.CheckCircle, null, tint = if (clipping) Color(0xFFFF7777) else Purple)
            }
            Spacer(Modifier.height(18.dp))
            Text("NÍVEL DE PICO", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("%.1f".format(peakDb), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(5.dp))
                Text("dBFS", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { peakHold.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Purple, trackColor = Bg)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("RMS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("%.1f".format(rmsDb), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("dBFS", color = Purple, fontSize = 10.sp)
                    }
                }
                Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("AMOSTRAS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(snapshot.totalSamples.toString(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("analisadas", color = Purple, fontSize = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Equalizador", color = Muted, fontSize = 12.sp)
                Text(if (enabled) "ATIVADO" else "DESATIVADO", color = if (enabled) Purple else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101019)), shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Purple.copy(alpha = 0.45f))) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("VU METER • LED EM TEMPO REAL", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LedLevelMeter("L", audioLevelLeft)
                    Spacer(Modifier.height(6.dp))
                    Text(if (audioLevelLeft > 0.0001f) "%.1f dBFS".format(20.0 * kotlin.math.log10(audioLevelLeft.toDouble())) else "−60 dBFS", color = Muted, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isPlaying) "SINAL ATIVO" else "PAUSADO", color = if (isPlaying) Color(0xFF71F58B) else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    NeonEqualizer(isPlaying = isPlaying)
                    Text("ESTÉREO", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LedLevelMeter("R", audioLevelRight)
                    Spacer(Modifier.height(6.dp))
                    Text(if (audioLevelRight > 0.0001f) "%.1f dBFS".format(20.0 * kotlin.math.log10(audioLevelRight.toDouble())) else "−60 dBFS", color = Muted, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Os LEDs acompanham o pico real do áudio PCM recebido pelo analisador.", color = Muted, fontSize = 10.sp)
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("INDICADORES DE SINAL", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("Próximas do limite", color = Muted, fontSize = 11.sp); Text(snapshot.nearLimitSamples.toString(), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                Column { Text("Clipping (≥ 0 dBFS)", color = Muted, fontSize = 11.sp); Text(snapshot.clippedSamples.toString(), color = if (clipping) Color(0xFFFF7777) else Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            Text("Medição digital do sinal PCM; não representa uma medição física do alto-falante.", color = Muted, fontSize = 11.sp)
        }
    }
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Relatório e recomendações", color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Pico máximo recente: " + "%.2f".format(peakHold * 100f) + "% da escala PCM.", color = Muted, fontSize = 13.sp)
            Text("Amostras próximas do limite desde que abriu esta tela: $nearLimitTotal", color = Muted, fontSize = 13.sp)
            Text("Amostras acima da escala desde que abriu esta tela: $clippedTotal", color = Muted, fontSize = 13.sp)
            Text("Total de amostras analisadas nesta sessão: $analyzedTotal", color = Muted, fontSize = 13.sp)
            if (snapshot.totalSamples > 0) {
                val nearPct = snapshot.nearLimitSamples.toDouble() * 100.0 / snapshot.totalSamples
                Text("Percentual próximo do limite nesta janela: " + "%.4f".format(nearPct) + "%", color = Muted, fontSize = 12.sp)
            }
            if (clipping || nearLimit || eqRisk) {
                Text("• Reduza os reforços do equalizador e teste novamente.", color = Muted, fontSize = 13.sp)
                Text("• Se houver aspereza ou estalos, reduza o volume de saída.", color = Muted, fontSize = 13.sp)
            } else {
                Text("• Não foram observadas amostras próximas do limite nesta janela.", color = Muted, fontSize = 13.sp)
                Text("• Evite grandes reforços de ganho para preservar margem de pico.", color = Muted, fontSize = 13.sp)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { confirmReset = true }) { Text("Zerar relatório", color = Purple) }
        TextButton(onClick = {
            val report = "PG MUSIC — Análise de áudio\\nPico recente: %.2f dBFS\\nRMS: %.2f dBFS\\nAmostras próximas do limite: %d\\nAmostras acima de 0 dBFS: %d\\nTotal analisado nesta sessão: %d\\nEqualizador: %s\\n\\nA análise mede PCM no pipeline e não confirma distorção física do alto-falante.".format(
                peakDb, rmsDb, nearLimitTotal, clippedTotal, analyzedTotal, if (enabled) "ativado" else "desativado"
            )
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "PG MUSIC — Análise de áudio"); putExtra(Intent.EXTRA_TEXT, report) }
            context.startActivity(Intent.createChooser(send, "Compartilhar relatório"))
        }) { Text("Compartilhar relatório", color = Purple) }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Zerar relatório?") },
        text = { Text("As métricas acumuladas nesta sessão serão apagadas.") },
        confirmButton = { TextButton(onClick = {
            AudioDiagnosticMetrics.reset()
            snapshot = AudioDiagnosticSnapshot(0f, 0f, 0L, 0L, 0L)
            peakHold = 0f
            clippedTotal = 0L
            nearLimitTotal = 0L
            analyzedTotal = 0L
            confirmReset = false
        }) { Text("Zerar") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } }
    )
    Text("A medição acompanha PCM processado pelo pipeline do player; formatos em passthrough/offload podem não passar pelo analisador. Clipping digital no sinal não comprova distorção física do alto-falante ou fone.", color = Muted, fontSize = 11.sp)
}

@Composable
private fun QueueScreen(player: MediaController?, tracks: List<AudioTrack>) {
    var queue by remember { mutableStateOf(emptyList<MediaItem>()) }
    var currentQueueIndex by remember { mutableIntStateOf(-1) }
    var confirmClear by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }

    DisposableEffect(player) {
        val active = player
        if (active == null) {
            queue = emptyList()
            currentQueueIndex = -1
            shuffleEnabled = false
            repeatMode = Player.REPEAT_MODE_OFF
            return@DisposableEffect onDispose { }
        }
        fun syncQueue() {
            queue = (0 until active.mediaItemCount).map { active.getMediaItemAt(it) }
            currentQueueIndex = active.currentMediaItemIndex
            shuffleEnabled = active.shuffleModeEnabled
            repeatMode = active.repeatMode
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncQueue()
            }
        }
        active.addListener(listener)
        syncQueue()
        onDispose { active.removeListener(listener) }
    }

    fun mediaItem(track: AudioTrack): MediaItem = MediaItem.Builder()
        .setUri(Uri.parse(track.uri))
        .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder()
            .setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build())
        .build()

    Column(Modifier.fillMaxSize()) {
    Text("Fila de reprodução", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Text("${queue.size} faixa(s) • ${if (currentQueueIndex >= 0) "posição ${currentQueueIndex + 1}" else "nenhuma tocando"}", color = Muted, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { player?.shuffleModeEnabled = !shuffleEnabled }, enabled = queue.size > 1) {
            Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(4.dp)); Text("Aleatório")
        }
        OutlinedButton(onClick = {
            player?.let { it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            } }
        }, enabled = queue.isNotEmpty()) {
            Icon(if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, null)
            Spacer(Modifier.width(4.dp))
            Text(when (repeatMode) { Player.REPEAT_MODE_ALL -> "Repetir fila"; Player.REPEAT_MODE_ONE -> "Repetir faixa"; else -> "Sem repetir" })
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { if (currentQueueIndex > 0) player?.removeMediaItems(0, currentQueueIndex) }, enabled = currentQueueIndex > 0) {
            Text("Remover anteriores", color = Purple, fontSize = 11.sp)
        }
        TextButton(onClick = { if (currentQueueIndex >= 0) player?.seekToDefaultPosition(currentQueueIndex) }, enabled = currentQueueIndex >= 0) {
            Text("Ir para atual", color = Purple, fontSize = 11.sp)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { confirmClear = true }, enabled = queue.isNotEmpty()) {
            Icon(Icons.Default.DeleteSweep, null, tint = Purple); Text("Limpar", color = Purple)
        }
    }
    Spacer(Modifier.height(6.dp))
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 18.dp)) {
        item { Text("TOCANDO E A SEGUIR", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        if (queue.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("A fila está vazia.", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Adicione uma faixa ou toda a biblioteca abaixo.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        itemsIndexed(queue, key = { index, item -> (item.localConfiguration?.uri?.toString() ?: "queue") + "-$index" }) { index, item ->
            val uri = item.localConfiguration?.uri?.toString()
            val track = tracks.firstOrNull { it.uri == uri }
            val title = track?.title ?: item.mediaMetadata.title?.toString() ?: "Faixa indisponível"
            val artist = track?.artist ?: item.mediaMetadata.artist?.toString() ?: "Artista desconhecido"
            Card(
                colors = CardDefaults.cardColors(containerColor = if (index == currentQueueIndex) Color(0xFF302044) else Panel),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                onClick = { player?.seekToDefaultPosition(index); player?.play() }
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (index == currentQueueIndex) Icons.Default.VolumeUp else Icons.Default.MusicNote, null, tint = Purple)
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(artist + if (index == currentQueueIndex) " • Tocando agora" else "", color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                    Column {
                        IconButton(onClick = { player?.moveMediaItem(index, index - 1) }, enabled = index > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Mover para cima", tint = if (index > 0) Purple else Muted)
                        }
                        IconButton(onClick = { player?.moveMediaItem(index, index + 1) }, enabled = index < queue.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Mover para baixo", tint = if (index < queue.lastIndex) Purple else Muted)
                        }
                    }
                    IconButton(onClick = { player?.removeMediaItem(index) }) {
                        Icon(Icons.Default.Close, "Remover da fila", tint = Muted)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Text("ADICIONAR DA BIBLIOTECA", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("Escolha uma faixa ou acrescente todas as músicas que ainda não estão na fila.", color = Muted, fontSize = 11.sp)
            OutlinedButton(onClick = {
                val existing = (0 until (player?.mediaItemCount ?: 0)).mapNotNull { player?.getMediaItemAt(it)?.localConfiguration?.uri?.toString() }.toSet()
                val newItems = tracks.filterNot { it.uri in existing }.map(::mediaItem)
                if (newItems.isNotEmpty()) player?.addMediaItems(newItems)
            }, enabled = player != null && tracks.any { track ->
                (0 until (player?.mediaItemCount ?: 0)).none { player?.getMediaItemAt(it)?.localConfiguration?.uri?.toString() == track.uri }
            }) {
                Icon(Icons.Default.PlaylistAdd, null); Spacer(Modifier.width(6.dp)); Text("Adicionar biblioteca sem duplicar")
            }
        }
        items(tracks, key = { "library-${it.uri}" }) { track ->
            val alreadyQueued = queue.any { it.localConfiguration?.uri?.toString() == track.uri }
            TextButton(
                onClick = { if (!alreadyQueued) player?.addMediaItem(mediaItem(track)) },
                enabled = player != null && !alreadyQueued
            ) {
                Icon(Icons.Default.Add, null, tint = Purple)
                Column(Modifier.weight(1f)) {
                    Text(track.title, color = Color.White, maxLines = 1)
                    Text(track.artist, color = Muted, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Limpar fila?") },
        text = { Text("Todas as faixas serão removidas da sequência de reprodução.") },
        confirmButton = { TextButton(onClick = { player?.clearMediaItems(); confirmClear = false }) { Text("Limpar fila") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } }
    )
}

@Composable
private fun SimpleScreen(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Text(title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text(description, color = Muted, fontSize = 14.sp)
    Spacer(Modifier.height(24.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Purple, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(14.dp))
            Text("Em desenvolvimento", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}


private fun collectFolderAudioTracks(
    context: android.content.Context,
    root: DocumentFile
): List<AudioTrack> {
    val supportedExtensions = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "3gp", "amr")
    val found = ArrayList<AudioTrack>()
    val visitedDirectories = HashSet<String>()
    val maxDepth = 16
    val maxTracks = 4000

    fun visit(directory: DocumentFile, depth: Int) {
        if (depth > maxDepth || found.size >= maxTracks) return
        if (!visitedDirectories.add(directory.uri.toString())) return

        // Read each directory only once and classify its children in one pass.
        val audioFiles = ArrayList<DocumentFile>()
        val childDirectories = ArrayList<DocumentFile>()
        val children = directory.listFiles()
        for (child in children) {
            if (found.size + audioFiles.size >= maxTracks) break
            runCatching {
                when {
                    child.isDirectory -> childDirectories.add(child)
                    child.isFile -> {
                        val name = child.name ?: return@runCatching
                        val extension = name.substringAfterLast('.', "").lowercase()
                        // Known audio extensions avoid an expensive provider MIME lookup.
                        val isAudio = extension in supportedExtensions ||
                            (child.type ?: context.contentResolver.getType(child.uri).orEmpty()).startsWith("audio/")
                        if (isAudio) audioFiles.add(child)
                    }
                }
            }
        }

        audioFiles.sortBy { it.name.orEmpty().lowercase() }
        for (file in audioFiles) {
            if (found.size >= maxTracks) break
            runCatching {
                val name = file.name ?: return@runCatching
                found.add(
                    AudioTrack(
                        file.uri.toString(),
                        name.substringBeforeLast('.').ifBlank { name },
                        "Artista desconhecido",
                        "Álbum desconhecido"
                    )
                )
            }
        }

        childDirectories.sortBy { it.name.orEmpty().lowercase() }
        for (child in childDirectories) {
            if (found.size >= maxTracks) break
            runCatching { visit(child, depth + 1) }
        }
    }

    // Root access errors propagate; inaccessible child folders are skipped safely.
    visit(root, 0)
    return found
}

private suspend fun loadAudioTracks(
    context: android.content.Context,
    folderUri: Uri?
): List<AudioTrack> = withContext(Dispatchers.IO) {
    val found = mutableListOf<AudioTrack>()
    if (folderUri == null) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM
        )
        val audioCollections = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.getExternalVolumeNames(context).map { MediaStore.Audio.Media.getContentUri(it) }
        } else listOf(collection)
        var failedCollections = 0
        audioCollections.forEach { audioCollection ->
            val succeeded = runCatching {
                val cursor = context.contentResolver.query(
                    audioCollection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
                ) ?: throw IllegalStateException("O provedor de mídia não retornou a biblioteca.")
                cursor.use {
                    val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    while (it.moveToNext()) {
                        val id = it.getLong(idCol)
                        val mediaUri = Uri.withAppendedPath(audioCollection, id.toString())
                        val metadata = readAudioMetadata(
                            context,
                            mediaUri,
                            it.getString(titleCol)?.takeIf(String::isNotBlank) ?: "Faixa sem título",
                            it.getString(artistCol)?.takeIf(String::isNotBlank) ?: "Artista desconhecido",
                            it.getString(albumCol)?.takeIf(String::isNotBlank) ?: "Álbum desconhecido"
                        )
                        found.add(
                            AudioTrack(
                                mediaUri.toString(),
                                metadata.first,
                                metadata.second,
                                metadata.third,
                                metadata.fourth,
                                metadata.fifth
                            )
                        )
                    }
                }
            }.isSuccess
            if (!succeeded) failedCollections++
        }
        if (audioCollections.isNotEmpty() && failedCollections == audioCollections.size) {
            throw IllegalStateException("Não foi possível consultar a biblioteca de áudio do Android.")
        }
    } else {
        // Read only files directly inside the selected root. Subfolders are browsed
        // on demand in FolderScreen; recursively scanning an entire storage tree
        // here can exhaust memory or stall/close the app on large music libraries.
        val root = DocumentFile.fromTreeUri(context, folderUri)
            ?: throw IllegalStateException("Não foi possível abrir a pasta selecionada.")
        val supportedExtensions = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "3gp", "amr")
        for (child in root.listFiles()) {
            // Ignore an individual document that becomes unavailable or cannot be read;
            // one damaged file must not prevent the rest of the selected folder loading.
            runCatching {
                if (!child.isFile) return@runCatching
                val name = child.name ?: "Faixa sem título"
                val extension = name.substringAfterLast('.', "").lowercase()
                val mime = child.type ?: context.contentResolver.getType(child.uri).orEmpty()
                if (!mime.startsWith("audio/") && extension !in supportedExtensions) return@runCatching
                val metadata = readAudioMetadata(
                    context, child.uri, name.substringBeforeLast('.').ifBlank { name },
                    "Artista desconhecido", "Álbum desconhecido"
                )
                found.add(AudioTrack(child.uri.toString(), metadata.first, metadata.second, metadata.third, metadata.fourth, metadata.fifth))
            }
        }
    }
    found.distinctBy { it.uri }.sortedBy { it.title.lowercase() }
}

private fun readAudioMetadata(
    context: android.content.Context,
    uri: Uri,
    fallbackTitle: String,
    fallbackArtist: String,
    fallbackAlbum: String
): QuadrupleAudioMetadata {
    var title = fallbackTitle
    var artist = fallbackArtist
    var album = fallbackAlbum
    var genre = "Gênero desconhecido"
    var durationMs = 0L
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: title
        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: artist
        album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: album
        genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE) ?: genre
        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
    } finally {
        runCatching { retriever.release() }
    }
    return QuadrupleAudioMetadata(title, artist, album, genre, durationMs)
}

private data class QuadrupleAudioMetadata(
    val first: String, val second: String, val third: String, val fourth: String, val fifth: Long
)

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
