package com.kaan.melo

import com.kaan.melo.feature.home.HomeScreen
import com.kaan.melo.feature.downloads.DownloadsScreen
import com.kaan.melo.feature.library.LibraryScreen
import com.kaan.melo.feature.settings.SettingsScreen
import com.kaan.melo.ui.components.*
import com.kaan.melo.player.FullPlayerScreen

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity
import android.widget.Toast
import com.kaan.melo.data.LocalAudioImporter
import com.kaan.melo.feature.library.LibraryViewModel
import com.kaan.melo.feature.library.LibraryViewModelFactory
import com.kaan.melo.feature.home.HomeViewModel
import com.kaan.melo.feature.downloads.DownloadViewModel
import com.kaan.melo.feature.downloads.DownloadViewModelFactory
import com.kaan.melo.player.PlayerViewModel
import com.kaan.melo.player.PlayerViewModelFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kaan.melo.data.ArtworkResolver
import com.kaan.melo.data.LibraryBackup
import com.kaan.melo.ui.components.TrackArtwork
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kaan.melo.data.local.DownloadedTrack
import com.kaan.melo.data.local.MeloDatabase
import com.kaan.melo.download.DownloadScheduler
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal var Background = Color(0xFF09090F)
internal var SurfaceDark = Color(0xFF171722)
internal var Accent = Color(0xFF9B7BFF)
internal var Muted = Color(0xFF9291A3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences("durka_settings", MODE_PRIVATE)
        setContent {
            var themeMode by remember { mutableStateOf(preferences.getString("theme_mode", "dark") ?: "dark") }
            MeloTheme(themeMode) { MeloApp(themeMode = themeMode, onThemeModeChange = { selected ->
                themeMode = selected
                preferences.edit().putString("theme_mode", selected).apply()
            }) }
        }
    }
}

@Composable
private fun MeloTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = themeMode == "dark" || themeMode == "amoled" || isSystemInDarkTheme()
    Background = when {
        themeMode == "amoled" -> Color.Black
        dark -> Color(0xFF09090F)
        else -> Color(0xFFF5F5F8)
    }
    SurfaceDark = when {
        themeMode == "amoled" -> Color(0xFF09090F)
        dark -> Color(0xFF171722)
        else -> Color.White
    }
    Accent = if (dark) Color(0xFF9B7BFF) else Color(0xFF6542B8)
    Muted = if (dark) Color(0xFF9291A3) else Color(0xFF666675)
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            background = Background, surface = SurfaceDark, primary = Accent,
            secondary = Color(0xFFC4B4FF)
        ) else lightColorScheme(
            background = Background, surface = SurfaceDark, primary = Accent,
            secondary = Color(0xFF8062CC)
        ),
        content = content
    )
}

