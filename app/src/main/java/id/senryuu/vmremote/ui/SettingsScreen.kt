package id.senryuu.vmremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.BuildConfig
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.DiscoveredPc

@Composable
fun SettingsScreen(state: VmState, onDisconnected: () -> Unit) {
    var host by remember { mutableStateOf(state.prefs.host) }
    var port by remember { mutableStateOf(state.prefs.port.toString()) }
    var token by remember { mutableStateOf(state.prefs.token) }
    var showToken by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }

    val applyFound: (DiscoveredPc) -> Unit = { pc ->
        host = pc.address
        port = pc.port.toString()
        error = null
        savedNote = "Found ${pc.name} at ${pc.address}:${pc.port}"
    }

    LaunchedEffect(state.configured, state.online, state.autoCheckUpdates, state.updateChecked) {
        if (state.configured && state.online && state.autoCheckUpdates && !state.updateChecked) {
            state.checkAppUpdate(manual = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader("Settings")
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("PC agent") {
                AutoSearchBlock(state = state, onPick = applyFound)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; error = null; savedNote = null },
                    label = { Text("PC address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit); error = null; savedNote = null },
                    label = { Text("Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; error = null; savedNote = null },
                    label = { Text("Pairing code") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showToken) "Hide pairing code" else "Show pairing code",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    ErrorCard(error ?: "")
                }
                if (savedNote != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(savedNote ?: "", color = Green, fontSize = 13.sp)
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        state.connect(host, port, token) { err ->
                            error = err
                            savedNote = if (err == null) "Saved and connected to ${state.prefs.host}:${state.prefs.port}" else null
                        }
                    },
                    enabled = !state.checking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Testing connection…")
                    } else {
                        Text("Save & test connection", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            UpdatesCard(state)

            SectionCard("About") {
                InfoRow("App", "VM Remote for Android")
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                InfoRow("PC agent", "vm-agent · port 8789")
                InfoRow("Auto search", "UDP 8797")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Start VM Remote on the PC (VM Remote desktop tray app, or vm-agent\\start-vm-agent.cmd). Tap Auto search to find the PC automatically; type the pairing code shown on the PC once. Phone and PC need to be on the same Wi-Fi/LAN, and Voicemeeter must be running on the PC.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }

            OutlinedButton(
                onClick = {
                    state.disconnect()
                    onDisconnected()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
            ) {
                Text("Disconnect this PC")
            }
        }
    }
}

@Composable
private fun UpdatesCard(state: VmState) {
    val currentCode = BuildConfig.VERSION_CODE
    val release = state.updateRelease
    val serverCode = release?.takeIf { it.available }?.versionCode ?: 0
    val available = release != null && release.available && release.versionCode > currentCode

    SectionCard("App updates") {
        InfoRow("Installed", "Version ${BuildConfig.VERSION_NAME} (build $currentCode)")
        InfoRow(
            "On server",
            when {
                release == null -> "Not checked yet"
                !release.available -> "No build published"
                else -> "Version ${release.versionName} (build $serverCode)"
            },
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Check automatically", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Look for a new build when Settings opens.", color = TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = state.autoCheckUpdates,
                onCheckedChange = { state.changeAutoCheckUpdates(it) },
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { state.checkAppUpdate(manual = true) },
            enabled = !state.updateChecking && !state.updateDownloading,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (state.updateChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Checking…")
            } else {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Check for updates")
            }
        }
        if (state.updateError != null) {
            Spacer(Modifier.height(8.dp))
            Text(state.updateError ?: "", color = Red, fontSize = 12.sp)
        }
        if (release != null && !state.updateDownloading) {
            Spacer(Modifier.height(8.dp))
            when {
                !release.available -> Text(
                    "No build has been published on the PC yet. Run vm-agent\\publish-apk.cmd on the PC after building a new APK.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                !available -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("You're up to date.", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                else -> {
                    Text(
                        "Version ${release.versionName} (build ${release.versionCode}) is available · ${formatBytes(release.size)}",
                        color = TextMain,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (release.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(release.notes, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (state.updateReadyFile != null) state.installAppUpdate() else state.downloadAppUpdate()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.updateReadyFile != null) "Install update" else "Download & install",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (state.updateReadyFile != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Downloaded. Tap Install update to open the system installer.",
                            color = TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        if (state.updateDownloading) {
            Spacer(Modifier.height(10.dp))
            val progress = state.updateProgress
            LinearProgressIndicator(
                progress = { if (progress >= 0) progress / 100f else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = Blue,
                trackColor = SurfaceHigh,
                strokeCap = StrokeCap.Round,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (progress >= 0) "Downloading update… $progress%" else "Downloading update…",
                color = TextMuted,
                fontSize = 12.sp,
            )
        }
    }
}
