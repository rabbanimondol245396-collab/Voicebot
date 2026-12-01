package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.Product
import java.util.Locale
import kotlin.math.abs

@Composable
fun QuickPriceUpdatePanel(
    allProducts: List<Product>,
    filteredProducts: List<Product>,
    priceDrafts: MutableMap<Pair<Long, Int>, String>,
    isSaving: Boolean,
    onSaveAll: (List<Product>) -> Unit,
    onDiscardAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draftSummary by remember(allProducts) {
        derivedStateOf {
            val modifiedProducts = mutableListOf<Product>()
            val modifiedProductIds = mutableSetOf<Long>()
            val invalidKeys = mutableSetOf<Pair<Long, Int>>()

            for (product in allProducts) {
                var productChanged = false
                val newSizes = product.sizes.mapIndexed { index, size ->
                    val key = product.id to index
                    val draftText = priceDrafts[key]
                    if (draftText == null) {
                        size
                    } else {
                        val parsed = parseFlexiblePrice(draftText)
                        if (parsed == null || parsed <= 0.0) {
                            invalidKeys.add(key)
                            size
                        } else if (abs(parsed - size.price) > 0.001) {
                            productChanged = true
                            size.copy(price = parsed)
                        } else {
                            size
                        }
                    }
                }
                if (productChanged) {
                    modifiedProductIds.add(product.id)
                    modifiedProducts.add(product.copy(sizes = newSizes))
                }
            }

            QuickPriceDraftSummary(
                modifiedProducts = modifiedProducts,
                modifiedProductIds = modifiedProductIds,
                invalidKeys = invalidKeys
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "মোট পণ্য: ${filteredProducts.size} টি",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PriceChange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "সাইজের ঘরে নতুন দাম লিখুন",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        if (filteredProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "কোনো কীটনাশক পণ্য পাওয়া যায়নি",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredProducts, key = { it.id }) { product ->
                    val isProductModified = draftSummary.modifiedProductIds.contains(product.id)
                    val hasInvalidForProduct = product.sizes.indices.any { idx ->
                        draftSummary.invalidKeys.contains(product.id to idx)
                    }

                    QuickPriceProductCard(
                        product = product,
                        priceDrafts = priceDrafts,
                        isModified = isProductModified,
                        hasInvalidInput = hasInvalidForProduct,
                        invalidKeys = draftSummary.invalidKeys,
                        enabled = !isSaving
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }

        AnimatedVisibility(
            visible = draftSummary.modifiedProducts.isNotEmpty() || draftSummary.invalidKeys.isNotEmpty() || isSaving,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    val hasErrors = draftSummary.invalidKeys.isNotEmpty()
                    val statusText = when {
                        isSaving -> "দাম সংরক্ষণ ও সিঙ্ক হচ্ছে..."
                        hasErrors -> "${draftSummary.invalidKeys.size}টি সাইজের দাম সঠিক নয় (০-এর বেশি সংখ্যা লিখুন)"
                        else -> "${draftSummary.modifiedProducts.size}টি পণ্যের দাম পরিবর্তিত হয়েছে"
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasErrors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDiscardAll,
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("quick_price_discard_button")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "বাতিল",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("বাতিল")
                        }

                        Button(
                            onClick = { onSaveAll(draftSummary.modifiedProducts) },
                            enabled = draftSummary.modifiedProducts.isNotEmpty() && !hasErrors && !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("quick_price_save_all_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("সেভ হচ্ছে...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "সব সেভ করুন",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "সব সেভ করুন (${draftSummary.modifiedProducts.size})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPriceProductCard(
    product: Product,
    priceDrafts: MutableMap<Pair<Long, Int>, String>,
    isModified: Boolean,
    hasInvalidInput: Boolean,
    invalidKeys: Set<Pair<Long, Int>>,
    enabled: Boolean
) {
    val borderColor = when {
        hasInvalidInput -> MaterialTheme.colorScheme.error
        isModified -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_price_card_${product.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isModified || hasInvalidInput) 1.5.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(
            containerColor = if (isModified) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isModified) 3.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val subtitleParts = listOfNotNull(
                        product.genericName.takeIf { it.isNotBlank() },
                        product.category.takeIf { it.isNotBlank() }
                    )
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isModified) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "পরিবর্তিত",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (product.sizes.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "কোনো সাইজ যুক্ত নেই — পণ্য তালিকা থেকে সাইজ যোগ করুন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    product.sizes.forEachIndexed { index, size ->
                        val key = product.id to index
                        val currentValue = priceDrafts[key] ?: formatPriceForInput(size.price)
                        val isRowInvalid = invalidKeys.contains(key)
                        val parsedVal = parseFlexiblePrice(currentValue)
                        val isRowModified = parsedVal != null && parsedVal > 0.0 && abs(parsedVal - size.price) > 0.001

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = size.sizeLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (isRowModified || isRowInvalid) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "আগের দাম: ৳${formatPriceForInput(size.price)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isRowInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            OutlinedTextField(
                                value = currentValue,
                                onValueChange = { newText ->
                                    val sanitized = sanitizePriceInput(newText)
                                    val parsedNew = parseFlexiblePrice(sanitized)
                                    if (parsedNew != null && abs(parsedNew - size.price) <= 0.001 && sanitized == formatPriceForInput(size.price)) {
                                        priceDrafts.remove(key)
                                    } else {
                                        priceDrafts[key] = sanitized
                                    }
                                },
                                enabled = enabled,
                                singleLine = true,
                                isError = isRowInvalid,
                                prefix = {
                                    Text(
                                        text = "৳",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = if (isRowModified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = if (isRowModified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(142.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_price_input_${product.id}_$index")
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuickPriceDraftSummary(
    val modifiedProducts: List<Product>,
    val modifiedProductIds: Set<Long>,
    val invalidKeys: Set<Pair<Long, Int>>
)

internal fun normalizeBengaliDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private fun sanitizePriceInput(raw: String): String {
    val filtered = StringBuilder()
    var dotSeen = false
    for (ch in raw) {
        if (ch in '0'..'9' || ch in '০'..'৯') {
            filtered.append(ch)
        } else if (ch == '.' && !dotSeen) {
            filtered.append('.')
            dotSeen = true
        }
    }
    return filtered.toString().take(10)
}

internal fun parseFlexiblePrice(raw: String): Double? {
    val normalized = normalizeBengaliDigits(raw).trim()
    if (normalized.isBlank() || normalized == ".") return null
    val value = normalized.toDoubleOrNull() ?: return null
    return if (value.isFinite()) value else null
}

internal fun formatPriceForInput(price: Double): String {
    return if (abs(price - price.toLong().toDouble()) < 0.001) {
        price.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", price).trimEnd('0').trimEnd('.')
    }
}
