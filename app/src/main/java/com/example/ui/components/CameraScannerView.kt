package com.example.ui.components

import android.annotation.SuppressLint
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

enum class ScanMode {
    AUTO,
    OCR_ONLY,
    BARCODE_ONLY
}

@Composable
fun CameraScannerView(
    modifier: Modifier = Modifier,
    scanMode: ScanMode = ScanMode.BARCODE_ONLY,
    isPaused: Boolean = false,
    onBarcodeDetected: (String) -> Unit,
    onTextRecognized: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnBarcodeDetected by rememberUpdatedState(onBarcodeDetected)
    val currentOnTextRecognized by rememberUpdatedState(onTextRecognized)
    val currentScanMode by rememberUpdatedState(scanMode)
    val currentIsPaused by rememberUpdatedState(isPaused)

    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val lastOcrTimestamp = remember { AtomicLong(0L) }
    var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                boundCameraProvider?.unbindAll()
            } catch (_: Exception) {}
            try {
                barcodeScanner.close()
            } catch (_: Exception) {}
            try {
                textRecognizer.close()
            } catch (_: Exception) {}
            try {
                executor.shutdown()
            } catch (_: Exception) {}
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize().testTag("camera_preview_view"),
            factory = { ctx ->
                val previewView = PreviewView(ctx)

                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        boundCameraProvider = cameraProvider

                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        imageAnalysis.setAnalyzer(executor) { imageProxy ->
                            if (currentIsPaused) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            processImageProxy(
                                scanMode = currentScanMode,
                                barcodeScanner = barcodeScanner,
                                textRecognizer = textRecognizer,
                                lastOcrTimestamp = lastOcrTimestamp,
                                imageProxy = imageProxy,
                                onBarcodeDetected = { code -> currentOnBarcodeDetected(code) },
                                onTextRecognized = { recognizedText ->
                                    currentOnTextRecognized?.invoke(recognizedText)
                                }
                            )
                        }

                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageAnalysis
                        )
                    } catch (_: Exception) {}
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            }
        )

        // Overlay reticle
        Box(
            modifier = Modifier
                .size(260.dp)
                .align(Alignment.Center)
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
        )

        val guideMessage = when (scanMode) {
            ScanMode.OCR_ONLY -> "বোতল বা প্যাকেটের নামের লেখা স্ক্যান বক্সে ধরুন"
            ScanMode.BARCODE_ONLY -> "পণ্যের বারকোড বা কিউআর কোড স্ক্যান বক্সে রাখুন"
            ScanMode.AUTO -> "বারকোড অথবা বোতলের গায়ের নাম স্ক্যান বক্সে ধরুন"
        }

        Text(
            text = guideMessage,
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@SuppressLint("UnsafeOptInUsageError")
private fun processImageProxy(
    scanMode: ScanMode,
    barcodeScanner: BarcodeScanner,
    textRecognizer: TextRecognizer,
    lastOcrTimestamp: AtomicLong,
    imageProxy: ImageProxy,
    onBarcodeDetected: (String) -> Unit,
    onTextRecognized: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }

    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

    when (scanMode) {
        ScanMode.BARCODE_ONLY -> {
            barcodeScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    for (barcode in barcodes) {
                        val rawValue = barcode.rawValue
                        if (!rawValue.isNullOrBlank()) {
                            onBarcodeDetected(rawValue)
                            break
                        }
                    }
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        }

        ScanMode.OCR_ONLY -> {
            val now = System.currentTimeMillis()
            if (now - lastOcrTimestamp.get() < 550L) {
                imageProxy.close()
                return
            }
            lastOcrTimestamp.set(now)
            textRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val rawText = visionText.text.trim()
                    if (rawText.isNotBlank()) {
                        onTextRecognized(rawText)
                    }
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        }

        ScanMode.AUTO -> {
            barcodeScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    var detectedBarcode: String? = null
                    for (barcode in barcodes) {
                        val rawValue = barcode.rawValue
                        if (!rawValue.isNullOrBlank()) {
                            detectedBarcode = rawValue
                            break
                        }
                    }
                    if (detectedBarcode != null) {
                        onBarcodeDetected(detectedBarcode)
                        imageProxy.close()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastOcrTimestamp.get() >= 600L) {
                            lastOcrTimestamp.set(now)
                            textRecognizer.process(image)
                                .addOnSuccessListener { visionText ->
                                    val rawText = visionText.text.trim()
                                    if (rawText.isNotBlank()) {
                                        onTextRecognized(rawText)
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }
                }
                .addOnFailureListener {
                    imageProxy.close()
                }
        }
    }
}
