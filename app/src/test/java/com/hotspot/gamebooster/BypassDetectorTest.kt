package com.hotspot.gamebooster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BypassDetectorTest {

    private var fakeClockMs = 1_000L

    private fun newDetector(isSamsung: Boolean = true, apiLevel: Int = 36): BypassDetector =
        BypassDetector(
            isSamsung = isSamsung,
            apiLevel = apiLevel,
            clockMs = { fakeClockMs }
        )

    private fun signals(
        plugged: Int = 1,
        status: Int = BypassDetector.STATUS_CHARGING,
        health: Int = 2, // GOOD
        levelPercent: Int = 55,
        chargingState: Int = BypassDetector.CHARGING_STATE_INVALID,
        passThrough: Int = -1,
        passThroughTag: String = "",
        currentNowRaw: Int = 2_000_000,
        currentAvgRaw: Int = Int.MIN_VALUE,
        tempTenths: Int = 345
    ) = BypassDetector.Signals(
        plugged = plugged,
        status = status,
        health = health,
        levelPercent = levelPercent,
        chargingState = chargingState,
        passThrough = passThrough,
        passThroughTag = passThroughTag,
        currentNowRaw = currentNowRaw,
        currentAvgRaw = currentAvgRaw,
        tempTenths = tempTenths
    )

    @Test
    fun unplugCommitsInactiveImmediately() {
        val detector = newDetector()
        // Initial active state via Samsung pass_through == 1
        val init = detector.evaluate(signals(passThrough = 1, passThroughTag = "sys"), forceCommit = true)
        assertEquals(BypassProbe.BypassState.ACTIVE, init.state)
        assertFalse(init.stateChanged)

        // Unplug should flip immediately without debounce
        val unplugged = detector.evaluate(signals(plugged = 0, passThrough = 1))
        assertEquals(BypassProbe.BypassState.INACTIVE, unplugged.state)
        assertTrue(unplugged.stateChanged)
        assertEquals(0L, unplugged.pendingDelayMs)
    }

    @Test
    fun samsungPassThroughActiveAt20PercentOrHigher() {
        val detector = newDetector(isSamsung = true)
        detector.evaluate(signals(passThrough = 0, levelPercent = 50), forceCommit = true)

        val active = detector.evaluate(signals(passThrough = 1, passThroughTag = "sys", levelPercent = 20))
        assertEquals(BypassProbe.BypassState.ACTIVE, active.state)
        assertTrue(active.stateChanged)
        assertTrue(active.debugSummary.contains("pt=1(sys)"))
    }

    @Test
    fun samsungPassThroughBlockedBelow20Percent() {
        val detector = newDetector(isSamsung = true)
        val snap = detector.evaluate(
            signals(passThrough = 1, levelPercent = 19, currentNowRaw = 2_000_000),
            forceCommit = true
        )
        assertEquals(BypassProbe.BypassState.INACTIVE, snap.state)
    }

    @Test
    fun deadZeroMaSensorWhileChargingNeverReportsActive() {
        val detector = newDetector(isSamsung = false, apiLevel = 35)
        detector.evaluate(signals(currentNowRaw = 1_800_000), forceCommit = true)

        val zeroSample1 = detector.evaluate(signals(status = BypassDetector.STATUS_CHARGING, currentNowRaw = 0))
        assertEquals(BypassProbe.BypassState.INACTIVE, zeroSample1.state)
        assertEquals(0L, zeroSample1.pendingDelayMs)

        fakeClockMs += 5_000L
        val zeroSample2 = detector.evaluate(signals(status = BypassDetector.STATUS_CHARGING, currentNowRaw = 0))
        assertEquals(BypassProbe.BypassState.INACTIVE, zeroSample2.state)
    }

    @Test
    fun notChargingAt97PercentBypassesTaperGuardAfterDebounce() {
        val detector = newDetector(isSamsung = false, apiLevel = 35)
        detector.evaluate(signals(levelPercent = 97, status = BypassDetector.STATUS_CHARGING), forceCommit = true)

        val pending = detector.evaluate(
            signals(levelPercent = 97, status = BypassDetector.STATUS_NOT_CHARGING, currentNowRaw = 0)
        )
        assertEquals(BypassProbe.BypassState.INACTIVE, pending.state)
        assertEquals(BypassDetector.DEBOUNCE_MS, pending.pendingDelayMs)

        fakeClockMs += 1_999L
        val stillPending = detector.evaluate(
            signals(levelPercent = 97, status = BypassDetector.STATUS_NOT_CHARGING, currentNowRaw = 0)
        )
        assertEquals(BypassProbe.BypassState.INACTIVE, stillPending.state)
        assertEquals(1L, stillPending.pendingDelayMs)

        fakeClockMs += 1L
        val committed = detector.evaluate(
            signals(levelPercent = 97, status = BypassDetector.STATUS_NOT_CHARGING, currentNowRaw = 0)
        )
        assertEquals(BypassProbe.BypassState.ACTIVE, committed.state)
        assertTrue(committed.stateChanged)
        assertEquals(0L, committed.pendingDelayMs)
    }

    @Test
    fun samsungTrickle5000uAReadCorrectlyWhenPausedOrPassThrough() {
        val detector = newDetector(isSamsung = true, apiLevel = 36)
        val reading = detector.resolveCurrent(
            nowRaw = 5_000,
            avgRaw = Int.MIN_VALUE,
            plugged = 1,
            isStatusPaused = true,
            passThrough = -1
        )
        assertTrue(reading.isMicroAmps)
        assertEquals(5L, reading.ma)
    }

    @Test
    fun overheatOverridesPassThroughImmediately() {
        val detector = newDetector(isSamsung = true)
        detector.evaluate(signals(passThrough = 1, levelPercent = 60), forceCommit = true)

        val hot = detector.evaluate(
            signals(passThrough = 1, levelPercent = 60, health = BypassDetector.HEALTH_OVERHEAT)
        )
        assertEquals(BypassProbe.BypassState.INACTIVE, hot.state)
        assertTrue(hot.stateChanged)
    }
}
