package id.senryuu.vmremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.VmDevice

private data class DeviceTarget(val kind: String, val index: Int, val label: String)

private data class DevicePick(val target: DeviceTarget, val device: VmDevice)

@Composable
fun DevicesScreen(state: VmState) {
    val vm = state.vm
    val running = vm?.running == true
    LaunchedEffect(state.configured, running) {
        if (running) state.loadDevices()
    }
    var target by remember { mutableStateOf<DeviceTarget?>(null) }
    var confirm by remember { mutableStateOf<DevicePick?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader("Devices") { ConnectionPill(state) }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VmGate(state) { model ->
                val physicalCount = model.strips.count { it.physical }

                SectionCard(
                    title = "Output devices",
                    trailing = {
                        TextButton(
                            onClick = { state.loadDevices(force = true) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text(if (state.devicesLoading) "Loading…" else "Refresh", fontSize = 12.sp, color = Blue)
                        }
                    },
                ) {
                    Text("Tap a bus to choose its playback device.", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    model.buses.forEach { bus ->
                        val label = busTitle(bus.index, model.type)
                        DeviceRow(
                            title = label,
                            device = bus.device,
                            onClick = { target = DeviceTarget("bus", bus.index, label) },
                        )
                    }
                }

                SectionCard("Input devices") {
                    Text("Tap an input to choose its capture device.", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    model.strips.filter { it.physical }.forEach { strip ->
                        val label = stripTitle(strip, physicalCount)
                        DeviceRow(
                            title = label,
                            device = strip.device,
                            onClick = { target = DeviceTarget("strip", strip.index, label) },
                        )
                    }
                }

                if (state.devicesError != null && state.vmError == null && state.devicesError != state.vmError) {
                    ErrorCard(state.devicesError ?: "") { state.loadDevices(force = true) }
                }
                if (state.devicesLoading) {
                    LoadingRow("Listing audio devices…")
                }
                Text(
                    "Changing a device briefly restarts Voicemeeter's audio engine. ASIO output is only available on A1.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }

    val pickTarget = target
    if (pickTarget != null) {
        val lists = state.devices
        val devices = if (lists == null) emptyList() else if (pickTarget.kind == "bus") lists.outputs else lists.inputs
        val allowed = if (pickTarget.kind == "bus") {
            listOf("mme", "wdm", "ks") + (if (pickTarget.index == 0) listOf("asio") else emptyList())
        } else {
            listOf("mme", "wdm", "ks")
        }
        val filtered = devices.filter { it.driver in allowed }
        AlertDialog(
            onDismissRequest = { target = null },
            containerColor = Surface,
            title = {
                Text("${pickTarget.label} device", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    when {
                        lists == null && state.devicesLoading -> Text("Loading audio devices…", color = TextMuted, fontSize = 13.sp)
                        lists == null -> Text(state.devicesError ?: "No device list available", color = TextMuted, fontSize = 13.sp)
                        filtered.isEmpty() -> Text("No devices listed", color = TextMuted, fontSize = 13.sp)
                    }
                    filtered.forEach { device ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    target = null
                                    confirm = DevicePick(pickTarget, device)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    device.name,
                                    color = TextMain,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    device.driver.uppercase(),
                                    color = TextMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { target = null }) { Text("Close") }
            },
        )
    }

    val pickConfirm = confirm
    if (pickConfirm != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Surface,
            title = {
                Text(
                    "Change ${pickConfirm.target.label} device?",
                    color = TextMain,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    "Use \"${pickConfirm.device.name}\" (${pickConfirm.device.driver.uppercase()})? Voicemeeter restarts its audio engine briefly.",
                    color = TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val pick = pickConfirm
                    confirm = null
                    state.applyDevice(pick.target.kind, pick.target.index, pick.device.driver, pick.device.name, pick.target.label)
                }) { Text("Change") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DeviceRow(title: String, device: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                device.ifBlank { "No device selected" },
                color = if (device.isBlank()) Amber else TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
    }
}
