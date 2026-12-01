package com.example.network

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class NetworkStatus(
    val isConnected: Boolean,
    val isValidated: Boolean,
    val transportLabel: String
)

object NetworkConnectivityHelper {

    fun checkInternetStatus(context: Context): NetworkStatus {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatus(isConnected = false, isValidated = false, transportLabel = "ইন্টারনেট সংযোগ নেই")

        val activeNetwork = cm.activeNetwork
            ?: return NetworkStatus(isConnected = false, isValidated = false, transportLabel = "ইন্টারনেট সংযোগ নেই")

        val caps = cm.getNetworkCapabilities(activeNetwork)
            ?: return NetworkStatus(isConnected = false, isValidated = false, transportLabel = "ইন্টারনেট সংযোগ নেই")

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        if (!hasInternet || !hasTransport) {
            return NetworkStatus(isConnected = false, isValidated = false, transportLabel = "ইন্টারনেট সংযোগ নেই")
        }

        val label = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi সংযুক্ত"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "মোবাইল ডাটা সংযুক্ত"
            else -> "ইন্টারনেট সংযুক্ত"
        }
        return NetworkStatus(isConnected = true, isValidated = isValidated, transportLabel = label)
    }

    fun openInternetSettings(context: Context) {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            }
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            add(Intent(Settings.ACTION_WIFI_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }

        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try fallback settings intent
            }
        }
    }
}

@Composable
fun rememberNetworkStatus(): State<NetworkStatus> {
    val context = LocalContext.current
    val state = remember(context) {
        mutableStateOf(NetworkConnectivityHelper.checkInternetStatus(context))
    }

    DisposableEffect(context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                state.value = NetworkConnectivityHelper.checkInternetStatus(context)
            }

            override fun onLost(network: Network) {
                state.value = NetworkConnectivityHelper.checkInternetStatus(context)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                state.value = NetworkConnectivityHelper.checkInternetStatus(context)
            }
        }

        val registered = try {
            cm?.registerDefaultNetworkCallback(callback)
            true
        } catch (_: Exception) {
            false
        }

        state.value = NetworkConnectivityHelper.checkInternetStatus(context)

        onDispose {
            if (registered) {
                try {
                    cm?.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                }
            }
        }
    }

    return state
}

@Composable
fun InternetAccessRequiredDialog(
    message: String = "Google অ্যাকাউন্ট লগইন ও ক্লাউড সিঙ্ক করার জন্য ইন্টারনেট অ্যাক্সেস প্রয়োজন। অনুগ্রহ করে Wi-Fi বা মোবাইল ডাটা চালু করুন।",
    onDismiss: () -> Unit,
    onOpenInternetSettings: () -> Unit,
    onRetry: () -> Unit,
    offlineActionLabel: String? = null,
    onOfflineAction: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = "ইন্টারনেট সংযোগ নেই",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "ইন্টারনেট অ্যাক্সেস প্রয়োজন",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onOpenInternetSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_internet_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ইন্টারনেট চালু করুন (Wi-Fi / ডাটা)")
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("retry_internet_check_button")
            ) {
                Text("আবার চেষ্টা করুন")
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (offlineActionLabel != null && onOfflineAction != null) {
                    TextButton(
                        onClick = onOfflineAction,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(offlineActionLabel)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("বন্ধ করুন")
                }
            }
        }
    )
}
