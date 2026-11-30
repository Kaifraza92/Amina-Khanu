package `in`.alzuhraacademy.portal.ui.viewers

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.repository.MediaRepository
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.PureBlack
import `in`.alzuhraacademy.portal.ui.theme.PureWhite
import `in`.alzuhraacademy.portal.ui.theme.Rose500
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ImageLightboxScreen(
    url: String,
    caption: String?,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("image_lightbox_dialog")
        ) {
            AsyncImage(
                model = url,
                contentDescription = caption ?: "Full screen image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(PureBlack.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = PureWhite)
                }
                IconButton(onClick = onDownload) {
                    Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.cd_download), tint = PureWhite)
                }
            }

            if (!caption.isNullOrBlank()) {
                Surface(
                    color = PureBlack.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InAppPdfViewerScreen(
    attachment: AttachmentEntity,
    mediaRepository: MediaRepository,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var localPdfFile by remember { mutableStateOf<File?>(null) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(attachment.id, attachment.streamUrl) {
        isLoading = true
        errorMsg = null
        mediaRepository.getOrDownloadCachedFile(
            attachmentId = attachment.id,
            batchId = attachment.batchId,
            url = attachment.streamUrl,
            fileName = attachment.originalFilename.ifBlank { "document.pdf" },
            mimeType = "application/pdf",
            category = "documents"
        ).onSuccess { file ->
            localPdfFile = file
            val bitmaps = renderPdfPages(file)
            if (bitmaps.isEmpty()) {
                errorMsg = "Could not render PDF pages."
            } else {
                renderedPages = bitmaps
            }
        }.onFailure { err ->
            errorMsg = err.message ?: "Unable to download PDF."
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("in_app_pdf_viewer")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.originalFilename.ifBlank { "PDF Document" },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (renderedPages.isNotEmpty()) {
                    Text(
                        text = "${renderedPages.size} page(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
            IconButton(
                onClick = {
                    val file = localPdfFile
                    if (file != null && file.exists()) {
                        try {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
                        } catch (_: Exception) {
                            onShowToast("Unable to share PDF")
                        }
                    }
                }
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share PDF", tint = colors.textPrimary)
            }
            IconButton(
                onClick = {
                    scope.launch {
                        mediaRepository.saveToDeviceDownloads(
                            url = attachment.fileUrl,
                            fileName = attachment.originalFilename.ifBlank { "document.pdf" },
                            mimeType = "application/pdf"
                        ).onSuccess {
                            onShowToast("PDF saved to Downloads")
                        }.onFailure {
                            onShowToast(it.message ?: "Download failed")
                        }
                    }
                }
            ) {
                Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.cd_download), tint = colors.textPrimary)
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                isLoading -> CircularProgressIndicator(color = colors.textPrimary)
                errorMsg != null -> Text(text = errorMsg!!, color = Rose500, style = MaterialTheme.typography.bodyMedium)
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(renderedPages) { index, bmp ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PureWhite,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "PDF Page ${index + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "Page ${index + 1} of ${renderedPages.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureBlack.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun renderPdfPages(file: File): List<Bitmap> = withContext(Dispatchers.IO) {
    val result = mutableListOf<Bitmap>()
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    try {
        pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(pfd)
        val maxPages = renderer.pageCount.coerceAtMost(40)
        for (i in 0 until maxPages) {
            renderer.openPage(i).use { page ->
                val targetWidth = 1080
                val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                result.add(bitmap)
            }
        }
    } catch (_: Exception) {
        // Return partial or empty list
    } finally {
        try { renderer?.close() } catch (_: Exception) {}
        try { pfd?.close() } catch (_: Exception) {}
    }
    result
}
