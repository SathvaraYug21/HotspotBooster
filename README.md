# Hotspot Guard (Updated for v2.0)

Ultra-lightweight, pure-black (`#000000`) OLED monitor categorized as a game (`android:isGame="true"`, `android:appCategory="game"`) so your phone's built-in Game Booster can enable **Bypass Charging** (Pause USB PD charging) during long mobile hotspot sessions.

> **Version note:** The **V2.0** release packages the **v2.2** app build (`versionCode 4`, `versionName "2.2"`). **V1.0** (renamed to **HotspotGuard V1.0**) remains available in the Releases section.

## Downloads

| Version | Release Page | Direct APK Download |
| :--- | :--- | :--- |
| **HotspotGuard V2.0** *(Latest — build v2.2)* | [V2.0 Release](https://github.com/SathvaraYug21/HotspotBooster/releases/tag/v2.0) | [HotspotGuard-v2.0-debug.apk](https://github.com/SathvaraYug21/HotspotBooster/raw/v2.0/HotspotGuard-v2.0-debug.apk) |
| **HotspotGuard V1.0** *(Legacy)* | [V1.0 Release](https://github.com/SathvaraYug21/HotspotBooster/releases/tag/Semantic_Versioning) | [HotspotBooster.apk](https://github.com/SathvaraYug21/HotspotBooster/releases/download/Semantic_Versioning/HotspotBooster.apk) |

> You can also download the V2.0 debug and unsigned release APKs from the [GitHub Actions build artifacts](https://github.com/SathvaraYug21/HotspotBooster/actions/runs/52914132402).
>
> **Upgrading from V1.0?** Because the V2.0 APK is signed with a debug key, Android may ask you to uninstall V1.0 before installing V2.0.

## What's New in v2.0 (Build v2.2)

- **Hardened `BypassDetector` Engine & Unit Tests:** Extracted the pure-Kotlin state machine (`BypassDetector.kt`) with JVM JUnit 4 tests (`BypassDetectorTest.kt`), fixed the Samsung µA/mA trickle scaling edge case, and removed the broken `BATTERY_PROPERTY_CHARGE_COUNTER` `0 mA` false-positive guard.
- **Multi-Table `pass_through` Probe & Diagnostics:** Checks and observes `Settings.System`, `Settings.Global`, and `Settings.Secure` for Samsung `"pass_through"`, reporting the source table (`sys`/`glb`/`sec`) or exception class name in the hidden long-press debug line.
- **Audible Chimes in Silent / DND:** Switched `BypassSoundPlayer` from `USAGE_NOTIFICATION_EVENT` to `USAGE_MEDIA` and fixed silent commit suppression when returning from full-screen Game Booster settings.
- **45s Auto-Blackout, OLED Pixel-Shift, Session Timer & TalkBack:** Automatically drops to pure `#000000` blackout after 45 seconds of active bypass, shifts visible UI by 1 dp every 60 seconds to prevent burn-in, tracks local session duration with zero CPU wake-ups during blackout, and updates live TalkBack accessibility labels.
- **Lifecycle & Touch Fixes:** Deferred lowest refresh-rate lock until window focus, consumed long-presses during blackout mode so pocket presses cannot wake the screen, and removed redundant startup battery IPC reads.

## How to Enable Bypass Charging

1. **Install Hotspot Guard** using the V2.0 link above (allow "Install from unknown sources" if prompted).
2. **Plug in your charger.** Most phones require a compatible **USB PD / PPS fast charger** (often 25W+ on Samsung) and a minimum battery level (commonly **20% or higher**).
3. **Turn on your Mobile Hotspot.**
4. **Open Hotspot Guard** (it should trigger your phone's Game Booster / Game Mode automatically).
   - If your phone does **not** detect it automatically, follow the manual setup steps below.
5. **Open the Game Booster / Game Mode sidebar or overlay** while Hotspot Guard is on screen.
6. **Turn on Bypass Charging** (on Samsung, this setting is called **"Pause USB PD charging"**).
7. **Verify the status:** Hotspot Guard should switch to **`Bypass Charging: Active`**, play a confirmation chime, and start the session timer. After **45 seconds**, the screen automatically fades to pure black (`#000000`) to save power and protect your OLED display.

## If Your Device Doesn't Detect Hotspot Guard Automatically

Even though Hotspot Guard declares itself as a game (`android:isGame="true"` and `android:appCategory="game"`), some phones do not auto-add sideloaded apps to their Game Booster. If the Game Booster sidebar does not appear:

1. **Manually add Hotspot Guard to your phone's Game Booster app** (see the brand-by-brand list below).
2. **Close Hotspot Guard completely** (swipe it away from Recents).
3. **Launch Hotspot Guard directly from inside your Game Booster / Games app** the first time so the phone applies the game profile.
4. **Check hardware & charger requirements:**
   - Make sure the phone is actively plugged in while Hotspot Guard is open.
   - Try a **USB PD / PPS charger and rated cable** (standard slow/USB-A chargers often hide the Pause USB PD / Bypass Charging option).
   - Ensure your battery is above your manufacturer's minimum threshold (typically **20%**).
   - Confirm your phone model and OS version support bypass charging natively — Hotspot Guard triggers and monitors your phone's built-in bypass feature; it cannot add bypass hardware to unsupported devices.
5. **Optional diagnostics:** While the screen is visible (not in blackout mode), **long-press** anywhere on the screen to toggle the debug diagnostics line showing the detected state and Samsung `pass_through` table (`sys`/`glb`/`sec`).

## Game Booster Instructions by Phone Brand

Use your phone brand's own built-in Game Booster / Game Mode app:

### Samsung (One UI)
- **App:** **Gaming Hub** (formerly Game Launcher) → **Game Booster**
- **How to add:** Open **Gaming Hub** → tap **⋮** (menu) or **My Games** → **Add games** → select **Hotspot Guard** → **Add**.
- **How to enable bypass:** Plug in a **PD/PPS charger (25W+ recommended)** with battery **≥ 20%** → open **Hotspot Guard** → open the **Game Booster** panel → tap **Settings (⚙)** → turn on **Pause USB PD charging**.

### OnePlus (OxygenOS)
- **App:** **Games** (`OnePlus Games`)
- **How to add:** Open **Games** → tap **⋮** / **Manage games** (or **+**) → enable **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → swipe open the **Game Sidebar** from the top-left/edge → enable **Bypass Charging**.

### realme (realme UI)
- **App:** **Games** (`realme Games`)
- **How to add:** Open **Games** → tap **⋮** → **Add games** → select **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → swipe open the **Game Toolbar** → enable **Bypass Charging**.

### OPPO (ColorOS)
- **App:** **Games** (`OPPO Games`)
- **How to add:** Open **Games** → tap **Manage games** / **+** → select **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → swipe open the **Game Sidebar** → enable **Bypass Charging**.

### iQOO / vivo (Funtouch OS / OriginOS)
- **App:** **Ultra Game Mode** (in Settings or the Game Center)
- **How to add:** Go to **Settings** → **Ultra Game Mode** → **+** (Add games) → select **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → swipe open the **Game Sidebar** → enable **Bypass Charging**.

### Nothing / CMF (Nothing OS)
- **App:** **Game Mode**
- **How to add:** Go to **Settings** → **System** (or **Apps**) → **Game Mode** → **Add apps** → select **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → open the **Game Overlay** → enable **Bypass Charging** (if supported by your model/OS).

### Motorola (Moto)
- **App:** **Moto Games** / **Games** (Game Mode)
- **How to add:** Open **Games** (or **Settings** → **Moto** → **Games**) → **Add apps** → select **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → open the **Game Toolkit** → enable **Bypass Charging** (if supported).

### Xiaomi / POCO / Redmi / Black Shark (HyperOS / MIUI)
- **App:** **Game Turbo** (inside the **Security** app)
- **How to add:** Open **Security** → **Game Turbo** → tap **+** → toggle on **Hotspot Guard**.
- **How to enable bypass:** Open **Hotspot Guard** → swipe open the **Game Turbo sidebar** → enable **Bypass Charging** (only available on supported models).

### Other Brands
If your brand is not listed above (for example, **ASUS** Armoury Crate / Game Genie, **Sony** Game Enhancer, **Infinix / Tecno** XArena, **Honor / Huawei** AppAssistant / Game Space, **Google Pixel** Game Dashboard, etc.):
1. Open your phone's built-in **Game Mode / Game Space / Game Hub** app.
2. Add **Hotspot Guard** manually to its games list.
3. Launch **Hotspot Guard** and open the in-game overlay panel.
4. Enable **Bypass Charging** / **Charge Separation** / **Pause USB Charging** if your device provides it.

## Controls

- **Single-tap (when visible):** Immediately hide the screen into pure `#000000` touch-protection blackout mode.
- **Double-tap (when in blackout):** Wake the screen back up (within 400 ms).
- **Auto-blackout:** Automatically enters pure `#000000` mode after **45 seconds** of active bypass charging.
- **Long-press (when visible):** Toggle the hidden debug diagnostics line (ignored while in blackout to prevent pocket wakes).
- **OLED burn-in protection:** Shifts visible UI by **1 dp every 60 seconds**.
- **Audio alerts:** Confirmation chimes use `USAGE_MEDIA` so they remain audible even in Silent / Do Not Disturb mode.

