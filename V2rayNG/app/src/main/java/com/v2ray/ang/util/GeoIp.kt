package com.v2ray.ang.util // ← پکیج پروژه‌ی خودت

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

object GeoIp {

    data class Info(
        val ip: String,
        val country: String,
        val countryCode: String,
        val lat: Double,
        val lon: Double
    )

    /**
     * درخواست از طریق پروکسی SOCKS خود v2ray فرستاده می‌شه،
     * چون v2rayNG ترافیک خود اپ رو از VPN مستثنا می‌کنه.
     */
    suspend fun fetch(socksPort: Int = 10808): Info? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort))
            conn = URL("https://ipwho.is/").openConnection(proxy) as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val j = JSONObject(body)
            if (!j.optBoolean("success", false)) return@withContext null
            Info(
                ip = j.optString("ip"),
                country = j.optString("country"),
                countryCode = j.optString("country_code"),
                lat = j.getDouble("latitude"),
                lon = j.getDouble("longitude")
            )
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
