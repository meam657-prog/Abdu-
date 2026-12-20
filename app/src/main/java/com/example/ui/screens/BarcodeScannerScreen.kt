package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Gs1PrefixDatabase
import com.example.data.model.BarcodeCheckInfo
import com.example.ui.components.BarcodeLtrText
import com.example.ui.theme.LocalStatusColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "BarcodeScanner"

@Composable
fun BarcodeScannerScreen(
    isBusy: Boolean,
    onBack: () -> Unit,
    onBarcodeScanned: (rawCode: String, formatLabel: String) -> Unit,
    onCaptureBitmap: (Bitmap) -> Unit,
    onPickImage: () -> Unit,
    onOpenManualBarcode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequested = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequested) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionFallback(
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onPickImage = onPickImage,
            onOpenManualBarcode = onOpenManualBarcode,
            onBack = onBack,
            modifier = modifier
        )
        return
    }

    LiveBarcodeCameraContent(
        isBusy = isBusy,
        onBack = onBack,
        onBarcodeScanned = onBarcodeScanned,
        onCaptureBitmap = onCaptureBitmap,
        onPickImage = onPickImage,
        onOpenManualBarcode = onOpenManualBarcode,
        modifier = modifier
    )
}

@Composable
private fun LiveBarcodeCameraContent(
    isBusy: Boolean,
    onBack: () -> Unit,
    onBarcodeScanned: (rawCode: String, formatLabel: String) -> Unit,
    onCaptureBitmap: (Bitmap) -> Unit,
    onPickImage: () -> Unit,
    onOpenManualBarcode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var detectedPreview by remember { mutableStateOf<BarcodeCheckInfo?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val scanLocked = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    // Unlock scanner when analysis finishes/dismisses so user can scan another item seamlessly
    LaunchedEffect(isBusy) {
        if (!isBusy) {
            scanLocked.set(false)
            detectedPreview = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                barcodeScanner.close()
            } catch (_: Exception) {
            }
            analysisExecutor.shutdown()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "scanner_laser")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // CameraX Preview
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    try {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        imageCaptureRef = capture

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    processImageProxy(
                                        imageProxy = imageProxy,
                                        scanner = barcodeScanner,
                                        scanLocked = scanLocked,
                                        isBusy = isBusy
                                    ) { raw, format ->
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            if (detectedPreview == null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val info = Gs1PrefixDatabase.decodeBarcode(raw, format)
                                                detectedPreview = info
                                                onBarcodeScanned(raw, format)
                                            }
                                        }
                                    }
                                }
                            }

                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture,
                            imageAnalysis
                        )
                        boundCamera = camera
                        hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                        cameraError = null
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to bind CameraX use cases", e)
                        cameraError = "تعذر تشغيل الكاميرا على هذا الجهاز. يمكنك اختيار صورة أو إدخال الباركود يدوياً."
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            }
        )

        // Reticle mask + animated corner brackets + laser beam
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameWidth = (size.width * 0.78f).coerceAtMost(320.dp.toPx())
            val frameHeight = (frameWidth * 0.62f).coerceAtMost(230.dp.toPx())
            val left = (size.width - frameWidth) / 2f
            val top = (size.height - frameHeight) / 2f - 28.dp.toPx()
            val cornerRadius = 22.dp.toPx()

            val maskPath = Path().apply {
                addRect(Rect(Offset.Zero, size))
                addRoundRect(
                    RoundRect(
                        left = left,
                        top = top,
                        right = left + frameWidth,
                        bottom = top + frameHeight,
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                    )
                )
                fillType = PathFillType.EvenOdd
            }
            drawPath(maskPath, color = Color.Black.copy(alpha = 0.56f))

            // Corner brackets
            val accent = if (detectedPreview != null) Color(0xFF4FD1B2) else Color(0xFF63D4B8)
            val strokePx = 4.dp.toPx()
            val arm = 30.dp.toPx()

            // Top-Left
            drawLine(accent, Offset(left, top + arm), Offset(left, top + cornerRadius * 0.5f), strokePx, StrokeCap.Round)
            drawLine(accent, Offset(left + cornerRadius * 0.5f, top), Offset(left + arm, top), strokePx, StrokeCap.Round)
            // Top-Right
            drawLine(accent, Offset(left + frameWidth - arm, top), Offset(left + frameWidth - cornerRadius * 0.5f, top), strokePx, StrokeCap.Round)
            drawLine(accent, Offset(left + frameWidth, top + cornerRadius * 0.5f), Offset(left + frameWidth, top + arm), strokePx, StrokeCap.Round)
            // Bottom-Left
            drawLine(accent, Offset(left, top + frameHeight - arm), Offset(left, top + frameHeight - cornerRadius * 0.5f), strokePx, StrokeCap.Round)
            drawLine(accent, Offset(left + cornerRadius * 0.5f, top + frameHeight), Offset(left + arm, top + frameHeight), strokePx, StrokeCap.Round)
            // Bottom-Right
            drawLine(accent, Offset(left + frameWidth - arm, top + frameHeight), Offset(left + frameWidth - cornerRadius * 0.5f, top + frameHeight), strokePx, StrokeCap.Round)
            drawLine(accent, Offset(left + frameWidth, top + frameHeight - cornerRadius * 0.5f), Offset(left + frameWidth, top + frameHeight - arm), strokePx, StrokeCap.Round)

            // Subtle outline frame
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(left, top),
                size = Size(frameWidth, frameHeight),
                cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                style = Stroke(width = 1.dp.toPx())
            )

            // Sweeping scan laser beam
            if (detectedPreview == null && !isBusy) {
                val laserY = top + 16.dp.toPx() + (frameHeight - 32.dp.toPx()) * laserProgress
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF63D4B8),
                            Color(0xFFE8BA67),
                            Color(0xFF63D4B8),
                            Color.Transparent
                        ),
                        startX = left + 12.dp.toPx(),
                        endX = left + frameWidth - 12.dp.toPx()
                    ),
                    start = Offset(left + 12.dp.toPx(), laserY),
                    end = Offset(left + frameWidth - 12.dp.toPx(), laserY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Top Bar Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("scanner_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = null,
                        tint = Color(0xFF63D4B8),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (detectedPreview != null) "تم التقاط الباركود" else "وجّه الكاميرا نحو الباركود",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (torchEnabled) Color(0xFFE8BA67) else Color.Black.copy(alpha = 0.45f)
            ) {
                IconButton(
                    onClick = {
                        if (hasFlashUnit) {
                            torchEnabled = !torchEnabled
                            boundCamera?.cameraControl?.enableTorch(torchEnabled)
                        }
                    },
                    enabled = hasFlashUnit,
                    modifier = Modifier.testTag("scanner_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "تشغيل أو إيقاف الفلاش",
                        tint = if (torchEnabled) Color.Black else Color.White.copy(alpha = if (hasFlashUnit) 1f else 0.4f)
                    )
                }
            }
        }

        // Camera Error Banner
        if (cameraError != null) {
            Surface(
                color = Color(0xCC421914),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Text(
                    text = cameraError.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Bottom Controls & Instant Barcode Detection Banner
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AnimatedVisibility(
                visible = detectedPreview != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut()
            ) {
                detectedPreview?.let { info ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xEE10241F),
                        border = BorderStroke(1.dp, Color(0xFF63D4B8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(text = info.flagEmoji, fontSize = 28.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info.registeredCountryAr,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                BarcodeLtrText(
                                    text = "${info.normalizedCode} • ${info.formatLabel}",
                                    color = Color(0xFFBDF5E6),
                                    fontSizeSp = 12
                                )
                            }
                            if (info.isCheckDigitValid != null) {
                                Icon(
                                    imageVector = if (info.isCheckDigitValid) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = if (info.isCheckDigitValid) {
                                        Color(0xFF5AD9B5)
                                    } else {
                                        Color(0xFFFF8F80)
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (detectedPreview == null) {
                Text(
                    text = "أو اضغط زر التصوير لفحص ملصق (صُنع في) بالذكاء الاصطناعي",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )
            }

            // Glass Action Dock
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.52f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScannerDockAction(
                        label = "المعرض",
                        icon = Icons.Filled.AddAPhoto,
                        onClick = onPickImage,
                        modifier = Modifier.testTag("scanner_gallery_button")
                    )

                    // Big shutter button for multimodal photo inspection
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color.White, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF63D4B8))
                            .clickable(enabled = !isBusy) {
                                val capture = imageCaptureRef ?: return@clickable
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                capture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bitmap = image.toRotatedBitmap()
                                            image.close()
                                            if (bitmap != null) {
                                                onCaptureBitmap(bitmap)
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            Log.e(TAG, "Image capture failed", exception)
                                        }
                                    }
                                )
                            }
                            .testTag("scanner_capture_photo_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = "التقاط صورة وفحص الملصق",
                            tint = Color(0xFF00382C),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    ScannerDockAction(
                        label = "إدخال يدوي",
                        icon = Icons.Filled.Dialpad,
                        onClick = onOpenManualBarcode,
                        modifier = Modifier.testTag("scanner_manual_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerDockAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onPickImage: () -> Unit,
    onOpenManualBarcode: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.QrCodeScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "السماح بالوصول إلى الكاميرا",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "نحتاج إذن الكاميرا لمسح الرمز الشريطي (Barcode) وتصوير ملصق المنتج مباشرةً لمعرفة بلد المنشأ وأصالته.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("grant_camera_permission_button")
        ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("تفعيل الكاميرا للمسح")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPickImage,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("permission_fallback_gallery_button")
            ) {
                Text("من المعرض")
            }
            OutlinedButton(
                onClick = onOpenManualBarcode,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("permission_fallback_manual_button")
            ) {
                Text("إدخال يدوي")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onBack,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            border = null
        ) {
            Text("العودة للرئيسية")
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processImageProxy(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    scanLocked: AtomicBoolean,
    isBusy: Boolean,
    onDetected: (raw: String, formatLabel: String) -> Unit
) {
    if (isBusy || scanLocked.get()) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            val candidate = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
            val raw = candidate?.rawValue?.trim()
            if (!raw.isNullOrEmpty() && scanLocked.compareAndSet(false, true)) {
                onDetected(raw, barcodeFormatLabel(candidate.format))
            }
        }
        .addOnFailureListener { e ->
            Log.w(TAG, "Barcode frame analysis failed: ${e.message}")
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

private fun barcodeFormatLabel(format: Int): String = when (format) {
    Barcode.FORMAT_EAN_13 -> "EAN-13"
    Barcode.FORMAT_EAN_8 -> "EAN-8"
    Barcode.FORMAT_UPC_A -> "UPC-A"
    Barcode.FORMAT_UPC_E -> "UPC-E"
    Barcode.FORMAT_CODE_128 -> "Code 128"
    Barcode.FORMAT_CODE_39 -> "Code 39"
    Barcode.FORMAT_ITF -> "ITF"
    Barcode.FORMAT_QR_CODE -> "QR Code"
    Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
    else -> "Barcode"
}

private fun ImageProxy.toRotatedBitmap(): Bitmap? {
    return try {
        val rawBitmap = toBitmap()
        val rotation = imageInfo.rotationDegrees.toFloat()
        if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { if (it != rawBitmap) rawBitmap.recycle() }
        } else {
            rawBitmap
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to convert ImageProxy to Bitmap", e)
        null
    }
}
