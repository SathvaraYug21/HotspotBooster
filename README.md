<p align="center">
  <img src="assets/logo.svg" alt="Hotspot Booster App Logo" width="220" />
</p>

<h1 align="center">Hotspot Booster</h1>

<p align="center">
  A lightweight, pitch-black Android app categorized as a <strong>game</strong> (<code>android:appCategory="game"</code>) to trigger <strong>Samsung Game Booster</strong> and <strong>Bypass Charging (Pause USB Power Delivery)</strong> for long mobile hotspot sessions without draining or overheating your battery.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Tested%20on-Samsung%20Galaxy%20A37%205G-1428A0?style=for-the-badge&logo=samsung&logoColor=white" alt="Tested on Samsung Galaxy A37 5G" />
  <img src="https://img.shields.io/badge/Android-5.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=black" alt="Android 5.0+" />
  <img src="https://img.shields.io/badge/License-MIT-black?style=for-the-badge" alt="MIT License" />
</p>

<p align="center">
  <a href="https://github.com/SathvaraYug21/HotspotBooster/releases/latest/download/HosportBooster.apk">
    <img src="https://img.shields.io/badge/Download%20APK-v1.0.0-00B853?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v1.0.0" />
  </a>
</p>

---

## Why This Exists

When using a Samsung phone as a Wi-Fi hotspot for hours, keeping it plugged in continuously heats up and degrades the battery. Samsung's **Pause USB Power Delivery** (bypass charging) powers the phone directly from the charger instead of the battery — but it only activates inside apps recognized by **Game Booster**.

**Hotspot Booster** solves this by registering as a minimal game with:
- A **pitch-black AMOLED screen** (pixels off, near-zero power draw & burn-in safe)
- **Almost 0% CPU/GPU usage** (no animations, no moving elements, 0 FPS)
- **Screen-on WakeLock** so your phone and hotspot stay active reliably
- **One-tap text toggle** to hide/show the status text

---

## Screenshots

| In-App Screen | Game Booster Active | Touch Protection (Level 0) |
| :---: | :---: | :---: |
| ![In-app black screen](screenshots/screenshot-2.png) | ![Samsung Game Booster overlay](screenshots/screenshot-3.png) | ![Touch Protection screen](screenshots/screenshot-1.png) |

---

## Requirements

- Samsung Galaxy device with **Game Booster / Gaming Hub** and **Bypass Charging (Pause USB Power Delivery)** support
- A **25W+ USB-PD PPS charger** (battery level must be **20% or higher**)
- Android 5.0 (API 21) or newer

---

## How to Use

1. Install the app on your Samsung phone.
2. Open **Samsung Gaming Hub** (or Game Launcher) → tap **More** → **Add apps** → select **Hotspot Booster**.
3. Turn on your **Mobile Hotspot** and plug in your **USB-PD PPS charger**.
4. Launch **Hotspot Booster** from Gaming Hub.
5. Swipe open the **Game Booster** panel → enable **Pause USB Power Delivery** (Bypass Charging) and optionally set mode to **Battery saver**.
6. Tap the screen to hide the status text, or enable **Touch protection** in Game Booster for lowest brightness.

---

## Build From Source

1. Open the project folder in **Android Studio**.
2. Go to **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. Install the generated `.apk` on your phone.

---

## Author

### 𝗬𝗨𝗚 𝗦𝗔𝗧𝗛𝗩𝗔𝗥𝗔

[![Author - YUG SATHVARA](https://img.shields.io/badge/Author-YUG%20SATHVARA-000000?style=for-the-badge&logo=github&logoColor=3DDC84)](https://github.com/SathvaraYug21)

---

## License

This project is licensed under the [MIT License](LICENSE).
