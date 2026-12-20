package com.bethub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

class MainActivity : ComponentActivity() {
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(applicationContext)
        setContent {
            BetHubTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (store.user == null) LoginScreen(store) else MainScreen(store)
                }
            }
        }
    }
}

@Composable
fun MainScreen(store: Store) {
    var browsing by remember { mutableStateOf<Site?>(null) }
    val b = browsing
    if (b != null) {
        BrowserScreen(b) { browsing = null }
        return
    }
    val tabs: List<Pair<String, ImageVector>> = listOf(
        "Home" to Icons.Filled.Home,
        "Sites" to Icons.Filled.List,
        "Live" to Icons.Filled.PlayArrow,
        "Stakes" to Icons.Filled.Star,
        "Settings" to Icons.Filled.Settings
    )
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = store.tab == i,
                        onClick = { store.tab = i },
                        icon = { Icon(t.second, t.first) },
                        label = { Text(t.first) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = Emerald)
                    )
                }
            }
        }
    ) { pad ->
        androidx.compose.foundation.layout.Box(Modifier.padding(pad).fillMaxSize()) {
            when (store.tab) {
                0 -> HomeScreen(store)
                1 -> SitesScreen(store) { browsing = it }
                2 -> LiveScreen(store) { browsing = it }
                3 -> StakesScreen(store)
                else -> SettingsScreen(store)
            }
        }
    }
}
