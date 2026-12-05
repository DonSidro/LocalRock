package com.kodraliu.localrock.ui.vacuum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kodraliu.localrock.shared.vacuum.CLEAN_TYPE_PET_PATROL
import com.kodraliu.localrock.shared.vacuum.CleanRecord
import com.kodraliu.localrock.shared.vacuum.LocalGallerySaver
import com.kodraliu.localrock.shared.vacuum.PatrolThumbnail
import com.kodraliu.localrock.shared.vacuum.cleanDurationLabel
import com.kodraliu.localrock.shared.vacuum.cruiseTitle
import com.kodraliu.localrock.shared.vacuum.patrolFailureMessage
import com.kodraliu.localrock.shared.vacuum.map.ParsedMap
import com.kodraliu.localrock.shared.vacuum.map.PatrolPoint
import com.kodraliu.localrock.ui.AppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.compose.resources.decodeToImageBitmap

internal data class OpenPatrolPhoto(
    val taskId: Long,
    val point: PatrolPoint,
    val photoId: String?,
    val initialBitmap: ImageBitmap,
    val initialBytes: ByteArray,
)

/** A Cruise or Pet Patrol run: its map with numbered points, then each point's photos, loaded as the row scrolls into view. */
@Composable
internal fun CruiseRecordDetail(
    record: CleanRecord,
    loadMap: suspend (beginEpoch: Long) -> ParsedMap,
    loadThumbnails: suspend (taskId: Long, x: Int, y: Int) -> List<PatrolThumbnail>,
    loadOriginal: suspend (taskId: Long, x: Int, y: Int, photoId: String) -> ByteArray,
    mapRotation: Int,
    modifier: Modifier = Modifier,
) {
    var map by remember(record.beginEpoch) { mutableStateOf<ParsedMap?>(null) }
    var failed by remember(record.beginEpoch) { mutableStateOf(false) }
    var openPhoto by remember(record.beginEpoch) { mutableStateOf<OpenPatrolPhoto?>(null) }
    LaunchedEffect(record.beginEpoch) {
        runCatching { loadMap(record.beginEpoch) }.onSuccess { map = it }.onFailure { failed = true }
    }
    val loaded = map
    val points = loaded?.patrolPoints.orEmpty()
    val done = record.complete == 1
    val isPetPatrol = record.cleanType == CLEAN_TYPE_PET_PATROL

    LazyColumn(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
                        null,
                        Modifier.size(24.dp),
                        if (done) AppColors.Good else AppColors.Warn,
                    )
                    Text(
                        "${record.cruiseTitle}, ${cleanDurationLabel(record.durationSeconds)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        loaded != null -> CruiseMapImage(loaded, points, Modifier.fillMaxSize().padding(8.dp), mapRotation)
                        failed -> Text(
                            "Couldn't load this run's map",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
                if (loaded != null && points.isEmpty()) {
                    Text(
                        if (isPetPatrol) "No pet photos were saved for this run." else "The robot sent no cruise points for this run.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        itemsIndexed(points) { index, point ->
            val taskId = loaded?.patrolTaskId ?: 0L
            CruisePointRow(
                index = index,
                point = point,
                taskId = taskId,
                isPetPatrol = isPetPatrol,
                loadThumbnails = loadThumbnails,
                onOpen = { photoIndex, bmp, bytes ->
                    openPhoto = OpenPatrolPhoto(
                        taskId = taskId,
                        point = point,
                        photoId = point.photoIds.getOrNull(photoIndex),
                        initialBitmap = bmp,
                        initialBytes = bytes,
                    )
                },
            )
        }
    }

    openPhoto?.let { active ->
        FullScreenPatrolPhotoDialog(
            photo = active,
            loadOriginal = loadOriginal,
            onDismiss = { openPhoto = null },
        )
    }
}

@Composable
internal fun FullScreenPatrolPhotoDialog(
    photo: OpenPatrolPhoto,
    loadOriginal: suspend (taskId: Long, x: Int, y: Int, photoId: String) -> ByteArray,
    onDismiss: () -> Unit,
) {
    var displayBitmap by remember(photo) { mutableStateOf(photo.initialBitmap) }
    var displayBytes by remember(photo) { mutableStateOf(photo.initialBytes) }
    var loadingHd by remember(photo) { mutableStateOf(!photo.photoId.isNullOrBlank()) }
    var hdLoaded by remember(photo) { mutableStateOf(false) }
    var saveMessage by remember(photo) { mutableStateOf<String?>(null) }
    var zoom by remember(photo) { mutableFloatStateOf(1f) }
    var pan by remember(photo) { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(photo) {
        val pid = photo.photoId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        runCatching {
            val bytes = loadOriginal(photo.taskId, photo.point.x, photo.point.y, pid)
            bytes.decodeToImageBitmap() to bytes
        }.onSuccess { (bmp, bytes) ->
            displayBitmap = bmp
            displayBytes = bytes
            hdLoaded = true
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
        loadingHd = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(photo) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                            zoom = nextZoom
                            pan = if (nextZoom <= 1.01f) Offset.Zero else pan + panChange
                        }
                    }
                    .pointerInput(photo) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.05f) {
                                    zoom = 1f
                                    pan = Offset.Zero
                                } else {
                                    zoom = 2.2f
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = displayBitmap,
                    contentDescription = "Patrol photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                )
            }

            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text(
                        "${displayBitmap.width} × ${displayBitmap.height}" + when {
                            loadingHd -> " · Loading HD…"
                            hdLoaded -> " · HD"
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                if (LocalGallerySaver.isSupported) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                saveMessage = runCatching { LocalGallerySaver.savePhoto("patrol", displayBytes) }
                                    .getOrElse { it.message ?: "Could not save photo" }
                            }
                        },
                    ) {
                        Text("Save")
                    }
                }
            }

            saveMessage?.let { msg ->
                Surface(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(20.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(msg, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CruisePointRow(
    index: Int,
    point: PatrolPoint,
    taskId: Long,
    isPetPatrol: Boolean,
    loadThumbnails: suspend (taskId: Long, x: Int, y: Int) -> List<PatrolThumbnail>,
    onOpen: (photoIndex: Int, ImageBitmap, ByteArray) -> Unit,
) {
    var photos by remember(taskId, point) { mutableStateOf<List<Pair<ImageBitmap, ByteArray>>?>(null) }
    var failure by remember(taskId, point) { mutableStateOf<String?>(null) }
    var attempt by remember(taskId, point) { mutableStateOf(0) }
    LaunchedEffect(taskId, point, attempt) {
        failure = null
        runCatching { loadThumbnails(taskId, point.x, point.y).map { it.image.decodeToImageBitmap() to it.image } }
            .onSuccess { photos = it }
            .onFailure { e ->
                if (e is CancellationException) throw e
                failure = patrolFailureMessage(e)
            }
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (isPetPatrol) "Pet spotted${if (index > 0) " (${index + 1})" else ""}" else "Cruise point ${index + 1}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        val loaded = photos
        val error = failure
        when {
            loaded != null && loaded.isNotEmpty() -> LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(loaded) { pIdx, (thumb, rawBytes) ->
                    Image(
                        bitmap = thumb,
                        contentDescription = if (isPetPatrol) "Pet photo" else "Cruise point ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(180.dp)
                            .height(135.dp)
                            .clip(MaterialTheme.shapes.large)
                            .clickable { onOpen(pIdx, thumb, rawBytes) },
                    )
                }
            }
            loaded != null -> Text(
                "No photos at this point",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            error != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = { attempt++ }) { Text("Retry") }
            }
            else -> Surface(
                Modifier.width(180.dp).height(135.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
            }
        }
    }
}

/** The floor plan cropped and fitted as [SavedMapImage] does, with each cruise point drawn as a numbered badge. */
@Composable
private fun CruiseMapImage(map: ParsedMap, points: List<PatrolPoint>, modifier: Modifier, rotationDegrees: Int) {
    val bitmap = rememberMapBitmap(map)
    val bounds = remember(map) { map.contentBoundsNorm() }
    val measurer = rememberTextMeasurer()
    val badge = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val usable = bounds.isUsable
        val srcLeft = if (usable) bounds.left * bitmap.width else 0f
        val srcTop = if (usable) bounds.top * bitmap.height else 0f
        val srcW = (if (usable) bounds.width * bitmap.width else bitmap.width.toFloat()).coerceAtLeast(1f)
        val srcH = (if (usable) bounds.height * bitmap.height else bitmap.height.toFloat()).coerceAtLeast(1f)
        val sideways = rotationDegrees % 180 != 0
        val scale = minOf(size.width / (if (sideways) srcH else srcW), size.height / (if (sideways) srcW else srcH))
        val dstW = srcW * scale
        val dstH = srcH * scale
        val dstLeft = (size.width - dstW) / 2
        val dstTop = (size.height - dstH) / 2
        rotate(rotationDegrees.toFloat()) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(srcLeft.toInt(), srcTop.toInt()),
                srcSize = IntSize(srcW.toInt(), srcH.toInt()),
                dstOffset = IntOffset(dstLeft.toInt(), dstTop.toInt()),
                dstSize = IntSize(dstW.toInt(), dstH.toInt()),
                filterQuality = FilterQuality.Low,
            )
        }
        val cellToBitmap = bitmap.width.toFloat() / map.width
        val centre = Offset(size.width / 2, size.height / 2)
        val radians = rotationDegrees * (PI.toFloat() / 180f)
        points.forEachIndexed { i, p ->
            val cell = map.mmToCell(p.x, p.y)
            val flat = Offset(dstLeft + (cell.x * cellToBitmap - srcLeft) * scale, dstTop + (cell.y * cellToBitmap - srcTop) * scale)
            val d = flat - centre
            val at = Offset(centre.x + d.x * cos(radians) - d.y * sin(radians), centre.y + d.x * sin(radians) + d.y * cos(radians))
            val r = 11.dp.toPx()
            drawCircle(Color.White, r + 1.5.dp.toPx(), at)
            drawCircle(badge, r, at)
            val label = measurer.measure("${i + 1}", TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - label.size.height / 2f))
        }
    }
}
