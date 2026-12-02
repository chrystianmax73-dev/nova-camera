package com.novacamera.s24.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.novacamera.s24.ZoomPresets
import com.novacamera.s24.core.CameraMath
import kotlin.math.abs

/**
 * Barra de zoom compacta: paradas reais (só as alcançáveis), a ativa mostra o valor exato.
 * Toque numa parada = transição suave; arrastar ao longo da barra = zoom contínuo.
 */
class ZoomBar(context: Context) : View(context) {
    interface Listener {
        fun onStop(value: Float)
        fun onDrag(value: Float)
        fun onDragEnd()
    }

    var listener: Listener? = null
    var stops: List<Float> = listOf(1f)
        set(value) { field = value; requestLayout(); invalidate() }
    /** Fileira expandida (toque longo) inclui 20× e 30×; recolhe sozinha depois de [COLLAPSE_MS]. */
    private var expanded = false
    private val shown get() = if (expanded) stops else ZoomPresets.collapsed(stops)
    private var swallowUp = false
    private val longPress = Runnable { swallowUp = true; setExpanded(true) }
    private val collapse = Runnable { setExpanded(false) }
    private fun setExpanded(value: Boolean) {
        removeCallbacks(collapse)
        if (value) postDelayed(collapse, COLLAPSE_MS)
        if (expanded == value || stops.size == ZoomPresets.collapsed(stops).size) return
        expanded = value
        if (value) Haptics.tick(this)
        requestLayout(); invalidate()
    }
    var zoom = 1f
        set(value) { field = value; invalidate() }
    var orientation = 0
        set(value) { field = value; invalidate() }

    private val item = dp(34f)
    private val gap = dp(4f)
    private val pad = dp(4f)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4D262628 }
    private val activeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99505054.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { fontFeatureSettings = "tnum"; textAlign = Paint.Align.CENTER; typeface = Nova.MEDIUM }
    private val rect = RectF()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var dragging = false
    private var lastStopIndex = -1

    init {
        contentDescription = "Zoom"
        isClickable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val n = shown.size
        val w = (pad * 2 + n * item + (n - 1) * gap).toInt()
        setMeasuredDimension(w, (item + pad * 2).toInt())
    }

    private fun centerX(i: Int) = pad + item / 2 + i * (item + gap)

    /** Parada "dona" do zoom atual: a maior parada ≤ zoom (com tolerância). */
    private fun activeIndex(): Int {
        var idx = 0
        shown.forEachIndexed { i, s -> if (zoom >= s * 0.97f) idx = i }
        return idx
    }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, height / 2f, height / 2f, bg)
        val active = activeIndex()
        val cy = height / 2f
        shown.forEachIndexed { i, s ->
            val cx = centerX(i)
            val isActive = i == active
            if (isActive) canvas.drawCircle(cx, cy, item / 2f, activeBg)
            val label = if (isActive) ZoomPresets.label(zoom) else ZoomPresets.label(s).removeSuffix("×")
            text.color = if (isActive) Nova.ACCENT_SOFT else Nova.TEXT
            text.textSize = dp(if (isActive) 12f else 11.5f)
            if (isActive && label.length > 4) text.textSize = dp(10.5f)
            canvas.save()
            canvas.rotate(CameraMath.iconRotationFor(orientation), cx, cy)
            canvas.drawText(label, cx, cy - (text.descent() + text.ascent()) / 2f, text)
            canvas.restore()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || stops.isEmpty()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; dragging = false
                lastStopIndex = activeIndex()
                parent?.requestDisallowInterceptTouchEvent(true)
                swallowUp = false
                removeCallbacks(longPress)
                if (!expanded && stops.size > shown.size) postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && abs(event.x - downX) > slop && shown.size > 1) { dragging = true; removeCallbacks(longPress) }
                if (dragging) {
                    val list = shown
                    val f = ((event.x - centerX(0)) / (centerX(list.size - 1) - centerX(0))).coerceIn(0f, 1f)
                    val z = CameraMath.zoomForFraction(list, f)
                    if (expanded) setExpanded(true)
                    zoom = z
                    val idx = activeIndex()
                    if (idx != lastStopIndex) lastStopIndex = idx // o tique da parada vem do zoom real (MainActivity.onZoom)
                    listener?.onDrag(z)
                }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                if (dragging) listener?.onDragEnd()
                else if (!swallowUp) {
                    val list = shown
                    val i = ((event.x - pad) / (item + gap)).toInt().coerceIn(0, list.size - 1)
                    // Toque no último número com zoom já acima de 10×: abre a fileira até 30×.
                    if (!expanded && i == list.size - 1 && zoom > ZoomPresets.MAIN_MAX + 0.5f && stops.size > list.size) { setExpanded(true); return true }
                    Haptics.tick(this)
                    performClick()
                    listener?.onStop(list[i])
                    if (expanded) setExpanded(true)
                }
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(longPress); if (dragging) listener?.onDragEnd(); dragging = false }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private companion object { const val COLLAPSE_MS = 3000L }
}
