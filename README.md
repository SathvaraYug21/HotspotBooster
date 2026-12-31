# Hotspot Guard (v2.2)

Ultra-lightweight, pure-black OLED monitor for OEM Game Booster bypass charging during mobile hotspot sessions.

## What's New in v2.2
- **Hardened `BypassDetector` Engine & Unit Tests:** Extracted the pure-Kotlin state machine (`BypassDetector.kt`) with JVM JUnit 4 tests (`BypassDetectorTest.kt`), fixed the Samsung µA/mA trickle scaling edge case, and removed the broken `BATTERY_PROPERTY_CHARGE_COUNTER` `0 mA` false-positive guard.
- **Multi-Table `pass_through` Probe & Diagnostics:** Checks and observes `Settings.System`, `Settings.Global`, and `Settings.Secure` for Samsung `"pass_through"`, reporting the source table (`sys`/`glb`/`sec`) or exception class name in the hidden long-press debug line.
- **Audible Chimes in Silent / DND:** Switched `BypassSoundPlayer` from `USAGE_NOTIFICATION_EVENT` to `USAGE_MEDIA` and fixed silent commit suppression when returning from full-screen Game Booster settings.
- **45s Auto-Blackout, OLED Pixel-Shift, Session Timer & TalkBack:** Automatically drops to pure `#000000` blackout after 45 seconds of active bypass, shifts visible UI by 1 dp every 60 seconds to prevent burn-in, tracks local session duration with zero CPU wake-ups during blackout, and updates live TalkBack accessibility labels.
- **Lifecycle & Touch Fixes:** Deferred lowest refresh-rate lock until window focus, consumed long-presses during blackout mode so pocket presses cannot wake the screen, and removed redundant startup battery IPC reads.
