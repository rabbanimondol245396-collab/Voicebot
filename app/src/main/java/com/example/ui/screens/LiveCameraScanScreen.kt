package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.OcrMatchResult
import com.example.model.Product
import com.example.model.ProductSize
import com.example.ui.components.CameraScannerView
import com.example.ui.components.ScanMode
import com.example.viewmodel.ShopViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveCameraScanScreen(
    viewModel: ShopViewModel,
    onBackToChat: () -> Unit
) {
    val context = LocalContext.current
    val products by viewModel.products.collectAsState()

    var scanMode by remember { mutableStateOf(ScanMode.AUTO) }
    var scannedProduct by remember { mutableStateOf<Product?>(null) }
    var scannedSize by remember { mutableStateOf<ProductSize?>(null) }
    var scannedCode by remember { mutableStateOf<String?>(null) }
    var detectionSourceLabel by remember { mutableStateOf<String?>(null) }
    var lastOcrMatch by remember { mutableStateOf<OcrMatchResult?>(null) }
    var liveOcrSnippet by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isPaused = scannedProduct != null || scannedCode != null

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            CameraScannerView(
                modifier = Modifier.fillMaxSize(),
                scanMode = scanMode,
                isPaused = isPaused,
                onBarcodeDetected = { code ->
                    if (!isPaused && scannedCode != code) {
                        scannedCode = code
                        val matched = products.find { it.barcode == code }
                        if (matched != null) {
                            scannedProduct = matched
                            scannedSize = null
                            detectionSourceLabel = "বারকোড স্ক্যান"
                            lastOcrMatch = null
                            viewModel.onProductDirectIdentify(matched)
                        } else {
                            scannedProduct = null
                            scannedSize = null
                            detectionSourceLabel = null
                            viewModel.onBarcodeDetected(code)
                        }
                    }
                },
                onTextRecognized = { rawOcrText ->
                    if (!isPaused) {
                        val cleanedPreview = rawOcrText.replace("\n", " ").trim()
                        if (cleanedPreview.isNotBlank()) {
                            liveOcrSnippet = cleanedPreview.take(60)
                        }
                        val ocrMatch = viewModel.matchProductFromOcr(rawOcrText)
                        if (ocrMatch != null) {
                            scannedProduct = ocrMatch.product
                            scannedSize = ocrMatch.matchedSize
                            detectionSourceLabel = "বোতলের লেখা (OCR)"
                            lastOcrMatch = ocrMatch
                            scannedCode = null
                            viewModel.onProductOcrIdentify(ocrMatch)
                        }
                    }
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "লাইভ ক্যামেরা ও বোতলের লেখা স্ক্যান করতে ক্যামেরা অনুমতি দিন",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                ) {
                    Text("অনুমতি দিন")
                }
            }
        }

        // Top bar + Scan mode chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.68f))
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "লাইভ ক্যামেরা ও OCR স্ক্যানার",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onBackToChat,
                    modifier = Modifier.testTag("close_camera_screen_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "ফিরে যান", tint = Color.White)
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = scanMode == ScanMode.AUTO,
                    onClick = {
                        scanMode = ScanMode.AUTO
                        liveOcrSnippet = ""
                    },
                    label = { Text("অটো স্ক্যান", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        iconColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    ),
                    modifier = Modifier.testTag("scan_mode_auto_chip")
                )

                FilterChip(
                    selected = scanMode == ScanMode.OCR_ONLY,
                    onClick = {
                        scanMode = ScanMode.OCR_ONLY
                        liveOcrSnippet = ""
                    },
                    label = { Text("বোতলের লেখা (OCR)", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        iconColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    ),
                    modifier = Modifier.testTag("scan_mode_ocr_chip")
                )

                FilterChip(
                    selected = scanMode == ScanMode.BARCODE_ONLY,
                    onClick = {
                        scanMode = ScanMode.BARCODE_ONLY
                        liveOcrSnippet = ""
                    },
                    label = { Text("বারকোড", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Color.White,
                        iconColor = Color.White,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    ),
                    modifier = Modifier.testTag("scan_mode_barcode_chip")
                )
            }

            if (hasCameraPermission && !isPaused && scanMode != ScanMode.BARCODE_ONLY && liveOcrSnippet.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = "পড়া হচ্ছে (অফলাইন OCR): $liveOcrSnippet",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Detected Card Overlay (Known Product from Barcode or OCR OR Unknown Barcode retry)
        if (scannedProduct != null) {
            val prod = scannedProduct!!
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (detectionSourceLabel != null) {
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$detectionSourceLabel দ্বারা সনাক্ত",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                val ocrRes = lastOcrMatch
                                if (ocrRes != null) {
                                    viewModel.onProductOcrIdentify(ocrRes)
                                } else {
                                    viewModel.onProductDirectIdentify(prod)
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "ভয়েসে দাম শুনুন",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (scannedSize != null) "শনাক্তকৃত সাইজ (${scannedSize!!.sizeLabel}) ও দর তালিকা:" else "সাইজ ভিত্তিক দর তালিকা:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        prod.sizes.forEach { size ->
                            val isHighlighted = scannedSize?.sizeLabel == size.sizeLabel
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${size.sizeLabel}: ৳${size.price.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHighlighted) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "ব্যবহার বিধি: ${prod.usageInstructions}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                scannedProduct = null
                                scannedSize = null
                                scannedCode = null
                                detectionSourceLabel = null
                                lastOcrMatch = null
                                liveOcrSnippet = ""
                            },
                            modifier = Modifier.testTag("scan_another_product_button")
                        ) {
                            Text("অন্য পণ্য স্ক্যান করুন")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onBackToChat,
                            modifier = Modifier.testTag("send_to_chat_from_camera_button")
                        ) {
                            Text("ভয়েস চ্যাটে যান")
                        }
                    }
                }
            }
        } else if (scannedCode != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "অজানা বারকোড: $scannedCode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "বারকোড না মিললে 'বোতলের লেখা (OCR)' মোড বেছে নিয়ে সরাসরি বোতলের নাম স্ক্যান করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                scannedCode = null
                                scanMode = ScanMode.OCR_ONLY
                                liveOcrSnippet = ""
                            },
                            modifier = Modifier.testTag("switch_to_ocr_button")
                        ) {
                            Text("লেখা স্ক্যান (OCR)")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { scannedCode = null },
                            modifier = Modifier.testTag("retry_barcode_scan_button")
                        ) {
                            Text("পুনরায় স্ক্যান")
                        }
                    }
                }
            }
        }
    }
}
