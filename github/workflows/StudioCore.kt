package com.suhas.dotisland.core

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import kotlin.math.roundToInt

enum class GestureAction(val label: String) {
    EXPAND_CAPSULE("Expand the capsule"),
    OPEN_APP("Open the app"),
    PLAY_PAUSE("Play / pause"),
    NEXT_TRACK("Next track"),
    SCREENSHOT_WITHOUT_ISLAND("Screenshot without the island"),
    NOTHING("Nothing"),
    DISMISS_NOTIFICATION("Dismiss notification"),
    SCROLL_TO_TOP("Scroll to top")
}

enum class HorizontalSwipeAction(val label: String) {
    CHANGE_TRACKS("Change tracks"),
    SWAP_PILLS("Swap active pills"),
    DISMISS_NOTIFICATION("Dismiss notification"),
    NOTHING("Nothing")
}

enum class SecondPillMode(val label: String) {
    SINGLE("Single"),
    DETACHED("Detached"),
    LIQUID_BRIDGE("Liquid bridge")
}

enum class CardDisplayMode(val label: String) {
    PILL_ONLY("Pill only"),
    SMALL_CARD("Small card"),
    LARGE_CARD("Large card"),
    PILL_TO_CARD("Pill -> Card")
}

enum class FaceUnlockPhase {
    IDLE,
    SCANNING,
    UNLOCKED,
    FAILED
}

data class TorchState(
    val isEnabled: Boolean = false,
    val brightness: Float = 0.25f,
    val beamFocus: Float = 0.50f,
    val supportsDimming: Boolean = false,
    val maxHardwareLevel: Int = 1,
    val errorMessage: String? = null
)

data class LockscreenStatus(
    val isLocked: Boolean = false,
    val isScreenOn: Boolean = true,
    val isPrivacyMasked: Boolean = false,
    val facePhase: FaceUnlockPhase = FaceUnlockPhase.IDLE,
    val statusLabel: String = "Ready"
)

data class GestureConfig(
    val singleTap: GestureAction = GestureAction.EXPAND_CAPSULE,
    val doubleTap: GestureAction = GestureAction.NOTHING,
    val longPress: GestureAction = GestureAction.NOTHING,
    val pullDownEnabled: Boolean = true,
    val horizontalSwipe: HorizontalSwipeAction = HorizontalSwipeAction.CHANGE_TRACKS,
    val activityBubbleGestures: Boolean = false,
    val smartContextEnabled: Boolean = true,
    val secondPillMode: SecondPillMode = SecondPillMode.DETACHED
)

data class StudioActivityRule(
    val id: String,
    val title: String,
    val displayMode: CardDisplayMode = CardDisplayMode.PILL_TO_CARD,
    val showProgressBar: Boolean = true,
    val showActionButtons: Boolean = true
)

object DefaultActivityRules {
    val all: List<StudioActivityRule> = listOf(
        StudioActivityRule("music", "Music & Lyrics"),
        StudioActivityRule("timer", "Timers & Stopwatch"),
        StudioActivityRule("call", "Phone Calls"),
        StudioActivityRule("flashlight", "Flashlight"),
        StudioActivityRule("face_unlock", "Face Unlock"),
        StudioActivityRule("charging", "Charging"),
        StudioActivityRule("navigation", "Navigation"),
        StudioActivityRule("delivery", "Live Deliveries"),
        StudioActivityRule("otp", "2FA OTP & Alerts")
    )
}

class StudioPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dot_island_studio", Context.MODE_PRIVATE)

    private val _gestureConfig = MutableStateFlow(loadGestures())
    val gestureConfig: StateFlow<GestureConfig> = _gestureConfig.asStateFlow()

    private val _activityRules = MutableStateFlow(loadActivityRules())
    val activityRules: StateFlow<List<StudioActivityRule>> = _activityRules.asStateFlow()

    fun updateGestures(transform: (GestureConfig) -> GestureConfig) {
        val next = transform(_gestureConfig.value)
        _gestureConfig.value = next
        saveGestures(next)
    }

    fun restoreGesturesSnapshot(snapshot: GestureConfig) {
        _gestureConfig.value = snapshot
        saveGestures(snapshot)
    }

    fun resetGestures(): GestureConfig {
        val previous = _gestureConfig.value
        val defaults = GestureConfig()
        _gestureConfig.value = defaults
        saveGestures(defaults)
        return previous
    }

    fun updateActivityRule(id: String, transform: (StudioActivityRule) -> StudioActivityRule) {
        val next = _activityRules.value.map { if (it.id == id) transform(it) else it }
        _activityRules.value = next
        saveActivityRules(next)
    }

    fun restoreActivityRulesSnapshot(snapshot: List<StudioActivityRule>) {
        _activityRules.value = snapshot
        saveActivityRules(snapshot)
    }

    fun resetActivityRules(): List<StudioActivityRule> {
        val previous = _activityRules.value
        val defaults = DefaultActivityRules.all
        _activityRules.value = defaults
        saveActivityRules(defaults)
        return previous
    }

    private fun saveGestures(config: GestureConfig) {
        val json = JSONObject().apply {
            put("singleTap", config.singleTap.name)
            put("doubleTap", config.doubleTap.name)
            put("longPress", config.longPress.name)
            put("pullDownEnabled", config.pullDownEnabled)
            put("horizontalSwipe", config.horizontalSwipe.name)
            put("activityBubbleGestures", config.activityBubbleGestures)
            put("smartContextEnabled", config.smartContextEnabled)
            put("secondPillMode", config.secondPillMode.name)
        }
        prefs.edit().putString("gestures_v1", json.toString()).apply()
    }

    private fun loadGestures(): GestureConfig {
        val raw = prefs.getString("gestures_v1", null) ?: return GestureConfig()
        return runCatching {
            val j = JSONObject(raw)
            GestureConfig(
                singleTap = enumOrDefault(j.optString("singleTap"), GestureAction.EXPAND_CAPSULE),
                doubleTap = enumOrDefault(j.optString("doubleTap"), GestureAction.NOTHING),
                longPress = enumOrDefault(j.optString("longPress"), GestureAction.NOTHING),
                pullDownEnabled = j.optBoolean("pullDownEnabled", true),
                horizontalSwipe = enumOrDefault(j.optString("horizontalSwipe"), HorizontalSwipeAction.CHANGE_TRACKS),
                activityBubbleGestures = j.optBoolean("activityBubbleGestures", false),
                smartContextEnabled = j.optBoolean("smartContextEnabled", true),
                secondPillMode = enumOrDefault(j.optString("secondPillMode"), SecondPillMode.DETACHED)
            )
        }.getOrDefault(GestureConfig())
    }

    private fun saveActivityRules(rules: List<StudioActivityRule>) {
        val root = JSONObject()
        rules.forEach { r ->
            root.put(
                r.id,
                JSONObject().apply {
                    put("displayMode", r.displayMode.name)
                    put("showProgressBar", r.showProgressBar)
                    put("showActionButtons", r.showActionButtons)
                }
            )
        }
        prefs.edit().putString("rules_v1", root.toString()).apply()
    }

    private fun loadActivityRules(): List<StudioActivityRule> {
        val raw = prefs.getString("rules_v1", null) ?: return DefaultActivityRules.all
        return runCatching {
            val root = JSONObject(raw)
            DefaultActivityRules.all.map { base ->
                val obj = root.optJSONObject(base.id) ?: return@map base
                base.copy(
                    displayMode = enumOrDefault(obj.optString("displayMode"), base.displayMode),
                    showProgressBar = obj.optBoolean("showProgressBar", base.showProgressBar),
                    showActionButtons = obj.optBoolean("showActionButtons", base.showActionButtons)
                )
            }
        }.getOrDefault(DefaultActivityRules.all)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)
    }
}

class TorchHardwareController(context: Context) {
    private val cameraManager = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var torchCameraId: String? = null
    private var maxLevel = 1
    private var registered = false

    private val _state = MutableStateFlow(TorchState())
    val state: StateFlow<TorchState> = _state.asStateFlow()

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _state.update { it.copy(isEnabled = enabled, errorMessage = null) }
            }
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (cameraId == torchCameraId && maxLevel > 1) {
                val frac = (newStrengthLevel.toFloat() / maxLevel.toFloat()).coerceIn(0.10f, 1f)
                _state.update { it.copy(brightness = frac, errorMessage = null) }
            }
        }
    }

    init {
        resolveRearFlashCamera()
        runCatching {
            cameraManager.registerTorchCallback(callback, mainHandler)
            registered = true
        }
    }

    private fun resolveRearFlashCamera() {
        try {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        maxLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    }
                    _state.update {
                        it.copy(supportsDimming = maxLevel > 1, maxHardwareLevel = maxLevel)
                    }
                    return
                }
            }
        } catch (e: Exception) {
            _state.update { it.copy(errorMessage = e.message) }
        }
    }

    fun toggle() = setEnabled(!_state.value.isEnabled)

    fun setEnabled(enabled: Boolean) {
        val id = torchCameraId ?: return
        try {
            if (enabled) {
                applyTorchBrightness(id, _state.value.brightness)
            } else {
                cameraManager.setTorchMode(id, false)
            }
            _state.update { it.copy(isEnabled = enabled, errorMessage = null) }
        } catch (e: CameraAccessException) {
            _state.update { it.copy(errorMessage = "Flash busy") }
        }
    }

    fun setBrightness(fraction: Float, turnOnIfOff: Boolean = false) {
        val clamped = fraction.coerceIn(0.10f, 1.0f)
        _state.update { it.copy(brightness = clamped) }
        val id = torchCameraId ?: return
        if (_state.value.isEnabled || turnOnIfOff) {
            try {
                applyTorchBrightness(id, clamped)
                _state.update { it.copy(isEnabled = true, errorMessage = null) }
            } catch (_: CameraAccessException) {
                _state.update { it.copy(errorMessage = "Flash busy") }
            }
        }
    }

    fun cycleQuickStep() {
        val steps = listOf(0.25f, 0.50f, 0.75f, 1.0f)
        val cur = _state.value
        if (!cur.isEnabled) {
            setBrightness(0.25f, turnOnIfOff = true)
            return
        }
        val nextIdx = steps.indexOfFirst { it > cur.brightness + 0.05f }
        if (nextIdx == -1) setEnabled(false) else setBrightness(steps[nextIdx], turnOnIfOff = true)
    }

    fun setBeamFocus(focus: Float) {
        _state.update { it.copy(beamFocus = focus.coerceIn(0f, 1f)) }
    }

    private fun applyTorchBrightness(cameraId: String, fraction: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxLevel > 1) {
            val level = (fraction * maxLevel).roundToInt().coerceIn(1, maxLevel)
            cameraManager.turnOnTorchWithStrengthLevel(cameraId, level)
        } else {
            cameraManager.setTorchMode(cameraId, true)
        }
    }

    fun release() {
        if (registered) {
            runCatching { cameraManager.unregisterTorchCallback(callback) }
            registered = false
        }
    }
}

class LockscreenStateMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val keyguardManager = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager

    private val _status = MutableStateFlow(
        LockscreenStatus(
            isLocked = keyguardManager.isKeyguardLocked,
            isScreenOn = powerManager.isInteractive,
            isPrivacyMasked = keyguardManager.isKeyguardLocked
        )
    )
    val status: StateFlow<LockscreenStatus> = _status.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> _status.update {
                    it.copy(isLocked = true, isScreenOn = false, isPrivacyMasked = true, facePhase = FaceUnlockPhase.IDLE, statusLabel = "Hidden while locked")
                }
                Intent.ACTION_SCREEN_ON -> {
                    val locked = keyguardManager.isKeyguardLocked
                    _status.update {
                        it.copy(
                            isLocked = locked,
                            isScreenOn = true,
                            isPrivacyMasked = locked,
                            facePhase = if (locked) FaceUnlockPhase.SCANNING else FaceUnlockPhase.IDLE,
                            statusLabel = if (locked) "Scanning face..." else "Unlocked"
                        )
                    }
                }
                Intent.ACTION_USER_PRESENT -> _status.update {
                    it.copy(isLocked = false, isScreenOn = true, isPrivacyMasked = false, facePhase = FaceUnlockPhase.UNLOCKED, statusLabel = "Unlocked")
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { appContext.unregisterReceiver(receiver) }
        registered = false
    }

    fun setFacePhase(phase: FaceUnlockPhase, label: String) {
        _status.update { it.copy(facePhase = phase, statusLabel = label) }
    }
}

class SystemQuickControls(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    fun getMediaVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun setMediaVolumeFraction(fraction: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    fun getScreenBrightnessFraction(): Float {
        return runCatching {
            (Settings.System.getInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f).coerceIn(0.05f, 1f)
        }.getOrDefault(0.5f)
    }

    fun setScreenBrightnessFraction(context: Context, fraction: Float): Boolean {
        if (!Settings.System.canWrite(appContext)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return false
        }
        return runCatching {
            val level = (fraction.coerceIn(0.05f, 1f) * 255f).toInt()
            Settings.System.putInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(appContext.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
            true
        }.getOrDefault(false)
    }

    fun isWifiEnabled(): Boolean = runCatching {
        (appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
    }.getOrDefault(false)

    fun isAeroplaneModeEnabled(): Boolean = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    }.getOrDefault(false)

    fun isRingerMuted(): Boolean = audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun toggleRingerMute(): Boolean = runCatching {
        val next = if (isRingerMuted()) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
        audioManager.ringerMode = next
        next != AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(isRingerMuted())

    fun openInternetPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openBluetoothSettings() {
        appContext.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openAeroplaneSettings() {
        appContext.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openAccessibilitySettings() {
        appContext.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun takeScreenshotWithoutIsland(service: AccessibilityService, setOverlayVisible: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        setOverlayVisible(false)
        mainHandler.postDelayed({
            try {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            } finally {
                mainHandler.postDelayed({ setOverlayVisible(true) }, 450L)
            }
        }, 140L)
    }

    fun dispatchScrollToTopSwipe(service: AccessibilityService) {
        val m = appContext.resources.displayMetrics
        val path = Path().apply {
            moveTo(m.widthPixels * 0.5f, m.heightPixels * 0.30f)
            lineTo(m.widthPixels * 0.5f, m.heightPixels * 0.85f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 180L)
        service.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }
}
