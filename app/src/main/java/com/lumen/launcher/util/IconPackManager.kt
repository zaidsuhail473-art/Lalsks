package com.lumen.launcher.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import com.lumen.launcher.model.IconPackInfo
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStreamReader

object IconPackManager {

    private var loadedPackPkg: String = ""
    private var componentMap: Map<String, String> = emptyMap()
    private var packageFallbackMap: Map<String, String> = emptyMap()
    private var packResources: Resources? = null
    private val drawableCache = HashMap<String, Drawable?>()

    fun clearCache() {
        loadedPackPkg = ""
        componentMap = emptyMap()
        packageFallbackMap = emptyMap()
        packResources = null
        drawableCache.clear()
    }

    fun getInstalledIconPacks(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val themeActions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME"
        )
        val found = LinkedHashMap<String, IconPackInfo>()

        for (action in themeActions) {
            val intent = Intent(action)
            val infos = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
            } catch (_: Exception) {
                emptyList()
            }
            for (ri in infos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg !in found && pkg != context.packageName) {
                    val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                    found[pkg] = IconPackInfo(packageName = pkg, label = label)
                }
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun loadIconForComponent(
        context: Context,
        iconPackPackage: String,
        packageName: String,
        activityName: String
    ): Drawable? {
        if (iconPackPackage.isBlank()) return null

        synchronized(this) {
            if (loadedPackPkg != iconPackPackage) {
                loadPackMappings(context, iconPackPackage)
            }
        }

        val res = packResources ?: return null
        val compKey = "ComponentInfo{$packageName/$activityName}"
        val drawableName = componentMap[compKey] ?: packageFallbackMap[packageName] ?: return null

        val cacheKey = "$iconPackPackage/$drawableName"
        if (drawableCache.containsKey(cacheKey)) {
            return drawableCache[cacheKey]
        }

        val drawable = try {
            val resId = res.getIdentifier(drawableName, "drawable", iconPackPackage)
            if (resId != 0) res.getDrawable(resId, null) else null
        } catch (_: Exception) {
            null
        }
        drawableCache[cacheKey] = drawable
        return drawable
    }

    private fun loadPackMappings(context: Context, packPkg: String) {
        drawableCache.clear()
        loadedPackPkg = packPkg
        val compMap = HashMap<String, String>()
        val pkgMap = HashMap<String, String>()

        try {
            val res = context.packageManager.getResourcesForApplication(packPkg)
            packResources = res

            val xmlResId = res.getIdentifier("appfilter", "xml", packPkg)
            if (xmlResId != 0) {
                val parser = res.getXml(xmlResId)
                parseXmlPullParser(parser, compMap, pkgMap)
            } else {
                res.assets.open("appfilter.xml").use { stream ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(InputStreamReader(stream))
                    parseXmlPullParser(parser, compMap, pkgMap)
                }
            }
        } catch (_: Exception) {
            packResources = null
        }

        componentMap = compMap
        packageFallbackMap = pkgMap
    }

    private fun parseXmlPullParser(
        parser: XmlPullParser,
        compMap: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>
    ) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    compMap[component] = drawable
                    if (component.startsWith("ComponentInfo{") && component.contains("/")) {
                        val pkg = component.substringAfter("ComponentInfo{").substringBefore("/")
                        if (pkg.isNotBlank() && pkg !in pkgMap) {
                            pkgMap[pkg] = drawable
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }
}
