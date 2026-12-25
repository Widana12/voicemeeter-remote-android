package id.senryuu.vmremote.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.AppSession
import id.senryuu.vmremote.data.VmStateModel
import kotlin.math.roundToInt

private fun decodeAppIcon(icon: String): ImageBitmap? {
    if (icon.isBlank()) return null
    return try {
        val bytes = Base64.decode(icon, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

private fun appDestination(vm: VmStateModel, physicalCount: Int, virtual: Int): String {
    val strip = vm.strips.firstOrNull { it.index == physicalCount + virtual }
    return if (strip != null) stripTitle(strip, physicalCount) else "Virtual Input ${virtual + 1}"
}

// Voicemeeter Potato's Master Section app rows: each app playing into a virtual input,
// with its icon, volume fader, M mute button and live peak meter.
@Composable
fun AppsCard(state: VmState, vm: VmStateModel, physicalCount: Int) {
    val apps = state.apps
    if (apps.isEmpty()) return
    SectionCard(title = "Applications") {
        apps.forEachIndexed { index, app ->
            if (index > 0) {
                HorizontalDivider(
                    color = Outline.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            key(app.virtual, app.pid) {
                AppRow(state, app, destination = appDestination(vm, physicalCount, app.virtual))
            }
        }
    }
}

@Composable
private fun AppRow(state: VmState, app: AppSession, destination: String) {
    var local by remember { mutableFloatStateOf(app.volume) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(app.volume) {
        if (!dragging) local = app.volume
    }
    val icon = remember(app.icon) { decodeAppIcon(app.icon) }
    val level = app.level.coerceIn(0f, 1f)
    val meterColor = when {
        app.mute -> TextMuted.copy(alpha = 0.5f)
        level > 0.92f -> Red
        level > 0.75f -> Amber
        else -> Green
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(app.name.take(1).uppercase(), color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    app.name,
                    color = TextMain,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Plays into $destination",
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val muteShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(muteShape)
                    .background(if (app.mute) Red.copy(alpha = 0.24f) else SurfaceHigh)
                    .border(1.dp, if (app.mute) Red else Outline, muteShape)
                    .clickable { state.setAppMute(app.virtual, app.pid, !app.mute) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "M",
                    color = if (app.mute) Red else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = local.coerceIn(0f, 100f),
                valueRange = 0f..100f,
                onValueChange = { raw ->
                    val snapped = raw.roundToInt().toFloat()
                    dragging = true
                    local = snapped
                    state.setAppVolume(app.virtual, app.pid, snapped)
                },
                onValueChangeFinished = {
                    dragging = false
                    state.setAppVolume(app.virtual, app.pid, local, immediate = true)
                },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Blue,
                    activeTrackColor = Blue,
                    inactiveTrackColor = Outline,
                ),
            )
            Text(
                text = "${local.roundToInt()}%",
                color = TextMain,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(42.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SurfaceHigh),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(level)
                    .background(meterColor),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}
