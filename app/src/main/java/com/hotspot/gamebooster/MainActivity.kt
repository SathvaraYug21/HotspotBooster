package com.hotspot.gamebooster

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var rootLayout: View
    private lateinit var contentContainer: View
    private lateinit var temperatureText: TextView
    private lateinit var statusText: TextView
    private lateinit var sessionTimerText: TextView
    private lateinit var guideText: TextView
    private lateinit var debugText: TextView

    private lateinit var bypassProbe: BypassProbe
    private lateinit var soundPlayer: BypassSoundPlayer
    private val mainHandler = Handler(Looper.getMainLooper())

    private var isReceiverRegistered: Boolean = false
    private var isPassThroughObserverRegistered: Boolean = false
    private var hasInitializedState: Boolean = false
    private var hasRequestedRefreshRate: Boolean = false
    private var isHiddenMode: Boolean = false
    private var showDebug: Boolean = false
    private var lastBlackoutTapMs: Long = 0L

    private var sessionStartElapsedMs: Long = 0L
    private var pixelShiftStep: Int = 0

    private var renderedTemp: String? = null
    private var renderedTempColor: Int = 0
    private var renderedState: BypassProbe.BypassState? = null
    private var renderedDebug: String? = null
    private var renderedTimer: String? = null

    private val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    private val debounceConfirmRunnable = Runnable {
        if (!isReceiverRegistered) return@Runnable
        handleBatteryIntent(readStickyBatteryIntent(), forceCommit = false)
    }

    private val autoBlackoutRunnable = Runnable {
        if (!isReceiverRegistered || isHiddenMode) return@Runnable
        if (renderedState == BypassProbe.BypassState.ACTIVE) {
            isHiddenMode = true
            lastBlackoutTapMs = 0L
            applyHiddenMode()
        }
    }

    private val pixelShiftRunnable = object : Runnable {
        override fun run() {
            if (!isReceiverRegistered || isHiddenMode) return
            pixelShiftStep = (pixelShiftStep + 1) % PIXEL_SHIFT_OFFSETS_DP.size
            val density = resources.displayMetrics.density
            val (dxDp, dyDp) = PIXEL_SHIFT_OFFSETS_DP[pixelShiftStep]
            contentContainer.translationX = dxDp * density
            contentContainer.translationY = dyDp * density
            mainHandler.postDelayed(this, PIXEL_SHIFT_INTERVAL_MS)
        }
    }

    private val sessionTimerRunnable = object : Runnable {
        override fun run() {
            if (!isReceiverRegistered || isHiddenMode) return
            updateSessionTimerDisplay()
            mainHandler.postDelayed(this, SESSION_TIMER_TICK_MS)
        }
    }

    private val passThroughObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            if (!isReceiverRegistered) return
            handleBatteryIntent(readStickyBatteryIntent(), forceCommit = false)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            handleBatteryIntent(intent, forceCommit = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureWindowBeforeContent()
        setContentView(R.layout.activity_main)
        configureSystemBarsAfterContent()

        rootLayout = findViewById(R.id.rootLayout)
        contentContainer = findViewById(R.id.contentContainer)
        temperatureText = findViewById(R.id.temperatureText)
        statusText = findViewById(R.id.statusText)
        sessionTimerText = findViewById(R.id.sessionTimerText)
        guideText = findViewById(R.id.guideText)
        debugText = findViewById(R.id.debugText)

        applyWindowInsets(contentContainer)
        guideText.text = BrandGuideProvider.getInstruction(getString(R.string.app_name))

        bypassProbe = BypassProbe(this)
        soundPlayer = BypassSoundPlayer()

        isHiddenMode = savedInstanceState?.getBoolean(STATE_HIDDEN_MODE, false) ?: false
        showDebug = savedInstanceState?.getBoolean(STATE_SHOW_DEBUG, false) ?: false
        sessionStartElapsedMs = savedInstanceState?.getLong(
            STATE_SESSION_START_MS,
            SystemClock.elapsedRealtime()
        ) ?: SystemClock.elapsedRealtime()

        debugText.visibility = if (showDebug) View.VISIBLE else View.GONE
        applyHiddenMode()

        // Single-tap hides immediately; double-tap wakes to prevent accidental touches.
        rootLayout.setOnClickListener {
            if (!isHiddenMode) {
                isHiddenMode = true
                lastBlackoutTapMs = 0L
                applyHiddenMode()
            } else {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBlackoutTapMs <= DOUBLE_TAP_WAKE_MS) {
                    isHiddenMode = false
                    lastBlackoutTapMs = 0L
                    applyHiddenMode()
                } else {
                    lastBlackoutTapMs = now
                }
            }
        }

        // Long-press while visible toggles raw battery/pass_through telemetry for troubleshooting.
        // Consume long-press during blackout mode so pocket presses cannot leak into onClick.
        rootLayout.setOnLongClickListener {
            if (isHiddenMode) return@setOnLongClickListener true
            showDebug = !showDebug
            debugText.visibility = if (showDebug) View.VISIBLE else View.GONE
            if (showDebug) {
                handleBatteryIntent(readStickyBatteryIntent(), forceCommit = false)
            }
            rescheduleAutoBlackout()
            true
        }
    }

    override fun onStart() {
        super.onStart()
        registerBatteryReceiver()
        registerPassThroughObserver()
        syncVisibleTimers()
    }

    override fun onResume() {
        super.onResume()
        if (isHiddenMode) {
            updateSystemBarsForHiddenMode(true)
        }
    }

    override fun onStop() {
        mainHandler.removeCallbacks(debounceConfirmRunnable)
        mainHandler.removeCallbacks(autoBlackoutRunnable)
        mainHandler.removeCallbacks(pixelShiftRunnable)
        mainHandler.removeCallbacks(sessionTimerRunnable)
        unregisterPassThroughObserver()
        unregisterBatteryReceiver()
        bypassProbe.clearPending()
        soundPlayer.release()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!hasRequestedRefreshRate) {
                hasRequestedRefreshRate = true
                requestLowestRefreshRate()
            }
            if (isHiddenMode) {
                updateSystemBarsForHiddenMode(true)
            }
            if (isReceiverRegistered) {
                handleBatteryIntent(readStickyBatteryIntent(), forceCommit = false)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_HIDDEN_MODE, isHiddenMode)
        outState.putBoolean(STATE_SHOW_DEBUG, showDebug)
        outState.putLong(STATE_SESSION_START_MS, sessionStartElapsedMs)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(debounceConfirmRunnable)
        mainHandler.removeCallbacks(autoBlackoutRunnable)
        mainHandler.removeCallbacks(pixelShiftRunnable)
        mainHandler.removeCallbacks(sessionTimerRunnable)
        soundPlayer.release()
        super.onDestroy()
    }

    private fun registerBatteryReceiver() {
        if (isReceiverRegistered) return
        val stickyIntent: Intent? = try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(batteryReceiver, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(batteryReceiver, batteryFilter)
            }
            isReceiverRegistered = true
            intent
        } catch (_: RuntimeException) {
            isReceiverRegistered = false
            null
        }
        // Only force-commit silently on the first cold start so returning from full-screen
        // Game Booster settings still plays a chime when bypass state changed.
        val isColdStart = !hasInitializedState
        hasInitializedState = true
        handleBatteryIntent(stickyIntent, forceCommit = isColdStart)
    }

    private fun registerPassThroughObserver() {
        if (isPassThroughObserverRegistered) return
        val uris = listOf(
            Settings.System.getUriFor(BypassProbe.SETTING_PASS_THROUGH),
            Settings.Global.getUriFor(BypassProbe.SETTING_PASS_THROUGH),
            Settings.Secure.getUriFor(BypassProbe.SETTING_PASS_THROUGH)
        )
        var registeredAny = false
        for (uri in uris) {
            try {
                contentResolver.registerContentObserver(uri, false, passThroughObserver)
                registeredAny = true
            } catch (_: RuntimeException) {
                // Continue probing remaining settings tables.
            }
        }
        isPassThroughObserverRegistered = registeredAny
    }

    private fun unregisterPassThroughObserver() {
        if (!isPassThroughObserverRegistered) return
        try {
            contentResolver.unregisterContentObserver(passThroughObserver)
        } catch (_: RuntimeException) {
            // Ignore.
        } finally {
            isPassThroughObserverRegistered = false
        }
    }

    private fun readStickyBatteryIntent(): Intent? {
        return try {
            registerReceiver(null, batteryFilter)
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun unregisterBatteryReceiver() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered.
        } finally {
            isReceiverRegistered = false
        }
    }

    private fun handleBatteryIntent(intent: Intent?, forceCommit: Boolean) {
        val snapshot = bypassProbe.evaluate(intent, forceCommit = forceCommit)

        mainHandler.removeCallbacks(debounceConfirmRunnable)
        if (snapshot.pendingDelayMs > 0L) {
            mainHandler.postDelayed(debounceConfirmRunnable, snapshot.pendingDelayMs + 50L)
        }

        var accessibilityDirty = false

        if (snapshot.temperatureText != renderedTemp) {
            renderedTemp = snapshot.temperatureText
            temperatureText.text = snapshot.temperatureText
            accessibilityDirty = true
        }

        val targetTempColor = when {
            snapshot.temperatureTenths >= TEMP_HOT_TENTHS -> COLOR_TEMP_HOT
            snapshot.temperatureTenths >= TEMP_WARM_TENTHS -> COLOR_TEMP_WARM
            else -> COLOR_TEMP_NORMAL
        }
        if (targetTempColor != renderedTempColor) {
            renderedTempColor = targetTempColor
            temperatureText.setTextColor(targetTempColor)
        }

        if (snapshot.state != renderedState) {
            renderedState = snapshot.state
            accessibilityDirty = true
            when (snapshot.state) {
                BypassProbe.BypassState.ACTIVE -> {
                    statusText.setText(R.string.status_active)
                    statusText.setTextColor(COLOR_STATUS_ACTIVE)
                    guideText.visibility = View.GONE
                }

                BypassProbe.BypassState.INACTIVE -> {
                    statusText.setText(R.string.status_inactive)
                    statusText.setTextColor(COLOR_STATUS_INACTIVE)
                    guideText.visibility = View.VISIBLE
                }
            }
            rescheduleAutoBlackout()
        }

        if (showDebug && snapshot.debugSummary != renderedDebug) {
            renderedDebug = snapshot.debugSummary
            debugText.text = snapshot.debugSummary
        }

        if (accessibilityDirty) {
            updateAccessibilityLabel()
        }

        if (snapshot.stateChanged) {
            soundPlayer.playTransition(snapshot.state)
        }
    }

    private fun applyHiddenMode() {
        val targetVisibility = if (isHiddenMode) View.INVISIBLE else View.VISIBLE
        if (contentContainer.visibility != targetVisibility) {
            contentContainer.visibility = targetVisibility
        }

        if (isHiddenMode) {
            contentContainer.translationX = 0f
            contentContainer.translationY = 0f
        }

        val attrs = window.attributes
        val targetBrightness = if (isHiddenMode) {
            BLACKOUT_BRIGHTNESS
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        if (attrs.screenBrightness != targetBrightness) {
            attrs.screenBrightness = targetBrightness
            window.attributes = attrs
        }

        updateSystemBarsForHiddenMode(isHiddenMode)
        syncVisibleTimers()
        updateAccessibilityLabel()
    }

    private fun syncVisibleTimers() {
        mainHandler.removeCallbacks(autoBlackoutRunnable)
        mainHandler.removeCallbacks(pixelShiftRunnable)
        mainHandler.removeCallbacks(sessionTimerRunnable)

        if (!isReceiverRegistered || isHiddenMode) return

        updateSessionTimerDisplay()
        mainHandler.postDelayed(sessionTimerRunnable, SESSION_TIMER_TICK_MS)
        mainHandler.postDelayed(pixelShiftRunnable, PIXEL_SHIFT_INTERVAL_MS)
        rescheduleAutoBlackout()
    }

    private fun rescheduleAutoBlackout() {
        mainHandler.removeCallbacks(autoBlackoutRunnable)
        if (!isReceiverRegistered || isHiddenMode) return
        if (renderedState == BypassProbe.BypassState.ACTIVE) {
            mainHandler.postDelayed(autoBlackoutRunnable, AUTO_BLACKOUT_DELAY_MS)
        }
    }

    private fun updateSessionTimerDisplay() {
        val elapsedSec = ((SystemClock.elapsedRealtime() - sessionStartElapsedMs).coerceAtLeast(0L)) / 1_000L
        val formatted = formatElapsedSeconds(elapsedSec)
        if (formatted != renderedTimer) {
            renderedTimer = formatted
            sessionTimerText.text = getString(R.string.session_timer_format, formatted)
        }
    }

    private fun updateAccessibilityLabel() {
        val temp = renderedTemp ?: getString(R.string.temp_placeholder)
        val status = when (renderedState) {
            BypassProbe.BypassState.ACTIVE -> getString(R.string.status_active)
            else -> getString(R.string.status_inactive)
        }
        val elapsedSec = ((SystemClock.elapsedRealtime() - sessionStartElapsedMs).coerceAtLeast(0L)) / 1_000L
        val timer = formatElapsedSeconds(elapsedSec)
        val actionHint = if (isHiddenMode) {
            getString(R.string.a11y_blackout_active)
        } else {
            getString(R.string.a11y_toggle_blackout)
        }
        rootLayout.contentDescription = "$temp, $status, session $timer. $actionHint"
    }

    private fun formatElapsedSeconds(totalSeconds: Long): String {
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun updateSystemBarsForHiddenMode(hidden: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                if (hidden) {
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsets.Type.systemBars())
                } else {
                    controller.show(WindowInsets.Type.systemBars())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (hidden) {
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            } else {
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
        }
    }

    private fun configureWindowBeforeContent() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            window.attributes = lp
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
        ) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                @Suppress("DEPRECATION")
                window.isStatusBarContrastEnforced = false
            }
            window.isNavigationBarContrastEnforced = false
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = Color.BLACK
                window.navigationBarColor = Color.BLACK
            }
        }
    }

    private fun requestLowestRefreshRate() {
        try {
            val activeDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val current = activeDisplay?.mode ?: return
            val lowestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == current.physicalWidth &&
                        it.physicalHeight == current.physicalHeight
                }
                .minByOrNull { it.refreshRate } ?: return
            if (lowestMode.modeId != current.modeId) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = lowestMode.modeId
                window.attributes = attrs
            }
        } catch (_: RuntimeException) {
            // Safe fallback to system default refresh rate.
        }
    }

    private fun configureSystemBarsAfterContent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    private fun applyWindowInsets(target: View) {
        target.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                WindowInsets.CONSUMED
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                insets
            }
        }
        target.requestApplyInsets()
    }

    companion object {
        private const val STATE_HIDDEN_MODE = "state_hidden_mode"
        private const val STATE_SHOW_DEBUG = "state_show_debug"
        private const val STATE_SESSION_START_MS = "state_session_start_ms"

        private const val BLACKOUT_BRIGHTNESS = 0.01f
        private const val DOUBLE_TAP_WAKE_MS = 400L
        private const val AUTO_BLACKOUT_DELAY_MS = 45_000L
        private const val PIXEL_SHIFT_INTERVAL_MS = 60_000L
        private const val SESSION_TIMER_TICK_MS = 1_000L

        private val PIXEL_SHIFT_OFFSETS_DP = arrayOf(
            0f to 0f,
            1f to 0f,
            1f to 1f,
            0f to 1f,
            -1f to 1f,
            -1f to 0f,
            -1f to -1f,
            0f to -1f,
            1f to -1f
        )

        private const val TEMP_WARM_TENTHS = 400 // 40.0°C
        private const val TEMP_HOT_TENTHS = 430  // 43.0°C

        private const val COLOR_TEMP_NORMAL = 0xFFFFFFFF.toInt()
        private const val COLOR_TEMP_WARM = 0xFFFFB74D.toInt()
        private const val COLOR_TEMP_HOT = 0xFFEF5350.toInt()

        private const val COLOR_STATUS_ACTIVE = 0xFF66BB6A.toInt()
        private const val COLOR_STATUS_INACTIVE = 0xFFB0B0B0.toInt()
    }
}
