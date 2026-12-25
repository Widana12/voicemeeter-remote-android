package id.senryuu.vmremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.BusState

private fun modeLabel(mode: String): String = when (mode) {
    "normal" -> "Normal"
    "amix" -> "A + B Mix"
    "bmix" -> "B Mix"
    "repeat" -> "Repeat"
    "composite" -> "Composite"
    "tvmix" -> "TV Mix"
    "upmix21" -> "Upmix 2.1"
    "upmix41" -> "Upmix 4.1"
    "upmix61" -> "Upmix 5.1"
    "centeronly" -> "Center only"
    "lfeonly" -> "LFE only"
    "rearonly" -> "Rear only"
    "leftonly" -> "Left only"
    "rightonly" -> "Right only"
    else -> mode.replaceFirstChar { it.uppercase() }
}

@Composable
fun OutputsScreen(state: VmState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader("Outputs") { ConnectionPill(state) }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VmGate(state) { vm ->
                vm.buses.forEach { bus ->
                    BusCard(state, vm.type, bus)
                }
            }
        }
    }
}

private fun toggle(state: VmState, param: String, current: Boolean) {
    state.setFloat(param, if (current) 0f else 1f, immediate = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusCard(state: VmState, vmType: Int, bus: BusState) {
    val i = bus.index
    val title = busTitle(i, vmType)
    val accent = if (title.startsWith("A")) Blue else Purple
    var renaming by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var expanded by rememberSaveable(i, "bus-extra") { mutableStateOf(false) }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(title, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    bus.label.ifBlank { "Bus $title" },
                    color = TextMain,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    bus.device.ifBlank { "No device selected" },
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = { renaming = true },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            ) {
                Text("Rename", fontSize = 12.sp, color = Blue)
            }
        }
        Spacer(Modifier.height(2.dp))

        ParamSlider(
            label = "Gain",
            param = "Bus[$i].Gain",
            value = bus.gain,
            range = -60f..12f,
            state = state,
            showResetButton = true,
            accent = Amber,
        )
        ParamSlider(
            label = "Limit",
            param = "Bus[$i].Limit",
            value = bus.limit,
            range = -20f..12f,
            state = state,
            accent = Amber,
            resetValue = 12f,
        )
        Spacer(Modifier.height(4.dp))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleChip("Mute", bus.mute, Red) { toggle(state, "Bus[$i].Mute", bus.mute) }
            ToggleChip(
                label = when (bus.mono) {
                    1 -> "Mono: On"
                    2 -> "Mono: Rev"
                    else -> "Mono: Off"
                },
                checked = bus.mono != 0,
                color = Green,
            ) {
                val next = (bus.mono + 1) % 3
                state.setFloat("Bus[$i].Mono", next.toFloat(), immediate = true)
            }
            ToggleChip("EQ", bus.eqOn, Green) { toggle(state, "Bus[$i].EQ.on", bus.eqOn) }
            ToggleChip("EQ A/B", bus.eqAb, Blue) { toggle(state, "Bus[$i].EQ.AB", bus.eqAb) }
        }
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mode", color = TextMuted, fontSize = 12.sp, modifier = Modifier.width(54.dp))
            Box {
                OutlinedButton(
                    onClick = { modeMenu = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Text(modeLabel(bus.mode), color = TextMain, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(
                    expanded = modeMenu,
                    onDismissRequest = { modeMenu = false },
                    containerColor = SurfaceHigh,
                ) {
                    VmState.BUS_MODES.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    modeLabel(mode),
                                    color = if (mode == bus.mode) Blue else TextMain,
                                    fontSize = 13.sp,
                                    fontWeight = if (mode == bus.mode) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                modeMenu = false
                                if (mode != bus.mode) state.setBusMode(i, mode)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        Text(
            if (expanded) "▾ Returns & options" else "▸ Returns & options",
            color = Blue,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp, horizontal = 2.dp),
        )

        if (expanded) {
            SubHeader("FX returns")
            ParamSlider("Reverb", "Bus[$i].ReturnReverb", bus.returnReverb, 0f..10f, state, accent = Purple)
            ParamSlider("Delay", "Bus[$i].ReturnDelay", bus.returnDelay, 0f..10f, state, accent = Purple)
            ParamSlider("FX 1", "Bus[$i].ReturnFx1", bus.returnFx1, 0f..10f, state, accent = Purple)
            ParamSlider("FX 2", "Bus[$i].ReturnFx2", bus.returnFx2, 0f..10f, state, accent = Purple)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleChip("Sel", bus.sel, Amber) { toggle(state, "Bus[$i].Sel", bus.sel) }
                ToggleChip("Monitor", bus.monitor, Green) { toggle(state, "Bus[$i].Monitor", bus.monitor) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (renaming) {
        LabelEditDialog(
            title = "Rename output",
            current = bus.label,
            onDismiss = { renaming = false },
            onSave = { label ->
                renaming = false
                state.setTextParam("Bus[$i].Label", label, "Output renamed")
            },
        )
    }
}
