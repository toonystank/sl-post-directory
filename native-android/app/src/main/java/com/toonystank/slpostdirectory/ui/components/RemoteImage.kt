package com.toonystank.slpostdirectory.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private object RemoteImageCache {
    val cache = LruCache<String, ImageBitmap>(48)
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

/**
 * Lightweight zero-dependency Compose image loader with in-memory LruCache.
 * Supports https:// URLs (e.g. Uploadcare cover images & community photos) and data:image/ base64 URIs (2FA QR codes).
 */
@Composable
fun RemoteImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderColor: Color = Color(0xFFEFE8DA),
) {
    val cleanUrl = url?.trim().orEmpty()
    var bitmap by remember(cleanUrl) { mutableStateOf(RemoteImageCache.cache.get(cleanUrl)) }
    var loading by remember(cleanUrl) { mutableStateOf(bitmap == null && cleanUrl.isNotBlank()) }

    LaunchedEffect(cleanUrl) {
        if (cleanUrl.isBlank()) {
            bitmap = null
            loading = false
            return@LaunchedEffect
        }
        RemoteImageCache.cache.get(cleanUrl)?.let {
            bitmap = it
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = if (cleanUrl.startsWith("data:image/")) {
                    val b64 = cleanUrl.substringAfter("base64,", "")
                    if (b64.isBlank()) null else Base64.decode(b64, Base64.DEFAULT)
                } else if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                    val req = Request.Builder()
                        .url(cleanUrl)
                        .header("User-Agent", "LankaPostAndroid/3.0")
                        .get()
                        .build()
                    RemoteImageCache.client.newCall(req).execute().use { res ->
                        if (res.isSuccessful) res.body?.bytes() else null
                    }
                } else null
                if (bytes != null) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxDim / sample > 1280) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                } else null
            }.getOrNull()
        }
        if (decoded != null) {
            RemoteImageCache.cache.put(cleanUrl, decoded)
            bitmap = decoded
        }
        loading = false
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(placeholderColor),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
    }
}
