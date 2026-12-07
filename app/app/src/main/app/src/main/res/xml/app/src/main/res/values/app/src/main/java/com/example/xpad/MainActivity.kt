package com.example.xpad

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
        fun btn(t: String, f: () -> Unit) {
            l.addView(Button(this).apply { text = t; setOnClickListener { f() } })
        }
        fun mode(m: Int) {
            val s = PadService.inst
            if (s == null) Toast.makeText(this, "Enable XPad Gamepad in Accessibility first", Toast.LENGTH_LONG).show()
            else s.setMode(m)
        }
        l.addView(TextView(this).apply {
            textSize = 16f
            text = "1. Enable \"XPad Gamepad\" in Accessibility.\n" +
                "2. Tap Edit layout: drag the gamepad buttons where you like, and drag each orange ring onto the game's matching on-screen control. Keep buttons off the rings.\n" +
                "3. Tap Play, then open your game (landscape).\n"
        })
        btn("Enable accessibility") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        btn("Edit layout") { mode(2) }
        btn("Play") { mode(1) }
        btn("Hide gamepad") { mode(0) }
        setContentView(ScrollView(this).apply { addView(l) })
    }
}
