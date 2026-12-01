package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.cloud.SyncStatus
import com.example.network.InternetAccessRequiredDialog
import com.example.network.NetworkConnectivityHelper
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.Product
import com.example.model.ProductSize
import com.example.speech.SpeechState
import com.example.viewmodel.ShopViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ShopViewModel,
    onNavigateToCameraScan: () -> Unit,
    onRequestSignIn: () -> Unit = {}
) {
    val context = LocalContext.current
    val messages by viewModel.chatMessages.collectAsState()
    val speechState by viewModel.speechState.collectAsState()
    val partialText by viewModel.partialSpeechText.collectAsState()
    val isTtsSpeaking by viewModel.isTtsSpeaking.collectAsState()
    val isTtsEnabled by viewModel.isTtsEnabled.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    var textInput by remember { mutableStateOf("") }
    var showInternetDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Stop active voice session if leaving ChatScreen
    DisposableEffect(Unit) {
        onDispose {
            viewModel.endVoiceSession()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.startListening()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val isListening = speechState is SpeechState.Listening || speechState is SpeechState.Ready
    val speechErrorMessage = (speechState as? SpeechState.Error)?.message

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.25f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Toolbar Control Bar: Shop Banner & TTS controls
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "রাব্বানী ট্রেডার্স হেল্পডেস্ক",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isTtsSpeaking) "উত্তর বলা হচ্ছে..." else "বাংলা ভয়েস সহায়তা সক্রিয়",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isTtsSpeaking) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val isCloudSyncEnabled = viewModel.isCloudSyncEnabled
                        val (syncLabel, syncColor) = if (!isCloudSyncEnabled) {
                            "অফলাইন মোড" to MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            when (syncStatus) {
                                is SyncStatus.Syncing -> "সিঙ্ক হচ্ছে..." to MaterialTheme.colorScheme.secondary
                                is SyncStatus.Synced -> "লাইভ সিঙ্ক" to MaterialTheme.colorScheme.primary
                                is SyncStatus.Error -> "অফলাইন/ত্রুটি" to MaterialTheme.colorScheme.error
                                is SyncStatus.Idle -> "অপেক্ষমাণ" to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        }
                        Surface(
                            onClick = {
                                if (!NetworkConnectivityHelper.checkInternetStatus(context).isConnected) {
                                    showInternetDialog = true
                                } else if (isCloudSyncEnabled) {
                                    viewModel.syncNow()
                                } else {
                                    onRequestSignIn()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = syncColor.copy(alpha = 0.12f),
                            modifier = Modifier.testTag("chat_sync_status_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!isCloudSyncEnabled) {
                                    Icon(
                                        Icons.Default.CloudOff,
                                        contentDescription = "অফলাইন মোড (লগইন করতে ট্যাপ করুন)",
                                        tint = syncColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    when (syncStatus) {
                                        is SyncStatus.Syncing -> CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.5.dp,
                                            color = syncColor
                                        )
                                        is SyncStatus.Synced -> Icon(
                                            Icons.Default.CloudDone,
                                            contentDescription = "লাইভ সিঙ্ক চালু",
                                            tint = syncColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        is SyncStatus.Error -> Icon(
                                            Icons.Default.CloudOff,
                                            contentDescription = "সিঙ্ক ত্রুটি",
                                            tint = syncColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        is SyncStatus.Idle -> Icon(
                                            Icons.Default.CloudQueue,
                                            contentDescription = "সিঙ্ক অপেক্ষমাণ",
                                            tint = syncColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = syncLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = syncColor,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isTtsSpeaking) {
                        IconButton(
                            onClick = { viewModel.stopSpeaking() },
                            modifier = Modifier.testTag("stop_tts_button")
                        ) {
                            Icon(
                                Icons.Default.StopCircle,
                                contentDescription = "কথা থামান",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    IconButton(
                        onClick = { onNavigateToCameraScan() },
                        modifier = Modifier.testTag("chat_camera_scan_button")
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = "ক্যামেরা দিয়ে পণ্য স্ক্যান",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleTts() },
                        modifier = Modifier.testTag("toggle_tts_button")
                    ) {
                        Icon(
                            if (isTtsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeMute,
                            contentDescription = if (isTtsEnabled) "সাউন্ড চালু" else "সাউন্ড বন্ধ",
                            tint = if (isTtsEnabled) MaterialTheme.colorScheme.primary else Color.Gray
                        )
                    }
                }
            }
        }

        // Live partial speech recognition banner
        AnimatedVisibility(visible = isListening) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color.Red)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (partialText.isNotBlank()) partialText else "ভাই, আপনি বলুন... আমি শুনছি...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Speech Recognition Error Banner
        AnimatedVisibility(visible = speechErrorMessage != null && !isListening) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = speechErrorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    IconButton(
                        onClick = { viewModel.clearSpeechError() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "বন্ধ করুন",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }

            items(messages, key = { it.id }) { message ->
                ChatMessageItem(
                    message = message,
                    onSpeakAgain = { viewModel.speakMessage(message) }
                )
            }

            item {
                // Quick Suggestion Chips for Farmers
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Text(
                        text = "কৃষক ভাইদের সাধারণ প্রশ্নসমূহ (ক্লিক করুন):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "এমিস্টার টপ ১০০ মিলি কত?",
                            "ভার্টিমেক ৫০ মিলি এর দাম কত?",
                            "আলুর নাবি ধসায় কি দিব?",
                            "ধানের ব্লাস্ট রোগের সমাধান কি?",
                            "কীটনাশক ব্যবহারের সঠিক নিয়ম"
                        ).forEach { sampleQuery ->
                            AssistChip(
                                onClick = { viewModel.onUserSaid(sampleQuery) },
                                label = { Text(sampleQuery, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }

        // Bottom Voice & Text Input Section
        Surface(
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Big Pulsing Voice Recognition Button
                    Box(contentAlignment = Alignment.Center) {
                        if (isListening) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                            )
                        }
                        FloatingActionButton(
                            onClick = {
                                if (isListening) {
                                    viewModel.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.startListening()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_mic_button")
                        ) {
                            Icon(
                                if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = if (isListening) "ভয়েস বন্ধ করুন" else "বাংলায় কথা বলুন"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("মুখে বলুন বা এখানে লিখুন...", style = MaterialTheme.typography.bodyMedium) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_text_input"),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                viewModel.onUserSaid(textInput)
                                textInput = ""
                            }
                        },
                        enabled = textInput.isNotBlank(),
                        modifier = Modifier
                            .background(
                                if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary else Color.LightGray,
                                CircleShape
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "পাঠান",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showInternetDialog) {
        InternetAccessRequiredDialog(
            onDismiss = { showInternetDialog = false },
            onOpenInternetSettings = {
                NetworkConnectivityHelper.openInternetSettings(context)
            },
            onRetry = {
                if (NetworkConnectivityHelper.checkInternetStatus(context).isConnected) {
                    showInternetDialog = false
                    if (viewModel.isCloudSyncEnabled) {
                        viewModel.syncNow()
                    } else {
                        onRequestSignIn()
                    }
                }
            }
        )
    }
}

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    onSpeakAgain: () -> Unit
) {
    val isUser = message.sender == MessageSender.USER
    val isSystem = message.sender == MessageSender.SYSTEM

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 2.dp,
                bottomEnd = if (isUser) 2.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isUser -> MaterialTheme.colorScheme.primary
                    isSystem -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.85f else 0.95f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (message.sender) {
                            MessageSender.USER -> "আপনি"
                            MessageSender.BOT -> "রাব্বানী ট্রেডার্স"
                            MessageSender.SYSTEM -> "সিস্টেম নোটিশ"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isUser) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary
                    )

                    if (!isUser) {
                        IconButton(
                            onClick = onSpeakAgain,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "পুনরায় শুনুন",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )

                if (message.matchedProduct != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ProductHighlightCard(
                        product = message.matchedProduct,
                        highlightedSize = message.matchedSize
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductHighlightCard(
    product: Product,
    highlightedSize: ProductSize?
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "সাইজ ভিত্তিক মূল্য তালিকা:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                product.sizes.forEach { size ->
                    val isSelected = highlightedSize?.sizeLabel == size.sizeLabel
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${size.sizeLabel}: ৳${size.price.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
