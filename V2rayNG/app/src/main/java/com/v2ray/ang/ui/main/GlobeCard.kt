package com.v2ray.ang.ui.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.v2ray.ang.ui.GlobeView
import com.v2ray.ang.util.GeoIp
import kotlinx.coroutines.delay

/**
 * کره‌ی زمین برای صفحه‌ی اصلی (Compose).
 * کانکت که بشه می‌چرخه، لوکیشن آی‌پی رو می‌گیره و علامت می‌زنه و اسم کشور رو زیرش می‌نویسه.
 */
@Composable
fun GlobeCard(mainViewModel: MainViewModel, modifier: Modifier = Modifier) {
    val uiState by mainViewModel.uiState.collectAsState()
    val isRunning = uiState.isRunning

    var globe by remember { mutableStateOf<GlobeView?>(null) }
    var country by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isRunning, globe) {
        val g = globe ?: return@LaunchedEffect
        if (isRunning) {
            country = null
            g.startSpinning()
            delay(1500) // تا تانل کامل بالا بیاد
            val info = GeoIp.fetch(10808) // پورت SOCKS اپ
            if (info != null) {
                g.setLocation(info.lat, info.lon)
                country = info.country
            } else {
                g.stopSpinning()
            }
        } else {
            g.reset()
            country = null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AndroidView(
            factory = { ctx -> GlobeView(ctx).also { globe = it } },
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )
        country?.let {
            Text(text = it, style = MaterialTheme.typography.titleMedium)
        }
    }
}
