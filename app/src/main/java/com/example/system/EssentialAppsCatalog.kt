package com.example.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Safeguards critical emergency, telecom, launcher, and OS packages from ever being restricted.
 */
object EssentialAppsCatalog {

    private val hardProtectedPackages = setOf(
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.emergency",
        "com.android.settings",
        "com.android.systemui",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "android"
    )

    private val defaultSuggestedEssentialPackages = setOf(
        "com.android.contacts",
        "com.google.android.contacts",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.android.calculator2",
        "com.google.android.calculator",
        "com.android.calendar",
        "com.google.android.calendar",
        "com.android.mms",
        "com.google.android.apps.messaging"
    )

    fun isHardProtected(context: Context, packageName: String): Boolean {
        if (packageName == context.packageName) return true
        if (packageName in hardProtectedPackages) return true
        if (packageName in getDefaultDialerAndLauncherPackages(context)) return true
        return false
    }

    fun isSuggestedEssential(packageName: String): Boolean {
        return packageName in defaultSuggestedEssentialPackages ||
            packageName.contains("dialer", ignoreCase = true) ||
            packageName.contains("emergency", ignoreCase = true) ||
            packageName.contains("telecom", ignoreCase = true)
    }

    private fun getDefaultDialerAndLauncherPackages(context: Context): Set<String> {
        val result = mutableSetOf<String>()
        val pm = context.packageManager

        val dialIntent = Intent(Intent.ACTION_DIAL)
        queryPackages(pm, dialIntent).forEach { result.add(it) }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        queryPackages(pm, homeIntent).forEach { result.add(it) }

        return result
    }

    private fun queryPackages(pm: PackageManager, intent: Intent): List<String> {
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos.mapNotNull { it.activityInfo?.packageName }
    }
}
