package com.example.system

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.example.GuardActivity

object AppLauncherHelper {

    private val iconCache = LruCache<String, Bitmap>(120)

    fun launchApp(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            } ?: return false
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun navigateToHomeScreen(context: Context) {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(homeIntent) }
    }

    fun openGuardTimerScreen(context: Context, packageName: String, appName: String) {
        val intent = GuardActivity.createSelectDurationIntent(context, packageName, appName)
        runCatching { context.startActivity(intent) }
    }

    fun openGuardBreakScreen(
        context: Context,
        packageName: String,
        appName: String,
        breakEndEpochMs: Long,
        expiredJustNow: Boolean
    ) {
        val intent = GuardActivity.createBreakIntent(
            context = context,
            packageName = packageName,
            appName = appName,
            breakEndEpochMs = breakEndEpochMs,
            expiredJustNow = expiredJustNow
        )
        runCatching { context.startActivity(intent) }
    }

    fun getAppIconBitmap(context: Context, packageName: String, sizePx: Int = 128): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        val drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        val bitmap = drawableToBitmap(drawable, sizePx)
        iconCache.put(packageName, bitmap)
        return bitmap
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
