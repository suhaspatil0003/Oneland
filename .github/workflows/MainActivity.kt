package com.suhas.dotisland

import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhas.dotisland.core.FaceUnlockPhase
import com.suhas.dotisland.core.LockscreenStateMonitor
import com.suhas.dotisland.core.StudioPreferencesStore
import com.suhas.dotisland.core.SystemQuickControls
import com.suhas.dotisland.core.TorchHardwareController
import com.suhas.dotisland.ui.CardPillCustomizerTab
import com.suhas.dotisland.ui.DotIslandGesturesTab
import com.suhas.dotisland.ui.DualPillCapsuleRow
import com.suhas.dotisland.ui.FaceUnlockExpandedCapsule
import com.suhas.dotisland.ui.FlashlightCapsule
import com.suhas.dotisland.ui.QuickControlShadeTab

class MainActivity : ComponentActivity() {

    private lateinit var torchController: TorchHardwareController
    private lateinit var lockMonitor: LockscreenStateMonitor
    private lateinit var store: StudioPreferencesStore
    private lateinit var systemControls: SystemQuickControls

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        torchController = TorchHardwareController(this)
        lockMonitor = LockscreenStateMonitor(this).also { it.register() }
        store = StudioPreferencesStore(this)
        systemControls = SystemQuickControls(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = Color(0xFF141417))) {
                DotIslandStudioApp(torchController, lockMonitor, store, systemControls)
            }
        }
    }

    override fun onDestroy() {
        torchController.release()
        lockMonitor.unregister()
        super.onDestroy()
    }
}

@Composable
private fun DotIslandStudioApp(
    torchController: TorchHardwareController,
    lockMonitor: LockscreenStateMonitor,
    store: StudioPreferencesStore,
    systemControls: SystemQuickControls
) {
    val torchState by torchController.state.collectAsState()
    val lockStatus by lockMonitor.status.collectAsState()
    val gestures by store.gestureConfig.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Island, 1=Shade, 2=Gestures, 3=Cards
    var previewMode by remember { mutableStateOf("dual") } // dual | torch | face

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0B0D))
                    .border(1.dp, Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Island", "Shade", "Gestures", "Cards").forEachIndexed { idx, label ->
                    val sel = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color.White else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (sel) Color.Black else Color(0xFFA1A1AA), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text("DOT ISLAND STUDIO", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("v1.4 · Nothing Phone (4a)", color = Color(0xFFA1A1AA), fontSize = 12.sp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF141417))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ENABLE LIVE ISLAND", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Turn on the accessibility service to show the island over other apps. Allow notification access for notification previews.", color = Color(0xFFA1A1AA), fontSize = 11.sp)
                        Button(
                            onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Enable Island service") }
                        OutlinedButton(
                            onClick = { startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Enable notification access", color = Color.White) }
                    }

                    // Mode chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dual" to "Dual Pill", "torch" to "Flashlight", "face" to "Face Unlock").forEach { (id, lbl) ->
                            val sel = previewMode == id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) Color.White else Color(0xFF1A1A1D))
                                    .clickable { previewMode = id }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(lbl, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    when (previewMode) {
                        "torch" -> FlashlightCapsule(
                            torchState = torchState,
                            onToggle = { torchController.toggle() },
                            onBrightnessChange = { torchController.setBrightness(it, turnOnIfOff = true) },
                            onBeamFocusChange = { torchController.setBeamFocus(it) }
                        )
                        "face" -> FaceUnlockExpandedCapsule(
                            phase = lockStatus.facePhase,
                            statusLabel = lockStatus.statusLabel
                        )
                        else -> DualPillCapsuleRow(
                            mode = gestures.secondPillMode,
                            primaryLabel = if (torchState.isEnabled) "TORCH ${(torchState.brightness * 100).toInt()}%" else "NIGHT DRIVE",
                            secondaryLabel = if (torchState.isEnabled) "LED" else "04:12",
                            onPrimaryTap = { previewMode = "torch" },
                            onSecondaryTap = { previewMode = "face" }
                        )
                    }

                    if (previewMode == "face") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                FaceUnlockPhase.SCANNING to "Scan",
                                FaceUnlockPhase.UNLOCKED to "OK",
                                FaceUnlockPhase.FAILED to "Fail"
                            ).forEach { (ph, lbl) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1A1A1D))
                                        .clickable {
                                            lockMonitor.setFacePhase(
                                                ph,
                                                when (ph) {
                                                    FaceUnlockPhase.SCANNING -> "Scanning face..."
                                                    FaceUnlockPhase.UNLOCKED -> "Face unlocked"
                                                    FaceUnlockPhase.FAILED -> "Try again"
                                                    else -> "Ready"
                                                }
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp)
                                ) {
                                    Text(lbl, color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                1 -> QuickControlShadeTab(
                    torchState = torchState,
                    systemControls = systemControls,
                    onFlashlightTap = { torchController.toggle() },
                    onFlashlightStep = { torchController.cycleQuickStep() }
                )
                2 -> DotIslandGesturesTab(store, snackbarHostState)
                3 -> CardPillCustomizerTab(store, snackbarHostState)
            }
        }
    }
}
