package com.kesepain.kemoapp.ui.screens.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import com.kesepain.kemoapp.data.repo.FilePreviewPayload
import com.kesepain.kemoapp.data.repo.FilePreviewTooLarge
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.LoadingButton
import com.kesepain.kemoapp.ui.components.SafeMarkdown
import com.kesepain.kemoapp.ui.components.fileGlyph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.FileInputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilePreviewDialog(file: RemoteFile, actions: FileActions, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, dragHandle = { BottomSheetDefaults.DragHandle() }) {
        RemoteFilePreview(file, actions, onDismiss)
    }
}

@Composable
internal fun RemoteFilePreview(file: RemoteFile, actions: FileActions, onDismiss: (() -> Unit)? = null) {
    var preview by remember(file) { mutableStateOf<FilePreviewPayload?>(null) }
    var issue by remember(file) { mutableStateOf<Int?>(null) }
    var attempt by remember(file) { mutableIntStateOf(0) }
    LaunchedEffect(file, attempt) {
        issue = null
        preview = null
        var loaded: FilePreviewPayload? = null
        try {
            loaded = actions.read(file)
            preview = loaded
            awaitCancellation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            issue = previewIssue(failure, file.name)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { loaded?.file?.delete() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onDismiss == null) {
                Spacer(Modifier.weight(1f))
            } else {
                KemoIcon(fileGlyph(file.name, preview?.mimeType.orEmpty()), null, Modifier.padding(end = 8.dp).size(20.dp))
                Text(file.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
            }
            val downloading = "download:${file.key}" in actions.pendingKeys
            LoadingButton(onClick = { actions.download(file) }, loading = downloading) {
                if (!downloading) {
                    KemoIcon(KemoGlyph.Download, null, Modifier.padding(end = 6.dp).size(18.dp), tint = LocalContentColor.current)
                }
                Text(stringResource(R.string.download))
            }
            if (onDismiss != null) IconButton(onClick = onDismiss) { KemoIcon(KemoGlyph.Close, stringResource(R.string.close)) }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            val data = preview
            val message = issue
            when {
                data != null -> FilePreviewContent(data, file.name)
                message != null -> Column(
                    Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                    if (message in setOf(R.string.knowledge_preview_failed, R.string.knowledge_preview_office_failed)) {
                        TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
                    }
                }
                else -> CircularProgressIndicator(Modifier.padding(24.dp))
            }
        }
    }
}

internal fun previewIssue(failure: Exception, name: String): Int = when {
    failure is FilePreviewTooLarge -> R.string.knowledge_preview_too_large
    failure is BridgeHttpException && failure.code == "artifact_not_granted" -> R.string.file_not_granted
    failure is BridgeHttpException && failure.code == "capability_not_granted" -> R.string.reference_not_exposed
    failure is BridgeHttpException && failure.status in setOf(404, 410) -> R.string.knowledge_preview_missing
    failure is BridgeHttpException && failure.status == 413 -> R.string.knowledge_preview_too_large
    failure is BridgeHttpException && failure.status in setOf(400, 415, 500, 502, 503) &&
        name.substringAfterLast('.', "").lowercase() in OFFICE_EXTENSIONS -> R.string.knowledge_preview_office_failed
    failure is BridgeHttpException && failure.status in setOf(400, 415) -> R.string.preview_external_hint
    else -> R.string.knowledge_preview_failed
}

private val OFFICE_EXTENSIONS = setOf("doc", "docx", "ppt", "pptx", "odt", "odp", "xls", "xlsx", "ods", "rtf")

@Composable
private fun FilePreviewContent(preview: FilePreviewPayload, name: String) {
    when {
        preview.mimeType == "application/pdf" -> PdfPreview(preview, name)
        preview.mimeType.startsWith("image/") -> ImagePreview(preview, name)
        preview.mimeType.startsWith("audio/") -> AudioPreview(preview)
        preview.mimeType.startsWith("video/") -> VideoPreview(preview)
        preview.mimeType.startsWith("text/") -> SelectionContainer {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                if (name.substringAfterLast('.').lowercase() in setOf("md", "markdown")) {
                    SafeMarkdown(preview.text, streaming = false, modifier = Modifier.fillMaxWidth(), compact = true, loadRemoteImages = false)
                } else Text(preview.text.ifEmpty { stringResource(R.string.file_preview_empty) }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        else -> Text(stringResource(R.string.preview_external_hint), Modifier.padding(24.dp))
    }
}

@Composable
private fun AudioPreview(preview: FilePreviewPayload) {
    val file = preview.file
    var player by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(file) { mutableStateOf(false) }
    var failed by remember(file) { mutableStateOf(false) }
    var position by remember(file) { mutableIntStateOf(0) }
    var duration by remember(file) { mutableIntStateOf(0) }
    DisposableEffect(file) {
        val value = MediaPlayer()
        try {
            FileInputStream(file).use { value.setDataSource(it.fd) }
            value.setOnPreparedListener {
                player = it
                duration = it.duration.coerceAtLeast(0)
            }
            value.setOnErrorListener { _, _, _ ->
                failed = true
                player = null
                playing = false
                true
            }
            value.setOnCompletionListener {
                playing = false
                position = duration
            }
            value.prepareAsync()
        } catch (failure: Exception) {
            failed = true
        }
        onDispose { value.release() }
    }
    LaunchedEffect(player, playing) {
        while (playing) {
            position = player?.currentPosition ?: 0
            delay(250)
        }
    }
    if (failed) {
        Text(stringResource(R.string.media_preview_failed), Modifier.padding(24.dp))
    } else if (player == null) {
        CircularProgressIndicator()
    } else Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                player?.let {
                    if (it.isPlaying) it.pause() else {
                        if (position >= duration && duration > 0) it.seekTo(0)
                        it.start()
                    }
                    playing = it.isPlaying
                }
            }) {
                KemoIcon(
                    if (playing) KemoGlyph.Pause else KemoGlyph.Play,
                    stringResource(if (playing) R.string.media_pause else R.string.media_play),
                )
            }
            Text("${formatMediaTime(position)} / ${formatMediaTime(duration)}")
        }
        if (duration > 0) Slider(
            value = position.coerceIn(0, duration).toFloat(),
            onValueChange = {
                position = it.toInt()
                player?.seekTo(position)
            },
            valueRange = 0f..duration.toFloat(),
        )
    }
}

