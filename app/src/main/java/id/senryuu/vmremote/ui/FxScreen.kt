package id.senryuu.vmremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState

@Composable
fun FxScreen(state: VmState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader("FX") { ConnectionPill(state) }
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VmGate(state) { vm ->
                SectionCard("Internal FX") {
                    FxRow("Reverb", "reverb", vm.fx.reverbOn, vm.fx.reverbAB, state)
                    Spacer(Modifier.height(8.dp))
                    FxRow("Delay", "delay", vm.fx.delayOn, vm.fx.delayAB, state)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A / B picks which of the two internal FX engines each effect uses.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                SectionCard("Sends & returns") {
                    Text(
                        "Per-input send levels (Reverb, Delay, FX 1, FX 2) are on the Inputs tab. Per-output return levels are on the Outputs tab.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                SectionCard("Voicemeeter") {
                    InfoRow("Type", typeName(vm.type))
                    InfoRow("Version", vm.version.ifBlank { "—" })
                    InfoRow(
                        "Inputs",
                        "${vm.strips.count { it.physical }} hardware · ${vm.strips.count { !it.physical }} virtual",
                    )
                    InfoRow("Outputs", "${vm.buses.size} buses")
                }
            }
        }
    }
}

@Composable
private fun FxRow(title: String, target: String, on: Boolean, ab: Boolean, state: VmState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleChip("On", on, Green) { state.setFx(target, on = !on) }
            ToggleChip("A", !ab, Blue) { state.setFx(target, ab = false) }
            ToggleChip("B", ab, Blue) { state.setFx(target, ab = true) }
        }
    }
}
