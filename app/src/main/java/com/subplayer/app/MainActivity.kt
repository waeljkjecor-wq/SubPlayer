package com.subplayer.app

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var future: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        App(controller)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        future = f
        f.addListener({
            controller = try { f.get() } catch (e: Exception) { null }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
        super.onStop()
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Browse(val forSync: Boolean) : Screen
    data object Player : Screen
    data class Sync(val track: Track) : Screen
}

@Composable
fun App(controller: MediaController?) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var folder by remember { mutableStateOf(prefs.folder) }
    var folderTitle by remember { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var stack by remember { mutableStateOf(listOf<Screen>(Screen.Home)) }
    var nowTitle by remember { mutableStateOf<String?>(null) }

    fun go(s: Screen) { stack = stack + s }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }

    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            val rw = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val ok = runCatching { ctx.contentResolver.takePersistableUriPermission(uri, rw) }.isSuccess
            if (!ok) runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            prefs.folder = uri
            folder = uri
        }
    }

    LaunchedEffect(folder, reloadKey) {
        val f = folder ?: return@LaunchedEffect
        loading = true
        val (list, title) = withContext(Dispatchers.IO) { scanFolder(ctx, f) to folderName(ctx, f) }
        tracks = list
        folderTitle = title
        loading = false
    }

    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            nowTitle = c.currentMediaItem?.mediaMetadata?.title?.toString()
            delay(1000)
        }
    }

    fun play(index: Int) {
        val c = controller ?: return
        if (index !in tracks.indices) return
        val items = tracks.map { it.toMediaItem() }
        val same = c.mediaItemCount == items.size &&
            (0 until c.mediaItemCount).all { c.getMediaItemAt(it).mediaId == items[it].mediaId }
        if (same) {
            if (c.currentMediaItemIndex != index) c.seekTo(index, 0L)
        } else {
            c.setMediaItems(items, index, 0L)
            c.prepare()
        }
        c.play()
        go(Screen.Player)
    }

    BackHandler(enabled = stack.size > 1) { back() }

    when (val s = stack.last()) {
        Screen.Home -> HomeScreen(
            folderTitle = if (folder == null) null else (folderTitle ?: "المجلد المختار"),
            tracks = tracks,
            loading = loading,
            nowPlaying = nowTitle,
            onPickFolder = { picker.launch(folder) },
            onBrowse = { go(Screen.Browse(forSync = false)) },
            onResume = { go(Screen.Player) },
            onSync = { go(Screen.Browse(forSync = true)) }
        )
        is Screen.Browse -> BrowseScreen(
            tracks = tracks,
            loading = loading,
            hasFolder = folder != null,
            forSync = s.forSync,
            onBack = { back() },
            onPickFolder = { picker.launch(folder) },
            onOpen = { play(it) },
            onSync = { go(Screen.Sync(it)) }
        )
        Screen.Player -> PlayerScreen(
            controller = controller,
            tracks = tracks,
            prefs = prefs,
            onBack = { back() }
        )
        is Screen.Sync -> SyncScreen(
            track = s.track,
            controller = controller,
            folder = folder,
            onSaved = { reloadKey++ },
            onBack = { back() }
        )
    }
}
