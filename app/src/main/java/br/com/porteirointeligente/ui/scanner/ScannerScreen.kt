package br.com.porteirointeligente.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.porteirointeligente.ui.components.ConciergeEmptyState
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalDialog
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogCancelButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.ScannerOverlay
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import br.com.porteirointeligente.util.FeedbackHelper
import br.com.porteirointeligente.util.QrCodeAnalyzer
import kotlinx.coroutines.flow.collectLatest
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    onNavigateBack: () -> Unit,
    viewModel: ScannerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isScanning by remember { mutableStateOf(true) }
    var isTorchOn by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var showOfflineDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val currentIsScanning by rememberUpdatedState(isScanning)

    DisposableEffect(cameraExecutor) {
        onDispose { cameraExecutor.shutdown() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    val scanLineAnim = rememberInfiniteTransition(label = "scan_line")
    val scanLineProgress by scanLineAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_progress"
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(viewModel.uiEvent) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is ScannerViewModel.ScannerUiEvent.OpenWhatsApp -> {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.url)))
                        onNavigateBack()
                    } catch (_: Exception) {
                        Toast.makeText(context, "Erro ao abrir link", Toast.LENGTH_SHORT).show()
                        isScanning = true
                    }
                }
                is ScannerViewModel.ScannerUiEvent.ShowOfflineMessage -> {
                    showOfflineDialog = event.message to event.url
                }
                is ScannerViewModel.ScannerUiEvent.InvalidQrCode -> {
                    Toast.makeText(context, "QR Code inválido. Escaneie o código de um morador.", Toast.LENGTH_SHORT).show()
                    isScanning = true
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also {
                                it.setAnalyzer(cameraExecutor, QrCodeAnalyzer { qrContent ->
                                    if (currentIsScanning) {
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            if (currentIsScanning) {
                                                isScanning = false
                                                FeedbackHelper.playScanSuccess(ctx)
                                                viewModel.onQrCodeDetected(qrContent)
                                            }
                                        }
                                    }
                                })
                            }
                        runCatching {
                            cameraProvider.unbindAll()
                            camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageAnalysis
                            )
                        }
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ScannerOverlay,
                                ScannerOverlay.copy(alpha = 0.25f),
                                ScannerOverlay.copy(alpha = 0.25f),
                                ScannerOverlay
                            )
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val scanButtonShape = RoundedCornerShape(8.dp)
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .padding(end = 2.dp, bottom = 2.dp)
                            .neoBrutalShadow(
                                shadowColor = NeoBrutalTokens.shadowColor,
                                offsetX = 3.dp,
                                offsetY = 3.dp,
                                cornerRadius = 8.dp
                            )
                            .size(44.dp)
                            .clip(scanButtonShape)
                            .background(BrutalYellow)
                            .border(NeoBrutalTokens.BorderWidth, BrutalInk, scanButtonShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar",
                            tint = BrutalInk
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(end = 2.dp, bottom = 2.dp)
                            .neoBrutalShadow(
                                shadowColor = NeoBrutalTokens.shadowColor,
                                offsetX = 2.dp,
                                offsetY = 2.dp,
                                cornerRadius = 6.dp
                            )
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrutalYellow)
                            .border(NeoBrutalTokens.BorderWidth, BrutalInk, RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "LEITOR DE QR CODE",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = BrutalInk
                        )
                    }

                    IconButton(
                        onClick = {
                            isTorchOn = !isTorchOn
                            camera?.cameraControl?.enableTorch(isTorchOn)
                        },
                        modifier = Modifier
                            .padding(end = 2.dp, bottom = 2.dp)
                            .neoBrutalShadow(
                                shadowColor = NeoBrutalTokens.shadowColor,
                                offsetX = 3.dp,
                                offsetY = 3.dp,
                                cornerRadius = 8.dp
                            )
                            .size(44.dp)
                            .clip(scanButtonShape)
                            .background(if (isTorchOn) BrutalYellow else Color(0xFF23252E))
                            .border(
                                NeoBrutalTokens.BorderWidth,
                                if (isTorchOn) BrutalInk else Color(0xFFF4F1E8),
                                scanButtonShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                            contentDescription = if (isTorchOn) "Desligar lanterna" else "Ligar lanterna",
                            tint = if (isTorchOn) BrutalInk else Color(0xFFF4F1E8)
                        )
                    }
                }

                val frameSize = 256.dp
                val maxTravelPx = with(LocalDensity.current) { (frameSize - 4.dp).toPx() }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(frameSize)) {
                        ScannerCorner(Alignment.TopStart)
                        ScannerCorner(Alignment.TopEnd)
                        ScannerCorner(Alignment.BottomStart)
                        ScannerCorner(Alignment.BottomEnd)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .graphicsLayer {
                                    translationY = maxTravelPx * scanLineProgress
                                }
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, BrutalYellow, Color.Transparent)
                                    )
                                )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 32.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Aponte a câmera para o QR Code do morador",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "O contato no WhatsApp ou recado de ausência abre automaticamente",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ConciergeEmptyState(
                        icon = Icons.Outlined.QrCodeScanner,
                        title = "Permissão de câmera necessária",
                        description = "Permita o acesso à câmera para ler os QR Codes dos moradores na portaria.",
                        actionLabel = "Conceder permissão",
                        onActionClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                }
            }
        }
    }

    showOfflineDialog?.let { (message, url) ->
        NeoBrutalDialog(
            onDismissRequest = {
                showOfflineDialog = null
                isScanning = true
            },
            title = {
                Text(
                    text = "Morador ausente",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Text(
                    text = message.ifBlank { "O morador está ausente no momento e pode não responder de imediato." },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                NeoBrutalDialogButton(
                    text = "Abrir mesmo assim",
                    onClick = {
                        showOfflineDialog = null
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            onNavigateBack()
                        } catch (_: Exception) {
                            Toast.makeText(context, "Erro ao abrir link", Toast.LENGTH_SHORT).show()
                            isScanning = true
                        }
                    }
                )
            },
            dismissButton = {
                NeoBrutalDialogCancelButton(
                    text = "Voltar",
                    onClick = {
                        showOfflineDialog = null
                        onNavigateBack()
                    }
                )
            }
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.ScannerCorner(alignment: Alignment) {
    val barThickness = 3.dp
    val barLength = 26.dp
    Box(
        modifier = Modifier
            .size(32.dp)
            .align(alignment)
    ) {
        Box(
            modifier = Modifier
                .width(barThickness)
                .height(barLength)
                .background(BrutalYellow, RoundedCornerShape(2.dp))
                .border(1.dp, BrutalInk, RoundedCornerShape(2.dp))
                .align(alignment)
        )
        Box(
            modifier = Modifier
                .width(barLength)
                .height(barThickness)
                .background(BrutalYellow, RoundedCornerShape(2.dp))
                .border(1.dp, BrutalInk, RoundedCornerShape(2.dp))
                .align(alignment)
        )
    }
}
