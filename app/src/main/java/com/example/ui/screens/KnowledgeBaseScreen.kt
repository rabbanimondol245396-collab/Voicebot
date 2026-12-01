package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.KnowledgeEntry
import com.example.model.PronunciationCorrection
import com.example.model.UnansweredQuery
import com.example.ui.components.AddEditKnowledgeDialog
import com.example.ui.components.AddEditPronunciationDialog
import com.example.viewmodel.ShopViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeBaseScreen(
    viewModel: ShopViewModel
) {
    val knowledgeList by viewModel.knowledgeBase.collectAsState()
    val pronunciationList by viewModel.pronunciations.collectAsState()
    val unansweredList by viewModel.unansweredQueries.collectAsState()
    val products by viewModel.products.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: নলেজ, 1: উচ্চারণ ডিকশনারি, 2: শেখার তালিকা

    // Knowledge state
    var knowledgeSearchQuery by remember { mutableStateOf("") }
    var showAddKnowledgeDialog by remember { mutableStateOf(false) }
    var editingKnowledgeEntry by remember { mutableStateOf<KnowledgeEntry?>(null) }
    var knowledgeToDelete by remember { mutableStateOf<KnowledgeEntry?>(null) }

    // Pronunciation state
    var pronunciationSearchQuery by remember { mutableStateOf("") }
    var showAddPronunciationDialog by remember { mutableStateOf(false) }
    var editingPronunciationEntry by remember { mutableStateOf<PronunciationCorrection?>(null) }
    var pronunciationToDelete by remember { mutableStateOf<PronunciationCorrection?>(null) }

    // Unanswered Query -> Training state
    var trainingAsKnowledgeItem by remember { mutableStateOf<UnansweredQuery?>(null) }
    var trainingAsPronunciationItem by remember { mutableStateOf<UnansweredQuery?>(null) }
    var showClearAllUnansweredConfirm by remember { mutableStateOf(false) }

    val filteredKnowledge = knowledgeList.filter { entry ->
        knowledgeSearchQuery.isBlank() ||
                entry.topic.contains(knowledgeSearchQuery, ignoreCase = true) ||
                entry.crop.contains(knowledgeSearchQuery, ignoreCase = true) ||
                entry.pestOrDisease.contains(knowledgeSearchQuery, ignoreCase = true) ||
                entry.question.contains(knowledgeSearchQuery, ignoreCase = true) ||
                entry.answer.contains(knowledgeSearchQuery, ignoreCase = true)
    }

    val filteredPronunciations = pronunciationList.filter { item ->
        pronunciationSearchQuery.isBlank() ||
                item.misheardWord.contains(pronunciationSearchQuery, ignoreCase = true) ||
                item.correctProductName.contains(pronunciationSearchQuery, ignoreCase = true) ||
                item.notes.contains(pronunciationSearchQuery, ignoreCase = true)
    }

    Scaffold(
        floatingActionButton = {
            when (selectedTabIndex) {
                0 -> {
                    FloatingActionButton(
                        onClick = { showAddKnowledgeDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("add_knowledge_fab")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("চ্যাটবট ট্রেইনিং", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                1 -> {
                    FloatingActionButton(
                        onClick = { showAddPronunciationDialog = true },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("add_pronunciation_fab")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("নতুন উচ্চারণ সংশোধন", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // M3 ScrollableTabRow: নলেজবেস, উচ্চারণ ডিকশনারি এবং শেখার তালিকা
            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = when (selectedTabIndex) {
                            0 -> MaterialTheme.colorScheme.primary
                            1 -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                    )
                }
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ModelTraining, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("রোগ ও নলেজ (${knowledgeList.size})")
                        }
                    },
                    modifier = Modifier.testTag("tab_knowledge_guides")
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("উচ্চারণ ডিকশনারি (${pronunciationList.size})")
                        }
                    },
                    modifier = Modifier.testTag("tab_pronunciation_dictionary")
                )
                Tab(
                    selected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("শেখার তালিকা (${unansweredList.size})")
                        }
                    },
                    modifier = Modifier.testTag("tab_unanswered_queries")
                )
            }

            when (selectedTabIndex) {
                0 -> {
                    // Tab 0 Content: Disease & Pest Knowledge
                    Column(modifier = Modifier.fillMaxSize()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "রোগ ও পোকা নিধন নির্দেশিকা",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "কৃষকদের প্রশ্নের উত্তর দিতে চ্যাটবট এই জ্ঞানভাণ্ডার ব্যবহার করে। প্রয়োজনমতো এডিট ও ডিলিট করুন।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            OutlinedTextField(
                                value = knowledgeSearchQuery,
                                onValueChange = { knowledgeSearchQuery = it },
                                placeholder = { Text("ফসল, রোগ বা প্রশ্ন খুঁজুন...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("knowledge_search_input"),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                singleLine = true
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredKnowledge, key = { it.id }) { entry ->
                                KnowledgeItemCard(
                                    entry = entry,
                                    onEdit = { editingKnowledgeEntry = entry },
                                    onDelete = { knowledgeToDelete = entry }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(80.dp)) }
                        }
                    }
                }

                1 -> {
                    // Tab 1 Content: Pronunciation & Spelling Dictionary
                    Column(modifier = Modifier.fillMaxSize()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "উচ্চারণ ও বানান সংশোধক ডিকশনারি",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "ভয়েস চ্যাটে কৃষকদের আঞ্চলিক উচ্চারণ বা ভুল শুনলে চ্যাটবট নিজে থেকেই সঠিক পণ্যে রূপান্তর করে নিবে।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Button(
                                    onClick = { viewModel.autoGeneratePronunciationsWithAi() },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_auto_generate_pronunciations_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "AI দিয়ে পণ্য তালিকা থেকে অটো ভ্যারিয়েন্ট তৈরি করুন",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                            OutlinedTextField(
                                value = pronunciationSearchQuery,
                                onValueChange = { pronunciationSearchQuery = it },
                                placeholder = { Text("উচ্চারণ, ভুল বানান বা পণ্য খুঁজুন...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pronunciation_search_input"),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                singleLine = true
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (filteredPronunciations.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "কোনো উচ্চারণ সংশোধন পাওয়া যায়নি।\nউপরে 'AI দিয়ে অটো ভ্যারিয়েন্ট তৈরি করুন' ক্লিক করুন অথবা নতুন যোগ করুন।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Gray,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredPronunciations, key = { it.id }) { item ->
                                    PronunciationItemCard(
                                        item = item,
                                        onEdit = { editingPronunciationEntry = item },
                                        onDelete = { pronunciationToDelete = item }
                                    )
                                }
                                item { Spacer(modifier = Modifier.height(80.dp)) }
                            }
                        }
                    }
                }

                else -> {
                    // Tab 2 Content: Unanswered Queries ("শেখার তালিকা")
                    Column(modifier = Modifier.fillMaxSize()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Default.School,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "অজানা প্রশ্ন (শেখার তালিকা)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Text(
                                                text = "ভয়েস চ্যাটে বট যে প্রশ্ন বুঝতে পারেনি তা এখানে জমা থাকে। ১ ক্লিকেই নলেজবেস বা উচ্চারণ ডিকশনারিতে যোগ করুন।",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }

                                if (unansweredList.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        OutlinedButton(
                                            onClick = { showClearAllUnansweredConfirm = true },
                                            modifier = Modifier.testTag("clear_all_unanswered_button")
                                        ) {
                                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("তালিকা খালি করুন")
                                        }
                                    }
                                }
                            }
                        }

                        if (unansweredList.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "এখন কোনো অজানা প্রশ্ন জমা নেই!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "চ্যাটবট কোনো প্রশ্নের উত্তর না পেলে বা পণ্য চিনতে না পারলে সেটি স্বয়ংক্রিয়ভাবে এখানে জমা হবে।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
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
                                items(unansweredList, key = { it.id }) { queryItem ->
                                    UnansweredQueryCard(
                                        item = queryItem,
                                        onAddToKnowledge = { trainingAsKnowledgeItem = queryItem },
                                        onAddToPronunciation = { trainingAsPronunciationItem = queryItem },
                                        onDelete = { viewModel.deleteUnansweredQuery(queryItem) }
                                    )
                                }
                                item { Spacer(modifier = Modifier.height(24.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Knowledge Dialogs
    if (showAddKnowledgeDialog) {
        AddEditKnowledgeDialog(
            initialEntry = null,
            onDismiss = { showAddKnowledgeDialog = false },
            onSave = { newEntry ->
                viewModel.saveKnowledge(newEntry) {
                    showAddKnowledgeDialog = false
                }
            }
        )
    }

    if (editingKnowledgeEntry != null) {
        AddEditKnowledgeDialog(
            initialEntry = editingKnowledgeEntry,
            onDismiss = { editingKnowledgeEntry = null },
            onSave = { updatedEntry ->
                viewModel.saveKnowledge(updatedEntry) {
                    editingKnowledgeEntry = null
                }
            }
        )
    }

    if (trainingAsKnowledgeItem != null) {
        val targetUnanswered = trainingAsKnowledgeItem!!
        val prefilledKnowledge = remember(targetUnanswered) {
            KnowledgeEntry(
                id = 0L,
                topic = targetUnanswered.queryText.take(45),
                question = targetUnanswered.queryText,
                answer = "",
                keywords = extractSuggestedKeywords(targetUnanswered.queryText)
            )
        }
        AddEditKnowledgeDialog(
            initialEntry = prefilledKnowledge,
            onDismiss = { trainingAsKnowledgeItem = null },
            onSave = { savedEntry ->
                viewModel.resolveUnansweredAsKnowledge(
                    unanswered = targetUnanswered,
                    entry = savedEntry.copy(id = 0L)
                ) {
                    trainingAsKnowledgeItem = null
                }
            }
        )
    }

    if (knowledgeToDelete != null) {
        AlertDialog(
            onDismissRequest = { knowledgeToDelete = null },
            title = { Text("নলেজ এন্ট্রি মুছবেন?") },
            text = { Text("'${knowledgeToDelete?.topic}' এন্ট্রিটি সত্যিই মুছে ফেলতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        knowledgeToDelete?.let { viewModel.deleteKnowledge(it) }
                        knowledgeToDelete = null
                    }
                ) {
                    Text("মুছুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { knowledgeToDelete = null }) {
                    Text("বাতিল")
                }
            }
        )
    }

    // Pronunciation Dialogs
    if (showAddPronunciationDialog) {
        AddEditPronunciationDialog(
            initialCorrection = null,
            products = products,
            onDismiss = { showAddPronunciationDialog = false },
            onSave = { newCorrection ->
                viewModel.savePronunciation(newCorrection) {
                    showAddPronunciationDialog = false
                }
            }
        )
    }

    if (editingPronunciationEntry != null) {
        AddEditPronunciationDialog(
            initialCorrection = editingPronunciationEntry,
            products = products,
            onDismiss = { editingPronunciationEntry = null },
            onSave = { updatedCorrection ->
                viewModel.savePronunciation(updatedCorrection) {
                    editingPronunciationEntry = null
                }
            }
        )
    }

    if (trainingAsPronunciationItem != null) {
        val targetUnanswered = trainingAsPronunciationItem!!
        val prefilledCorrection = remember(targetUnanswered) {
            PronunciationCorrection(
                id = 0L,
                misheardWord = extractMisheardCandidate(targetUnanswered.queryText),
                correctProductName = products.firstOrNull()?.name ?: "",
                productId = products.firstOrNull()?.id,
                notes = "শেখার তালিকা থেকে যুক্ত"
            )
        }
        AddEditPronunciationDialog(
            initialCorrection = prefilledCorrection,
            products = products,
            onDismiss = { trainingAsPronunciationItem = null },
            onSave = { savedCorrection ->
                viewModel.resolveUnansweredAsPronunciation(
                    unanswered = targetUnanswered,
                    correction = savedCorrection.copy(id = 0L)
                ) {
                    trainingAsPronunciationItem = null
                }
            }
        )
    }

    if (pronunciationToDelete != null) {
        AlertDialog(
            onDismissRequest = { pronunciationToDelete = null },
            title = { Text("উচ্চারণ রূপ মুছবেন?") },
            text = { Text("'${pronunciationToDelete?.misheardWord}' সংশোধন রূপটি ডিকশনারি থেকে মুছে ফেলতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pronunciationToDelete?.let { viewModel.deletePronunciation(it) }
                        pronunciationToDelete = null
                    }
                ) {
                    Text("মুছুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pronunciationToDelete = null }) {
                    Text("বাতিল")
                }
            }
        )
    }

    if (showClearAllUnansweredConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllUnansweredConfirm = false },
            title = { Text("সব অজানা প্রশ্ন মুছবেন?") },
            text = { Text("শেখার তালিকায় থাকা সকল ${unansweredList.size}টি প্রশ্ন মুছে ফেলতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllUnansweredQueries()
                        showClearAllUnansweredConfirm = false
                    }
                ) {
                    Text("সব মুছুন", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllUnansweredConfirm = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun UnansweredQueryCard(
    item: UnansweredQuery,
    onAddToKnowledge: () -> Unit,
    onAddToPronunciation: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedDate = remember(item.lastAskedAt) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.lastAskedAt))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unanswered_query_card_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${item.askCount} বার জিজ্ঞাসিত",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "\"${item.queryText}\"",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp).testTag("delete_unanswered_${item.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddToKnowledge,
                    modifier = Modifier.weight(1f).testTag("train_as_knowledge_${item.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("নলেজে যোগ", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onAddToPronunciation,
                    modifier = Modifier.weight(1f).testTag("train_as_pronunciation_${item.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("উচ্চারণ রূপ", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun extractSuggestedKeywords(query: String): List<String> {
    val stopWords = setOf(
        "এর", "দাম", "কত", "টাকা", "কি", "কী", "হবে", "দিব", "করব", "ব্যবহার",
        "নিয়ম", "মাত্রা", "ভাই", "আছে", "নাকি", "জন্য", "কোন", "কেমন", "হয়"
    )
    return query.split(" ", "?", "।", ",", "!")
        .map { it.trim() }
        .filter { it.length >= 3 && !stopWords.contains(it.lowercase()) }
        .distinct()
        .take(5)
}

private fun extractMisheardCandidate(query: String): String {
    val cleaned = query
        .replace(Regex("(এর\\s+)?(দাম\\s+কত|রেট\\s+কত|মূল্য\\s+কত|ব্যবহার\\s+বিধি|নিয়ম|কত\\s+টাকা|আছে\\s+নাকি|আছে|দাম|কত)[?।!]*"), "")
        .trim()
    return cleaned.ifBlank { query.trim() }
}

@Composable
fun PronunciationItemCard(
    item: PronunciationCorrection,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pronunciation_item_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.misheardWord,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "রূপান্তরিত হবে",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = item.correctProductName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (item.notes.isNotBlank() || item.isAutoGenerated) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isAutoGenerated) {
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "AI জেনারেটেড",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (item.notes.isNotBlank()) {
                            Text(
                                text = item.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp).testTag("edit_pronunciation_${item.id}")) {
                    Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp).testTag("delete_pronunciation_${item.id}")) {
                    Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeItemCard(
    entry: KnowledgeEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("knowledge_item_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .clickable { isExpanded = !isExpanded }
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.topic,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (entry.crop.isNotBlank() || entry.pestOrDisease.isNotBlank()) {
                        Text(
                            text = listOf(entry.crop, entry.pestOrDisease).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp).testTag("edit_knowledge_btn_${entry.id}")) {
                        Icon(Icons.Default.Edit, contentDescription = "এডিট", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp).testTag("delete_knowledge_btn_${entry.id}")) {
                        Icon(Icons.Default.Delete, contentDescription = "ডিলিট", tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = { isExpanded = !isExpanded }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "সংক্ষেপ করুন" else "বিস্তারিত দেখুন"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "প্রশ্ন: ${entry.question}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "চ্যাটবটের উত্তর:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.answer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (entry.keywords.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            entry.keywords.forEach { kw ->
                                AssistChip(
                                    onClick = {},
                                    label = { Text(kw, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
