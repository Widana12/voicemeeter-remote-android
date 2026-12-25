package id.senryuu.vmremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.senryuu.vmremote.VmState
import id.senryuu.vmremote.data.StripState
import id.senryuu.vmremote.data.VmStateModel
import java.util.Locale
import kotlin.math.roundToInt

val ROUTE_KEYS = listOf("A1", "A2", "A3", "A4", "A5", "B1", "B2", "B3")

fun routeKeys(type: Int): List<String> = when (type) {
    1 -> listOf("A1", "A2")
    2 -> listOf("A1", "A2", "A3", "B1", "B2")
    else -> ROUTE_KEYS
}

fun busTitles(type: Int): List<String> = when (type) {
    1 -> listOf("A1", "A2")
    2 -> listOf("A1", "A2", "A3", "B1", "B2")
    else -> listOf("A1", "A2", "A3", "A4", "A5", "B1", "B2", "B3")
}

fun busTitle(index: Int, type: Int): String = busTitles(type).getOrElse(index) { "Bus ${index + 1}" }

fun stripTitle(strip: StripState, physicalCount: Int): String = strip.label.ifBlank {
    if (strip.physical) {
        if (strip.index < 2) "Input ${strip.index + 1}" else "Stereo Input ${strip.index + 1}"
    } else {
        "Virtual Input ${strip.index - physicalCount + 1}"
    }
}

fun typeName(type: Int): String = when (type) {
    1 -> "Voicemeeter (Standard)"
    2 -> "Voicemeeter Banana"
    3 -> "Voicemeeter Potato"
    else -> "Voicemeeter"
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index += 1
    }
    return if (index == 0) "${value.roundToInt()} ${units[index]}" else String.format(Locale.US, "%.1f %s", value, units[index])
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(color, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun ConnectionPill(state: VmState) {
    when {
        !state.online -> StatusPill("Offline", Amber)
        state.vm?.running == true -> StatusPill("Running", Green)
        else -> StatusPill("Not running", Amber)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (title != null || trailing != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (title != null) {
                        Text(
                            title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (trailing != null) trailing()
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, color = TextMuted, fontSize = 13.sp, modifier = Modifier.width(104.dp))
        Text(
            value,
            color = TextMain,
            fontSize = 13.sp,
            fontFamily = if (mono) FontFamily.Monospace else null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun ErrorCard(message: String, onRetry: (() -> Unit)? = null) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Red.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Something went wrong", color = Red, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(message, color = TextMain, fontSize = 13.sp)
            if (onRetry != null) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

@Composable
fun LoadingRow(text: String = "Loading…") {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = TextMuted, fontSize = 13.sp)
    }
}

@Composable
fun VmGate(state: VmState, content: @Composable (VmStateModel) -> Unit) {
    val vm = state.vm
    when {
        vm != null && vm.running -> content(vm)
        vm != null -> SectionCard("Voicemeeter") {
            Text("Voicemeeter isn't running on the PC", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            if (vm.error.isNotBlank()) {
                Text(vm.error, color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
            }
            Text("Open Voicemeeter on the PC, then tap Retry.", color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { state.refreshState(quiet = false) }) { Text("Retry") }
        }
        state.lastError != null || state.vmError != null -> ErrorCard(
            message = state.vmError ?: state.lastError ?: "Can't reach the PC agent",
            onRetry = {
                state.refreshStatus()
                state.refreshState(quiet = false)
            },
        )
        else -> LoadingRow("Reading Voicemeeter…")
    }
}

@Composable
fun ToggleChip(
    label: String,
    checked: Boolean,
    color: Color = Blue,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (checked) color.copy(alpha = 0.22f) else SurfaceHigh)
            .border(1.dp, if (checked) color.copy(alpha = 0.7f) else Outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (checked) color else TextMuted,
            fontSize = 12.sp,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun SubHeader(text: String) {
    Text(
        text.uppercase(),
        color = TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
    )
}

@Composable
fun ParamSlider(
    label: String,
    param: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    state: VmState,
    modifier: Modifier = Modifier,
    decimals: Int = 1,
    resetValue: Float = 0f,
    showResetButton: Boolean = false,
    accent: Color = Blue,
) {
    var local by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!dragging) local = value
    }
    val canReset = resetValue in range
    val resetText = if (decimals == 0) resetValue.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", resetValue)
    val reset = {
        if (canReset) {
            dragging = false
            local = resetValue
            state.setFloat(param, resetValue, immediate = true)
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(74.dp),
        )
        Slider(
            value = local.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = { raw ->
                val snapped = if (decimals == 0) raw.roundToInt().toFloat() else (raw * 10f).roundToInt() / 10f
                dragging = true
                local = snapped
                state.setFloat(param, snapped)
            },
            onValueChangeFinished = {
                dragging = false
                state.flushFloat(param, local)
            },
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Outline,
            ),
        )
        Text(
            text = if (decimals == 0) local.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", local),
            color = TextMain,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(6.dp))
                .then(if (canReset) Modifier.clickable { reset() } else Modifier)
                .padding(vertical = 6.dp, horizontal = 4.dp),
        )
        if (showResetButton && canReset) {
            Box(
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { reset() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Reset $label to $resetText",
                    tint = if (local != resetValue) accent else TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun LabelEditDialog(
    title: String,
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 64) text = it },
                label = { Text("Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
