package com.suhas.dotisland.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhas.dotisland.core.CardDisplayMode
import com.suhas.dotisland.core.GestureAction
import com.suhas.dotisland.core.HorizontalSwipeAction
import com.suhas.dotisland.core.SecondPillMode
import com.suhas.dotisland.core.StudioPreferencesStore
import com.suhas.dotisland.core.SystemQuickControls
import com.suhas.dotisland.core.TorchState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class GestureDialogTarget { SINGLE_TAP, DOUBLE_TAP, LONG_PRESS, HORIZONTAL_SWIPE }

@Composable
fun DotIslandGesturesTab(store: StudioPreferencesStore, snackbarHostState: SnackbarHostState) {
    val config by store.gestureConfig.collectAsState()
    var activeDialog by remember { mutableStateOf<GestureDialogTarget?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Gestures", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)

        SectionTitle("Taps")
        CardGroup {
            RowItem("Single tap", config.singleTap.label) { activeDialog = GestureDialogTarget.SINGLE_TAP }
            CardDivider()
            RowItem("Double tap", config.doubleTap.label) { activeDialog = GestureDialogTarget.DOUBLE_TAP }
            CardDivider()
            RowItem("Long press", config.longPress.label) { activeDialog = GestureDialogTarget.LONG_PRESS }
        }

        SectionTitle("Swipes")
        CardGroup {
            ToggleItem("Pull down", "Expand the capsule, up — collapse", config.pullDownEnabled) { v ->
                store.updateGestures { it.copy(pullDownEnabled = v) }
            }
            CardDivider()
            RowItem("Horizontal swipe", config.horizontalSwipe.label) { activeDialog = GestureDialogTarget.HORIZONTAL_SWIPE }
            CardDivider()
            ToggleItem("Activity bubble gestures", "Swipe inward to pin or down to expand", config.activityBubbleGestures) { v ->
                store.updateGestures { it.copy(activityBubbleGestures = v) }
            }
        }

        SectionTitle("Dual Pill Mode")
        CardGroup {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondPillMode.entries.forEach { mode ->
                    val sel = config.secondPillMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) Color.White else Color(0xFF222226))
                            .clickable { store.updateGestures { it.copy(secondPillMode = mode) } }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(mode.label, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            CardDivider()
            ToggleItem("Smart context overrides", "Adapt double tap for timers & active calls", config.smartContextEnabled) { v ->
                store.updateGestures { it.copy(smartContextEnabled = v) }
            }
        }

        OutlinedButton(
            onClick = {
                val prev = store.resetGestures()
                scope.launch {
                    val res = snackbarHostState.showSnackbar("Gestures reset", "Undo", duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) store.restoreGesturesSnapshot(prev)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Reset gestures", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
    }

    activeDialog?.let { target ->
        when (target) {
            GestureDialogTarget.SINGLE_TAP -> ActionPicker("Single tap", config.singleTap, { a ->
                store.updateGestures { it.copy(singleTap = a) }; activeDialog = null
            }, { activeDialog = null })
            GestureDialogTarget.DOUBLE_TAP -> ActionPicker("Double tap", config.doubleTap, { a ->
                store.updateGestures { it.copy(doubleTap = a) }; activeDialog = null
            }, { activeDialog = null })
            GestureDialogTarget.LONG_PRESS -> ActionPicker("Long press", config.longPress, { a ->
                store.updateGestures { it.copy(longPress = a) }; activeDialog = null
            }, { activeDialog = null })
            GestureDialogTarget.HORIZONTAL_SWIPE -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = Color(0xFF1A1A1D),
                title = { Text("Horizontal swipe", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column {
                        HorizontalSwipeAction.entries.forEach { opt ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    store.updateGestures { it.copy(horizontalSwipe = opt) }; activeDialog = null
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = config.horizontalSwipe == opt,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(Color.White, Color(0xFF9CA3AF))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(opt.label, color = Color.White, fontSize = 15.sp)
                            }
                        }
                    }
                },
                confirmButton = { TextButton({ activeDialog = null }) { Text("Close", color = Color.White) } }
            )
        }
    }
}

@Composable
fun CardPillCustomizerTab(store: StudioPreferencesStore, snackbarHostState: SnackbarHostState) {
    val rules by store.activityRules.collectAsState()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Cards & Pills", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Customize whether each activity stays in the pill or expands into a small or large card.", color = Color(0xFFA1A1AA), fontSize = 12.5.sp)

        rules.forEach { rule ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF141417))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(rule.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardDisplayMode.entries.forEach { mode ->
                        val sel = rule.displayMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color.White else Color(0xFF222226))
                                .clickable { store.updateActivityRule(rule.id) { it.copy(displayMode = mode) } }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, color = if (sel) Color.Black else Color(0xFFD4D4D8), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Progress bar", color = Color(0xFFA1A1AA), fontSize = 12.sp)
                    Switch(rule.showProgressBar, { v -> store.updateActivityRule(rule.id) { it.copy(showProgressBar = v) } }, colors = SwitchDefaults.colors(Color.Black, Color.White))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Action buttons", color = Color(0xFFA1A1AA), fontSize = 12.sp)
                    Switch(rule.showActionButtons, { v -> store.updateActivityRule(rule.id) { it.copy(showActionButtons = v) } }, colors = SwitchDefaults.colors(Color.Black, Color.White))
                }
            }
        }

        OutlinedButton(
            onClick = {
                val prev = store.resetActivityRules()
                scope.launch {
                    val res = snackbarHostState.showSnackbar("Card rules reset", "Undo", duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) store.restoreActivityRulesSnapshot(prev)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Reset card rules", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun QuickControlShadeTab(
    torchState: TorchState,
    systemControls: SystemQuickControls,
    onFlashlightTap: () -> Unit,
    onFlashlightStep: () -> Unit
) {
    val context = LocalContext.current
    var brightness by remember { mutableFloatStateOf(systemControls.getScreenBrightnessFraction()) }
    var volume by remember { mutableFloatStateOf(systemControls.getMediaVolumeFraction()) }
    var isMuted by remember { mutableStateOf(systemControls.isRingerMuted()) }
    val pct = (torchState.brightness * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Control Shade", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(94.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF141417))
                .border(1.dp, if (torchState.isEnabled) Color(0xFFFACC15).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
        ) {
            if (torchState.isEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFACC15).copy(alpha = 0.30f * torchState.brightness), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.35f),
                            radius = size.width * 0.45f
                        )
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxSize().clickable(onClick = onFlashlightTap).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (torchState.isEnabled) "Flashlight · $pct%" else "Flashlight · Off", color = if (torchState.isEnabled) Color(0xFFFACC15) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (torchState.supportsDimming) "Tap to toggle" else "Standard hardware torch", color = Color(0xFFA1A1AA), fontSize = 11.sp)
                }
                if (torchState.supportsDimming) {
                    Box(
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onFlashlightStep).padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Step", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShadeTile("Wi-Fi / Data", if (systemControls.isWifiEnabled()) "On" else "Panel", systemControls.isWifiEnabled(), { systemControls.openInternetPanel() }, Modifier.weight(1f))
            ShadeTile("Bluetooth", "Settings", false, { systemControls.openBluetoothSettings() }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShadeTile("Aeroplane", if (systemControls.isAeroplaneModeEnabled()) "On" else "Off", systemControls.isAeroplaneModeEnabled(), { systemControls.openAeroplaneSettings() }, Modifier.weight(1f))
            ShadeTile("Ringer", if (isMuted) "Muted" else "Ring", !isMuted, { isMuted = systemControls.toggleRingerMute() }, Modifier.weight(1f))
        }

        Row(modifier = Modifier.fillMaxWidth().height(156.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VertSlider("Bright", brightness, { v -> brightness = v; systemControls.setScreenBrightnessFraction(context, v) }, Modifier.weight(1f))
            VertSlider("Vol", volume, { v -> volume = v; systemControls.setMediaVolumeFraction(v) }, Modifier.weight(1f))
        }

        OutlinedButton(
            onClick = { systemControls.openAccessibilitySettings() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Open Accessibility Settings", color = Color.White)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ActionPicker(title: String, selected: GestureAction, onSelect: (GestureAction) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1A1D),
        title = { Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                GestureAction.entries.forEach { a ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(a) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected == a, null, colors = RadioButtonDefaults.colors(Color.White, Color(0xFF9CA3AF)))
                        Spacer(Modifier.width(10.dp))
                        Text(a.label, color = Color.White, fontSize = 14.5.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Close", color = Color.White) } }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color(0xFFA1A1AA), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
}

@Composable
private fun CardGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF141417))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
    ) { content() }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun RowItem(title: String, subtitle: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Color(0xFFA1A1AA), fontSize = 12.5.sp)
    }
}

@Composable
private fun ToggleItem(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color(0xFFA1A1AA), fontSize = 12.sp)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(Color.Black, Color.White))
    }
}

@Composable
private fun ShadeTile(title: String, subtitle: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (active) Color.White else Color(0xFF1A1A1D))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = if (active) Color.Black else Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = if (active) Color(0xFF3F3F46) else Color(0xFFA1A1AA), fontSize = 11.sp)
    }
}

@Composable
private fun VertSlider(label: String, value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF1A1A1D))
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, drag ->
                    change.consume()
                    onValueChange((value - drag / size.height.toFloat()).coerceIn(0.05f, 1f))
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0.05f, 1f)).align(Alignment.BottomCenter).background(Color.White))
        Column(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(value * 100f).roundToInt()}%", color = if (value > 0.25f) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(label, color = if (value > 0.25f) Color(0xFF3F3F46) else Color(0xFFA1A1AA), fontSize = 10.sp)
        }
    }
}
