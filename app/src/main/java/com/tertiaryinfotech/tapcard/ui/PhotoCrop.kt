package com.tertiaryinfotech.tapcard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.tertiaryinfotech.tapcard.ui.theme.BrandCoral
import com.tertiaryinfotech.tapcard.ui.theme.BrandViolet
import com.tertiaryinfotech.tapcard.util.CropHandle
import com.tertiaryinfotech.tapcard.util.CropMath
import com.tertiaryinfotech.tapcard.util.UnitRect
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * After the shot, before it's read: drag the frame's corners or edges to keep
 * just the contact details (e.g. the billing block of an order page), Crop to
 * zoom in, Rotate a photo taken with the phone sideways, Undo to go back.
 * "Use photo" hands over an upright JPEG with any pending frame applied; Retake
 * goes back to the camera. Same screen as the iOS app's confirm step.
 */
@Composable
fun PhotoCropDialog(photo: Uri, onUse: (Uri) -> Unit, onRetake: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember(photo) { mutableStateOf<Bitmap?>(null) }
    var edited by remember(photo) { mutableStateOf<Bitmap?>(null) }
    var crop by remember(photo) { mutableStateOf(UnitRect.WHOLE) }
    var saving by remember { mutableStateOf(false) }

    // A dialog window gets no insets here; read the bars in the host screen.
    val density = LocalDensity.current
    val topInset = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }

    LaunchedEffect(photo) {
        original = withContext(Dispatchers.IO) { PhotoEdits.loadUpright(context, photo) }
        // Unreadable file: hand it over untouched, as before this step existed.
        if (original == null) onUse(photo)
    }

    Dialog(
        onDismissRequest = onRetake,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier.fillMaxSize().background(Color.Black).padding(top = topInset, bottom = bottomInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shown = edited ?: original
            Text(
                if (crop.isWhole) "Drag the corners to keep just the contact details"
                else "Tap Crop to zoom in, or Use photo",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp, start = 24.dp, end = 24.dp),
            )
            // No padding here: the frame's touch area reaches into the margin,
            // so a corner handle on the photo's edge can be grabbed from outside.
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (shown == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    CropFrame(shown, crop, onCrop = { crop = it })
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.padding(bottom = 18.dp),
            ) {
                EditButton("Rotate", Icons.Filled.RotateLeft, enabled = shown != null) {
                    shown?.let { edited = PhotoEdits.rotateCounterclockwise(PhotoEdits.crop(it, crop)) }
                    crop = UnitRect.WHOLE
                }
                EditButton("Crop", Icons.Filled.Crop, enabled = shown != null && !crop.isWhole) {
                    shown?.let { edited = PhotoEdits.crop(it, crop) }
                    crop = UnitRect.WHOLE
                }
                EditButton("Undo", Icons.AutoMirrored.Filled.Undo, enabled = edited != null || !crop.isWhole) {
                    edited = null
                    crop = UnitRect.WHOLE
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            ) {
                PillButton("Retake", Modifier.weight(1f), SolidColor(Color.White.copy(alpha = 0.18f))) {
                    onRetake()
                }
                PillButton("Use photo", Modifier.weight(1f), Brush.horizontalGradient(listOf(BrandViolet, BrandCoral))) {
                    // Still loading, or already saving: nothing to do yet.
                    val base = shown ?: return@PillButton
                    if (saving) return@PillButton
                    // Nothing changed: the original file, so nothing is re-encoded.
                    if (edited == null && crop.isWhole) {
                        onUse(photo)
                        return@PillButton
                    }
                    saving = true
                    val frame = crop
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) { PhotoEdits.save(context, PhotoEdits.crop(base, frame)) }
                        saving = false
                        onUse(uri ?: photo)
                    }
                }
            }
        }
    }
}

