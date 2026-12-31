package com.hotspot.gamebooster

import android.os.Build
import java.util.Locale

object BrandGuideProvider {

    fun getInstruction(appName: String): String {
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val id = "$brand $manufacturer"

        return when {
            id.contains("samsung") ->
                "Add $appName in Gaming Hub (Game Booster).\n" +
                    "Enable \"Pause USB PD charging\" while plugged in."

            id.contains("oneplus") ->
                "Add $appName in the OnePlus Games app.\n" +
                    "Open the game sidebar and enable Bypass Charging."

            id.contains("realme") ->
                "Add $appName in the realme Games app.\n" +
                    "Open the game toolbar and enable Bypass Charging."

            id.contains("oppo") ->
                "Add $appName in the OPPO Games app.\n" +
                    "Open the game sidebar and enable Bypass Charging."

            id.contains("iqoo") || id.contains("vivo") ->
                "Add $appName in Ultra Game Mode.\n" +
                    "Open the game sidebar and enable Bypass Charging."

            id.contains("nothing") || id.contains("cmf") ->
                "Add $appName in Game Mode settings.\n" +
                    "Open the game overlay and enable Bypass Charging."

            id.contains("motorola") || id.contains("moto") ->
                "Add $appName in Moto Games (Game Mode).\n" +
                    "Open the game toolkit and enable Bypass Charging."

            id.contains("poco") || id.contains("redmi") ||
                id.contains("xiaomi") || id.contains("blackshark") ->
                "Add $appName in Game Turbo (Security app).\n" +
                    "Open the Game Turbo sidebar and enable Bypass Charging."

            else ->
                "Add $appName to your phone's Game Mode app.\n" +
                    "Open its in-game panel and enable Bypass Charging."
        }
    }
}
