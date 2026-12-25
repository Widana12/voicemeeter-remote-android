package id.senryuu.vmremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.StripState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputsScreen(state: VmState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader("Inputs") { ConnectionPill(state) }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VmGate(state) { vm ->
                val physicalCount = vm.strips.count { it.physical }
                val routes = routeKeys(vm.type)
                AppsCard(state, vm, physicalCount)
                vm.strips.forEach { strip ->
                    StripCard(state, strip, routes, physicalCount)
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
private fun StripCard(state: VmState, strip: StripState, routes: List<String>, physicalCount: Int) {
    val i = strip.index
    var expanded by rememberSaveable(i) { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stripTitle(strip, physicalCount),
                    color = TextMain,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (strip.physical) strip.device.ifBlank { "No device selected" } else "Virtual input",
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
            param = "Strip[$i].Gain",
            value = strip.gain,
            range = -60f..12f,
            state = state,
            showResetButton = true,
            accent = Amber,
        )
        Spacer(Modifier.height(4.dp))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleChip("Mute", strip.mute, Red) { toggle(state, "Strip[$i].Mute", strip.mute) }
            ToggleChip("Solo", strip.solo, Amber) { toggle(state, "Strip[$i].Solo", strip.solo) }
            ToggleChip("Mono", strip.mono, Green) { toggle(state, "Strip[$i].Mono", strip.mono) }
            ToggleChip("M.C", strip.mc, Green) { toggle(state, "Strip[$i].MC", strip.mc) }
        }
        Spacer(Modifier.height(10.dp))

        SubHeader("Routing")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            routes.forEach { key ->
                val checked = strip.routes.getOrElse(ROUTE_KEYS.indexOf(key)) { false }
                ToggleChip(key, checked, if (key.startsWith("A")) Blue else Purple) {
                    toggle(state, "Strip[$i].$key", checked)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        Text(
            if (expanded) "▾ Tone, dynamics & sends" else "▸ Tone, dynamics & sends",
            color = Blue,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp, horizontal = 2.dp),
        )

        if (expanded) {
            StripExtras(state, strip)
        }
    }

    if (renaming) {
        LabelEditDialog(
            title = "Rename input",
            current = strip.label,
            onDismiss = { renaming = false },
            onSave = { label ->
                renaming = false
                state.setTextParam("Strip[$i].Label", label, "Input renamed")
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StripExtras(state: VmState, strip: StripState) {
    val i = strip.index
    if (strip.physical) {
        var compOpen by rememberSaveable(i, "comp") { mutableStateOf(false) }
        var gateOpen by rememberSaveable(i, "gate") { mutableStateOf(false) }
        var denoiserOpen by rememberSaveable(i, "denoiser") { mutableStateOf(false) }

        SubHeader("Dynamics")
        ParamSlider("Comp", "Strip[$i].Comp", strip.comp, 0f..10f, state, accent = Amber)
        ParamSlider("Gate", "Strip[$i].Gate", strip.gate, 0f..10f, state, accent = Amber)
        ParamSlider("Denoiser", "Strip[$i].Denoiser", strip.denoiser, 0f..10f, state, accent = Amber)

        ExpandLink("Comp settings", compOpen) { compOpen = !compOpen }
        if (compOpen) {
            ParamSlider("Gain In", "Strip[$i].Comp.GainIn", strip.compGainIn, -24f..24f, state, accent = Amber)
            ParamSlider("Ratio", "Strip[$i].Comp.Ratio", strip.compRatio, 1f..8f, state, accent = Amber)
            ParamSlider("Threshold", "Strip[$i].Comp.Threshold", strip.compThreshold, -40f..3f, state, accent = Amber)
            ParamSlider("Attack", "Strip[$i].Comp.Attack", strip.compAttack, 0f..200f, state, accent = Amber)
            ParamSlider("Release", "Strip[$i].Comp.Release", strip.compRelease, 0f..5000f, state, accent = Amber)
            ParamSlider("Knee", "Strip[$i].Comp.Knee", strip.compKnee, 0f..1f, state, accent = Amber)
            ParamSlider("Gain Out", "Strip[$i].Comp.GainOut", strip.compGainOut, -24f..24f, state, accent = Amber)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleChip("Make-up", strip.compMakeUp, Green) { toggle(state, "Strip[$i].Comp.MakeUp", strip.compMakeUp) }
            }
            Spacer(Modifier.height(4.dp))
        }

        ExpandLink("Gate settings", gateOpen) { gateOpen = !gateOpen }
        if (gateOpen) {
            ParamSlider("Threshold", "Strip[$i].Gate.Threshold", strip.gateThreshold, -60f..-10f, state, accent = Amber)
            ParamSlider("Damping", "Strip[$i].Gate.Damping", strip.gateDamping, -60f..-10f, state, accent = Amber)
            ParamSlider("Sidechain", "Strip[$i].Gate.BPSidechain", strip.gateBPSidechain, 100f..4000f, state, accent = Amber)
            ParamSlider("Attack", "Strip[$i].Gate.Attack", strip.gateAttack, 0f..1000f, state, accent = Amber)
            ParamSlider("Hold", "Strip[$i].Gate.Hold", strip.gateHold, 0f..5000f, state, accent = Amber)
            ParamSlider("Release", "Strip[$i].Gate.Release", strip.gateRelease, 0f..5000f, state, accent = Amber)
            Spacer(Modifier.height(4.dp))
        }

        ExpandLink("Denoiser settings", denoiserOpen) { denoiserOpen = !denoiserOpen }
        if (denoiserOpen) {
            ParamSlider("Threshold", "Strip[$i].Denoiser.Threshold", strip.denoiserThreshold, 0f..10f, state, accent = Amber)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleChip("Bypass", strip.denoiserBypass, Amber) { toggle(state, "Strip[$i].Denoiser.Bypass", strip.denoiserBypass) }
                ToggleChip("Learn", strip.denoiserLearn, Green) { toggle(state, "Strip[$i].Denoiser.Learn", strip.denoiserLearn) }
            }
            Spacer(Modifier.height(4.dp))
        }
    } else {
        SubHeader("Tone")
        ParamSlider("Bass", "Strip[$i].EQGain1", strip.eqGain1, -12f..12f, state, accent = Amber)
        ParamSlider("Med", "Strip[$i].EQGain2", strip.eqGain2, -12f..12f, state, accent = Amber)
        ParamSlider("Treble", "Strip[$i].EQGain3", strip.eqGain3, -12f..12f, state, accent = Amber)
        ParamSlider("Audibility", "Strip[$i].Audibility", strip.audibility, 0f..10f, state, accent = Green)
    }

    SubHeader("IntelliPan & Colour")
    ParamSlider("Pan X", "Strip[$i].Pan_x", strip.panX, -0.5f..0.5f, state, accent = Green)
    ParamSlider("Pan Y", "Strip[$i].Pan_y", strip.panY, 0f..1f, state, accent = Green)
    ParamSlider("Color X", "Strip[$i].Color_x", strip.colorX, -0.5f..0.5f, state, accent = Purple)
    ParamSlider("Color Y", "Strip[$i].Color_y", strip.colorY, 0f..1f, state, accent = Purple)

    SubHeader("FX sends")
    ParamSlider("Reverb", "Strip[$i].Reverb", strip.reverb, 0f..10f, state, accent = Purple)
    ParamSlider("Delay", "Strip[$i].Delay", strip.delay, 0f..10f, state, accent = Purple)
    ParamSlider("FX 1", "Strip[$i].Fx1", strip.fx1, 0f..10f, state, accent = Purple)
    ParamSlider("FX 2", "Strip[$i].Fx2", strip.fx2, 0f..10f, state, accent = Purple)
    Spacer(Modifier.height(4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ToggleChip("Post Reverb", strip.postReverb, Purple) { toggle(state, "Strip[$i].PostReverb", strip.postReverb) }
        ToggleChip("Post Delay", strip.postDelay, Purple) { toggle(state, "Strip[$i].PostDelay", strip.postDelay) }
        ToggleChip("Post FX 1", strip.postFx1, Purple) { toggle(state, "Strip[$i].PostFx1", strip.postFx1) }
        ToggleChip("Post FX 2", strip.postFx2, Purple) { toggle(state, "Strip[$i].PostFx2", strip.postFx2) }
    }
}

@Composable
private fun ExpandLink(text: String, expanded: Boolean, onClick: () -> Unit) {
    Text(
        if (expanded) "▾ $text" else "▸ $text",
        color = Blue,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
    )
}
