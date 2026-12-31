<div align="center">

# Hotspot Guard

**Ultra-lightweight, pure-black (`#000000`) OLED monitor that enables OEM Game Booster Bypass Charging during mobile hotspot sessions.**

[![Latest Release](https://img.shields.io/github/v/release/SathvaraYug21/HotspotGuard?label=release&color=00c853)](https://github.com/SathvaraYug21/HotspotGuard/releases/tag/v2.0)
[![Build Status](https://img.shields.io/github/actions/workflow/status/SathvaraYug21/HotspotGuard/build-apk.yml?branch=main&label=build)](https://github.com/SathvaraYug21/HotspotGuard/actions)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9336)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Permissions](https://img.shields.io/badge/permissions-zero-blue)](#privacy--security)
[![Dependencies](https://img.shields.io/badge/runtime%20deps-zero-informational)](#technical-specifications)

[Downloads](#downloads) · [Screenshots](#screenshots) · [How It Works](#how-it-works) · [Setup Guide](#how-to-enable-bypass-charging) · [Brand Guides](#game-booster-setup-by-brand) · [Controls](#controls) · [Build from Source](#building-from-source) · [FAQ](#faq)

</div>

---

## Overview

Running a mobile hotspot for hours while charging heats up your battery and accelerates degradation. Many modern Android phones include **Bypass Charging** (also called *Pause USB PD charging* or *Charge Separation*) — a hardware feature that routes power directly from the charger to the motherboard, bypassing the battery. However, manufacturers restrict this toggle to **games**.

**Hotspot Guard** declares itself as a game (`android:isGame="true"`, `android:appCategory="game"`) while rendering an ultra-minimal, pure-black (`#000000`) OLED monitor with **zero runtime dependencies, zero permissions, and zero background services**.

> [!IMPORTANT]
> Hotspot Guard triggers and monitors your phone's **built-in** hardware bypass charging feature. It cannot add bypass charging support to devices or chargers that do not support it natively.

---

## Downloads

| Release | Build | Status | Release Page | Direct APK |
| :--- | :--- | :--- | :--- | :--- |
| **HotspotGuard V2.0** | `v2.2` (`versionCode 4`) | **Latest** | [View Release](https://github.com/SathvaraYug21/HotspotGuard/releases/tag/v2.0) | [HotspotGuard-v2.0-debug.apk](https://github.com/SathvaraYug21/HotspotGuard/raw/v2.0/HotspotGuard-v2.0-debug.apk) |
| **HotspotGuard V1.0** | `v1.0` | Legacy | [View Release](https://github.com/SathvaraYug21/HotspotGuard/releases/tag/Semantic_Versioning) | [HotspotBooster.apk](https://github.com/SathvaraYug21/HotspotGuard/releases/download/Semantic_Versioning/HotspotBooster.apk) |

- **CI Build Artifacts (Debug & Unsigned Release):** [GitHub Actions Run #52914132402](https://github.com/SathvaraYug21/HotspotGuard/actions/runs/52914132402)

> [!NOTE]
> **Upgrading from V1.0?** Because the V2.0 APK is signed with a debug key, Android may reject an in-place update due to a signature mismatch. Uninstall **V1.0** first, then install **V2.0**.

---

## Screenshots

| Active Bypass Monitor | Game Booster Overlay (Samsung) | Pure Blackout Mode (`#000000`) |
| :---: | :---: | :---: |
| ![Active Bypass Monitor](/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3afb1a29-a158-432a-929f-7b831fbcce89/screenshots/active-monitor.png) | ![Samsung Game Booster Overlay](/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3afb1a29-a158-432a-929f-7b831fbcce89/screenshots/game-booster-overlay.png) | ![Pure Blackout Mode](/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/3afb1a29-a158-432a-929f-7b831fbcce89/screenshots/blackout-mode.png) |
| Live battery temperature, `Bypass Charging: Active` status, and session timer on pure black OLED UI. | Recognized as a game by Samsung Game Booster (7 FPS low-power mode & Battery saver active). | Single-tap or 45s auto-blackout for OLED burn-in & pocket touch protection. Double-tap to wake. |

---

## Key Features

- **Zero-Bloat Native Design:** Pure Android Framework (`Activity` + XML Views) and Kotlin stdlib only — no Compose, no third-party SDKs, no network access.
- **Hardened Multi-Brand Detection Engine:** Pure-Kotlin `BypassDetector` state machine with JVM unit tests (`BypassDetectorTest`), adaptive µA/mA unit normalization, and 2-second debounce filtering to eliminate false flips.
- **Multi-Table Samsung Probe:** Reads and observes Samsung's `pass_through` flag across `Settings.System`, `Settings.Global`, and `Settings.Secure` with live source-table diagnostics (`sys` / `glb` / `sec`).
- **OLED Burn-In & Pocket Protection:** Automatically drops to pure `#000000` blackout after **45 seconds** of active bypass, shifts visible UI by **1 dp every 60 seconds**, locks lowest refresh rate on window focus, and ignores long-presses during blackout.
- **Audible Status Chimes:** Plays confirmation chimes over `USAGE_MEDIA` so state transitions remain audible even in **Silent** or **Do Not Disturb** mode.
- **Session Tracking & Accessibility:** Displays live active bypass session duration with zero CPU wake-ups during blackout, plus live TalkBack announcements.

---

## How It Works

Hotspot Guard uses a purely event-driven, 3-tier priority pipeline (`BypassProbe` → `BypassDetector`):

```mermaid
flowchart TD
    A["Battery Intent / ContentObserver Event"] --> B{"Tier 1: Samsung pass_through == 1?"}
    B -->|"Yes (plugged & >= 20%)"| E["Active Bypass Candidate"]
    B -->|"No / Other OEM"| C{"Tier 2: OS Charging Pause?"}
    C -->|"NOT_CHARGING / DISCHARGING while plugged"| E
    C -->|"No"| D{"Tier 3: Normalized Trickle Current?"}
    D -->|"1..150 mA while plugged & < 95%"| E
    D -->|"No"| F["Inactive Candidate"]
    E --> G["2s Debounce Filter"]
    F --> G
    G -->|"Confirmed"| H["Update UI + USAGE_MEDIA Chime + 45s Auto-Blackout"]
```

1. **Tier 1 (Samsung):** Checks `pass_through == 1` across `Settings.System`, `Settings.Global`, and `Settings.Secure` while plugged in with battery ≥ 20%.
2. **Tier 2 (OS Status):** Checks explicit Android pause states (`BATTERY_STATUS_NOT_CHARGING` / `BATTERY_STATUS_DISCHARGING`) while plugged in.
3. **Tier 3 (Heuristic):** Evaluates normalized trickle current (`1..150 mA`) while plugged in and below 95% battery, automatically handling both `µA` and `mA` kernel reporting quirks (especially on Samsung devices).

---

## How to Enable Bypass Charging

1. **Install Hotspot Guard** using the [V2.0 direct download link](https://github.com/SathvaraYug21/HotspotGuard/raw/v2.0/HotspotGuard-v2.0-debug.apk) *(allow "Install from unknown sources" if prompted)*.
2. **Plug in a compatible charger.** Most phones require a **USB PD / PPS fast charger** (e.g., 25W+ on Samsung) and a minimum battery level (typically **≥ 20%**).
3. **Turn on your Mobile Hotspot.**
4. **Open Hotspot Guard.** Your phone's Game Booster / Game Mode should detect it automatically. *(If not, see [Troubleshooting](#if-your-device-doesnt-detect-hotspot-guard) below.)*
5. **Open the Game Booster / Game Mode sidebar** while Hotspot Guard is on screen.
6. **Enable Bypass Charging** *(on Samsung, this is labeled **"Pause USB PD charging"**)*.
7. **Confirm active status:** Hotspot Guard switches to **`Bypass Charging: Active`**, plays a chime, and starts the session timer. After **45 seconds**, the screen fades to pure `#000000` blackout.

---

## If Your Device Doesn't Detect Hotspot Guard

Even though the app declares `android:isGame="true"` and `android:appCategory="game"`, some OEM launchers do not auto-add sideloaded apps. Follow this checklist:

1. **Manually add Hotspot Guard** inside your phone's built-in Game Booster app (see [Brand Guides](#game-booster-setup-by-brand) below).
2. **Force-close Hotspot Guard** (swipe it away from Recents).
3. **Launch Hotspot Guard from inside your Game Booster app** the first time so the OEM game profile binds properly.
4. **Verify charger & battery prerequisites:**
   - The charger must be actively plugged in *before* opening the Game Booster toggle.
   - Use a **USB PD / PPS charger and rated cable** — standard USB-A/slow chargers often hide the bypass toggle.
   - Ensure battery level is above your manufacturer's threshold (commonly **20%**).
   - Confirm your device model and OS version natively support bypass charging.
5. **Inspect live diagnostics:** While the UI is visible (not in blackout mode), **long-press anywhere** on the screen to toggle the debug line showing the detected state and Samsung `pass_through` source table (`sys` / `glb` / `sec`) or exception class.

---

## Game Booster Setup by Brand

| Brand (OS) | Built-In App | How to Add Hotspot Guard | Where to Enable Bypass |
| :--- | :--- | :--- | :--- |
| **Samsung** (One UI) | **Gaming Hub** → Game Booster | Gaming Hub → **⋮** / My Games → **Add games** → **Hotspot Guard** | Game Booster panel → **⚙ Settings** → **Pause USB PD charging** |
| **OnePlus** (OxygenOS) | **Games** (*OnePlus Games*) | Games → **⋮** / **Manage games** (`+`) → **Hotspot Guard** | Swipe **Game Sidebar** → **Bypass Charging** |
| **realme** (realme UI) | **Games** (*realme Games*) | Games → **⋮** → **Add games** → **Hotspot Guard** | Swipe **Game Toolbar** → **Bypass Charging** |
| **OPPO** (ColorOS) | **Games** (*OPPO Games*) | Games → **Manage games** (`+`) → **Hotspot Guard** | Swipe **Game Sidebar** → **Bypass Charging** |
| **iQOO / vivo** (Funtouch / OriginOS) | **Ultra Game Mode** | Settings → **Ultra Game Mode** → **`+`** → **Hotspot Guard** | Swipe **Game Sidebar** → **Bypass Charging** |
| **Nothing / CMF** (Nothing OS) | **Game Mode** | Settings → **System / Apps** → **Game Mode** → **Add apps** | **Game Overlay** → **Bypass Charging** *(if supported)* |
| **Motorola** (Moto) | **Moto Games** | Games (or Settings → Moto → Games) → **Add apps** | **Game Toolkit** → **Bypass Charging** *(if supported)* |
| **Xiaomi / POCO / Redmi / Black Shark** (HyperOS / MIUI) | **Game Turbo** (*Security* app) | Security → **Game Turbo** → **`+`** → **Hotspot Guard** | Swipe **Game Turbo Sidebar** → **Bypass Charging** *(supported models)* |

<details>
<summary><b>Other Brands (ASUS, Sony, Infinix/Tecno, Honor/Huawei, Google Pixel)</b></summary>

1. Open your device's built-in **Game Space / Game Mode / Game Hub** app (e.g., *Armoury Crate / Game Genie*, *Game Enhancer*, *XArena*, *AppAssistant*, or *Game Dashboard*).
2. Manually add **Hotspot Guard** to the games list.
3. Launch **Hotspot Guard** and open the in-game overlay panel.
4. Enable **Bypass Charging**, **Charge Separation**, or **Pause USB Charging** if supported by your device firmware.

</details>

---

## Controls

| Gesture / Trigger | Behavior |
| :--- | :--- |
| **Single-tap** *(visible)* | Immediately enters pure `#000000` touch-protection blackout mode. |
| **Double-tap** *(blackout, within 400 ms)* | Wakes the screen back up. |
| **Auto-blackout** | Activates automatically **45 seconds** after `Bypass Charging: Active`. |
| **Long-press** *(visible)* | Toggles the hidden debug diagnostics line (`sys` / `glb` / `sec`). |
| **Long-press** *(blackout)* | Ignored to prevent accidental pocket wakes. |
| **OLED pixel-shift** | Shifts visible UI by **1 dp every 60 seconds** to prevent burn-in. |
| **Audio alerts** | Chimes play on `USAGE_MEDIA` so they stay audible in Silent / DND mode. |

---

## Technical Specifications

| Property | Value |
| :--- | :--- |
| **Application ID** | `com.hotspot.gamebooster` |
| **Current Release / Build** | V2.0 (`versionName "2.2"`, `versionCode 4`) |
| **Android Compatibility** | Android 8.0+ (`minSdk 26`, `compileSdk 36`, `targetSdk 36`) |
| **Language & UI** | Kotlin, Pure Android Framework `Activity` + XML Views |
| **Runtime Dependencies** | None (Kotlin stdlib only) |
| **Test Dependencies** | JUnit 4 (`4.13.2`, JVM unit tests only) |
| **Build Toolchain** | JDK 17 · Gradle `8.11.1` · AGP `8.9.1` |
| **Debug APK Size** | ~850 KB |
| **Game Categorization** | `android:isGame="true"`, `android:appCategory="game"` |

---

## Privacy & Security

- **Zero Permissions:** No `INTERNET`, location, storage, overlay, or accessibility permissions requested in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
- **100% Offline:** No analytics, no crash reporting, no ads, no trackers.
- **No Backup:** `android:allowBackup="false"`.
- **No Root / No Shizuku Required:** Uses only standard Android framework APIs and read-only system properties.

---

## Building from Source

### Prerequisites
- **JDK 17** (e.g., Eclipse Temurin)
- **Android SDK** with **API 36** installed
- **Gradle 8.11.1** (or use the included Gradle configuration)

### Commands

```bash
# Clone the repository
git clone https://github.com/SathvaraYug21/HotspotGuard.git
cd HotspotGuard

# Run JVM unit tests (BypassDetectorTest)
gradle testDebugUnitTest

# Build Debug & Unsigned Release APKs
gradle assembleDebug assembleRelease
```

Output locations:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`

> The CI workflow in [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) automatically runs unit tests and builds both APKs on every push to `main`.

---

## Changelog

### V2.0 (App Build `v2.2`)
- **Hardened `BypassDetector` Engine & Unit Tests:** Extracted the pure-Kotlin state machine (`BypassDetector.kt`) with JVM JUnit 4 tests (`BypassDetectorTest.kt`), fixed the Samsung µA/mA trickle scaling edge case, and removed the broken `BATTERY_PROPERTY_CHARGE_COUNTER` `0 mA` false-positive guard.
- **Multi-Table `pass_through` Probe & Diagnostics:** Checks and observes `Settings.System`, `Settings.Global`, and `Settings.Secure` for Samsung `"pass_through"`, reporting the source table (`sys`/`glb`/`sec`) or exception class name in the hidden long-press debug line.
- **Audible Chimes in Silent / DND:** Switched `BypassSoundPlayer` from `USAGE_NOTIFICATION_EVENT` to `USAGE_MEDIA` and fixed silent commit suppression when returning from full-screen Game Booster settings.
- **45s Auto-Blackout, OLED Pixel-Shift, Session Timer & TalkBack:** Automatically drops to pure `#000000` blackout after 45 seconds of active bypass, shifts visible UI by 1 dp every 60 seconds, tracks local session duration with zero CPU wake-ups during blackout, and updates live TalkBack labels.
- **Lifecycle & Touch Fixes:** Deferred lowest refresh-rate lock until window focus, consumed long-presses during blackout mode to prevent pocket wakes, and removed redundant startup battery IPC reads.

### V1.0 (Legacy)
- Initial release (formerly *HotspotBooster V1.0*) providing Samsung Game Booster bypass triggering with a pitch-black screen. Still available at the [V1.0 Release page](https://github.com/SathvaraYug21/HotspotGuard/releases/tag/Semantic_Versioning).

---

## FAQ

<details>
<summary><b>Why is "Pause USB PD charging" greyed out or missing on Samsung?</b></summary>

Samsung requires all three conditions simultaneously:
1. A **USB PD / PPS fast charger** (25W+ recommended) actively plugged in.
2. Battery level **≥ 20%**.
3. An app recognized as a game in **Gaming Hub / Game Booster** open in the foreground.
</details>

<details>
<summary><b>Does Hotspot Guard drain battery while running?</b></summary>

No — it uses zero background services, zero wake-ups during blackout, pure `#000000` OLED pixels (turned off physically on OLED screens), and requests the lowest supported refresh rate once the window gains focus.
</details>

<details>
<summary><b>Can I install V2.0 directly over V1.0?</b></summary>

If Android shows an "App not installed" / signature conflict error, uninstall **HotspotGuard V1.0** first and then install **V2.0**.
</details>

<details>
<summary><b>Is the APK safe to install?</b></summary>

Yes — the app requests **zero permissions** in its manifest, contains zero third-party runtime dependencies, and is built transparently via [GitHub Actions](.github/workflows/build-apk.yml). You can inspect the entire source code or build it yourself.
</details>
