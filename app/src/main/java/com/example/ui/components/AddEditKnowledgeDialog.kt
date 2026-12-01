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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.model.KnowledgeEntry

@Composable
fun AddEditKnowledgeDialog(
    initialEntry: KnowledgeEntry? = null,
    onDismiss: () -> Unit,
    onSave: (KnowledgeEntry) -> Unit
) {
    var topic by remember { mutableStateOf(initialEntry?.topic ?: "") }
    var crop by remember { mutableStateOf(initialEntry?.crop ?: "") }
    var pestOrDisease by remember { mutableStateOf(initialEntry?.pestOrDisease ?: "") }
    var question by remember { mutableStateOf(initialEntry?.question ?: "") }
    var answer by remember { mutableStateOf(initialEntry?.answer ?: "") }
    var keywordsStr by remember { mutableStateOf(initialEntry?.keywords?.joinToString(", ") ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_edit_knowledge_dialog"),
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
                        text = if (initialEntry == null) "চ্যাটবট ট্রেইনিং / নতুন নলেজ" else "নলেজ এন্ট্রি সম্পাদনা",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_knowledge_dialog_button")) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("বিষয় / শিরোনাম (যেমন: ভুট্টার ফল আর্মিওয়ার্ম)") },
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_topic_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = crop,
                        onValueChange = { crop = it },
                        label = { Text("ফসল (যেমন: ভুট্টা)") },
                        modifier = Modifier.weight(1f).testTag("knowledge_crop_input"),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = pestOrDisease,
                        onValueChange = { pestOrDisease = it },
                        label = { Text("রোগ / পোকা") },
                        modifier = Modifier.weight(1f).testTag("knowledge_pest_input"),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("কাস্টমার বা কৃষকের সম্ভাব্য প্রশ্ন") },
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_question_input"),
                    minLines = 2
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("চ্যাটবটের বিস্তারিত উত্তর ও সঠিক চিকিৎসা") },
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_answer_input"),
                    minLines = 3,
                    maxLines = 6
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = keywordsStr,
                    onValueChange = { keywordsStr = it },
                    label = { Text("কীওয়ার্ডস (কমা দিয়ে আলাদা করুন)") },
                    modifier = Modifier.fillMaxWidth().testTag("knowledge_keywords_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_knowledge_button")) {
                        Text("বাতিল")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (topic.isNotBlank() && answer.isNotBlank()) {
                                val kwList = keywordsStr.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }

                                val entry = KnowledgeEntry(
                                    id = initialEntry?.id ?: 0L,
                                    topic = topic.trim(),
                                    crop = crop.trim(),
                                    pestOrDisease = pestOrDisease.trim(),
                                    question = question.trim(),
                                    answer = answer.trim(),
                                    keywords = kwList
                                )
                                onSave(entry)
                            }
                        },
                        enabled = topic.isNotBlank() && answer.isNotBlank(),
                        modifier = Modifier.testTag("save_knowledge_button")
                    ) {
                        Text("সংরক্ষণ করুন")
                    }
                }
            }
        }
    }
}
