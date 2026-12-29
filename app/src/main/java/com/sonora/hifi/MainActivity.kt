package com.sonora.hifi

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.hifi.data.Track
import com.sonora.hifi.ui.NavTab
import com.sonora.hifi.ui.SonoraViewModel
import com.sonora.hifi.ui.components.MiniPlayerDock
import com.sonora.hifi.ui.screens.*
import com.sonora.hifi.ui.theme.*

class MainActivity : ComponentActivity() {
    private val vm: SonoraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            SonoraTheme {
                val state by vm.state.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var moreTarget by remember { mutableStateOf<Pair<Track, String?>?>(null) }

                LaunchedEffect(state.statusMessage) {
                    state.statusMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                        vm.clearToast()
                    }
                }

                // SAF multi audio file picker (FLAC, WAV, ALAC, M4A, OGG, MP3...)
                val filePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenMultipleDocuments()
                ) { uris ->
                    if (uris.isNotEmpty()) vm.importLocalUris(uris)
                }

                // Runtime permission launcher for MediaStore scanning & notifications
                val permLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    if (results.values.any { it }) vm.scanDeviceLibrary()
                    else vm.showToast("Cần quyền đọc âm thanh để quét nhạc trên điện thoại.")
                }

                val onScanDevice: () -> Unit = {
                    if (vm.hasAudioPermission()) {
                        vm.scanDeviceLibrary()
                    } else {
                        val perms = mutableListOf<String>()
                        if (Build.VERSION.SDK_INT >= 33) {
                            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                        }
                        permLauncher.launch(perms.toTypedArray())
                    }
                }

                val onPickFiles: () -> Unit = {
                    filePicker.launch(arrayOf("audio/*", "application/octet-stream"))
                }

                Box(modifier = Modifier.fillMaxSize().background(ObsidianBase)) {
                    Scaffold(
                        containerColor = ObsidianBase,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Column(modifier = Modifier.background(ObsidianVoid).navigationBarsPadding()) {
                                state.currentTrack?.let { cur ->
                                    val prog = if (state.durationMs > 0L) state.positionMs.toFloat() / state.durationMs.toFloat() else 0f
                                    MiniPlayerDock(
                                        track = cur,
                                        isPlaying = state.isPlaying,
                                        progress = prog,
                                        onOpenFull = { vm.openNowPlaying(true) },
                                        onPlayPause = { vm.togglePlayPause() },
                                        onNext = { vm.playNext() }
                                    )
                                }
                                NavigationBar(
                                    containerColor = ObsidianVoid,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.height(64.dp)
                                ) {
                                    listOf(
                                        NavTab.HOME to Icons.Rounded.Home,
                                        NavTab.LIBRARY to Icons.Rounded.LibraryMusic,
                                        NavTab.SOURCES to Icons.Rounded.CloudQueue,
                                        NavTab.PLAYLISTS to Icons.AutoMirrored.Rounded.QueueMusic,
                                        NavTab.SETTINGS to Icons.Rounded.Settings
                                    ).forEach { (tab, icon) ->
                                        NavigationBarItem(
                                            selected = state.activeTab == tab,
                                            onClick = { vm.setTab(tab) },
                                            icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(21.dp)) },
                                            label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Champagne,
                                                selectedTextColor = Champagne,
                                                unselectedIconColor = Ash,
                                                unselectedTextColor = Ash,
                                                indicatorColor = ChampagneSoft
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding()) {
                            when (state.activeTab) {
                                NavTab.HOME -> HomeScreen(state, vm, onPickFiles) { t, pl -> moreTarget = t to pl }
                                NavTab.LIBRARY -> LibraryScreen(state, vm, onPickFiles, onScanDevice) { t, pl -> moreTarget = t to pl }
                                NavTab.SOURCES -> SourcesScreen(state, vm, onPickFiles, onScanDevice)
                                NavTab.PLAYLISTS -> PlaylistsScreen(state, vm) { t, pl -> moreTarget = t to pl }
                                NavTab.SETTINGS -> SettingsScreen(state, vm)
                            }
                        }
                    }

                    // Fullscreen Now Playing overlay
                    AnimatedVisibility(
                        visible = state.showNowPlaying,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it }
                    ) {
                        NowPlayingOverlay(state = state, vm = vm)
                    }

                    // Track action dialog (add to playlist / remove / delete)
                    moreTarget?.let { (track, plId) ->
                        AlertDialog(
                            onDismissRequest = { moreTarget = null },
                            containerColor = ObsidianCard,
                            title = { Text(track.title, color = Alabaster, maxLines = 1) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${track.artist} · ${track.specBadge()}", color = Pewter, fontSize = 12.sp)
                                    Spacer(Modifier.height(6.dp))
                                    TextButton(onClick = {
                                        vm.playTrack(track)
                                        vm.openNowPlaying(true, subTab = 3)
                                        moreTarget = null
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Xem thông số tệp", color = Alabaster)
                                    }
                                    state.playlists.forEach { pl ->
                                        TextButton(onClick = {
                                            vm.addTrackToPlaylist(pl.id, track.id)
                                            moreTarget = null
                                        }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Thêm vào \"${pl.name}\"", color = Champagne)
                                        }
                                    }
                                    if (plId != null) {
                                        TextButton(onClick = {
                                            vm.removeTrackFromPlaylist(plId, track.id)
                                            moreTarget = null
                                        }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Gỡ khỏi playlist này", color = StatusWarn)
                                        }
                                    } else {
                                        TextButton(onClick = {
                                            vm.deleteTrack(track.id)
                                            moreTarget = null
                                        }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Xoá khỏi thư viện", color = StatusErr)
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { moreTarget = null }) { Text("Đóng", color = Pewter) }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri -> vm.importLocalUris(listOf(uri)) }
        }
    }
}