@Composable
private fun MeloApp(themeMode: String, onThemeModeChange: (String) -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appContainer = remember { (context.applicationContext as DurkaApplication).container }
    val database = remember { appContainer.database }
    var settingsStatus by remember { mutableStateOf<String?>(null) }
    val importAudioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) coroutineScope.launch {
            runCatching { LocalAudioImporter.import(context, database, uris) }
                .onSuccess { result ->
                    Toast.makeText(
                        context,
                        "${result.imported} eklendi, ${result.skipped} zaten vardı, ${result.failed} başarısız",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .onFailure {
                    Toast.makeText(context, "Dosyalar içe aktarılamadı.", Toast.LENGTH_LONG).show()
                }
        }
    }

    var audioSessionId by remember { mutableIntStateOf(context.getSharedPreferences("durka_settings", android.content.Context.MODE_PRIVATE).getInt("audio_session_id", 0)) }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) coroutineScope.launch {
            settingsStatus = "Yedek oluşturuluyor..."
            runCatching { withContext(Dispatchers.IO) { LibraryBackup.export(context, database, uri) } }
                .onSuccess { settingsStatus = "Yedek başarıyla oluşturuldu." }
                .onFailure { settingsStatus = "Yedek oluşturulamadı: " + (it.message ?: "Bilinmeyen hata") }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) coroutineScope.launch {
            settingsStatus = "Yedek geri yükleniyor..."
            runCatching { withContext(Dispatchers.IO) { LibraryBackup.restore(context, database, uri) } }
                .onSuccess { settingsStatus = "Yedek geri yüklendi. Cihazda bulunmayan şarkı dosyaları geri yüklenmez." }
                .onFailure { settingsStatus = "Yedek geri yüklenemedi: " + (it.message ?: "Dosya geçersiz") }
        }
    }
    var player by remember { mutableStateOf<MediaController?>(null) }
    val controllerFuture = remember(context) {
        MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, MeloPlaybackService::class.java))
        ).buildAsync()
    }
    LaunchedEffect(player) {
        while (true) {
            audioSessionId = context.getSharedPreferences("durka_settings", android.content.Context.MODE_PRIVATE).getInt("audio_session_id", 0)
            kotlinx.coroutines.delay(500)
        }
    }
    DisposableEffect(controllerFuture) {
        controllerFuture.addListener(
            {
                runCatching { controllerFuture.get() }.onSuccess { player = it }
            },
            ContextCompat.getMainExecutor(context)
        )
        onDispose { MediaController.releaseFuture(controllerFuture) }
    }
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = remember(database) { LibraryViewModelFactory(appContainer.libraryRepository) }
    )
    val tracks by libraryViewModel.tracks.collectAsState()
    val playerViewModel: PlayerViewModel = viewModel(
        factory = remember(database) { PlayerViewModelFactory(appContainer.libraryRepository) }
    )
    val playerUiState by playerViewModel.uiState.collectAsState()
    val playingTrackId = playerUiState.currentTrackId
    val isPlaying = playerUiState.isPlaying
    val downloadViewModel: DownloadViewModel = viewModel(
        factory = remember(appContainer) { DownloadViewModelFactory(appContainer.workManager) }
    )
    val jobs by downloadViewModel.jobs.observeAsState(initial = emptyList())
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"
    var showFullPlayer by remember { mutableStateOf(false) }
    var vehicleMode by remember { mutableStateOf(false) }
    val homeViewModel: HomeViewModel = viewModel()
    val homeState by homeViewModel.uiState.collectAsState()
    LaunchedEffect(vehicleMode) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (vehicleMode) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    var message by remember { mutableStateOf<String?>(null) }
    val playlists by libraryViewModel.playlists.collectAsState()
    var selectedLibrarySection by remember { mutableStateOf("Şarkılar") }
    var libraryQuery by remember { mutableStateOf("") }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var selectedPlaylistTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val artworkLookupAttempts = remember { mutableSetOf<Long>() }
    LaunchedEffect(selectedPlaylistId) {
        val id = selectedPlaylistId
        if (id == null) selectedPlaylistTrackIds = emptySet()
        else libraryViewModel.observePlaylistTrackIds(id).collect { ids ->
            selectedPlaylistTrackIds = ids
        }
    }

    LaunchedEffect(tracks) {
        tracks.filter { it.artworkUrl.isNullOrBlank() && artworkLookupAttempts.add(it.id) }
            .forEach { track ->
                val artwork = withContext(Dispatchers.IO) {
                    runCatching { ArtworkResolver.findArtwork(track.title, track.artist) }.getOrNull()
                }
                if (!artwork.isNullOrBlank()) libraryViewModel.updateArtwork(track.id, artwork)
            }
    }

    DisposableEffect(player, playerViewModel) {
        playerViewModel.bind(player)
        onDispose { playerViewModel.bind(null) }
    }

    LaunchedEffect(Unit) {
        runCatching { appContainer.workManager.pruneWork() }
    }

    fun playTrack(track: DownloadedTrack) {
        val activePlayer = player ?: return
        if (!File(track.localPath).isFile) {
            coroutineScope.launch {
                libraryViewModel.removeMissingTrack(track.id)
            }
            message = "Bu şarkının dosyası bulunamadı; kütüphaneden kaldırıldı."
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && context is android.app.Activity) {
            ActivityCompat.requestPermissions(context, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1002)
        }
        if (playingTrackId == track.id) {
            if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play()
        } else {
            playerViewModel.selectTrack(track.id)
            val playableTracks = tracks.filter { File(it.localPath).isFile }
            if (playableTracks.isEmpty()) {
                message = "Çalınabilir müzik dosyası bulunamadı."
                return
            }
            val queue = playableTracks.map { item ->
                val metadata = MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist ?: "Durka")
                    .apply { item.artworkUrl?.let { setArtworkUri(android.net.Uri.parse(it)) } }
                    .build()
                MediaItem.Builder()
                    .setMediaId(item.id.toString())
                    .setUri(android.net.Uri.fromFile(File(item.localPath)))
                    .setMediaMetadata(metadata)
                    .build()
            }
            val startIndex = playableTracks.indexOfFirst { it.id == track.id }
            if (startIndex < 0) {
                message = "Şarkı oynatma kuyruğuna eklenemedi."
                return
            }
            runCatching {
                activePlayer.setMediaItems(queue, startIndex, 0L)
                activePlayer.prepare()
                activePlayer.play()
            }.onFailure {
                message = "Şarkı başlatılamadı. Dosya biçimini kontrol et."
            }
        }
    }

    Scaffold(
        containerColor = Background,
        floatingActionButton = {
            if (!showFullPlayer && !vehicleMode) {
                ExtendedFloatingActionButton(
                    onClick = { vehicleMode = true },
                    icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                    text = { Text("Araç modu") },
                    containerColor = Color(0xFF392B5D),
                    contentColor = Color.White
                )
            }
        },
        bottomBar = {
            if (!showFullPlayer && !vehicleMode) Column {
                val currentTrack = tracks.firstOrNull { it.id == playingTrackId }
                if (currentTrack != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)
                            .background(Color(0xFF28203F), RoundedCornerShape(15.dp))
                            .clickable { showFullPlayer = true }.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(currentTrack.artworkUrl, Modifier.size(42.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(currentTrack.title, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                            Text(currentTrack.artist ?: "Bilinmeyen sanatçı", color = Muted, fontSize = 11.sp, maxLines = 1)
                        }
                        IconButton(onClick = {
                            player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
                        }) {
                            Icon(Icons.Default.Shuffle, "Karıştır", tint = if (player?.shuffleModeEnabled == true) Accent else Muted)
                        }
                        IconButton(onClick = {
                            player?.let {
                                it.repeatMode = when (it.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            }
                        }) {
                            Icon(
                                if (player?.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                "Tekrar",
                                tint = if (player?.repeatMode != Player.REPEAT_MODE_OFF) Accent else Muted
                            )
                        }
                        IconButton(onClick = { player?.let { if (it.isPlaying) it.pause() else it.play() } }) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Oynat/Duraklat", tint = Accent)
                        }
                        IconButton(onClick = { player?.seekToNextMediaItem() }) {
                            Icon(Icons.Default.SkipNext, "Sonraki", tint = Color.White)
                        }
                    }
                }
                NavigationBar(containerColor = SurfaceDark) {
                val tabs = listOf(
                    Triple("home", "Keşfet", Icons.Default.Explore),
                    Triple("downloads", "İndirmeler", Icons.Default.Download),
                    Triple("library", "Kütüphane", Icons.Default.LibraryMusic),
                    Triple("settings", "Ayarlar", Icons.Default.Settings)
                )
                tabs.forEach { (route, label, icon) ->
                    NavigationBarItem(
                        selected = currentRoute == route,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            indicatorColor = Accent.copy(alpha = 0.16f),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
                }
            }
        }
    ) { padding ->
        if (vehicleMode) {
            val currentIndex = tracks.indexOfFirst { it.id == playingTrackId }
            val currentTrack = tracks.getOrNull(currentIndex)
            val nextTrack = tracks.getOrNull(currentIndex + 1)
            VehicleModeScreen(
                player = player,
                currentTrack = currentTrack,
                nextTrack = nextTrack,
                isPlaying = isPlaying,
                onPrevious = { if (player?.hasPreviousMediaItem() == true) player?.seekToPreviousMediaItem() },
                onPlayPause = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
                onNext = { if (player?.hasNextMediaItem() == true) player?.seekToNextMediaItem() },
                onExit = { vehicleMode = false }
            )
        } else if (showFullPlayer) {
            val currentTrack = tracks.firstOrNull { it.id == playingTrackId }
            FullPlayerScreen(
                player = player,
                title = player?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: currentTrack?.title ?: "Şimdi çalıyor",
                artist = player?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: currentTrack?.artist ?: "Bilinmeyen sanatçı",
                isPlaying = isPlaying,
                artworkUrl = currentTrack?.artworkUrl ?: player?.mediaMetadata?.artworkUri?.toString(),
                audioSessionId = audioSessionId,
                sleepTimerMinutes = playerUiState.sleepTimerMinutes,
                onSetSleepTimer = playerViewModel::setSleepTimer,
                onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                onBack = { showFullPlayer = false }
            )
        } else NavHost(navController = navController, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(
                modifier = Modifier.fillMaxSize(),
                link = homeState.link,
                onLinkChange = { homeViewModel.onLinkChanged(it); message = null },
                title = homeState.title,
                onTitleChange = homeViewModel::onTitleChanged,
                onAnalyze = { homeViewModel.analyze { message = it } },
                playlistTitle = homeState.playlistTitle,
                playlistItems = homeState.playlistItems,
                resolvingPlaylist = homeState.resolvingPlaylist,
                onDownloadAllPlaylist = {
                    val playlistItems = homeState.playlistItems
                    coroutineScope.launch {
                        var queued = 0
                        var alreadyQueued = 0
                        playlistItems.forEach { track ->
                            if (DownloadScheduler.enqueue(context, track.url, track.title, track.artist)) alreadyQueued++
                            else queued++
                        }
                        message = if (alreadyQueued > 0) {
                            "$queued yeni parça eklendi, $alreadyQueued parça zaten kuyruktaydı."
                        } else "$queued parça indirme kuyruğuna eklendi."
                        navController.navigate("downloads") { launchSingleTop = true }
                    }
                },
                onDownloadPlaylistTrack = { track ->
                    coroutineScope.launch {
                        val duplicate = DownloadScheduler.enqueue(
                            context = context,
                            url = track.url,
                            title = track.title,
                            artist = track.artist
                        )
                        message = if (duplicate) "Bu parça zaten indirme kuyruğunda." else "${track.title} indirme kuyruğuna eklendi."
                        navController.navigate("downloads") { launchSingleTop = true }
                    }
                },
                onDownload = {
                    coroutineScope.launch {
                        val duplicate = DownloadScheduler.enqueue(
                            context = context,
                            url = homeState.link.trim(),
                            title = if (homeState.source == com.kaan.melo.core.links.MusicSource.YOUTUBE) "Bilinmeyen parça" else homeState.title.ifBlank { homeState.link.substringAfterLast('/').substringBefore('?').ifBlank { "Durka parçası" } }
                        )
                        message = if (duplicate) "Bu bağlantı zaten indirme kuyruğunda." else "İndirme kuyruğa eklendi. Durumunu İndirmeler sekmesinden takip edebilirsin."
                        navController.navigate("downloads") { launchSingleTop = true }
                    }
                },
                onOpenSource = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(homeState.link.trim())))
                    }.onFailure {
                        message = "Bağlantı açılamadı. İlgili uygulamanın yüklü olduğundan emin ol."
                    }
                },
                message = message,
                source = homeState.source
            ) }
            composable("downloads") { DownloadsScreen(
                Modifier.fillMaxSize(),
                jobs,
                onCancel = { job -> downloadViewModel.cancel(job.id) },
                onRetry = { job ->
                    val url = job.inputData.getString(com.kaan.melo.download.DirectAudioDownloadWorker.KEY_URL)
                    val title = job.inputData.getString(com.kaan.melo.download.DirectAudioDownloadWorker.KEY_TITLE)
                    val artist = job.inputData.getString(com.kaan.melo.download.DirectAudioDownloadWorker.KEY_ARTIST)
                    if (!url.isNullOrBlank() && !title.isNullOrBlank()) {
                        coroutineScope.launch {
                            runCatching { DownloadScheduler.enqueue(context, url, title, artist) }
                                .onFailure { settingsStatus = "İndirme yeniden başlatılamadı." }
                        }
                    } else {
                        settingsStatus = "Bu indirme için kaynak bilgisi bulunamadı."
                    }
                }
            ) }
            composable("library") { LibraryScreen(
                modifier = Modifier.fillMaxSize(),
                tracks = tracks,
                playingTrackId = playingTrackId,
                isPlaying = isPlaying,
                playlists = playlists,
                selectedPlaylistId = selectedPlaylistId,
                selectedPlaylistTrackIds = selectedPlaylistTrackIds,
                libraryQuery = libraryQuery,
                onLibraryQueryChange = { libraryQuery = it },
                selectedLibrarySection = selectedLibrarySection,
                onSectionChange = { selectedLibrarySection = it },
                onSelectPlaylist = { selectedPlaylistId = it },
                onCreatePlaylistClick = { showCreatePlaylist = true },
                onAddToPlaylist = { playlistId, trackId ->
                    libraryViewModel.addTrackToPlaylist(playlistId, trackId)
                },
                onDeletePlaylist = { id ->
                    libraryViewModel.deletePlaylist(id)
                    if (selectedPlaylistId == id) selectedPlaylistId = null
                },
                onPlay = ::playTrack,
                onImportLocalFiles = { importAudioLauncher.launch(arrayOf("audio/*")) },
                onShare = { track ->
                    runCatching {
                        val file = File(track.localPath)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = track.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Şarkıyı paylaş"))
                    }.onFailure {
                        Toast.makeText(context, "Şarkı paylaşılamadı.", Toast.LENGTH_SHORT).show()
                    }
                },
                onBulkDelete = { ids ->
                    if (ids.isNotEmpty()) {
                        val selected = tracks.filter { it.id in ids }
                        if (playingTrackId != null && playingTrackId in ids) {
                            player?.stop()
                            playerViewModel.clearSelection()
                        }
                        libraryViewModel.deleteTracks(selected)
                    }
                },
                onRemoveFromPlaylist = { playlistId, trackId ->
                    libraryViewModel.removeTrackFromPlaylist(playlistId, trackId)
                },
                onDelete = { track ->
                    if (playingTrackId == track.id) {
                        player?.stop()
                        playerViewModel.clearSelection()
                    }
                    libraryViewModel.deleteTrack(track)
                }
            ) }
            composable("settings") { SettingsScreen(
                modifier = Modifier.fillMaxSize(),
                statusMessage = settingsStatus,
                onExportBackup = { exportBackupLauncher.launch("durka-yedek.json") },
                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/json")) },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            ) }
        }
    }
    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false; newPlaylistName = "" },
            title = { Text("Yeni çalma listesi") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    label = { Text("Liste adı") },
                    colors = fieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotEmpty()) libraryViewModel.createPlaylist(name)
                    showCreatePlaylist = false
                    newPlaylistName = ""
                }) { Text("Oluştur") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false; newPlaylistName = "" }) { Text("İptal") } }
        )
    }

}

