package com.hotspot.gamebooster

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings

/**
 * Purely event-driven multi-brand bypass charging detector.
 *
 * Detection priority:
 * 1. Samsung Game Booster live "pass_through" == 1 across System/Global/Secure (while plugged & >= 20%).
 * 2. Explicit OS charging pause (BATTERY_STATUS_NOT_CHARGING / BATTERY_STATUS_DISCHARGING while plugged).
 * 3. Normalized trickle-current heuristic (1..150 mA while plugged & < 95%, handling both µA and mA kernels).
 */
class BypassProbe(context: Context) {

    enum class BypassState {
        ACTIVE,
        INACTIVE
    }

    data class Snapshot(
        val temperatureText: String,
        val temperatureTenths: Int,
        val state: BypassState,
        val stateChanged: Boolean,
        val pendingDelayMs: Long,
        val debugSummary: String
    )

    private data class PassThroughRead(
        val value: Int,
        val tag: String
    )

    private val appContext: Context = context.applicationContext
    private val batteryManager: BatteryManager? =
        appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    private val isSamsung: Boolean =
        Build.MANUFACTURER.equals("samsung", ignoreCase = true) ||
            Build.BRAND.equals("samsung", ignoreCase = true)

    private val detector = BypassDetector(
        isSamsung = isSamsung,
        apiLevel = Build.VERSION.SDK_INT,
        clockMs = { SystemClock.elapsedRealtime() }
    )

    fun evaluate(intent: Intent?, forceCommit: Boolean = false): Snapshot {
        if (intent == null) {
            return Snapshot(
                temperatureText = UNKNOWN_TEMP,
                temperatureTenths = Int.MIN_VALUE,
                state = detector.currentCommittedState(),
                stateChanged = false,
                pendingDelayMs = 0L,
                debugSummary = "no battery intent"
            )
        }

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val status = intent.getIntExtra(
            BatteryManager.EXTRA_STATUS,
            BatteryManager.BATTERY_STATUS_UNKNOWN
        )
        val health = intent.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_UNKNOWN
        )
        val levelPercent = readBatteryPercent(intent)
        val chargingState = readApi34ChargingStatus(intent)
        val pt = readSamsungPassThrough()
        val nowRaw = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?: Int.MIN_VALUE
        val avgRaw = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            ?: Int.MIN_VALUE
        val tempTenths = readTempTenths(intent)

        val signals = BypassDetector.Signals(
            plugged = plugged,
            status = status,
            health = health,
            levelPercent = levelPercent,
            chargingState = chargingState,
            passThrough = pt.value,
            passThroughTag = pt.tag,
            currentNowRaw = nowRaw,
            currentAvgRaw = avgRaw,
            tempTenths = tempTenths
        )

        return detector.evaluate(signals, forceCommit = forceCommit)
    }

    fun clearPending() {
        detector.clearPending()
    }

    private fun readSamsungPassThrough(): PassThroughRead {
        val resolver = appContext.contentResolver
        var lastError = ""

        try {
            val sysVal = Settings.System.getInt(resolver, SETTING_PASS_THROUGH, Int.MIN_VALUE)
            if (sysVal != Int.MIN_VALUE) return PassThroughRead(sysVal, "sys")
        } catch (e: RuntimeException) {
            lastError = e.javaClass.simpleName
        }

        try {
            val glbVal = Settings.Global.getInt(resolver, SETTING_PASS_THROUGH, Int.MIN_VALUE)
            if (glbVal != Int.MIN_VALUE) return PassThroughRead(glbVal, "glb")
        } catch (e: RuntimeException) {
            if (lastError.isEmpty()) lastError = e.javaClass.simpleName
        }

        try {
            val secVal = Settings.Secure.getInt(resolver, SETTING_PASS_THROUGH, Int.MIN_VALUE)
            if (secVal != Int.MIN_VALUE) return PassThroughRead(secVal, "sec")
        } catch (e: RuntimeException) {
            if (lastError.isEmpty()) lastError = e.javaClass.simpleName
        }

        return PassThroughRead(-1, lastError)
    }

    private fun readBatteryPercent(intent: Intent): Int {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            return ((level.toLong() * 100L) / scale.toLong()).toInt()
        }
        val fallback = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?: Int.MIN_VALUE
        return if (fallback in 0..100) fallback else -1
    }

    private fun readApi34ChargingStatus(intent: Intent): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return BypassDetector.CHARGING_STATE_INVALID
        }
        return if (intent.hasExtra(BatteryManager.EXTRA_CHARGING_STATUS)) {
            intent.getIntExtra(
                BatteryManager.EXTRA_CHARGING_STATUS,
                BypassDetector.CHARGING_STATE_INVALID
            )
        } else {
            BypassDetector.CHARGING_STATE_INVALID
        }
    }

    private fun readTempTenths(intent: Intent): Int {
        val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (tenths == Int.MIN_VALUE || tenths <= -500 || tenths >= 1500) {
            Int.MIN_VALUE
        } else {
            tenths
        }
    }

    companion object {
        const val UNKNOWN_TEMP = "--.-°C"
        const val SETTING_PASS_THROUGH = "pass_through"
    }
}
