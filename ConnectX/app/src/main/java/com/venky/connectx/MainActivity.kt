package com.venky.connectx

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Dark = darkColorScheme(
    primary = Color(0xFF7C8CFF), secondary = Color(0xFFB388FF),
    background = Color(0xFF0E1020), surface = Color(0xFF181B30),
    surfaceVariant = Color(0xFF22264A)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        setContent { ConnectXApp(store) }
    }
}

@Composable
fun ConnectXApp(store: Store) {
    val ctx = LocalContext.current
    var profile by remember { mutableStateOf(store.loadProfile()) }
    var connections by remember { mutableStateOf(store.loadConnections()) }
    var tab by remember { mutableIntStateOf(0) }
    val nearby = remember { NearbyManager(ctx.applicationContext) { profile } }
    DisposableEffect(Unit) { onDispose { nearby.stop() } }

    val addConnection: (Profile) -> Unit = {
        store.addConnection(it.copy(savedAt = System.currentTimeMillis()))
        connections = store.loadConnections()
    }
    val tabs = listOf("Home" to Icons.Default.Home, "Profile" to Icons.Default.Person,
        "Nearby" to Icons.Default.Share, "Cards" to Icons.Default.List)

    MaterialTheme(colorScheme = Dark) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icon, label) }, label = { Text(label) })
                    }
                }
            }
        ) { pad ->
            androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
                when (tab) {
                    0 -> HomeScreen(profile, connections, onNearby = { tab = 2 }, onProfile = { tab = 1 })
                    1 -> ProfileScreen(profile) { profile = it; store.saveProfile(it) }
                    2 -> NearbyScreen(nearby, profile, addConnection)
                    else -> ConnectionsScreen(connections, addConnection) {
                        store.deleteConnection(it); connections = store.loadConnections()
                    }
                }
            }
        }
    }
}