/** The photo, fitted, with the crop frame drawn over it and dragged by touch. */
@Composable
private fun CropFrame(image: Bitmap, crop: UnitRect, onCrop: (UnitRect) -> Unit) {
    val density = LocalDensity.current
    var box by remember { mutableStateOf(IntSize.Zero) }
    val imageBitmap = remember(image) { image.asImageBitmap() }
    // The photo sits inside a margin that still takes touches.
    val marginX = with(density) { 32.dp.toPx() }
    val marginY = with(density) { 16.dp.toPx() }
    val fitted = fittedRect(image.width, image.height, box, marginX, marginY)
    val reach = with(density) { 28.dp.toPx() }
    val minSide = with(density) { 48.dp.toPx() }

    // The latest values for the gesture, which is set up once per image.
    var current by remember { mutableStateOf(crop) }
    current = crop

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .testTag("photoCrop")
            .semantics { contentDescription = "Photo with crop frame" }
            .pointerInput(image, box) {
                var handle: CropHandle? = null
                var moving = false
                var start = current
                var total = Offset.Zero
                detectDragGestures(
                    onDragStart = { at ->
                        start = current
                        total = Offset.Zero
                        val ux = (at.x - fitted.left) / fitted.width
                        val uy = (at.y - fitted.top) / fitted.height
                        handle = CropMath.handleAt(start, ux, uy, reach / fitted.width, reach / fitted.height)
                        moving = handle == null && CropMath.contains(start, ux, uy)
                    },
                    onDrag = { change, amount ->
                        if (handle == null && !moving) return@detectDragGestures
                        change.consume()
                        total += amount
                        onCrop(
                            CropMath.adjusted(
                                start, handle, total.x / fitted.width, total.y / fitted.height,
                                minWidth = (minSide / fitted.width).coerceAtMost(1f),
                                minHeight = (minSide / fitted.height).coerceAtMost(1f),
                            ),
                        )
                    },
                )
            },
    ) {
        if (fitted.width <= 0f) return@Box
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 16.dp),
        )
        // The side handles sit near the screen edges, where a drag would be
        // taken as the system Back gesture: keep those spots for the frame.
        for (h in CropHandle.entries) {
            if (!h.movesLeft && !h.movesRight) continue
            val x = fitted.left + h.x(crop) * fitted.width
            val y = fitted.top + h.y(crop) * fitted.height
            Box(
                Modifier
                    .offset { IntOffset((x - reach).toInt(), (y - reach).toInt()) }
                    .size(with(density) { (2 * reach).toDp() })
                    .systemGestureExclusion(),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val frame = Rect(
                fitted.left + crop.left * fitted.width,
                fitted.top + crop.top * fitted.height,
                fitted.left + crop.right * fitted.width,
                fitted.top + crop.bottom * fitted.height,
            )
            // Dim what will be cut away.
            clipRect(frame.left, frame.top, frame.right, frame.bottom, ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.6f), fitted.topLeft, fitted.size)
            }
            // Rule-of-thirds lines, to help line up the text.
            for (i in 1..2) {
                val x = frame.left + frame.width * i / 3
                val y = frame.top + frame.height * i / 3
                drawLine(Color.White.copy(alpha = 0.35f), Offset(x, frame.top), Offset(x, frame.bottom), 1f)
                drawLine(Color.White.copy(alpha = 0.35f), Offset(frame.left, y), Offset(frame.right, y), 1f)
            }
            drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(2.dp.toPx()))
            val dot = 9.dp.toPx()
            for (h in CropHandle.entries) {
                val center = Offset(fitted.left + h.x(crop) * fitted.width, fitted.top + h.y(crop) * fitted.height)
                val corner = (h.movesLeft || h.movesRight) && (h.movesTop || h.movesBottom)
                if (corner) {
                    drawCircle(Color.White, dot, center)
                } else {
                    val vertical = h == CropHandle.LEFT || h == CropHandle.RIGHT
                    val size = if (vertical) Size(6.dp.toPx(), 26.dp.toPx()) else Size(26.dp.toPx(), 6.dp.toPx())
                    drawRoundRect(
                        Color.White,
                        Offset(center.x - size.width / 2, center.y - size.height / 2),
                        size,
                        androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                }
            }
        }
    }
}

/** Where a [w] x [h] image sits when fitted (aspect-fit, centred) in [box] less its margins. */
private fun fittedRect(w: Int, h: Int, box: IntSize, marginX: Float, marginY: Float): Rect {
    val availW = box.width - 2 * marginX
    val availH = box.height - 2 * marginY
    if (w <= 0 || h <= 0 || availW <= 0 || availH <= 0) return Rect.Zero
    val scale = minOf(availW / w, availH / h)
    val fw = w * scale
    val fh = h * scale
    val left = (box.width - fw) / 2
    val top = (box.height - fh) / 2
    return Rect(left, top, left + fw, top + fh)
}

@Composable
private fun EditButton(title: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PillButton(text: String, modifier: Modifier, background: Brush, onClick: () -> Unit) {
    Box(
        modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    }
}

/** Loading, cropping, turning and saving the photo, all as upright bitmaps. */
object PhotoEdits {
    /** Longest side kept: plenty for reading text, and a 50 MP photo still fits in memory. */
    private const val MAX_SIDE = 4000

    /** The photo at [uri], upright (its EXIF rotation applied), at most [MAX_SIDE] px. */
    fun loadUpright(context: Context, uri: Uri): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bitmap
        }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrNull()

    /** The part of [bitmap] inside [rect] (unit space); the bitmap itself when it's the whole. */
    fun crop(bitmap: Bitmap, rect: UnitRect): Bitmap {
        if (rect.isWhole) return bitmap
        val (x, y, w, h) = CropMath.pixels(rect, bitmap.width, bitmap.height).toList()
        return Bitmap.createBitmap(bitmap, x, y, w, h)
    }

    /** A quarter turn counter-clockwise: a photo taken with the phone held sideways comes upright. */
    fun rotateCounterclockwise(bitmap: Bitmap): Bitmap =
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(-90f) }, true)

    /** [bitmap] as a JPEG in the app's cache (the FileProvider's share dir), or null. */
    fun save(context: Context, bitmap: Bitmap): Uri? = runCatching {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "cropped-${System.nanoTime()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}
