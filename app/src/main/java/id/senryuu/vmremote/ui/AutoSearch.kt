package id.senryuu.vmremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.DiscoveredPc

@Composable
fun AutoSearchBlock(state: VmState, onPick: (DiscoveredPc) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                state.discover { found ->
                    if (found != null && state.discovered.size == 1) onPick(found)
                }
            },
            enabled = !state.discovering && !state.checking,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (state.discovering) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Searching your network…")
            } else {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Auto search for PC", fontWeight = FontWeight.SemiBold)
            }
        }
        if (state.discovering) {
            Text("Looking for VM Remote on your Wi-Fi…", color = TextMuted, fontSize = 12.sp)
        }
        if (!state.discovering) {
            state.discoverError?.let { error ->
                Text(error, color = Amber, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        state.discovered.forEach { pc ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(pc) },
                colors = CardDefaults.cardColors(containerColor = SurfaceHigh),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Computer,
                        contentDescription = null,
                        tint = Green,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pc.name, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${pc.address}:${pc.port}",
                            color = TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Text("Use", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
