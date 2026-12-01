package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.LiveCameraScanScreen
import com.example.ui.screens.ProductListScreen
import com.example.viewmodel.ShopViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.collectLatest

enum class MainDestination(val label: String, val icon: ImageVector) {
    CHAT("ভয়েস চ্যাট", Icons.AutoMirrored.Filled.Chat),
    PRODUCTS("পণ্য ও দর", Icons.Default.Inventory2),
    KNOWLEDGE("নলেজবেস", Icons.Default.Psychology),
    BACKUP("ব্যাকআপ", Icons.Default.Backup)
}

@Composable
fun MainScreen(
    viewModel: ShopViewModel,
    currentUser: FirebaseUser?,
    onSignOut: () -> Unit,
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    var currentDestination by remember { mutableStateOf(MainDestination.CHAT) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    val unansweredQueries by viewModel.unansweredQueries.collectAsState()

    // Toast event listener
    LaunchedEffect(Unit) {
        viewModel.toastEvent.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    // Back handling
    BackHandler(enabled = isLiveCameraActive || currentDestination != MainDestination.CHAT) {
        if (isLiveCameraActive) {
            isLiveCameraActive = false
        } else if (currentDestination != MainDestination.CHAT) {
            currentDestination = MainDestination.CHAT
        }
    }

    if (isLiveCameraActive) {
        LiveCameraScanScreen(
            viewModel = viewModel,
            onBackToChat = { isLiveCameraActive = false }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    MainDestination.entries.forEach { destination ->
                        val selected = currentDestination == destination
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (destination != MainDestination.CHAT) {
                                    viewModel.endVoiceSession()
                                }
                                currentDestination = destination
                            },
                            icon = {
                                if (destination == MainDestination.KNOWLEDGE && unansweredQueries.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("${unansweredQueries.size}")
                                            }
                                        }
                                    ) {
                                        Icon(destination.icon, contentDescription = destination.label)
                                    }
                                } else {
                                    Icon(destination.icon, contentDescription = destination.label)
                                }
                            },
                            label = { Text(destination.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_${destination.name.lowercase()}")
                        )
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (currentDestination) {
                    MainDestination.CHAT -> ChatScreen(
                        viewModel = viewModel,
                        onNavigateToCameraScan = { isLiveCameraActive = true },
                        onRequestSignIn = onRequestSignIn
                    )
                    MainDestination.PRODUCTS -> ProductListScreen(
                        viewModel = viewModel
                    )
                    MainDestination.KNOWLEDGE -> KnowledgeBaseScreen(
                        viewModel = viewModel
                    )
                    MainDestination.BACKUP -> BackupRestoreScreen(
                        viewModel = viewModel,
                        currentUser = currentUser,
                        onSignOut = onSignOut,
                        onRequestSignIn = onRequestSignIn
                    )
                }
            }
        }
    }
}
