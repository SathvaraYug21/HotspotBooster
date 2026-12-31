package com.hotspot.gamebooster

import kotlin.math.abs

/**
 * Pure-Kotlin bypass charging state machine, unit resolver, and 2-second debounce engine.
 * Kept free of Android framework dependencies so unit tests run directly on the JVM.
 */
internal class BypassDetector(
    private val isSamsung: Boolean,
    private val apiLevel: Int,
    private val clockMs: () -> Long
) {

    data class Signals(
        val plugged: Int,
        val status: Int,
        val health: Int,
        val levelPercent: Int,
        val chargingState: Int,
        val passThrough: Int,
        val passThroughTag: String,
        val currentNowRaw: Int,
        val currentAvgRaw: Int,
        val tempTenths: Int
    )

    data class CurrentReading(
        val ma: Long?,
        val raw: Int,
        val isMicroAmps: Boolean
    )

    private data class RawEvaluation(
        val state: BypassProbe.BypassState,
        val commitImmediately: Boolean,
        val debugSummary: String
    )

    // API 28+ non-Samsung devices follow the AOSP µA specification.
    // Samsung kernels may report either mA or µA depending on SoC/One UI version.
    private var usesMicroAmps: Boolean = !isSamsung && apiLevel >= API_28
    private var microAmpsConfirmed: Boolean = !isSamsung && apiLevel >= API_28

    private var committedState: BypassProbe.BypassState? = null
    private var pendingState: BypassProbe.BypassState? = null
    private var pendingSinceElapsedMs: Long = 0L
    private var lastPassThrough: Int = -1

    fun currentCommittedState(): BypassProbe.BypassState =
        committedState ?: BypassProbe.BypassState.INACTIVE

    fun evaluate(signals: Signals, forceCommit: Boolean = false): BypassProbe.Snapshot {
        val tempText = formatTemperature(signals.tempTenths)
        val raw = evaluateRawState(signals)
        val nowMs = clockMs()

        val previous = committedState
        if (previous == null || forceCommit) {
            committedState = raw.state
            pendingState = null
            pendingSinceElapsedMs = 0L
            return BypassProbe.Snapshot(
                temperatureText = tempText,
                temperatureTenths = signals.tempTenths,
                state = raw.state,
                stateChanged = false,
                pendingDelayMs = 0L,
                debugSummary = raw.debugSummary
            )
        }

        if (raw.state == previous) {
            pendingState = null
            pendingSinceElapsedMs = 0L
            return BypassProbe.Snapshot(
                temperatureText = tempText,
                temperatureTenths = signals.tempTenths,
                state = previous,
                stateChanged = false,
                pendingDelayMs = 0L,
                debugSummary = raw.debugSummary
            )
        }

        if (raw.commitImmediately) {
            committedState = raw.state
            pendingState = null
            pendingSinceElapsedMs = 0L
            return BypassProbe.Snapshot(
                temperatureText = tempText,
                temperatureTenths = signals.tempTenths,
                state = raw.state,
                stateChanged = true,
                pendingDelayMs = 0L,
                debugSummary = raw.debugSummary
            )
        }

        if (pendingState != raw.state) {
            pendingState = raw.state
            pendingSinceElapsedMs = nowMs
            return BypassProbe.Snapshot(
                temperatureText = tempText,
                temperatureTenths = signals.tempTenths,
                state = previous,
                stateChanged = false,
                pendingDelayMs = DEBOUNCE_MS,
                debugSummary = raw.debugSummary
            )
        }

        val elapsed = nowMs - pendingSinceElapsedMs
        if (elapsed >= DEBOUNCE_MS) {
            committedState = raw.state
            pendingState = null
            pendingSinceElapsedMs = 0L
            return BypassProbe.Snapshot(
                temperatureText = tempText,
                temperatureTenths = signals.tempTenths,
                state = raw.state,
                stateChanged = true,
                pendingDelayMs = 0L,
                debugSummary = raw.debugSummary
            )
        }

        return BypassProbe.Snapshot(
            temperatureText = tempText,
            temperatureTenths = signals.tempTenths,
            state = previous,
            stateChanged = false,
            pendingDelayMs = DEBOUNCE_MS - elapsed,
            debugSummary = raw.debugSummary
        )
    }

    fun clearPending() {
        pendingState = null
        pendingSinceElapsedMs = 0L
    }

    private fun evaluateRawState(s: Signals): RawEvaluation {
        val prevPassThrough = lastPassThrough
        lastPassThrough = s.passThrough

        val isStatusPaused = s.status == STATUS_NOT_CHARGING || s.status == STATUS_DISCHARGING
        val current = resolveCurrent(
            nowRaw = s.currentNowRaw,
            avgRaw = s.currentAvgRaw,
            plugged = s.plugged,
            isStatusPaused = isStatusPaused,
            passThrough = s.passThrough
        )

        val unitTag = if (current.isMicroAmps) "uA" else "mA"
        val curText = current.ma?.let { "${it}mA(${current.raw}$unitTag)" } ?: "n/a"
        val ptDisplay = if (s.passThroughTag.isNotEmpty()) {
            "${s.passThrough}(${s.passThroughTag})"
        } else {
            "${s.passThrough}"
        }
        val debug = "pt=$ptDisplay plg=${s.plugged} st=${s.status} chg=${s.chargingState} lvl=${s.levelPercent}% cur=$curText"

        if (s.plugged == 0) {
            return RawEvaluation(BypassProbe.BypassState.INACTIVE, commitImmediately = true, debugSummary = debug)
        }

        if (s.health == HEALTH_OVERHEAT ||
            s.health == HEALTH_COLD ||
            s.chargingState == CHARGING_STATE_TOO_COLD ||
            s.chargingState == CHARGING_STATE_TOO_HOT
        ) {
            return RawEvaluation(BypassProbe.BypassState.INACTIVE, commitImmediately = true, debugSummary = debug)
        }

        if (s.status == STATUS_FULL || s.levelPercent >= 100) {
            return RawEvaluation(BypassProbe.BypassState.INACTIVE, commitImmediately = true, debugSummary = debug)
        }

        // 1. Direct Samsung Game Booster Pause USB PD signal (requires plugged + battery >= 20%).
        if (s.passThrough == 1 && (s.levelPercent < 0 || s.levelPercent >= SAMSUNG_MIN_BYPASS_LEVEL)) {
            return RawEvaluation(BypassProbe.BypassState.ACTIVE, commitImmediately = true, debugSummary = debug)
        }

        // 2. Explicit OS charging pause (works across OEMs even at 95-99%).
        if (isStatusPaused) {
            return RawEvaluation(BypassProbe.BypassState.ACTIVE, commitImmediately = false, debugSummary = debug)
        }

        // If Samsung pass_through just flipped 1 -> 0 while status is CHARGING, commit INACTIVE immediately.
        if (prevPassThrough == 1 && s.passThrough == 0) {
            return RawEvaluation(BypassProbe.BypassState.INACTIVE, commitImmediately = true, debugSummary = debug)
        }

        // 3. Guard ONLY the current-based heuristic against CV taper near 100%.
        if (s.levelPercent >= MAX_HEURISTIC_LEVEL_PERCENT) {
            return RawEvaluation(BypassProbe.BypassState.INACTIVE, commitImmediately = false, debugSummary = debug)
        }

        // Require strictly positive trickle current (> 0 mA) while status == CHARGING so a
        // stubbed/dead 0 mA sensor never falsely reports Bypass Active.
        val currentMa = current.ma
        val isTrickleCurrent = currentMa != null &&
            currentMa > 0L &&
            currentMa <= TRICKLE_CURRENT_MA

        return RawEvaluation(
            state = if (isTrickleCurrent) BypassProbe.BypassState.ACTIVE else BypassProbe.BypassState.INACTIVE,
            commitImmediately = false,
            debugSummary = debug
        )
    }

    internal fun resolveCurrent(
        nowRaw: Int,
        avgRaw: Int,
        plugged: Int,
        isStatusPaused: Boolean,
        passThrough: Int
    ): CurrentReading {
        val raw = if (nowRaw != Int.MIN_VALUE) nowRaw else avgRaw
        if (raw == Int.MIN_VALUE) {
            return CurrentReading(null, Int.MIN_VALUE, usesMicroAmps)
        }

        val absNow = if (nowRaw != Int.MIN_VALUE) abs(nowRaw.toLong()) else -1L
        val absAvg = if (avgRaw != Int.MIN_VALUE) abs(avgRaw.toLong()) else -1L
        val maxSample = maxOf(absNow, absAvg)

        // Confirm µA definitively when any reading exceeds any plausible phone mA value (>= 15,000).
        if (!microAmpsConfirmed && maxSample >= MICRO_AMP_DEFINITIVE_THRESHOLD) {
            usesMicroAmps = true
            microAmpsConfirmed = true
        }

        // On Samsung/unconfirmed kernels, if raw is 1,000..14,999 while bypass/paused is active
        // (or when avgRaw is also in µA range), treat this reading as µA without permanently
        // latching on a single noisy fast-charge mA spike.
        val sampleIsMicroAmps = when {
            usesMicroAmps -> true
            plugged != 0 && maxSample >= MICRO_AMP_SOFT_THRESHOLD &&
                (isStatusPaused || passThrough == 1) -> true
            else -> false
        }

        val absRaw = abs(raw.toLong())
        val ma = if (sampleIsMicroAmps) absRaw / 1_000L else absRaw
        return CurrentReading(ma, raw, sampleIsMicroAmps)
    }

    companion object {
        const val API_28 = 28

        // Mirrors android.os.BatteryManager constants for pure-JVM testability.
        const val STATUS_CHARGING = 2
        const val STATUS_DISCHARGING = 3
        const val STATUS_NOT_CHARGING = 4
        const val STATUS_FULL = 5

        const val HEALTH_OVERHEAT = 3
        const val HEALTH_COLD = 7

        const val CHARGING_STATE_INVALID = 0
        const val CHARGING_STATE_TOO_COLD = 2
        const val CHARGING_STATE_TOO_HOT = 3

        const val DEBOUNCE_MS = 2_000L
        const val SAMSUNG_MIN_BYPASS_LEVEL = 20
        const val MAX_HEURISTIC_LEVEL_PERCENT = 95
        const val TRICKLE_CURRENT_MA = 150L
        const val MICRO_AMP_SOFT_THRESHOLD = 1_000L
        const val MICRO_AMP_DEFINITIVE_THRESHOLD = 15_000L

        fun formatTemperature(tenths: Int): String {
            if (tenths == Int.MIN_VALUE) return BypassProbe.UNKNOWN_TEMP
            val sign = if (tenths < 0) "-" else ""
            val absTenths = abs(tenths)
            return "$sign${absTenths / 10}.${absTenths % 10}°C"
        }
    }
}
