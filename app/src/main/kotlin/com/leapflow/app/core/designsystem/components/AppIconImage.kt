package com.leapflow.app.core.designsystem.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leapflow.app.core.designsystem.theme.LocalLeapTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 本机已装 App 元信息（用于两级操作添加器与首页分组快捷卡片）。
 */
data class InstalledAppMeta(
    val packageName: String,
    val appLabel: String,
    val isFeatured: Boolean = false
)

/**
 * 带 LRU 内存缓存的本机 App 真实图标异步加载器：
 * 兼容 Android AdaptiveIconDrawable，渲染与 iPhone 快捷指令一致的圆角彩色图标。
 */
object AppIconCache {

    private val cache = object : LruCache<String, ImageBitmap>(100) {}

    private val featuredOrder = listOf(
        "com.miui.notes",
        "com.android.camera",
        "com.android.deskclock",
        "com.eg.android.AlipayGphone",
        "com.tencent.mm",
        "com.baidu.BaiduMap",
        "com.autonavi.minimap",
        "com.android.calendar",
        "com.android.soundrecorder",
        "com.miui.calculator",
        "com.xiaomi.scanner",
        "com.android.settings",
        "tv.danmaku.bili",
        "com.xingin.xhs",
        "com.ss.android.ugc.aweme"
    )

    fun getCached(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun loadIcon(context: Context, packageName: String): ImageBitmap? {
        if (packageName.isBlank()) return null
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bmp = drawableToBitmap(drawable, 96)
                bmp.asImageBitmap().also { cache.put(packageName, it) }
            }.getOrNull()
        }
    }

    suspend fun loadInstalledApps(context: Context): List<InstalledAppMeta> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val ownPkg = context.packageName
        resolved
            .asSequence()
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString().trim() }
            .filter { (pkg, _) -> pkg != ownPkg }
            .distinctBy { it.first }
            .map { (pkg, label) ->
                InstalledAppMeta(
                    packageName = pkg,
                    appLabel = label.ifBlank { pkg.substringAfterLast('.') },
                    isFeatured = pkg in featuredOrder
                )
            }
            .sortedWith(
                compareBy<InstalledAppMeta> {
                    val idx = featuredOrder.indexOf(it.packageName)
                    if (idx >= 0) idx else 1000
                }.thenBy { it.appLabel.lowercase() }
            )
            .toList()
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0)
            ).enabled
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getApplicationInfo(packageName, 0).enabled
        }
    }.getOrDefault(false)

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) return src
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    fallbackLabel: String,
    size: Dp = 28.dp,
    cornerRadius: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalLeapTokens.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = AppIconCache.getCached(packageName),
        key1 = packageName
    ) {
        if (value == null && packageName.isNotBlank()) {
            value = AppIconCache.loadIcon(context, packageName)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = fallbackLabel,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tokens.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackLabel.take(1).ifBlank { "A" },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.accent
            )
        }
    }
}

/** 根据 URI 协议推断目标 App 包名，用于在自然语言卡片上显示真实 App 图标。 */
fun inferPackageFromUri(uri: String): String? {
    val lower = uri.trim().lowercase()
    return when {
        lower.startsWith("alipays:") || lower.startsWith("alipay:") -> "com.eg.android.AlipayGphone"
        lower.startsWith("weixin:") -> "com.tencent.mm"
        lower.startsWith("baidumap:") || lower.startsWith("bdapp:") -> "com.baidu.BaiduMap"
        lower.startsWith("androidamap:") || lower.startsWith("amapuri:") -> "com.autonavi.minimap"
        lower.startsWith("android.media.action.") -> "com.android.camera"
        lower.startsWith("android.intent.action.show_alarm") ||
            lower.startsWith("android.intent.action.show_timer") -> "com.android.deskclock"
        lower.startsWith("android.settings.") -> "com.android.settings"
        else -> null
    }
}
