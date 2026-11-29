package com.v2ray.ang.ui.main

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.util.GeoIp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * کره‌ی زمین بنفش با مرز کشورها، به‌جای دکمه‌ی دایره‌ای اتصال.
 * - با زدن روی کره، onClick صدا زده می‌شه (کانکت/دیسکانکت)
 * - موقع اتصال و پیدا کردن لوکیشن تند می‌چرخه
 * - بعد می‌چرخه سمت کشور، اون کشور رو پررنگ می‌کنه و علامت می‌زنه
 * نیاز: فایل countries.geojson توی پوشه‌ی assets
 */
@Composable
fun GlobeConnectButton(
    isRunning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    globeSize: Dp = 280.dp,
    refreshKey: Any? = null, // با عوض کردنش، دوباره پینگ/لوکیشن گرفته می‌شه
    socksPort: Int = 10808,
) {
    val context = LocalContext.current
    var countries by remember { mutableStateOf<List<WorldShapes.Country>>(emptyList()) }
    LaunchedEffect(Unit) { countries = WorldShapes.load(context) }

    var rotation by remember { mutableStateOf(0f) }
    var tilt by remember { mutableStateOf(0.35f) }
    var clock by remember { mutableStateOf(0f) }
    var spinning by remember { mutableStateOf(false) }
    var targetLat by remember { mutableStateOf<Float?>(null) }
    var targetLon by remember { mutableStateOf<Float?>(null) }
    var highlight by remember { mutableStateOf<String?>(null) }
    var countryName by remember { mutableStateOf<String?>(null) }

    // منطق اتصال و گرفتن لوکیشن
    LaunchedEffect(isRunning, refreshKey) {
        if (isRunning) {
            highlight = null; countryName = null; targetLat = null; targetLon = null
            spinning = true
            delay(1500)
            val info = GeoIp.fetch(socksPort)
            spinning = false
            if (info != null) {
                targetLat = Math.toRadians(info.lat).toFloat()
                targetLon = Math.toRadians(info.lon).toFloat()
                highlight = info.countryCode.uppercase()
                countryName = info.country
            }
        } else {
            spinning = false
            targetLat = null; targetLon = null; highlight = null; countryName = null
        }
    }

    // حلقه‌ی انیمیشن
    LaunchedEffect(Unit) {
        var last = 0L
        while (isActive) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                clock += dt
                val tLat = targetLat
                val tLon = targetLon
                when {
                    spinning -> rotation += 2.4f * dt
                    tLat != null && tLon != null -> {
                        val k = min(1f, dt * 3f)
                        rotation += angleDiff(tLon, rotation) * k
                        tilt += (tLat.coerceIn(-1f, 1f) - tilt) * k
                    }
                    else -> {
                        rotation += 0.2f * dt
                        tilt += (0.35f - tilt) * min(1f, dt * 2f)
                    }
                }
            }
        }
    }

    // رنگ‌های تم بنفش
    val glow = Color(0xFFA855F7)
    val oceanTop = Color(0xFF3A1F6B)
    val oceanBottom = Color(0xFF120922)
    val land = if (isRunning) Color(0xFF7C4DDB) else Color(0xFF4B3380)
    val border = Color(0xFFD6BCFA).copy(alpha = 0.55f)
    val highlightFill = Color(0xFFF3E8FF)
    val rim = Color(0xFFD8B4FE)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(globeSize)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val center = Offset(cx, cy)
                val r = min(size.width, size.height) * 0.38f

                // هاله
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glow.copy(alpha = if (spinning) 0.45f else 0.28f), Color.Transparent),
                        center = center, radius = r * 1.32f
                    ),
                    radius = r * 1.32f, center = center
                )

                // اقیانوس
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(oceanTop, oceanBottom),
                        center = Offset(cx - r * 0.35f, cy - r * 0.35f), radius = r * 1.6f
                    ),
                    radius = r, center = center
                )

                // کشورها
                val ct = cos(tilt)
                val st = sin(tilt)
                val thin = 0.8.dp.toPx()
                var hlPath: Path? = null
                for (c in countries) {
                    val path = Path().apply { fillType = PathFillType.EvenOdd }
                    var visible = false
                    for (ring in c.rings) {
                        if (addRing(path, ring, rotation, ct, st, cx, cy, r)) visible = true
                    }
                    if (!visible) continue
                    if (c.code == highlight) { hlPath = path; continue }
                    drawPath(path, land)
                    drawPath(path, border, style = Stroke(width = thin))
                }

                // کشور انتخاب‌شده (پررنگ)
                hlPath?.let {
                    val a = 0.5f + 0.3f * sin(clock * 4f)
                    drawPath(it, glow.copy(alpha = a), style = Stroke(width = 6.dp.toPx()))
                    drawPath(it, highlightFill)
                    drawPath(it, Color.White, style = Stroke(width = 1.8.dp.toPx()))
                }

                // سایه برای حس سه‌بعدی
                drawCircle(
                    brush = Brush.radialGradient(
                        0.6f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.45f),
                        center = center, radius = r
                    ),
                    radius = r, center = center
                )
                drawCircle(rim, radius = r, center = center, style = Stroke(width = 2.dp.toPx()))

                // نقطه‌ی چرخان دور کره موقع پینگ
                if (spinning) {
                    drawCircle(rim.copy(alpha = 0.3f), radius = r * 1.15f, center = center,
                        style = Stroke(width = 1.5.dp.toPx()))
                    for (i in 0 until 6) {
                        val ang = clock * 3f - i * 0.12f
                        drawCircle(
                            Color.White.copy(alpha = 1f - i * 0.15f),
                            radius = (5 - i * 0.6f).dp.toPx(),
                            center = Offset(cx + cos(ang) * r * 1.15f, cy + sin(ang) * r * 1.15f)
                        )
                    }
                }

                // علامت لوکیشن
                val tLat = targetLat
                val tLon = targetLon
                if (!spinning && tLat != null && tLon != null) {
                    val l = tLon - rotation
                    val X = cos(tLat) * sin(l)
                    val Y = sin(tLat)
                    val Z = cos(tLat) * cos(l)
                    val y = Y * ct - Z * st
                    val z = Y * st + Z * ct
                    if (z > 0f) {
                        val m = Offset(cx + X * r, cy - y * r)
                        val p = (clock % 1.6f) / 1.6f
                        drawCircle(Color(0xFFFF4FD8).copy(alpha = 1f - p), radius = (6 + p * 18).dp.toPx(),
                            center = m, style = Stroke(width = 2.dp.toPx()))
                        drawCircle(Color(0xFFFF4FD8), radius = 5.dp.toPx(), center = m)
                        drawCircle(Color.White, radius = 2.dp.toPx(), center = m)
                    }
                }
            }
        }
        countryName?.let {
            Spacer(Modifier.height(4.dp))
            Text(text = it, color = Color(0xFFE9D5FF), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

private fun angleDiff(a: Float, b: Float): Float {
    val twoPi = (2 * PI).toFloat()
    var d = (a - b) % twoPi
    if (d > PI) d -= twoPi
    if (d < -PI) d += twoPi
    return d
}

private fun addRing(
    path: Path, ring: WorldShapes.Ring, rot: Float,
    ct: Float, st: Float, cx: Float, cy: Float, r: Float
): Boolean {
    val n = ring.lon.size
    var anyFront = false
    for (k in 0 until n) {
        val l = ring.lon[k] - rot
        val z = ring.sinLat[k] * st + ring.cosLat[k] * cos(l) * ct
        if (z >= 0f) { anyFront = true; break }
    }
    if (!anyFront) return false
    for (k in 0 until n) {
        val l = ring.lon[k] - rot
        val cl = ring.cosLat[k]
        val X = cl * sin(l)
        val Y = ring.sinLat[k]
        val Z = cl * cos(l)
        var px = X
        var py = Y * ct - Z * st
        val z = Y * st + Z * ct
        if (z < 0f) {
            val m = sqrt(px * px + py * py)
            if (m > 1e-6f) { px /= m; py /= m }
        }
        val sx = cx + px * r
        val sy = cy - py * r
        if (k == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
    }
    path.close()
    return true
}

/** خوندن مرز کشورها از assets/countries.geojson (Natural Earth) */
object WorldShapes {
    class Ring(val lon: FloatArray, val sinLat: FloatArray, val cosLat: FloatArray)
    class Country(val code: String, val name: String, val rings: List<Ring>)

    @Volatile
    private var cache: List<Country>? = null

    suspend fun load(context: Context): List<Country> {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val text = context.assets.open("countries.geojson").bufferedReader().use { it.readText() }
                val features = JSONObject(text).getJSONArray("features")
                val list = ArrayList<Country>(features.length())
                for (i in 0 until features.length()) {
                    val f = features.getJSONObject(i)
                    val p = f.optJSONObject("properties") ?: JSONObject()
                    var code = p.optString("ISO_A2_EH", "")
                    if (code.length != 2) code = p.optString("ISO_A2", "")
                    val name = p.optString("NAME", p.optString("ADMIN", ""))
                    val geom = f.optJSONObject("geometry") ?: continue
                    val coords = geom.getJSONArray("coordinates")
                    val rings = ArrayList<Ring>()
                    when (geom.optString("type")) {
                        "Polygon" -> addPolygon(coords, rings)
                        "MultiPolygon" -> for (k in 0 until coords.length()) addPolygon(coords.getJSONArray(k), rings)
                    }
                    list.add(Country(code.uppercase(), name, rings))
                }
                cache = list
                list
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    private fun addPolygon(poly: JSONArray, out: MutableList<Ring>) {
        for (ri in 0 until poly.length()) {
            val ring = poly.getJSONArray(ri)
            val n = ring.length()
            val lon = FloatArray(n)
            val sl = FloatArray(n)
            val cl = FloatArray(n)
            for (k in 0 until n) {
                val pt = ring.getJSONArray(k)
                val lo = Math.toRadians(pt.getDouble(0))
                val la = Math.toRadians(pt.getDouble(1))
                lon[k] = lo.toFloat()
                sl[k] = sin(la).toFloat()
                cl[k] = cos(la).toFloat()
            }
            out.add(Ring(lon, sl, cl))
        }
    }
}
