package com.example.tracking

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSuggestedGame: Boolean,
    val icon: Drawable?
)

/**
 * Policy-compliant launcher app scanner.
 * Uses AndroidManifest <queries> for ACTION_MAIN + CATEGORY_LAUNCHER instead of QUERY_ALL_PACKAGES.
 */
object InstalledAppsScanner {

    fun scanLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val selfPackage = context.packageName
        val seen = HashSet<String>()
        val results = mutableListOf<InstalledAppInfo>()

        for (ri in resolveInfos) {
            val activityInfo = ri.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == selfPackage || !seen.add(pkg)) continue

            val appInfo = activityInfo.applicationInfo
            val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            val isGameCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()

            results.add(
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    isSuggestedGame = isGameCategory,
                    icon = icon
                )
            )
        }

        return results.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isSuggestedGame }
                .thenBy { it.appName.lowercase() }
        )
    }

    fun getInstalledPackageSet(context: Context): Set<String> =
        scanLaunchableApps(context).map { it.packageName }.toSet()

    fun loadAppIcon(context: Context, packageName: String?): Drawable? {
        if (packageName.isNullOrBlank()) return null
        return runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }
}
