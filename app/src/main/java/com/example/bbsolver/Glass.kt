package com.example.bbsolver

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableString
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Float): Float = v * resources.displayMetrics.density
fun Context.dpi(v: Int): Int = (v * resources.displayMetrics.density).toInt()

object Gl {
    fun white(a: Int) = Color.argb(a.coerceIn(0, 255), 255, 255, 255)
    fun withAlpha(c: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
    fun scale(c: Int, f: Float, a: Int) = Color.argb(a.coerceIn(0, 255), (Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))
    fun blend(c1: Int, c2: Int, t: Float) = Color.argb(
        (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * t).toInt(), (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt(),
        (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt(), (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt())
}

/** Drawable Liquid Glass: lớp kính bán trong, highlight, viền sáng và phản xạ màu. Không dùng blur-behind trên game. */
class GlassDrawable(private val radius: Float = -1f, private val base: Int = 0, private val tint: Int = 0, private val strength: Float = 1f) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var r = 0f
    override fun onBoundsChange(b: Rect) { rect.set(b); val m = minOf(rect.width(), rect.height()) / 2f; r = if (radius < 0f) m else minOf(radius, m) }
    override fun draw(c: Canvas) {
        if (rect.isEmpty) return
        val fallback = if (base != 0) base else 0xFF182238.toInt()
        if (!Theme.liquidGlass) {
            p.shader = null; p.style = Paint.Style.FILL; p.color = fallback; p.alpha = 255; c.drawRoundRect(rect, r, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0xFF34445D.toInt(); c.drawRoundRect(rect, r, r, p); return
        }
        val glassBase = if (base != 0) base else 0xB91B2940.toInt()
        p.style = Paint.Style.FILL; p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, intArrayOf(Gl.withAlpha(0xFF536987.toInt(), 105), glassBase, Gl.withAlpha(0xFF101A2C.toInt(), 215)), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, r, r, p); p.shader = null
        if (tint != 0) { p.color = Gl.withAlpha(tint, 24); c.drawRoundRect(rect, r, r, p) }
        val inset = maxOf(1f, rect.height() * 0.035f)
        val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, rect.height() * 0.012f)
        p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, intArrayOf(0xBFFFFFFF.toInt(), 0x38FFFFFF, 0x18FFFFFF, 0x78FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(inner, maxOf(0f, r - inset), maxOf(0f, r - inset), p); p.shader = null
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, rect.top, 0f, rect.top + rect.height() * 0.52f, intArrayOf(0x35FFFFFF, 0x12FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect.left + inset, rect.top + inset, rect.right - inset, rect.top + rect.height() * 0.52f, maxOf(0f, r - inset), maxOf(0f, r - inset), p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, rect.height() * 0.025f); p.color = Gl.withAlpha(Theme.accent2, 38)
        c.drawRoundRect(RectF(rect.left + 2, rect.top + 2, rect.right - 2, rect.bottom - 2), maxOf(0f, r - 2), maxOf(0f, r - 2), p)
    }
    override fun setAlpha(a: Int) { p.alpha = a; invalidateSelf() }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf; invalidateSelf() }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
/** Nền gradient tối, tinh giản, không sử dụng hiệu ứng kính. */
class AuroraView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private var bg: Shader? = null
    private var orbShaders: List<Shader> = emptyList()
    private val rad = floatArrayOf(0.85f, 0.7f, 0.9f, 0.6f)
    private val fx = floatArrayOf(1f, 2f, 1f, 3f); private val fy = floatArrayOf(2f, 1f, 3f, 1f); private val ph = floatArrayOf(0f, 1.7f, 3.1f, 4.6f)
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 90_000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedFraction; invalidate() }
    }
    var animated = true
        set(v) { field = v; syncAnim() }

    private fun syncAnim() { if (animated && isAttachedToWindow) { if (!anim.isStarted) anim.start() } else anim.cancel() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); syncAnim() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        bg = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF0B1220.toInt(), 0xFF101A2D.toInt(), 0xFF0A1423.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        val colors = intArrayOf(Theme.accent, Theme.accent2, 0xFF4B6BFF.toInt(), 0xFFFF4FA3.toInt())
        orbShaders = colors.indices.map { RadialGradient(0f, 0f, w * rad[it], Gl.withAlpha(colors[it], 48), Gl.withAlpha(colors[it], 0), Shader.TileMode.CLAMP) }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.shader = bg; c.drawRect(0f, 0f, w, h, p)
        val tau = (2 * Math.PI).toFloat()
        for (i in orbShaders.indices) {
            val cx = w * (0.5f + 0.42f * Math.sin((tau * t * fx[i] + ph[i]).toDouble()).toFloat())
            val cy = h * (0.5f + 0.40f * Math.cos((tau * t * fy[i] + ph[i]).toDouble()).toFloat())
            c.save(); c.translate(cx, cy); p.shader = orbShaders[i]; c.drawCircle(0f, 0f, w * rad[i], p); c.restore()
        }
        p.shader = null
    }
}

fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(OvershootInterpolator(2.2f)).start()
        }
        false
    }
}

fun Context.tv(t: String, sp: Float, color: Int = Color.WHITE, bold: Boolean = false): TextView = TextView(this).apply {
    text = t; textSize = sp; setTextColor(color); includeFontPadding = false
    typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
}

fun Context.glassButton(t: String, primary: Boolean = false, onClick: () -> Unit): TextView = tv(t, 15f, Color.WHITE, true).apply {
    gravity = Gravity.CENTER; setPadding(dpi(20), dpi(14), dpi(20), dpi(14))
    background = if (Theme.liquidGlass) GlassDrawable(dp(18f), base = 0xB91B2940.toInt(), tint = if (primary) Theme.accent else 0) else if (primary) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Theme.accent, Theme.accent2)).apply { cornerRadius = ctx.dp(18f) } else GradientDrawable().apply { setColor(0xFF202C40.toInt()); cornerRadius = dp(18f); setStroke(dpi(1), 0xFF34445D.toInt()) }
    pressable(); setOnClickListener { onClick() }
}

fun LinearLayout.add(v: View, top: Int = 0, w: Int = -1, h: Int = -2): LinearLayout {
    addView(v, LinearLayout.LayoutParams(w, h).apply { topMargin = context.dpi(top) }); return this
}

/** Thanh điều hướng phân đoạn, phong cách phẳng. twoLine = thanh tab hai dòng. */
class Segmented(ctx: Context, private val labels: List<String>, sel: Int, private val twoLine: Boolean = false, private val onSel: (Int) -> Unit) : FrameLayout(ctx) {
    private var idx = sel.coerceIn(0, labels.size - 1)
    private val thumb = View(ctx)
    private val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    private val items = ArrayList<TextView>()
    private val pad = ctx.dpi(4)

    init {
        background = if (Theme.liquidGlass) GlassDrawable(ctx.dp(22f), base = 0xA91A2940.toInt()) else GradientDrawable().apply { setColor(0xFF111B2B.toInt()); cornerRadius = ctx.dp(22f); setStroke(ctx.dpi(1), 0xFF26364D.toInt()) }
        thumb.background = if (Theme.liquidGlass) GlassDrawable(ctx.dp(18f), tint = Theme.accent, base = 0xB92B3D5B.toInt()) else GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Theme.accent, Theme.accent2)).apply { cornerRadius = dp(18f) }
        addView(thumb, FrameLayout.LayoutParams(0, 0).apply { setMargins(pad, pad, pad, pad) })
        labels.forEachIndexed { i, l ->
            val t = TextView(ctx).apply {
                gravity = Gravity.CENTER; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); includeFontPadding = false
                if (twoLine) {
                    val first = l.substringBefore("\n").length
                    val s = SpannableString(l); s.setSpan(RelativeSizeSpan(1.6f), 0, first, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    text = s; textSize = 11f; setPadding(0, ctx.dpi(10), 0, ctx.dpi(10))
                } else { text = l; textSize = 13f; setPadding(ctx.dpi(6), ctx.dpi(13), ctx.dpi(6), ctx.dpi(13)) }
                setOnClickListener { select(i, true) }
            }
            items.add(t); row.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        addView(row, FrameLayout.LayoutParams(-1, -2).apply { setMargins(pad, pad, pad, pad) })
        refreshTexts()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); layoutThumb(false) }

    private fun layoutThumb(anim: Boolean) {
        if (width == 0) return
        val tw = (width - 2 * pad) / labels.size; val th = height - 2 * pad
        val lp = thumb.layoutParams as FrameLayout.LayoutParams
        if (lp.width != tw || lp.height != th) { lp.width = tw; lp.height = th; thumb.layoutParams = lp }
        val tx = (idx * tw).toFloat()
        if (anim) thumb.animate().translationX(tx).setDuration(300).setInterpolator(OvershootInterpolator(0.9f)).start() else thumb.translationX = tx
    }

    private fun refreshTexts() { items.forEachIndexed { i, t -> t.alpha = if (i == idx) 1f else 0.6f } }
    fun select(i: Int, notify: Boolean) { idx = i; refreshTexts(); layoutThumb(true); if (notify) onSel(i) }
}

class GlassToggle(ctx: Context, checked: Boolean, private val onChange: (Boolean) -> Unit) : View(ctx) {
    var on = checked; private set
    private var pos = if (checked) 1f else 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init { setOnClickListener { setOn(!on, true); onChange(on) } }

