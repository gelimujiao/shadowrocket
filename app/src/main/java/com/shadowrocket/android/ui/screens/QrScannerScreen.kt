package com.shadowrocket.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.shadowrocket.android.core.QrCodeUtils
import com.shadowrocket.android.ui.components.IosNavIconButton
import com.shadowrocket.android.ui.components.IosNavTextButton
import com.shadowrocket.android.ui.components.IosNavigationBar
import com.shadowrocket.android.ui.theme.ShadowrocketIcons
import com.shadowrocket.android.ui.theme.ShadowrocketPrimaryBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen real camera QR scanner mirroring iOS DLWQRViewController + DLWQRFrameView + DLWQRLineView.
 * Supports live CameraX scanning, Gallery photo QR picking, Flashlight toggle, and manual paste fallback.
 */
@Composable
fun QrScannerScreen(
    title: String = "扫描二维码",
    onQrScanned: (String) -> Unit,
    onManualPaste: () -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    val scanHandled = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onMessage("未授予相机权限，可使用右上角“相册”识别二维码")
        }
    }

    // Gallery QR code photo picker
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val bmp = BitmapFactory.decodeStream(stream)
                            if (bmp != null) QrCodeUtils.decodeQrFromBitmap(bmp) else null
                        }
                    }.getOrNull()
                }
                if (!decoded.isNullOrBlank()) {
                    onQrScanned(decoded)
                } else {
                    onMessage("未在所选图片中识别到有效二维码")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    // Smooth animated laser scan line (DLWQRLineView)
    val infiniteTransition = rememberInfiniteTransition(label = "qrScanLine")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanY"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Exact iOS DLWQRViewController NavBar: Left Close (\uE954), Center Title, Right "相册"
        IosNavigationBar(
            title = title,
            leftContent = {
                IosNavIconButton(
                    glyph = ShadowrocketIcons.CLOSE,
                    contentDescription = "关闭",
                    onClick = onClose,
                    size = 22.sp
                )
            },
            rightContent = {
                IosNavTextButton(
                    text = "相册",
                    onClick = { galleryLauncher.launch("image/*") }
                )
            }
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { analysis ->
                                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                            try {
                                                if (!scanHandled.get()) {
                                                    val text = QrCodeUtils.decodeQrFromImageProxy(imageProxy)
                                                    if (!text.isNullOrBlank() && scanHandled.compareAndSet(false, true)) {
                                                        previewView.post { onQrScanned(text) }
                                                    }
                                                }
                                            } finally {
                                                imageProxy.close()
                                            }
                                        }
                                    }

                                cameraProvider.unbindAll()
                                cameraRef = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Authentic iOS DLWQRFrameView + DLWQRLineView overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boxSize = minOf(size.width * 0.68f, 260.dp.toPx())
                    val left = (size.width - boxSize) / 2f
                    val top = (size.height - boxSize) / 2f - 36.dp.toPx()
                    val right = left + boxSize
                    val bottom = top + boxSize
                    val dimColor = Color.Black.copy(alpha = 0.56f)

                    // 4 darkened regions around the viewfinder
                    drawRect(dimColor, Offset(0f, 0f), Size(size.width, top))
                    drawRect(dimColor, Offset(0f, bottom), Size(size.width, size.height - bottom))
                    drawRect(dimColor, Offset(0f, top), Size(left, boxSize))
                    drawRect(dimColor, Offset(right, top), Size(size.width - right, boxSize))

                    // Subtle white inner border
                    drawRect(
                        color = Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(left, top),
                        size = Size(boxSize, boxSize),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                    )

                    // 4 Shadowrocket Blue corner brackets
                    val cornerLen = 22.dp.toPx()
                    val strokeW = 3.5.dp.toPx()
                    val cornerColor = ShadowrocketPrimaryBlue
                    // Top-left
                    drawLine(cornerColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Square)
                    drawLine(cornerColor, Offset(left, top), Offset(left, top + cornerLen), strokeW, StrokeCap.Square)
                    // Top-right
                    drawLine(cornerColor, Offset(right - cornerLen, top), Offset(right, top), strokeW, StrokeCap.Square)
                    drawLine(cornerColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Square)
                    // Bottom-left
                    drawLine(cornerColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Square)
                    drawLine(cornerColor, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, StrokeCap.Square)
                    // Bottom-right
                    drawLine(cornerColor, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, StrokeCap.Square)
                    drawLine(cornerColor, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeW, StrokeCap.Square)

                    // Animated laser scan line
                    val lineY = top + 6.dp.toPx() + (boxSize - 12.dp.toPx()) * scanProgress
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, ShadowrocketPrimaryBlue, Color(0xFF5AC8FA), ShadowrocketPrimaryBlue, Color.Transparent),
                            startX = left,
                            endX = right
                        ),
                        start = Offset(left + 8.dp.toPx(), lineY),
                        end = Offset(right - 8.dp.toPx(), lineY),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }

                // Helper caption below viewfinder
                Text(
                    text = "将节点或订阅二维码放入框内，即可自动扫描",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = 128.dp)
                        .padding(horizontal = 32.dp)
                )

                // Bottom action row: Flashlight + Gallery + Manual Paste
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScannerActionButton(
                        icon = if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        label = if (torchEnabled) "关闭手电筒" else "手电筒",
                        active = torchEnabled,
                        onClick = {
                            val next = !torchEnabled
                            torchEnabled = next
                            cameraRef?.cameraControl?.enableTorch(next)
                        }
                    )
                    ScannerActionButton(
                        icon = Icons.Default.PhotoLibrary,
                        label = "相册",
                        active = false,
                        onClick = { galleryLauncher.launch("image/*") }
                    )
                    ScannerActionButton(
                        icon = Icons.Default.ContentPaste,
                        label = "粘贴链接",
                        active = false,
                        onClick = onManualPaste
                    )
                }
            } else {
                // Permission prompt fallback
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "需要相机权限以扫描二维码",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "您也可以点击右上角“相册”直接从图片识别节点二维码，或手动粘贴链接。",
                        color = Color.LightGray,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = ShadowrocketPrimaryBlue),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("授予相机权限", color = Color.White)
                        }
                        Button(
                            onClick = onManualPaste,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C2E)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("粘贴链接", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) ShadowrocketPrimaryBlue else Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
    }
}
