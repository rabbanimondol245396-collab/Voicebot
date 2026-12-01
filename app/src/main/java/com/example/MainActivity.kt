package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
import com.example.data.ShopRepository
import com.example.ui.MainScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val authState by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var isLoginSkipped by rememberSaveable { mutableStateOf(false) }
    var autoCheckOnLaunch by rememberSaveable { mutableStateOf(true) }

    val user = authState
    LaunchedEffect(user?.uid) {
        if (user != null) {
            isLoginSkipped = false
        }
    }

    if (user == null && !isLoginSkipped) {
        AuthScreen(
            autoCheckOnLaunch = autoCheckOnLaunch,
            onSkip = {
                isLoginSkipped = true
            }
        )
    } else {
        val effectiveUid = user?.uid ?: ""
        val scopeKey = user?.uid ?: "guest_offline"

        key(scopeKey) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val shopViewModel: ShopViewModel = viewModel(
                key = scopeKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val repository = ShopRepository(app.applicationContext, db, effectiveUid)
                        ShopViewModel(
                            applicationContext = app.applicationContext,
                            repository = repository,
                            currentUserId = effectiveUid
                        )
                    }
                }
            )

            MainScreen(
                viewModel = shopViewModel,
                currentUser = user,
                onSignOut = {
                    signOutGoogle(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeFirebaseSignOut = {
                            shopViewModel.stopSyncBeforeSignOut()
                        },
                        onSignOutComplete = {
                            autoCheckOnLaunch = false
                            isLoginSkipped = false
                        }
                    )
                },
                onRequestSignIn = {
                    autoCheckOnLaunch = false
                    isLoginSkipped = false
                }
            )
        }
    }
}
