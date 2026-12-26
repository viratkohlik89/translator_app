package com.vibeflow.translator.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vibeflow.translator.domain.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries launcher apps cleanly using Android 11+ <queries> intent filter
 * (no QUERY_ALL_PACKAGES needed) and caches decoded icons in an LruCache.
 */
class InstalledAppsRepository(private val context: Context) {

    private val iconCache = LruCache<String, ImageBitmap>(120)

    private val popularChatPackages = linkedSetOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.instagram.android",
        "org.telegram.messenger",
        "org.thunderdog.challegram",
        "com.snapchat.android",
        "com.discord",
        "com.twitter.android",
        "com.facebook.orca",
        "com.google.android.apps.messaging",
        "org.thoughtcrime.securesms",
        "com.linkedin.android",
        "com.Slack",
        "com.microsoft.teams",
        "com.instagram.barcelona",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.skype.raider",
        "jp.naver.line.android",
        "com.viber.voip"
    )

    suspend fun getInstalledApps(whitelisted: Set<String>): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            val selfPackage = context.packageName
            val seen = HashSet<String>()
            val apps = mutableListOf<InstalledAppInfo>()

            for (info in resolveInfos) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == selfPackage || !seen.add(pkg)) continue
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                apps.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                        isChatAppPreset = pkg in popularChatPackages,
                        isWhitelisted = pkg in whitelisted
                    )
                )
            }

            apps.sortedWith(
                compareByDescending<InstalledAppInfo> { it.isChatAppPreset }
                    .thenByDescending { it.isWhitelisted }
                    .thenBy { it.appName.lowercase() }
            )
        }

    suspend fun loadAppIcon(packageName: String, sizePx: Int = 96): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawableToBitmap(drawable, sizePx)
                val imageBitmap = bitmap.asImageBitmap()
                iconCache.put(packageName, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            return if (bmp.width > sizePx || bmp.height > sizePx) {
                Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            } else {
                bmp
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
