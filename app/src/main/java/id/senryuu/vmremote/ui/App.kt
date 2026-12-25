package id.senryuu.vmremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import kotlinx.coroutines.delay

private data class Tab(val id: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("inputs", "Inputs", Icons.Default.Tune),
    Tab("outputs", "Outputs", Icons.Default.Speaker),
    Tab("fx", "FX", Icons.Default.GraphicEq),
    Tab("devices", "Devices", Icons.Default.Devices),
    Tab("settings", "Settings", Icons.Default.Settings),
)

@Composable
fun VmRemoteApp(state: VmState) {
    VmRemoteTheme {
        val snackbarHostState = remember { SnackbarHostState() }
        var tab by rememberSaveable { mutableStateOf("inputs") }

        LaunchedEffect(state.message) {
            val msg = state.message ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg, withDismissAction = true, duration = SnackbarDuration.Short)
            state.clearMessage()
        }

        // Poll Voicemeeter's state while paired so the mixer mirrors the PC.
        LaunchedEffect(state.configured) {
            if (!state.configured) return@LaunchedEffect
            while (true) {
                state.refreshStatus()
                state.refreshState(quiet = true)
                delay(2000)
            }
        }

        // Per-app audio sessions (volume, mute, live peak meter) only show on Inputs; poll fast there.
        LaunchedEffect(state.configured, tab) {
            if (!state.configured || tab != "inputs") return@LaunchedEffect
            while (true) {
                if (state.online) state.refreshApps()
                delay(250)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Bg),
        ) {
            if (!state.configured) {
                ConnectScreen(state)
            } else {
                Scaffold(
                    containerColor = Bg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(containerColor = Surface) {
                            TABS.forEach { item ->
                                NavigationBarItem(
                                    selected = tab == item.id,
                                    onClick = { tab = item.id },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, fontSize = 10.sp, maxLines = 1, softWrap = false) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Blue,
                                        selectedTextColor = Blue,
                                        indicatorColor = Blue.copy(alpha = 0.16f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                    ),
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        when (tab) {
                            "inputs" -> InputsScreen(state)
                            "outputs" -> OutputsScreen(state)
                            "fx" -> FxScreen(state)
                            "devices" -> DevicesScreen(state)
                            "settings" -> SettingsScreen(state, onDisconnected = { tab = "inputs" })
                        }
                    }
                }
            }
        }
    }
}
