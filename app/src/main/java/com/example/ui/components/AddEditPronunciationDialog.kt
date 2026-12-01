package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.Product
import com.example.model.PronunciationCorrection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditPronunciationDialog(
    initialCorrection: PronunciationCorrection? = null,
    products: List<Product>,
    onDismiss: () -> Unit,
    onSave: (PronunciationCorrection) -> Unit
) {
    var misheardWord by remember { mutableStateOf(initialCorrection?.misheardWord ?: "") }
    var selectedProduct by remember {
        mutableStateOf(
            products.find { it.id == initialCorrection?.productId || it.name == initialCorrection?.correctProductName }
                ?: products.firstOrNull()
        )
    }
    var customProductName by remember { mutableStateOf(initialCorrection?.correctProductName ?: "") }
    var notes by remember { mutableStateOf(initialCorrection?.notes ?: "") }
    var isProductDropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_edit_pronunciation_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialCorrection == null) "উচ্চারণ সংশোধন যোগ করুন" else "উচ্চারণ রূপ সম্পাদনা",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_pronunciation_dialog_button")) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Misheard Spoken Word / Regional Pronunciation Input
                OutlinedTextField(
                    value = misheardWord,
                    onValueChange = { misheardWord = it },
                    label = { Text("ভুল শোনা বা মুখের আঞ্চলিক শব্দ (যেমন: ভিটাবাক্স)") },
                    placeholder = { Text("যেমন: এমিস্টর, ভারতিমেক, রেডোমিল") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("misheard_word_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // PRODUCT SELECTOR DROPDOWN (Requirement: পণ্যগুলো বেছে নেওয়ার ব্যবস্থা থাকবে)
                Text(
                    text = "সঠিক পণ্য বেছে নিন (তালিকা থেকে নির্বাচন করুন):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = isProductDropdownExpanded,
                    onExpandedChange = { isProductDropdownExpanded = !isProductDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.name ?: customProductName.ifBlank { "পণ্য নির্বাচন করুন" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("দোকানের কীটনাশক পণ্য") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isProductDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("select_product_for_pronunciation_dropdown")
                    )

                    ExposedDropdownMenu(
                        expanded = isProductDropdownExpanded,
                        onDismissRequest = { isProductDropdownExpanded = false }
                    ) {
                        products.forEach { prod ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(prod.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${prod.category} • ${prod.genericName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    selectedProduct = prod
                                    customProductName = prod.name
                                    isProductDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Notes / Description
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("নোট / বিবরণ (ঐচ্ছিক)") },
                    placeholder = { Text("যেমন: কৃষকদের আঞ্চলিক উচ্চারণ") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pronunciation_notes_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_pronunciation_button")) {
                        Text("বাতিল")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            val targetName = selectedProduct?.name ?: customProductName.trim()
                            if (misheardWord.isNotBlank() && targetName.isNotBlank()) {
                                val correction = PronunciationCorrection(
                                    id = initialCorrection?.id ?: 0L,
                                    misheardWord = misheardWord.trim(),
                                    correctProductName = targetName,
                                    productId = selectedProduct?.id,
                                    notes = notes.trim(),
                                    isAutoGenerated = false
                                )
                                onSave(correction)
                            }
                        },
                        enabled = misheardWord.isNotBlank() && (selectedProduct != null || customProductName.isNotBlank()),
                        modifier = Modifier.testTag("save_pronunciation_button")
                    ) {
                        Text("সংরক্ষণ করুন")
                    }
                }
            }
        }
    }
}
