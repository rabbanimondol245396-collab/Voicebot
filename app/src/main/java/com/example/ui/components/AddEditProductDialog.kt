package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.model.Product
import com.example.model.ProductNameValidator
import com.example.model.ProductSize
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditProductDialog(
    initialProduct: Product? = null,
    initialKeywords: String = "",
    existingProducts: List<Product> = emptyList(),
    onSuggestKeywords: ((String) -> List<String>)? = null,
    onDismiss: () -> Unit,
    onSave: (Product, List<String>) -> Unit
) {
    val context = LocalContext.current

    var name by remember { mutableStateOf(initialProduct?.name ?: "") }
    var genericName by remember { mutableStateOf(initialProduct?.genericName ?: "") }
    var category by remember { mutableStateOf(initialProduct?.category ?: "কীটনাশক") }
    var usageInstructions by remember { mutableStateOf(initialProduct?.usageInstructions ?: "") }
    var targetPests by remember { mutableStateOf(initialProduct?.targetPests ?: "") }
    var barcode by remember { mutableStateOf(initialProduct?.barcode ?: "") }
    var imageBase64 by remember { mutableStateOf(initialProduct?.imageBase64OrUri ?: "") }
    var pronunciationKeywordsText by remember { mutableStateOf(initialKeywords) }

    val isDuplicateName = remember(name, existingProducts, initialProduct?.id) {
        ProductNameValidator.isDuplicateProductName(
            candidateName = name,
            existingProducts = existingProducts,
            excludingProductId = initialProduct?.id ?: 0L
        )
    }

    val categories = listOf("কীটনাশক", "ছত্রাকনাশক", "মাকড়নাশক", "আগাছানাশক", "অনুখাদ্য ও সার", "বীজ শোধক")
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }

    val sizesState = remember {
        mutableStateListOf<ProductSize>().apply {
            if (initialProduct != null && initialProduct.sizes.isNotEmpty()) {
                addAll(initialProduct.sizes)
            } else {
                add(ProductSize("৫০ মিলি", 150.0, 20))
                add(ProductSize("১০০ মিলি", 280.0, 30))
            }
        }
    }

    var showCameraScannerModal by remember { mutableStateOf(false) }
    var showInAppPhotoCamera by remember { mutableStateOf(false) }
    var pendingCameraAction by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            when (pendingCameraAction) {
                "PHOTO" -> showInAppPhotoCamera = true
                "BARCODE" -> showCameraScannerModal = true
            }
        } else {
            android.widget.Toast.makeText(
                context,
                "ক্যামেরা ব্যবহারের জন্য অনুমতি প্রয়োজন",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        pendingCameraAction = null
    }

    val launchInAppCameraPhoto = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showInAppPhotoCamera = true
        } else {
            pendingCameraAction = "PHOTO"
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Zero-permission Android Photo Picker for gallery selection
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val decoded = BitmapFactory.decodeStream(stream)
                    if (decoded != null) {
                        imageBase64 = encodeScaledBitmapToBase64(decoded)
                        decoded.recycle()
                    }
                }
            } catch (_: Exception) {}
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_edit_product_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialProduct == null) "নতুন কীটনাশক পণ্য যোগ করুন" else "পণ্য তথ্য সম্পাদনা",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_product_dialog_button")) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Product Photo Section (Camera + Gallery)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable { launchInAppCameraPhoto() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageBase64.isNotBlank()) {
                            val decoded = remember(imageBase64) {
                                try {
                                    val bytes = Base64.decode(imageBase64, Base64.DEFAULT)
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                } catch (_: Exception) { null }
                            }
                            if (decoded != null) {
                                Image(
                                    bitmap = decoded,
                                    contentDescription = "পণ্যের ছবি",
                                    modifier = Modifier.size(72.dp),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Default.CameraAlt, contentDescription = "ছবি তুলুন")
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "ছবি তুলুন", tint = MaterialTheme.colorScheme.primary)
                                Text("ছবি তুলুন", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "পণ্যের বোতল বা প্যাকেটের ছবি",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { launchInAppCameraPhoto() },
                                modifier = Modifier.testTag("capture_product_photo_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("অ্যাপ ক্যামেরা", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_product_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("গ্যালারি", style = MaterialTheme.typography.labelSmall)
                            }
                            if (imageBase64.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { imageBase64 = "" },
                                    modifier = Modifier.testTag("clear_product_photo_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "ছবি সরান", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ছবি সরান", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("পণ্যের নাম (যেমন: এমিস্টার টপ ৩২৫ এসসি)") },
                    isError = isDuplicateName,
                    supportingText = if (isDuplicateName) {
                        {
                            Text(
                                text = "এই নামের পণ্য ইতিমধ্যেই তালিকায় রয়েছে — একই নামে নতুন পণ্য যোগ করা যাবে না।",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("duplicate_product_name_error")
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = genericName,
                    onValueChange = { genericName = it },
                    label = { Text("উপাদান / জেনেটিক নাম (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth().testTag("product_generic_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                ExposedDropdownMenuBox(
                    expanded = isCategoryDropdownExpanded,
                    onExpandedChange = { isCategoryDropdownExpanded = !isCategoryDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ক্যাটাগরি") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isCategoryDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("product_category_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = isCategoryDropdownExpanded,
                        onDismissRequest = { isCategoryDropdownExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    isCategoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("বারকোড / কিউআর কোড") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_barcode_input"),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                showCameraScannerModal = true
                            } else {
                                pendingCameraAction = "BARCODE"
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                            .testTag("scan_barcode_for_product_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "স্ক্যান করুন", tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "সাইজ অনুযায়ী দাম ও মজুদ (স্টক):",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                sizesState.forEachIndexed { index, sizeItem ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = sizeItem.sizeLabel,
                            onValueChange = { newLabel ->
                                sizesState[index] = sizeItem.copy(sizeLabel = newLabel)
                            },
                            label = { Text("সাইজ (যেমন: ১০০ মিলি)") },
                            modifier = Modifier.weight(1.3f).testTag("size_label_input_$index"),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedTextField(
                            value = if (sizeItem.price > 0) sizeItem.price.toInt().toString() else "",
                            onValueChange = { newPriceStr ->
                                val normalized = normalizeNumericDigits(newPriceStr)
                                val p = normalized.toDoubleOrNull() ?: 0.0
                                sizesState[index] = sizeItem.copy(price = p)
                            },
                            label = { Text("দাম (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("size_price_input_$index"),
                            singleLine = true
                        )
                        if (sizesState.size > 1) {
                            IconButton(
                                onClick = { sizesState.removeAt(index) },
                                modifier = Modifier.testTag("remove_size_button_$index")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        sizesState.add(ProductSize("২৫০ মিলি", 500.0, 10))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("add_size_row_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("আরও একটি সাইজ যোগ করুন")
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = usageInstructions,
                    onValueChange = { usageInstructions = it },
                    label = { Text("ব্যবহার বিধি ও মাত্রা (যেমন: প্রতি লিটার পানিতে ১ মিলি)") },
                    modifier = Modifier.fillMaxWidth().testTag("product_usage_input"),
                    minLines = 2,
                    maxLines = 4
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = targetPests,
                    onValueChange = { targetPests = it },
                    label = { Text("যেসব পোকা বা রোগের জন্য (যেমন: ব্লাস্ট, খোল পচা)") },
                    modifier = Modifier.fillMaxWidth().testTag("product_target_pests_input"),
                    minLines = 2
                )

                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_pronunciation_section"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "উচ্চারণ ও বানান ডিকশনারি:",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "মুখের ভুল শোনা শব্দ (কিওয়ার্ড কমা দিয়ে আলাদা)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (onSuggestKeywords != null) {
                                OutlinedButton(
                                    onClick = {
                                        if (name.isNotBlank()) {
                                            val suggestions = onSuggestKeywords(name)
                                            if (suggestions.isNotEmpty()) {
                                                val existing = pronunciationKeywordsText
                                                    .split(',', '，', '\n')
                                                    .map { it.trim() }
                                                    .filter { it.isNotBlank() }
                                                    .toMutableSet()
                                                existing.addAll(suggestions)
                                                pronunciationKeywordsText = existing.joinToString(", ")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("auto_suggest_keywords_button")
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("সাজেশন", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = pronunciationKeywordsText,
                            onValueChange = { pronunciationKeywordsText = it },
                            label = { Text("উচ্চারণ কিওয়ার্ড (যেমন: কোরাটে, কারাটে, ক্যারাটে)") },
                            placeholder = { Text("কোরাটে, কারাটে, ক্যারাটে, কোরাতি") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_pronunciation_keywords_input"),
                            minLines = 2,
                            maxLines = 4
                        )

                        val parsedKeywords = remember(pronunciationKeywordsText) {
                            pronunciationKeywordsText
                                .split(',', '，', '\n')
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .distinct()
                        }

                        if (parsedKeywords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "শনাক্তযোগ্য শব্দ (${parsedKeywords.size}টি):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                parsedKeywords.forEach { kw ->
                                    AssistChip(
                                        onClick = {
                                            val updated = parsedKeywords.filter { it != kw }.joinToString(", ")
                                            pronunciationKeywordsText = updated
                                        },
                                        label = { Text(kw, style = MaterialTheme.typography.labelSmall) },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "মুছুন",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_product_button")) {
                        Text("বাতিল")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            val cleanName = ProductNameValidator.sanitizeDisplayName(name)
                            if (cleanName.isNotBlank() && !isDuplicateName) {
                                val validSizes = sizesState
                                    .filter { it.sizeLabel.isNotBlank() }
                                    .map { it.copy(sizeLabel = it.sizeLabel.trim()) }
                                val productToSave = Product(
                                    id = initialProduct?.id ?: 0L,
                                    name = cleanName,
                                    genericName = genericName.trim(),
                                    category = category,
                                    sizes = validSizes,
                                    usageInstructions = usageInstructions.trim(),
                                    targetPests = targetPests.trim(),
                                    description = initialProduct?.description ?: "",
                                    barcode = barcode.trim(),
                                    imageBase64OrUri = imageBase64,
                                    createdAt = initialProduct?.createdAt ?: System.currentTimeMillis(),
                                    syncId = initialProduct?.syncId ?: ""
                                )
                                val keywordsList = pronunciationKeywordsText
                                    .split(',', '，', '\n')
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                onSave(productToSave, keywordsList)
                            }
                        },
                        enabled = name.isNotBlank() && !isDuplicateName,
                        modifier = Modifier.testTag("save_product_button")
                    ) {
                        Text("সংরক্ষণ করুন")
                    }
                }
            }
        }
    }

    if (showInAppPhotoCamera) {
        InAppPhotoCaptureDialog(
            onDismiss = { showInAppPhotoCamera = false },
            onPhotoCaptured = { bitmap ->
                imageBase64 = encodeScaledBitmapToBase64(bitmap)
                bitmap.recycle()
                showInAppPhotoCamera = false
            }
        )
    }

    if (showCameraScannerModal) {
        Dialog(onDismissRequest = { showCameraScannerModal = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CameraScannerView(
                        onBarcodeDetected = { detectedCode ->
                            barcode = detectedCode
                            showCameraScannerModal = false
                        }
                    )
                    IconButton(
                        onClick = { showCameraScannerModal = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }
            }
        }
    }
}

private fun normalizeNumericDigits(input: String): String {
    val bengaliToAscii = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )
    return input.map { bengaliToAscii[it] ?: it }.filter { it.isDigit() }.joinToString("")
}

private fun encodeScaledBitmapToBase64(bitmap: Bitmap, maxDimension: Int = 400): String {
    val width = bitmap.width
    val height = bitmap.height
    val scaled = if (width > maxDimension || height > maxDimension) {
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (ratio > 1f) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    } else {
        bitmap
    }

    val outputStream = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
    if (scaled !== bitmap) {
        scaled.recycle()
    }
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}
