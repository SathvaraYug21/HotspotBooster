package com.hotspot.gamebooster

import android.content.Context
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen on so hotspot stays active and Game Booster stays engaged
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Set content view to a simple black layout with a small status text
        setContentView(R.layout.activity_main)

        // Acquire a partial wake lock just in case
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "HotspotBooster::WakeLock")
        wakeLock?.acquire()

        val statusText = findViewById<TextView>(R.id.statusText)
        val rootLayout = findViewById<View>(R.id.rootLayout)

        // Tap screen to toggle text visibility (so you can verify it's running without burning pixels)
        var hidden = false
        rootLayout.setOnClickListener {
            hidden = !hidden
            statusText.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
    }
}
