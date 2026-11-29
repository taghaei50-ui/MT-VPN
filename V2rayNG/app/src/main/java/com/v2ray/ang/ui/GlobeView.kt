package com.v2ray.ang.ui // ← پکیج پروژه‌ی خودت رو بذار

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import com.v2ray.ang.R
import kotlin.math.*

/**
 * کره‌ی زمین سه‌بعدی (Orthographic) با Canvas خالص، بدون کتابخانه و بدون اینترنت.
 * - startSpinning(): موقع کانکت/پینگ می‌چرخه
 * - setLocation(lat, lon): می‌چرخه سمت لوکیشن و علامت می‌زنه
 * - reset(): پاک کردن علامت و توقف
 *
 * نیاز: یک تصویر equirectangular زمین در res/drawable-nodpi/earth_map.jpg (حدود 1024x512)
 */
class GlobeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val res = 220 // رزولوشن رندر داخلی؛ بیشتر = قشنگ‌تر ولی سنگین‌تر

    private val texW: Int
    private val texH: Int
    private val tex: IntArray

    init {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val bmp = BitmapFactory.decodeResource(resources, R.drawable.earth_map, opts)
        texW = bmp.width; texH = bmp.height
        tex = IntArray(texW * texH)
        bmp.getPixels(tex, 0, texW, 0, 0, texW, texH)
        bmp.recycle()
    }

    private val frame = Bitmap.createBitmap(res, res, Bitmap.Config.ARGB_8888)
    private val out = IntArray(res * res)
    private val baseLat = FloatArray(res * res)
    private val baseLon = FloatArray(res * res)
    private val shade = FloatArray(res * res)
    private var builtTilt = Float.NaN

    private var tilt = 0.35f       // عرض جغرافیایی مرکز دید (رادیان)
    private var rotation = 0f      // طول جغرافیایی مرکز دید (رادیان)
    private var spinning = false
    private var targetLat: Float? = null
    private var targetLon: Float? = null
    private var lastTime = 0L

    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF3B5C") }
    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.parseColor("#FF3B5C")
    }
    private val dst = RectF()

    // ---------- API ----------
    fun startSpinning() {
        spinning = true; targetLat = null; targetLon = null
        invalidate()
    }

    fun stopSpinning() { spinning = false; invalidate() }

    fun setLocation(lat: Double, lon: Double) {
        spinning = false
        targetLat = Math.toRadians(lat).toFloat()
        targetLon = Math.toRadians(lon).toFloat()
        invalidate()
    }

    fun reset() { spinning = false; targetLat = null; targetLon = null; invalidate() }

    // ---------- رندر ----------
    private fun buildTable(t: Float) {
        val ct = cos(t); val st = sin(t)
        for (j in 0 until res) for (i in 0 until res) {
            val idx = j * res + i
            val x = (2f * i + 1f) / res - 1f
            val y = 1f - (2f * j + 1f) / res
            val r2 = x * x + y * y
            if (r2 > 1f) { baseLat[idx] = Float.NaN; continue }
            val z = sqrt(1f - r2)
            val y2 = y * ct + z * st
            val z2 = -y * st + z * ct
            baseLat[idx] = asin(y2.coerceIn(-1f, 1f))
            baseLon[idx] = atan2(x, z2)
            shade[idx] = 0.35f + 0.65f * z
        }
        builtTilt = t
    }

    private fun renderSphere() {
        if (abs(tilt - builtTilt) > 0.002f || builtTilt.isNaN()) buildTable(tilt)
        val twoPi = (2 * PI).toFloat()
        for (idx in out.indices) {
            val lat = baseLat[idx]
            if (lat.isNaN()) { out[idx] = 0; continue }
            var u = (baseLon[idx] + rotation + PI.toFloat()) / twoPi
            u -= floor(u)
            val v = (PI.toFloat() / 2f - lat) / PI.toFloat()
            val px = (u * (texW - 1)).toInt()
            val py = (v * (texH - 1)).toInt().coerceIn(0, texH - 1)
            val c = tex[py * texW + px]
            val s = shade[idx]
            val r = (((c shr 16) and 0xFF) * s).toInt()
            val g = (((c shr 8) and 0xFF) * s).toInt()
            val b = ((c and 0xFF) * s).toInt()
            out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        frame.setPixels(out, 0, res, 0, 0, res, res)
    }

    private fun angleDiff(a: Float, b: Float): Float {
        var d = (a - b) % (2 * PI).toFloat()
        if (d > PI) d -= (2 * PI).toFloat()
        if (d < -PI) d += (2 * PI).toFloat()
        return d
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastTime == 0L) 0.016f else ((now - lastTime) / 1000f).coerceAtMost(0.05f)
        lastTime = now

        var animating = false
        val tLat = targetLat; val tLon = targetLon
        if (spinning) {
            rotation += 2.2f * dt // سرعت چرخش
            animating = true
        } else if (tLat != null && tLon != null) {
            val dRot = angleDiff(tLon, rotation)
            val dTilt = tLat.coerceIn(-1.05f, 1.05f) - tilt
            rotation += dRot * min(1f, dt * 4f)
            tilt += dTilt * min(1f, dt * 4f)
            animating = true // برای پالس علامت
        }

        renderSphere()

        val size = min(width, height).toFloat()
        val cx = width / 2f; val cy = height / 2f
        val radius = size * 0.42f

        // هاله‌ی اتمسفر
        glowPaint.shader = RadialGradient(
            cx, cy, radius * 1.18f,
            intArrayOf(Color.argb(90, 80, 160, 255), Color.TRANSPARENT),
            floatArrayOf(0.85f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 1.18f, glowPaint)

        dst.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawBitmap(frame, null, dst, bmpPaint)

        // علامت لوکیشن
        if (!spinning && tLat != null && tLon != null) {
            val l = tLon - rotation
            val X = cos(tLat) * sin(l)
            val Y = sin(tLat)
            val Z = cos(tLat) * cos(l)
            val y = Y * cos(tilt) - Z * sin(tilt)
            val z = Y * sin(tilt) + Z * cos(tilt)
            if (z > 0f) {
                val mx = cx + X * radius
                val my = cy - y * radius
                val phase = (now % 1500) / 1500f
                pulsePaint.alpha = ((1f - phase) * 255).toInt()
                canvas.drawCircle(mx, my, 8f + phase * 28f, pulsePaint)
                canvas.drawCircle(mx, my, 9f, markerPaint)
            }
        }

        if (animating) postInvalidateOnAnimation() else lastTime = 0L
    }
}
