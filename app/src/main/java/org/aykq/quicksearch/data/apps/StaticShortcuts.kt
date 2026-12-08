package org.aykq.quicksearch.data.apps

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import org.xmlpull.v1.XmlPullParser

data class StaticShortcut(val label: String, val intent: Intent, val icon: Bitmap? = null)

// Reads another app's resources from disk: call off the main thread.
object StaticShortcuts {

    private const val META_SHORTCUTS = "android.app.shortcuts"
    private const val MAX = 5

    fun load(pm: PackageManager, entry: AppEntry, iconPx: Int, circleColor: Int): List<StaticShortcut> = try {
        val activity = pm.getActivityInfo(
            ComponentName(entry.packageName, entry.activityName),
            PackageManager.GET_META_DATA,
        )
        val xmlRes = activity.metaData?.getInt(META_SHORTCUTS) ?: 0
        if (xmlRes == 0) {
            emptyList()
        } else {
            val res = pm.getResourcesForApplication(activity.applicationInfo)
            res.getXml(xmlRes).use { parse(it, res, entry.packageName) }
                .filter { isLaunchable(pm, it.shortcut.intent) }
                .take(MAX)
                .map { parsed ->
                    val drawable = parsed.iconRes.takeIf { it != 0 }
                        ?.let { runCatching { res.getDrawable(it, null) }.getOrNull() }
                    parsed.shortcut.copy(icon = drawable?.let { circleIcon(it, iconPx, circleColor) })
                }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private class Parsed(val shortcut: StaticShortcut, val iconRes: Int)

    private fun parse(parser: XmlResourceParser, res: Resources, packageName: String): List<Parsed> {
        val result = mutableListOf<Parsed>()
        var label: String? = null
        var iconRes = 0
        var enabled = true
        var intent: Intent? = null
        var inShortcut = false

        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "shortcut" -> {
                        inShortcut = true
                        enabled = parser.bool(android.R.attr.enabled, true)
                        iconRes = parser.indexOf(android.R.attr.icon).let { if (it < 0) 0 else parser.getAttributeResourceValue(it, 0) }
                        label = parser.text(res, android.R.attr.shortcutShortLabel)
                            ?: parser.text(res, android.R.attr.shortcutLongLabel)
                        intent = null
                    }
                    // Several <intent>s form a back stack; the last one is the screen that opens.
                    "intent" -> if (inShortcut) intent = parser.toIntent(res, packageName)
                    "extra" -> intent?.let { target ->
                        val name = parser.text(res, android.R.attr.name)
                        val value = parser.text(res, android.R.attr.value)
                        if (name != null && value != null) target.putExtra(name, value)
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "shortcut") {
                    val l = label
                    val i = intent
                    if (enabled && !l.isNullOrBlank() && i != null) result += Parsed(StaticShortcut(l, i), iconRes)
                    inShortcut = false
                }
            }
        }
        return result
    }

    private fun XmlResourceParser.toIntent(res: Resources, packageName: String): Intent {
        val intent = Intent(text(res, android.R.attr.action) ?: Intent.ACTION_VIEW)
        val targetPackage = text(res, android.R.attr.targetPackage) ?: packageName
        val targetClass = text(res, android.R.attr.targetClass)
        if (targetClass != null) {
            intent.component = ComponentName(targetPackage, targetClass)
        } else {
            intent.setPackage(targetPackage)
        }
        text(res, android.R.attr.data)?.let { intent.data = Uri.parse(it) }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return intent
    }

    // Match by attribute resource id: optimized APKs (e.g. Chrome) drop the namespace and getAttributeValue(ns, name) returns null.
    private fun XmlResourceParser.indexOf(attrId: Int): Int =
        (0 until attributeCount).firstOrNull { getAttributeNameResource(it) == attrId } ?: -1

    private fun XmlResourceParser.text(res: Resources, attrId: Int): String? {
        val index = indexOf(attrId)
        if (index < 0) return null
        val refId = getAttributeResourceValue(index, 0)
        return if (refId != 0) runCatching { res.getString(refId) }.getOrNull() else getAttributeValue(index)
    }

    private fun XmlResourceParser.bool(attrId: Int, default: Boolean): Boolean {
        val index = indexOf(attrId)
        return if (index < 0) default else getAttributeBooleanValue(index, default)
    }

    // Adaptive layers are 108dp with 72dp visible: draw them 1.5x or the glyph comes out tiny.
    private fun circleIcon(drawable: Drawable, size: Int, circleColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val clip = Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawPaint(Paint().apply { color = circleColor })
        if (drawable is AdaptiveIconDrawable) {
            val inset = size / 4
            listOfNotNull(drawable.background, drawable.foreground).forEach {
                it.setBounds(-inset, -inset, size + inset, size + inset)
                it.draw(canvas)
            }
        } else {
            val inset = size / 5
            drawable.setBounds(inset, inset, size - inset, size - inset)
            drawable.draw(canvas)
        }
        return bitmap
    }

    private fun isLaunchable(pm: PackageManager, intent: Intent): Boolean {
        val info: ActivityInfo = intent.component
            ?.let { runCatching { pm.getActivityInfo(it, 0) }.getOrNull() }
            ?: pm.resolveActivity(intent, 0)?.activityInfo
            ?: return false
        return info.exported && info.enabled && info.permission == null
    }
}