    private fun setOn(v: Boolean, anim: Boolean) {
        on = v
        if (anim) ValueAnimator.ofFloat(pos, if (v) 1f else 0f).apply { duration = 240; interpolator = OvershootInterpolator(1.3f); addUpdateListener { pos = it.animatedValue as Float; invalidate() }; start() }
        else { pos = if (v) 1f else 0f; invalidate() }
    }

    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(context.dpi(54), context.dpi(32)) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2
        p.style = Paint.Style.FILL; p.color = Gl.blend(Gl.white(40), Gl.withAlpha(Theme.accent, 235), pos.coerceIn(0f, 1f)); c.drawRoundRect(0f, 0f, w, h, r, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Gl.white(110); c.drawRoundRect(1f, 1f, w - 1, h - 1, r, r, p)
        val cx = r + (w - 2 * r) * pos
        p.style = Paint.Style.FILL; p.color = Color.WHITE; c.drawCircle(cx, r, r - 4f, p)
        p.color = Gl.withAlpha(Theme.accent, 70); c.drawCircle(cx, r, r - 9f, p)
    }
}

class GlassSlider(ctx: Context, private val min: Float, private val max: Float, v: Float, private val onChange: (Float) -> Unit) : View(ctx) {
    var value = v.coerceIn(min, max); private set
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(MeasureSpec.getSize(w), context.dpi(40)) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val pad = context.dp(14f); val th = context.dp(6f); val cy = h / 2
        val f = if (max > min) (value - min) / (max - min) else 0f
        val x1 = pad + (w - 2 * pad) * f
        p.style = Paint.Style.FILL; p.shader = null; p.color = Gl.white(40); c.drawRoundRect(pad, cy - th / 2, w - pad, cy + th / 2, th, th, p)
        p.shader = LinearGradient(pad, 0f, maxOf(x1, pad + 1f), 0f, Theme.accent, Theme.accent2, Shader.TileMode.CLAMP)
        c.drawRoundRect(pad, cy - th / 2, maxOf(x1, pad + th), cy + th / 2, th, th, p); p.shader = null
        p.color = Gl.withAlpha(Theme.accent2, 70); c.drawCircle(x1, cy, context.dp(17f), p)
        p.color = Color.WHITE; c.drawCircle(x1, cy, context.dp(11f), p)
        p.color = Gl.withAlpha(Theme.accent, 255); c.drawCircle(x1, cy, context.dp(4.5f), p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { parent.requestDisallowInterceptTouchEvent(true); upd(e.x) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    private fun upd(x: Float) {
        val pad = context.dp(14f)
        val f = ((x - pad) / (width - 2 * pad)).coerceIn(0f, 1f)
        value = min + (max - min) * f; invalidate(); onChange(value)
    }
}

/** Nút nguồn lớn, màu đặc; khi đang chạy có vòng báo trạng thái. */
class PowerButton(ctx: Context) : View(ctx) {
    var running = false
        set(v) { field = v; syncPulse(); invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pulse = ValueAnimator.ofFloat(0f, 1f).apply { duration = 2200; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); addUpdateListener { invalidate() } }

    private fun syncPulse() { if (running && isAttachedToWindow) { if (!pulse.isStarted) pulse.start() } else pulse.cancel() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); syncPulse() }
    override fun onDetachedFromWindow() { pulse.cancel(); super.onDetachedFromWindow() }
    override fun onMeasure(w: Int, h: Int) { val s = context.dpi(170); setMeasuredDimension(s, s) }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val rr = context.dp(60f)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, rr * 1.9f, Gl.withAlpha(Theme.accent, if (running) 120 else 38), Gl.withAlpha(Theme.accent, 0), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, rr * 1.9f, p); p.shader = null
        if (running) for (k in 0..1) {
            val ph = (pulse.animatedFraction + k * 0.5f) % 1f
            p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(2.5f); p.color = Gl.withAlpha(Theme.accent2, (130 * (1 - ph)).toInt())
            c.drawCircle(cx, cy, rr * (1f + 0.55f * ph), p)
        }
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, if (running) intArrayOf(Theme.accent, Theme.accent2) else intArrayOf(0xFF27354D.toInt(), 0xFF1B2940.toInt())).apply { cornerRadius = rr }
        g.setBounds((cx - rr).toInt(), (cy - rr).toInt(), (cx + rr).toInt(), (cy + rr).toInt()); g.draw(c)
        val ri = rr * 0.38f
        p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(4.5f); p.strokeCap = Paint.Cap.ROUND; p.color = Color.WHITE
        c.drawArc(RectF(cx - ri, cy - ri + ri * 0.08f, cx + ri, cy + ri + ri * 0.08f), 305f, 290f, false, p)
        c.drawLine(cx, cy - ri * 1.05f, cx, cy - ri * 0.1f, p)
        p.strokeCap = Paint.Cap.BUTT
    }
}
