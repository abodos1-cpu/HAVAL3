package com.example.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class DeviceAppCategory(val id: String, val labelAr: String) {
    ALL("all", "جميع التطبيقات"),
    MEDIA_VIDEO("media_video", "يوتيوب وصوتيات"),
    GOOGLE_NAV("google_nav", "قوقل والخرائط"),
    OTHER("other", "تطبيقات الجهاز")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val category: DeviceAppCategory,
    val priorityScore: Int
)

object DeviceAppsLoader {
    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPackage = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val results = mutableListOf<InstalledAppInfo>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPackage || !seenPackages.add(pkg)) continue

            val label = runCatching { info.loadLabel(pm).toString().trim() }
                .getOrDefault(pkg)
                .ifEmpty { pkg }

            val iconBitmap = runCatching {
                drawableToImageBitmap(info.loadIcon(pm))
            }.getOrNull()

            val category = classifyPackage(pkg, label)
            val priority = priorityForPackage(pkg, label)

            results.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = iconBitmap,
                    category = category,
                    priorityScore = priority
                )
            )
        }

        results.sortedWith(
            compareByDescending<InstalledAppInfo> { it.priorityScore }
                .thenBy { it.label.lowercase() }
        )
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun classifyPackage(packageName: String, label: String): DeviceAppCategory {
        val lowerPkg = packageName.lowercase()
        val lowerLbl = label.lowercase()
        return when {
            lowerPkg.contains("youtube") ||
                lowerPkg.contains("spotify") ||
                lowerPkg.contains("music") ||
                lowerPkg.contains("vlc") ||
                lowerPkg.contains("soundcloud") ||
                lowerPkg.contains("anghami") ||
                lowerPkg.contains("radio") ||
                lowerPkg.contains("netflix") ||
                lowerPkg.contains("shahid") ||
                lowerLbl.contains("youtube") ||
                lowerLbl.contains("يوتيوب") -> DeviceAppCategory.MEDIA_VIDEO

            lowerPkg.contains("google") ||
                lowerPkg.contains("chrome") ||
                lowerPkg.contains("maps") ||
                lowerPkg.contains("waze") ||
                lowerPkg.contains("sygic") ||
                lowerLbl.contains("google") ||
                lowerLbl.contains("قوقل") ||
                lowerLbl.contains("جوجل") ||
                lowerLbl.contains("خرائط") -> DeviceAppCategory.GOOGLE_NAV

            else -> DeviceAppCategory.OTHER
        }
    }

    private fun priorityForPackage(packageName: String, label: String): Int {
        val lowerPkg = packageName.lowercase()
        return when {
            lowerPkg.contains("youtube") -> 100
            lowerPkg.contains("maps") -> 95
            lowerPkg.contains("googlequicksearchbox") || lowerPkg == "com.google.android.gm" -> 90
            lowerPkg.contains("chrome") -> 85
            lowerPkg.contains("waze") -> 80
            lowerPkg.contains("spotify") -> 75
            lowerPkg.contains("google") -> 70
            label.contains("YouTube", ignoreCase = true) || label.contains("Google", ignoreCase = true) -> 65
            else -> 0
        }
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}