@Composable
private fun VideoPreview(preview: FilePreviewPayload) {
    val file = preview.file
    var ready by remember(file) { mutableStateOf(false) }
    var failed by remember(file) { mutableStateOf(false) }
    var view by remember(file) { mutableStateOf<VideoView?>(null) }
    var playing by remember(file) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            failed -> Text(stringResource(R.string.media_video_preview_failed))
            ready -> IconButton(onClick = {
                view?.let {
                    if (it.isPlaying) it.pause() else it.start()
                    playing = it.isPlaying
                }
            }) {
                KemoIcon(
                    if (playing) KemoGlyph.Pause else KemoGlyph.Play,
                    stringResource(if (playing) R.string.media_pause else R.string.media_play),
                )
            }
            else -> CircularProgressIndicator(Modifier.padding(24.dp))
        }
        key(file) {
            AndroidView(
                factory = { context ->
                    VideoView(context).apply {
                        val controller = MediaController(context)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { seekTo(1); ready = true }
                        setOnCompletionListener { playing = false }
                        setOnErrorListener { _, _, _ -> failed = true; true }
                        setVideoPath(file.absolutePath)
                        view = this
                    }
                },
                onRelease = { it.stopPlayback() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 168.dp, max = 380.dp),
            )
        }
    }
}

private fun formatMediaTime(milliseconds: Int): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return "%d:%02d".format(java.util.Locale.US, seconds / 60, seconds % 60)
}

@Composable
private fun ImagePreview(preview: FilePreviewPayload, name: String) {
    var image by remember(preview.file) { mutableStateOf<Result<Bitmap>?>(null) }
    LaunchedEffect(preview.file) {
        image = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(preview.file.absolutePath, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2160) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                checkNotNull(BitmapFactory.decodeFile(preview.file.absolutePath, options))
            }
        }
    }
    PreviewBitmap(image, name)
}

@Composable
private fun PdfPreview(preview: FilePreviewPayload, name: String) {
    var pageCount by remember(preview.file) { mutableIntStateOf(0) }
    var pageIndex by remember(preview.file) { mutableIntStateOf(0) }
    var image by remember(preview.file) { mutableStateOf<Result<Bitmap>?>(null) }
    LaunchedEffect(preview.file) {
        try {
            withContext(Dispatchers.IO) {
                val descriptor = ParcelFileDescriptor.open(preview.file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try {
                    PdfRenderer(descriptor)
                } catch (failure: Exception) {
                    descriptor.close()
                    throw failure
                }
                renderer.use {
                    check(it.pageCount > 0)
                    withContext(Dispatchers.Main) { pageCount = it.pageCount }
                    snapshotFlow { pageIndex }.collect { index ->
                        withContext(Dispatchers.Main) { image = null }
                        val bitmap = renderPdfPage(it, index)
                        withContext(Dispatchers.Main) { image = Result.success(bitmap) }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            image = Result.failure(failure)
        }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (pageCount > 1 && image?.isFailure != true) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { pageIndex-- }, enabled = pageIndex > 0) { Text(stringResource(R.string.previous_page)) }
                Text(stringResource(R.string.page_counter, pageIndex + 1, pageCount))
                TextButton(onClick = { pageIndex++ }, enabled = pageIndex + 1 < pageCount) { Text(stringResource(R.string.next_page)) }
            }
        }
        key(pageIndex) { PreviewBitmap(image, name) }
    }
}

@Composable
private fun PreviewBitmap(image: Result<Bitmap>?, name: String) {
    val bitmap = image?.getOrNull()
    if (bitmap != null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = name,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
            )
        }
    } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (image == null) CircularProgressIndicator()
        else Text(stringResource(R.string.knowledge_preview_failed), Modifier.padding(24.dp))
    }
}
private fun renderPdfPage(renderer: PdfRenderer, pageIndex: Int): Bitmap =
    renderer.openPage(pageIndex).use { page ->
        val scale = minOf(
            2f,
            MAX_PDF_RENDER_WIDTH.toFloat() / page.width,
            MAX_PDF_RENDER_HEIGHT.toFloat() / page.height,
            kotlin.math.sqrt(MAX_PDF_RENDER_PIXELS.toDouble() / (page.width.toDouble() * page.height)).toFloat(),
        )
        val width = (page.width * scale).toInt().coerceAtLeast(1)
        val height = (page.height * scale).toInt().coerceAtLeast(1)
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(
                bitmap,
                null,
                android.graphics.Matrix().apply { setScale(scale, scale) },
                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
            )
        }
    }

private const val MAX_PDF_RENDER_WIDTH = 2160
private const val MAX_PDF_RENDER_HEIGHT = 3840
private const val MAX_PDF_RENDER_PIXELS = 8_000_000L
