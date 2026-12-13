package com.tgdrive.app.playback

import android.app.Activity
import android.content.ComponentName
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.tgdrive.app.transfer.LibraryItem
import kotlinx.coroutines.delay
import java.io.File

/** What to play: the tapped file and, for music, the songs that follow it. */
data class MediaRequest(
    val startId: Long,
    val queueIds: List<Long>,
    val isVideo: Boolean,
)

@Composable
fun MediaPlayerScreen(
    request: MediaRequest,
    itemsById: Map<Long, LibraryItem>,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val resume = remember { ResumeStore(context) }
    val latestItems by rememberUpdatedState(itemsById)
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var failed by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(itemsById[request.startId]?.name ?: "") }

    ImmersiveMode(enabled = request.isVideo)

    // Connect to the player that lives in PlaybackService.
    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        var connected: MediaController? = null
        future.addListener({
            connected = try {
                future.get()
            } catch (e: Exception) {
                null
            }
            controller = connected
            if (connected == null) failed = true
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            connected?.let { c ->
                resume.save(c)
                // Video stops when you leave; music keeps playing in the background.
                if (request.isVideo) c.pause()
            }
            MediaController.releaseFuture(future)
        }
    }

    // Start playing once connected (unless this very file is already playing).
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        val queue = request.queueIds.mapNotNull { latestItems[it] }.filter { it.localPath != null }
        if (queue.isEmpty()) {
            failed = true
            return@LaunchedEffect
        }
        val startIndex = queue.indexOfFirst { it.messageId == request.startId }.coerceAtLeast(0)
        val start = queue[startIndex]
        if (c.mediaItemCount > 0 && c.currentMediaItem?.mediaId == start.messageId.toString()) {
            c.play()
        } else {
            c.setMediaItems(queue.map(::toMediaItem), startIndex, resume.get(start.messageId))
            c.prepare()
            c.play()
        }
    }

    // Remember the position every few seconds ("continue watching").
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            delay(5_000)
            resume.save(c)
        }
    }

    // Keep the title in sync as the music queue moves on.
    DisposableEffect(controller) {
        val c = controller
        val listener = object : Player.Listener {
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                mediaMetadata.title?.toString()?.let { title = it }
            }
        }
        c?.addListener(listener)
        c?.mediaMetadata?.title?.toString()?.let { title = it }
        onDispose { c?.removeListener(listener) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    if (!request.isVideo) {
                        // For music keep the controls on screen all the time.
                        controllerShowTimeoutMs = 0
                        controllerHideOnTouch = false
                    }
                }
            },
            update = { it.player = controller },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
        if (!request.isVideo) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
            )
        }
        if (failed) {
            Text(
                text = "Could not start the player.",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color(0x66000000)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Close", color = Color.White) }
            if (request.isVideo) {
                Text(title, color = Color.White, maxLines = 1, modifier = Modifier.padding(end = 16.dp))
            }
        }
    }
}

private fun toMediaItem(item: LibraryItem): MediaItem =
    MediaItem.Builder()
        .setMediaId(item.messageId.toString())
        .setUri(Uri.fromFile(File(item.localPath!!)))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(item.name).build())
        .build()

/** Hides the status and navigation bars (swipe from the edge to bring them back). */
@Composable
fun ImmersiveMode(enabled: Boolean) {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(enabled) {
        val insets = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (enabled) {
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { insets.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
