package com.example.xpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.*
import android.util.DisplayMetrics
import android.view.*
import android.view.accessibility.AccessibilityEvent
import kotlin.math.hypot

class D(val n: String, val x: Float, val y: Float, val c: Int, val s: Int, val stick: Boolean, val tx: Float, val ty: Float)
typealias Live = HashMap<Int, Pair<GestureDescription.StrokeDescription, FloatArray>>

class PadService : AccessibilityService() {
    companion object {
        var inst: PadService? = null
        private var i = 0
        private val G = 0xFF555555.toInt()
        private fun d(n: String, x: Float, y: Float, c: Int = G, s: Int = 52, st: Boolean = false) =
            D(n, x, y, c, s, st, .2f + .035f * i, .35f + .1f * (i % 2)).also { i++ }
        val defs = listOf(
            d("LS", .10f, .66f, G, 110, true), d("RS", .72f, .80f, G, 110, true),
            d("A", .88f, .74f, 0xFF107C10.toInt()), d("B", .95f, .62f, 0xFFE81123.toInt()),
            d("X", .81f, .62f, 0xFF0078D7.toInt()), d("Y", .88f, .50f, 0xFFFFB900.toInt()),
            d("LB", .07f, .12f), d("LT", .07f, .27f), d("RB", .93f, .12f), d("RT", .93f, .27f),
            d("▲", .27f, .66f), d("▼", .27f, .90f), d("◀", .20f, .78f), d("▶", .34f, .78f),
            d("BACK", .43f, .90f), d("START", .57f, .90f)
        )
    }

    lateinit var wm: WindowManager
    lateinit var sp: SharedPreferences
    val dm = DisplayMetrics()
    val views = ArrayList<View>()
    val inj = Inj()
    var mode = 0

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        inst = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        sp = getSharedPreferences("p", 0)
    }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onUnbind(i: Intent?): Boolean { clear(); inst = null; return super.onUnbind(i) }

    fun clear() {
        for (v in views) try { wm.removeView(v) } catch (_: Exception) {}
        views.clear(); inj.want.clear()
    }

    // 0 = hidden, 1 = play, 2 = edit layout and targets
    fun setMode(m: Int) {
        clear(); mode = m
        if (m == 0) return
        wm.defaultDisplay.getRealMetrics(dm)
        for (d in defs) { V(d, false); if (m == 2) V(d, true) }
    }

    // One small overlay window per control (or per target ring in edit mode).
    inner class V(val d: D, val mk: Boolean) : View(this@PadService) {
        val key = d.n + if (mk) ".t" else ""
        val sz = if (mk) dp(34) else dp(d.s)
        val idx = defs.indexOf(d)
        val lp = WindowManager.LayoutParams(
            sz, sz, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var down = false; var ux = 0f; var uy = 0f; var ox = 0f; var oy = 0f

        init {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = (sp.getFloat(key + "x", if (mk) d.tx else d.x) * dm.widthPixels - sz / 2).toInt()
            lp.y = (sp.getFloat(key + "y", if (mk) d.ty else d.y) * dm.heightPixels - sz / 2).toInt()
            wm.addView(this, lp); views.add(this)
        }

        override fun onDraw(c: Canvas) {
            val r = width / 2f
            p.style = if (mk) Paint.Style.STROKE else Paint.Style.FILL
            p.strokeWidth = 5f
            p.color = if (mk) 0xFFFF9800.toInt() else d.c
            p.alpha = if (down || mk) 255 else 170
            c.drawCircle(r, r, r - 3, p)
            if (d.stick && !mk) {
                p.color = Color.WHITE; p.alpha = 110
                c.drawCircle(r + ux * r * .5f, r + uy * r * .5f, r * .45f, p)
            }
            p.style = Paint.Style.FILL
            p.color = if (mk) 0xFFFF9800.toInt() else Color.WHITE
            p.alpha = 255; p.textAlign = Paint.Align.CENTER
            p.textSize = r * if (d.stick && !mk) .35f else .6f
            c.drawText(d.n, r, r - (p.ascent() + p.descent()) / 2, p)
        }

        fun move(e: MotionEvent) {
            val r = sz / 2f
            if (d.stick) {
                val dx = e.rawX - (lp.x + r); val dy = e.rawY - (lp.y + r)
                val l = hypot(dx, dy); val k = if (l > r) r / l else 1f
                ux = dx * k / r; uy = dy * k / r
            }
            val tx = sp.getFloat(d.n + ".tx", d.tx) * dm.widthPixels
            val ty = sp.getFloat(d.n + ".ty", d.ty) * dm.heightPixels
            inj.set(idx, tx + ux * dp(70), ty + uy * dp(70))
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ox = e.rawX - lp.x; oy = e.rawY - lp.y
                    if (mode == 1) { down = true; move(e) }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (mode == 2) { lp.x = (e.rawX - ox).toInt(); lp.y = (e.rawY - oy).toInt(); wm.updateViewLayout(this, lp) }
                    else if (d.stick) move(e)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (mode == 2) {
                        sp.edit().putFloat(key + "x", (lp.x + sz / 2f) / dm.widthPixels)
                            .putFloat(key + "y", (lp.y + sz / 2f) / dm.heightPixels).apply()
                    } else { down = false; ux = 0f; uy = 0f; inj.release(idx) }
                }
            }
            invalidate(); return true
        }
    }

    // Turns held controls into one continuous multi-finger gesture, re-dispatched in short segments.
    inner class Inj {
        val want = HashMap<Int, FloatArray>()
        var live = Live()
        var busy = false

        fun set(id: Int, x: Float, y: Float) { want[id] = floatArrayOf(x, y); pump() }
        fun release(id: Int) { want.remove(id); pump() }

        fun pump() {
            if (busy || (want.isEmpty() && live.isEmpty())) return
            val b = GestureDescription.Builder()
            val nxt = Live()
            for (id in (want.keys + live.keys).toSet()) {
                val w = want[id]; val l = live[id]
                val path = Path()
                if (l != null) path.moveTo(l.second[0], l.second[1]) else path.moveTo(w!![0], w[1])
                if (l != null && w != null) path.lineTo(w[0], w[1])
                val s = if (l == null) GestureDescription.StrokeDescription(path, 0, 40, true)
                else l.first.continueStroke(path, 0, 40
