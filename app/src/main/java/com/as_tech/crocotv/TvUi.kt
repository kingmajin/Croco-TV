package com.as_tech.crocotv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

val Background = Color(0xFFF6F8FB)
val Surface = Color.White
val Sidebar = Color(0xFFFBFCFE)
val Accent = Color(0xFF147DFA)
val AccentSoft = Color(0xFFE5F1FF)
val Ink = Color(0xFF0C1830)
val Muted = Color(0xFF6C7B91)
val Outline = Color(0xFFE4EAF2)
val Brand = Color(0xFFF03C5D)

private val tileColors = listOf(
    Color(0xFFE0EFFD) to Color(0xFF147DFA),
    Color(0xFFFCE6E1) to Color(0xFFE95745),
    Color(0xFFFFF2D3) to Color(0xFFD99600),
    Color(0xFFFCE4ED) to Color(0xFFD92F72),
    Color(0xFFEDE6FD) to Color(0xFF7947DE),
    Color(0xFFDCF9E8) to Color(0xFF0CA967),
    Color(0xFFDDF8F5) to Color(0xFF00A49B)
)
private val imageCache = object : LruCache<String, Bitmap>(48) {}

@Composable
fun ChannelArtwork(
    url: String?,
    name: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 34.dp
) {
    val colors = remember(name) { tileColors[(name.hashCode() and Int.MAX_VALUE) % tileColors.size] }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, url) {
        value = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            try {
                val cached = imageCache.get(url)
                if (cached != null) cached.asImageBitmap() else {
                    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5_000
                        readTimeout = 7_000
                    }
                    try {
                        val bytes = connection.inputStream.use { it.readBytes() }
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 500)
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                            ?.also { imageCache.put(url, it) }?.asImageBitmap()
                    } finally {
                        connection.disconnect()
                    }
                }
            } catch (_: Exception) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(13.dp)).background(colors.first),
        contentAlignment = Alignment.Center) {
        if (bitmap == null) {
            TvIcon(UiIcon.Tv, colors.second, Modifier.size(iconSize))
        } else {
            Image(
                bitmap = bitmap!!,
                contentDescription = "$name logo",
                modifier = Modifier.fillMaxSize().padding(7.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

enum class UiIcon { Tv, Grid, Heart, History, News, Sports, Movies, Kids, Music, Globe, Leaf, More, Search }

@Composable
fun TvIcon(icon: UiIcon, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2.1f * s, cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), strokeWidth = stroke.width,
                cap = StrokeCap.Round)
        }
        fun box(x: Float, y: Float, w: Float, h: Float, radius: Float = 2f) {
            drawRoundRect(color, Offset(x * s, y * s), Size(w * s, h * s),
                CornerRadius(radius * s), style = stroke)
        }
        fun circle(x: Float, y: Float, r: Float, fill: Boolean = false) {
            drawCircle(color, r * s, Offset(x * s, y * s),
                style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else stroke)
        }
        when (icon) {
            UiIcon.Tv -> {
                box(3f, 7f, 18f, 14f, 3f)
                line(8f, 2f, 12f, 7f)
                line(16f, 2f, 12f, 7f)
            }
            UiIcon.Grid -> {
                box(3f, 3f, 7f, 7f)
                box(14f, 3f, 7f, 7f)
                box(3f, 14f, 7f, 7f)
                box(14f, 14f, 7f, 7f)
            }
            UiIcon.Heart -> {
                val p = Path().apply {
                    moveTo(12f * s, 21f * s)
                    cubicTo(7f * s, 17f * s, 2f * s, 13f * s, 2f * s, 8f * s)
                    cubicTo(2f * s, 3f * s, 8f * s, 2f * s, 12f * s, 7f * s)
                    cubicTo(16f * s, 2f * s, 22f * s, 3f * s, 22f * s, 8f * s)
                    cubicTo(22f * s, 13f * s, 17f * s, 17f * s, 12f * s, 21f * s)
                    close()
                }
                drawPath(p, color, style = stroke)
            }
            UiIcon.History -> {
                circle(12f, 12f, 9f)
                line(12f, 6f, 12f, 12f)
                line(12f, 12f, 16f, 15f)
            }
            UiIcon.News -> {
                box(3f, 3f, 18f, 18f)
                box(6f, 7f, 5f, 5f, 0.5f)
                line(14f, 7f, 18f, 7f)
                line(14f, 11f, 18f, 11f)
                line(6f, 16f, 18f, 16f)
            }
            UiIcon.Sports -> {
                box(7f, 3f, 10f, 11f, 2f)
                line(7f, 6f, 3f, 6f)
                line(3f, 6f, 4f, 11f)
                line(4f, 11f, 8f, 13f)
                line(17f, 6f, 21f, 6f)
                line(21f, 6f, 20f, 11f)
                line(20f, 11f, 16f, 13f)
                line(12f, 14f, 12f, 20f)
                line(8f, 21f, 16f, 21f)
            }
            UiIcon.Movies -> {
                box(3f, 8f, 18f, 13f)
                line(3f, 8f, 20f, 4f)
                line(7f, 7f, 10f, 11f)
                line(13f, 5f, 16f, 9f)
            }
            UiIcon.Kids -> {
                circle(12f, 12f, 9f)
                circle(9f, 10f, 0.8f, true)
                circle(15f, 10f, 0.8f, true)
                line(8f, 15f, 10f, 17f)
                line(10f, 17f, 14f, 17f)
                line(14f, 17f, 16f, 15f)
            }
            UiIcon.Music -> {
                line(10f, 5f, 19f, 3f)
                line(10f, 5f, 10f, 18f)
                line(19f, 3f, 19f, 16f)
                circle(7f, 19f, 3f)
                circle(16f, 17f, 3f)
            }
            UiIcon.Globe -> {
                circle(12f, 12f, 9f)
                line(3f, 12f, 21f, 12f)
                line(12f, 3f, 12f, 21f)
                drawOval(color, topLeft = Offset(8f * s, 3f * s),
                    size = Size(8f * s, 18f * s), style = stroke)
            }
            UiIcon.Leaf -> {
                val p = Path().apply {
                    moveTo(4f * s, 20f * s)
                    cubicTo(2f * s, 9f * s, 9f * s, 4f * s, 21f * s, 3f * s)
                    cubicTo(21f * s, 14f * s, 14f * s, 21f * s, 4f * s, 20f * s)
                    close()
                }
                drawPath(p, color, style = stroke)
                line(4f, 20f, 16f, 9f)
            }
            UiIcon.More -> {
                circle(5f, 12f, 1.5f, true)
                circle(12f, 12f, 1.5f, true)
                circle(19f, 12f, 1.5f, true)
            }
            UiIcon.Search -> {
                circle(10f, 10f, 6.5f)
                line(15f, 15f, 21f, 21f)
            }
        }
    }
}

@Composable
fun TvAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(13.dp)
    val fill = if (primary) Accent else Surface
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (focused && !primary) AccentSoft else fill)
            .border(if (focused) 2.dp else 1.dp,
                if (focused) Accent else if (primary) Accent else Outline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 25.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.White else Ink,
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ChannelCard(channel: Channel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .shadow(if (focused) 7.dp else 2.dp, shape)
            .clip(shape)
            .background(if (focused) Color(0xFFF3F9FF) else Surface)
            .border(if (focused) 2.dp else 1.dp, if (focused) Accent else Outline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(12.dp)
            .height(62.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelArtwork(channel.logo, channel.name, Modifier.size(62.dp))
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.Center) {
            Text(channel.name, color = Ink, fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(channel.group ?: "Live TV", color = Muted, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EmptyMessage(title: String, subtitle: String, onExplore: (() -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(subtitle, color = Muted, fontSize = 17.sp, textAlign = TextAlign.Center)
        if (onExplore != null) {
            Spacer(Modifier.height(24.dp))
            TvAction("Explore channels", onExplore, primary = true)
        }
    }
}
