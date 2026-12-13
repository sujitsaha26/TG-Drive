package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tgdrive.app.playback.ImmersiveMode
import com.tgdrive.app.transfer.LibraryItem
import java.io.File

/**
 * Full-screen photos: swipe left/right for the next photo, pinch or double-tap to zoom.
 * A photo that is not on the phone yet is downloaded automatically when you reach it.
 */
@Composable
fun PhotoViewer(
    ids: List<Long>,
    startIndex: Int,
    itemsById: Map<Long, LibraryItem>,
    onDownload: (LibraryItem) -> Unit,
    onClose: () -> Unit,
) {
    ImmersiveMode(enabled = true)
    if (ids.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, ids.lastIndex)) { ids.size }
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) { zoomed = false }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !zoomed,
            key = { ids[it] },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            PhotoPage(
                item = itemsById[ids[page]],
                isCurrent = pagerState.currentPage == page,
                onDownload = onDownload,
                onZoomChanged = { zoomed = it },
            )
        }
        val currentName = itemsById[ids[pagerState.currentPage]]?.name ?: ""
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color(0x66000000)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Close", color = Color.White) }
            Text(
                "${pagerState.currentPage + 1} / ${ids.size}  $currentName",
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
    }
}

@Composable
private fun PhotoPage(
    item: LibraryItem?,
    isCurrent: Boolean,
    onDownload: (LibraryItem) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    when {
        item == null -> CenterMessage("This photo is no longer in the list.")
        item.localPath != null -> ZoomableImage(File(item.localPath), onZoomChanged)
        else -> {
            // Fetch it as soon as this page is the one on screen.
            LaunchedEffect(isCurrent, item.messageId) {
                if (isCurrent && item.progress == null && item.error == null) onDownload(item)
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val progress = item.progress
                    if (item.error != null) {
                        Text(item.error, color = Color.White)
                        OutlinedButton(onClick = { onDownload(item) }) { Text("Try again") }
                    } else if (progress != null) {
                        Text("Downloading ${(progress * 100).toInt()}%", color = Color.White)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text("Loading...", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Pinch and drag only take over from the pager while zoomed in (or while two fingers are down),
 * so a one-finger swipe at normal size still moves to the next photo.
 */
@Composable
private fun ZoomableImage(file: File, onZoomChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val multiTouch = event.changes.size > 1
                        if (multiTouch || scale > 1f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val newScale = (scale * zoom).coerceIn(1f, 6f)
                            val maxX = size.width * (newScale - 1f) / 2f
                            val maxY = size.height * (newScale - 1f) / 2f
                            scale = newScale
                            offset = if (newScale <= 1f) {
                                Offset.Zero
                            } else {
                                Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            }
                            onZoomChanged(newScale > 1f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(file).size(3000).build(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}
