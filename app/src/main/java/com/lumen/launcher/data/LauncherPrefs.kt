package com.lumen.launcher.data

import android.content.Context
import android.content.SharedPreferences
import com.lumen.launcher.model.ClockSize
import com.lumen.launcher.model.ClockStyle
import com.lumen.launcher.model.DoubleTapAction
import com.lumen.launcher.model.FlowerShape
import com.lumen.launcher.model.HomeDockItem
import com.lumen.launcher.model.HomeSwipeAction
import com.lumen.launcher.model.IconShape
import com.lumen.launcher.model.IconSize
import com.lumen.launcher.model.LauncherCategory
import com.lumen.launcher.model.LauncherFolder
import com.lumen.launcher.model.LauncherTheme
import com.lumen.launcher.model.PinnedWidgetEntry
import com.lumen.launcher.model.RoutineActionType
import com.lumen.launcher.model.RoutineTile
import com.lumen.launcher.model.SpeedDialContact
import com.lumen.launcher.model.TimeFormatMode
import com.lumen.launcher.model.WallpaperMode
import com.lumen.launcher.model.WeatherData
import com.lumen.launcher.model.WeatherTapAction
import com.lumen.launcher.model.WidgetPlacementZone
import com.lumen.launcher.model.WidgetStackPage
import com.lumen.launcher.util.CategoryIcons
import com.lumen.launcher.util.SecurityHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LauncherPrefs(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var theme: LauncherTheme
        get() = LauncherTheme.fromId(prefs.getString(KEY_THEME, LauncherTheme.AMOLED_DARK.id))
        set(value) {
            prefs.edit().putString(KEY_THEME, value.id).apply()
        }

    var isDarkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, theme.isDark)
        set(value) {
            prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()
            if (value && theme == LauncherTheme.LIGHT) {
                theme = LauncherTheme.AMOLED_DARK
            } else if (!value && theme != LauncherTheme.LIGHT) {
                theme = LauncherTheme.LIGHT
            }
        }

    var wallpaperMode: WallpaperMode
        get() = WallpaperMode.fromId(prefs.getString(KEY_WALLPAPER_MODE, WallpaperMode.THEME_SOLID.id))
        set(value) {
            prefs.edit().putString(KEY_WALLPAPER_MODE, value.id).apply()
        }

    var transparentScrim: Boolean
        get() = prefs.getBoolean(KEY_TRANSPARENT_SCRIM, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TRANSPARENT_SCRIM, value).apply()
        }

    var transparentWidgets: Boolean
        get() = prefs.getBoolean(KEY_TRANSPARENT_WIDGETS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TRANSPARENT_WIDGETS, value).apply()
        }

    var showGoogleSearchWidget: Boolean
        get() = prefs.getBoolean(KEY_SHOW_GOOGLE_SEARCH, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_GOOGLE_SEARCH, value).apply()
        }

    var weatherTapAction: WeatherTapAction
        get() = WeatherTapAction.fromId(
            prefs.getString(KEY_WEATHER_TAP_ACTION, WeatherTapAction.APP_FIRST.id)
        )
        set(value) {
            prefs.edit().putString(KEY_WEATHER_TAP_ACTION, value.id).apply()
        }

    fun getCustomWallpaperFile(): File = File(appContext.filesDir, "custom_wallpaper.jpg")

    var weatherCity: String
        get() = prefs.getString(KEY_WEATHER_CITY, DEFAULT_CITY) ?: DEFAULT_CITY
        set(value) {
            val cleaned = value.trim().ifEmpty { DEFAULT_CITY }
            prefs.edit().putString(KEY_WEATHER_CITY, cleaned).apply()
        }

    var useFahrenheit: Boolean
        get() = prefs.getBoolean(KEY_USE_FAHRENHEIT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_USE_FAHRENHEIT, value).apply()
        }

    var drawerColumns: Int
        get() = prefs.getInt(KEY_DRAWER_COLUMNS, 4).coerceIn(4, 5)
        set(value) {
            prefs.edit().putInt(KEY_DRAWER_COLUMNS, value.coerceIn(4, 5)).apply()
        }

    var homeColumns: Int
        get() = prefs.getInt(KEY_HOME_COLUMNS, 4).coerceIn(4, 5)
        set(value) {
            val nextCols = value.coerceIn(4, 5)
            val prevCols = homeColumns
            prefs.edit().putInt(KEY_HOME_COLUMNS, nextCols).apply()
            if (prevCols != nextCols) {
                remapHomeSlotsForColumnChange(prevCols, nextCols)
                remapHomeSlotsPage2ForColumnChange(prevCols, nextCols)
            }
        }

    var showNotificationBadges: Boolean
        get() = prefs.getBoolean(KEY_SHOW_NOTIFICATION_BADGES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_NOTIFICATION_BADGES, value).apply()
        }

    var lockHomeLayout: Boolean
        get() = prefs.getBoolean(KEY_LOCK_HOME_LAYOUT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCK_HOME_LAYOUT, value).apply()
        }

    var showBottomSearchPill: Boolean
        get() = prefs.getBoolean(KEY_SHOW_BOTTOM_SEARCH_PILL, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_BOTTOM_SEARCH_PILL, value).apply()
        }

    var enableSecondHomePage: Boolean
        get() = prefs.getBoolean(KEY_ENABLE_SECOND_HOME_PAGE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENABLE_SECOND_HOME_PAGE, value).apply()
        }

    fun getVisibleHomeSlotCount(): Int = homeColumns * HOME_ROWS

    var iconShape: IconShape
        get() = IconShape.fromId(prefs.getString(KEY_ICON_SHAPE, IconShape.SQUIRCLE.id))
        set(value) {
            prefs.edit().putString(KEY_ICON_SHAPE, value.id).apply()
        }

    var iconSize: IconSize
        get() = IconSize.fromId(prefs.getString(KEY_ICON_SIZE, IconSize.MEDIUM.id))
        set(value) {
            prefs.edit().putString(KEY_ICON_SIZE, value.id).apply()
        }

    var iconPackPackage: String
        get() = prefs.getString(KEY_ICON_PACK_PKG, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_ICON_PACK_PKG, value.trim()).apply()
        }

    var showAppLabels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_LABELS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_LABELS, value).apply()
        }

    var clockSize: ClockSize
        get() = ClockSize.fromId(prefs.getString(KEY_CLOCK_SIZE, ClockSize.BALANCED.id))
        set(value) {
            prefs.edit().putString(KEY_CLOCK_SIZE, value.id).apply()
        }

    var clockStyle: ClockStyle
        get() = ClockStyle.fromId(prefs.getString(KEY_CLOCK_STYLE, ClockStyle.LIGHT.id))
        set(value) {
            prefs.edit().putString(KEY_CLOCK_STYLE, value.id).apply()
        }

    var timeFormatMode: TimeFormatMode
        get() = TimeFormatMode.fromId(prefs.getString(KEY_TIME_FORMAT, TimeFormatMode.SYSTEM.id))
        set(value) {
            prefs.edit().putString(KEY_TIME_FORMAT, value.id).apply()
        }

    var doubleTapAction: DoubleTapAction
        get() = DoubleTapAction.fromId(prefs.getString(KEY_DOUBLE_TAP_ACTION, DoubleTapAction.LOCK_SCREEN.id))
        set(value) {
            prefs.edit().putString(KEY_DOUBLE_TAP_ACTION, value.id).apply()
        }

    var homeSwipeLeftAction: HomeSwipeAction
        get() = HomeSwipeAction.fromId(
            prefs.getString(KEY_HOME_SWIPE_LEFT, HomeSwipeAction.OPEN_NOTES.id),
            HomeSwipeAction.OPEN_NOTES
        )
        set(value) {
            prefs.edit().putString(KEY_HOME_SWIPE_LEFT, value.id).apply()
        }

    var homeSwipeRightAction: HomeSwipeAction
        get() = HomeSwipeAction.fromId(
            prefs.getString(KEY_HOME_SWIPE_RIGHT, HomeSwipeAction.OPEN_VAULT.id),
            HomeSwipeAction.OPEN_VAULT
        )
        set(value) {
            prefs.edit().putString(KEY_HOME_SWIPE_RIGHT, value.id).apply()
        }

    var twoFingerSwipeAction: HomeSwipeAction
        get() = HomeSwipeAction.fromId(
            prefs.getString(KEY_TWO_FINGER_SWIPE, HomeSwipeAction.OPEN_VAULT.id),
            HomeSwipeAction.OPEN_VAULT
        )
        set(value) {
            prefs.edit().putString(KEY_TWO_FINGER_SWIPE, value.id).apply()
        }

    var quickNotesText: String
        get() = prefs.getString(KEY_QUICK_NOTES, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_QUICK_NOTES, value).apply()
        }

    fun saveCachedWeather(weather: WeatherData) {
        prefs.edit()
            .putString(KEY_CACHED_WEATHER_CITY, weather.city)
            .putFloat(KEY_CACHED_WEATHER_TEMP, weather.temperatureC.toFloat())
            .putFloat(KEY_CACHED_WEATHER_FEELS, weather.feelsLikeC.toFloat())
            .putFloat(KEY_CACHED_WEATHER_HIGH, weather.highC.toFloat())
            .putFloat(KEY_CACHED_WEATHER_LOW, weather.lowC.toFloat())
            .putInt(KEY_CACHED_WEATHER_CODE, weather.weatherCode)
            .putString(KEY_CACHED_WEATHER_COND, weather.conditionLabel)
            .putLong(KEY_CACHED_WEATHER_TIME, weather.updatedAtMillis)
            .apply()
    }

    fun getCachedWeather(): WeatherData? {
        val temp = prefs.getFloat(KEY_CACHED_WEATHER_TEMP, Float.NaN)
        if (temp.isNaN()) return null
        val city = prefs.getString(KEY_CACHED_WEATHER_CITY, weatherCity) ?: weatherCity
        val feels = prefs.getFloat(KEY_CACHED_WEATHER_FEELS, temp)
        val high = prefs.getFloat(KEY_CACHED_WEATHER_HIGH, temp)
        val low = prefs.getFloat(KEY_CACHED_WEATHER_LOW, temp)
        val code = prefs.getInt(KEY_CACHED_WEATHER_CODE, 0)
        val cond = prefs.getString(KEY_CACHED_WEATHER_COND, "Clear") ?: "Clear"
        val time = prefs.getLong(KEY_CACHED_WEATHER_TIME, 0L)
        return WeatherData(
            city = city,
            temperatureC = temp.toDouble(),
            feelsLikeC = feels.toDouble(),
            highC = high.toDouble(),
            lowC = low.toDouble(),
            weatherCode = code,
            conditionLabel = cond,
            updatedAtMillis = time
        )
    }

    // Free-Placement Home Grid (4x5 = 20 or 5x5 = 25 sparse array where "" = empty cell)
    fun getHomeSlots(): List<String> {
        val visibleCount = getVisibleHomeSlotCount()
        val raw = prefs.getString(KEY_HOME_SLOTS, null)
        if (raw == null) {
            val legacy = loadLegacyPinnedPackages()
            val migrated = MutableList(MAX_PINNED_APPS) { "" }
            if (legacy.isNotEmpty()) {
                val cols = homeColumns
                val rowsNeeded = ((legacy.size + cols - 1) / cols).coerceIn(1, HOME_ROWS)
                val startSlot = (HOME_ROWS - rowsNeeded) * cols
                legacy.take(visibleCount).forEachIndexed { idx, key ->
                    val target = startSlot + idx
                    if (target in 0 until visibleCount) {
                        migrated[target] = key
                    }
                }
            }
            saveHomeSlots(migrated)
            return migrated
        }
        val list = MutableList(MAX_PINNED_APPS) { "" }
        val seen = HashSet<String>()
        try {
            val arr = JSONArray(raw)
            if (arr.length() == 16 && !prefs.getBoolean(KEY_HOME_SLOTS_EXPANDED_25, false)) {
                // Migrate legacy 4x4 (rows 0..3) into rows 1..4 so bottom dock remains at the bottom
                val cols = homeColumns
                for (i in 0 until 16) {
                    val entry = arr.optString(i, "").trim()
                    if (entry.isNotEmpty() && seen.add(entry)) {
                        val oldRow = i / 4
                        val oldCol = i % 4
                        val target = (oldRow + 1) * cols + oldCol
                        if (target in 0 until MAX_PINNED_APPS) {
                            list[target] = entry
                        }
                    }
                }
                prefs.edit().putBoolean(KEY_HOME_SLOTS_EXPANDED_25, true).apply()
                saveHomeSlots(list)
                return list
            }
            for (i in 0 until minOf(arr.length(), MAX_PINNED_APPS)) {
                val entry = arr.optString(i, "").trim()
                if (entry.isNotEmpty() && seen.add(entry)) {
                    list[i] = entry
                }
            }
        } catch (_: Exception) {
            return List(MAX_PINNED_APPS) { "" }
        }
        return list
    }

    private fun remapHomeSlotsForColumnChange(oldCols: Int, newCols: Int) {
        val current = getHomeSlots()
        val remapped = MutableList(MAX_PINNED_APPS) { "" }
        val overflow = mutableListOf<String>()

        for (i in 0 until minOf(current.size, oldCols * HOME_ROWS)) {
            val key = current[i]
            if (key.isBlank()) continue
            val row = i / oldCols
            val col = i % oldCols
            if (col < newCols && row < HOME_ROWS) {
                remapped[row * newCols + col] = key
            } else {
                overflow.add(key)
            }
        }
        for (key in overflow) {
            val target = findPreferredEmptyHomeSlotIn(remapped, newCols)
            if (target >= 0) remapped[target] = key
        }
        saveHomeSlots(remapped)
    }

    private fun remapHomeSlotsPage2ForColumnChange(oldCols: Int, newCols: Int) {
        val current = getHomeSlotsForPage(1)
        val remapped = MutableList(MAX_PINNED_APPS) { "" }
        val overflow = mutableListOf<String>()

        for (i in 0 until minOf(current.size, oldCols * HOME_ROWS)) {
            val key = current[i]
            if (key.isBlank()) continue
            val row = i / oldCols
            val col = i % oldCols
            if (col < newCols && row < HOME_ROWS) {
                remapped[row * newCols + col] = key
            } else {
                overflow.add(key)
            }
        }
        for (key in overflow) {
            val target = findPreferredEmptyHomeSlotIn(remapped, newCols)
            if (target >= 0) remapped[target] = key
        }
        setHomeSlotsForPage(1, remapped)
    }

    fun getHomeSlotsForPage(page: Int): List<String> {
        if (page <= 0) return getHomeSlots()
        val raw = prefs.getString(KEY_HOME_SLOTS_PAGE2, null) ?: return List(MAX_PINNED_APPS) { "" }
        val list = MutableList(MAX_PINNED_APPS) { "" }
        val seen = HashSet<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until minOf(arr.length(), MAX_PINNED_APPS)) {
                val entry = arr.optString(i, "").trim()
                if (entry.isNotEmpty() && seen.add(entry)) {
                    list[i] = entry
                }
            }
        } catch (_: Exception) {
            return List(MAX_PINNED_APPS) { "" }
        }
        return list
    }

    fun setHomeSlotsForPage(page: Int, slots: List<String>) {
        if (page <= 0) {
            setHomeSlots(slots)
            return
        }
        val normalized = MutableList(MAX_PINNED_APPS) { "" }
        val seen = HashSet<String>()
        for (i in 0 until minOf(slots.size, MAX_PINNED_APPS)) {
            val entry = slots[i].trim()
            if (entry.isNotEmpty() && seen.add(entry)) {
                normalized[i] = entry
            }
        }
        prefs.edit().putString(KEY_HOME_SLOTS_PAGE2, JSONArray(normalized).toString()).apply()
    }

    fun setHomeSlots(slots: List<String>) {
        val normalized = MutableList(MAX_PINNED_APPS) { "" }
        val seen = HashSet<String>()
        for (i in 0 until minOf(slots.size, MAX_PINNED_APPS)) {
            val entry = slots[i].trim()
            if (entry.isNotEmpty() && seen.add(entry)) {
                normalized[i] = entry
            }
        }
        prefs.edit().putBoolean(KEY_HOME_SLOTS_EXPANDED_25, true).apply()
        saveHomeSlots(normalized)
    }

    fun setHomeSlotAt(slotIndex: Int, itemKey: String, page: Int = 0) {
        val visibleCount = getVisibleHomeSlotCount()
        if (slotIndex !in 0 until visibleCount) return
        val slots = getHomeSlotsForPage(page).toMutableList()
        for (i in slots.indices) {
            if (slots[i] == itemKey) slots[i] = ""
        }
        slots[slotIndex] = itemKey
        setHomeSlotsForPage(page, slots)
    }

    fun moveItemToOtherHomePage(itemKey: String, fromPage: Int, toPage: Int): Boolean {
        if (fromPage == toPage) return false
        val src = getHomeSlotsForPage(fromPage).toMutableList()
        val dst = getHomeSlotsForPage(toPage).toMutableList()
        val srcIdx = src.indexOf(itemKey)
        if (srcIdx < 0) return false
        val emptyTarget = findPreferredEmptyHomeSlot(dst)
        if (emptyTarget < 0) return false
        src[srcIdx] = ""
        for (i in dst.indices) {
            if (dst[i] == itemKey) dst[i] = ""
        }
        dst[emptyTarget] = itemKey
        setHomeSlotsForPage(fromPage, src)
        setHomeSlotsForPage(toPage, dst)
        return true
    }

    private fun saveHomeSlots(slots: List<String>) {
        prefs.edit().putString(KEY_HOME_SLOTS, JSONArray(slots).toString()).apply()
        val compact = slots.filter { it.isNotBlank() }
        prefs.edit().putString(KEY_PINNED_PACKAGES, JSONArray(compact).toString()).apply()
    }

    private fun findPreferredEmptyHomeSlot(slots: List<String>): Int {
        return findPreferredEmptyHomeSlotIn(slots, homeColumns)
    }

    private fun findPreferredEmptyHomeSlotIn(slots: List<String>, cols: Int): Int {
        for (row in (HOME_ROWS - 1) downTo 0) {
            val rowStart = row * cols
            for (col in 0 until cols) {
                val idx = rowStart + col
                if (idx < slots.size && slots[idx].isBlank()) return idx
            }
        }
        return -1
    }

    fun shiftHomeKey(itemKey: String, delta: Int, page: Int = 0): Boolean {
        val visibleCount = getVisibleHomeSlotCount()
        val slots = getHomeSlotsForPage(page).toMutableList()
        val idx = slots.indexOf(itemKey)
        if (idx !in 0 until visibleCount) return false
        val target = (idx + delta).coerceIn(0, visibleCount - 1)
        if (target == idx) return false
        val temp = slots[target]
        slots[target] = slots[idx]
        slots[idx] = temp
        setHomeSlotsForPage(page, slots)
        return true
    }

    fun moveHomeKeyToTop(itemKey: String, page: Int = 0): Boolean {
        val visibleCount = getVisibleHomeSlotCount()
        val slots = getHomeSlotsForPage(page).toMutableList()
        val idx = slots.indexOf(itemKey)
        if (idx <= 0 || idx >= visibleCount) return false
        val temp = slots[0]
        slots[0] = slots[idx]
        slots[idx] = temp
        setHomeSlotsForPage(page, slots)
        return true
    }

    private fun loadLegacyPinnedPackages(): List<String> {
        val raw = prefs.getString(KEY_PINNED_PACKAGES, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val entry = arr.optString(i)
                if (entry.isNotBlank() && entry !in list) list.add(entry)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    // Backward-compatible Pinned Home Items helpers (app packages + "folder:<id>")
    fun getPinnedPackages(): List<String> = getHomeSlots().filter { it.isNotBlank() }

    fun isPackagePinned(packageName: String): Boolean =
        packageName in getHomeSlots() || (enableSecondHomePage && packageName in getHomeSlotsForPage(1))

    fun togglePinPackage(packageName: String, page: Int = 0): Boolean {
        val slots0 = getHomeSlotsForPage(0).toMutableList()
        val slots1 = getHomeSlotsForPage(1).toMutableList()
        val idx0 = slots0.indexOf(packageName)
        val idx1 = slots1.indexOf(packageName)
        if (idx0 >= 0 || idx1 >= 0) {
            if (idx0 >= 0) {
                slots0[idx0] = ""
                setHomeSlotsForPage(0, slots0)
            }
            if (idx1 >= 0) {
                slots1[idx1] = ""
                setHomeSlotsForPage(1, slots1)
            }
            return false
        }
        val targetSlots = getHomeSlotsForPage(page).toMutableList()
        val emptyIdx = findPreferredEmptyHomeSlot(targetSlots)
        if (emptyIdx >= 0) {
            targetSlots[emptyIdx] = packageName
        } else {
            targetSlots[MAX_PINNED_APPS - 1] = packageName
        }
        setHomeSlotsForPage(page, targetSlots)
        return true
    }

    fun setPinnedPackages(packages: List<String>) {
        val desired = packages.distinct().take(MAX_PINNED_APPS)
        val slots = getHomeSlots().toMutableList()
        // Remove keys that are no longer desired
        for (i in slots.indices) {
            if (slots[i].isNotBlank() && slots[i] !in desired) {
                slots[i] = ""
            }
        }
        // Add newly selected keys into preferred empty slots
        for (key in desired) {
            if (key !in slots) {
                val emptyIdx = findPreferredEmptyHomeSlot(slots)
                if (emptyIdx >= 0) {
                    slots[emptyIdx] = key
                }
            }
        }
        saveHomeSlots(slots)
    }

    private fun savePinnedPackages(packages: List<String>) {
        setPinnedPackages(packages)
    }

    // Widget Stack (Speed Dial Contacts, Modes & Routines, Enabled Pages)
    fun getSpeedDialContacts(): List<SpeedDialContact?> {
        val raw = prefs.getString(KEY_SPEED_DIAL_CONTACTS, "[]") ?: "[]"
        val result = MutableList<SpeedDialContact?>(4) { null }
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val idx = obj.optInt("slotIndex", i)
                val name = obj.optString("name", "").trim()
                val phone = obj.optString("phone", "").trim()
                if (idx in 0..3 && name.isNotEmpty() && phone.isNotEmpty()) {
                    result[idx] = SpeedDialContact(slotIndex = idx, name = name, phone = phone)
                }
            }
        } catch (_: Exception) {
            return List(4) { null }
        }
        return result
    }

    fun setSpeedDialContact(slotIndex: Int, name: String, phone: String) {
        if (slotIndex !in 0..3) return
        val list = getSpeedDialContacts().toMutableList()
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        list[slotIndex] = if (cleanName.isNotEmpty() && cleanPhone.isNotEmpty()) {
            SpeedDialContact(slotIndex, cleanName, cleanPhone)
        } else {
            null
        }
        saveSpeedDialContacts(list)
    }

    fun clearSpeedDialContact(slotIndex: Int) {
        if (slotIndex !in 0..3) return
        val list = getSpeedDialContacts().toMutableList()
        list[slotIndex] = null
        saveSpeedDialContacts(list)
    }

    private fun saveSpeedDialContacts(list: List<SpeedDialContact?>) {
        val arr = JSONArray()
        list.forEachIndexed { idx, contact ->
            if (contact != null) {
                arr.put(
                    JSONObject().apply {
                        put("slotIndex", idx)
                        put("name", contact.name)
                        put("phone", contact.phone)
                    }
                )
            }
        }
        prefs.edit().putString(KEY_SPEED_DIAL_CONTACTS, arr.toString()).apply()
    }

    fun getRoutineTiles(): List<RoutineTile> {
        val defaults = listOf(
            RoutineTile(0, RoutineActionType.SAMSUNG_MODES.defaultLabel, RoutineActionType.SAMSUNG_MODES),
            RoutineTile(1, RoutineActionType.SLEEP_DND.defaultLabel, RoutineActionType.SLEEP_DND),
            RoutineTile(2, RoutineActionType.WIFI_PANEL.defaultLabel, RoutineActionType.WIFI_PANEL),
            RoutineTile(3, RoutineActionType.RECENT_SCREENSHOTS.defaultLabel, RoutineActionType.RECENT_SCREENSHOTS)
        )
        val raw = prefs.getString(KEY_ROUTINE_TILES, null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val result = defaults.toMutableList()
            for (i in 0 until minOf(arr.length(), 4)) {
                val obj = arr.optJSONObject(i) ?: continue
                val action = RoutineActionType.fromId(obj.optString("actionId"))
                val label = obj.optString("label", action.defaultLabel).trim().ifEmpty { action.defaultLabel }
                result[i] = RoutineTile(i, label, action)
            }
            result
        } catch (_: Exception) {
            defaults
        }
    }

    fun updateRoutineTile(slotIndex: Int, action: RoutineActionType, customLabel: String? = null) {
        if (slotIndex !in 0..3) return
        val current = getRoutineTiles().toMutableList()
        val finalLabel = customLabel?.trim().takeUnless { it.isNullOrEmpty() } ?: action.defaultLabel
        current[slotIndex] = RoutineTile(slotIndex, finalLabel, action)
        val arr = JSONArray()
        current.forEach { tile ->
            arr.put(
                JSONObject().apply {
                    put("slotIndex", tile.slotIndex)
                    put("label", tile.label)
                    put("actionId", tile.action.id)
                }
            )
        }
        prefs.edit().putString(KEY_ROUTINE_TILES, arr.toString()).apply()
    }

    fun isWidgetStackPageEnabled(page: WidgetStackPage): Boolean {
        return when (page) {
            WidgetStackPage.GOOGLE_SEARCH -> showGoogleSearchWidget
            WidgetStackPage.SPEED_DIAL -> prefs.getBoolean(KEY_STACK_SPEED_DIAL, true)
            WidgetStackPage.ROUTINES -> prefs.getBoolean(KEY_STACK_ROUTINES, true)
            WidgetStackPage.SYSTEM_WIDGETS -> getPinnedWidgets().isNotEmpty()
        }
    }

    fun setWidgetStackPageEnabled(page: WidgetStackPage, enabled: Boolean) {
        when (page) {
            WidgetStackPage.GOOGLE_SEARCH -> showGoogleSearchWidget = enabled
            WidgetStackPage.SPEED_DIAL -> prefs.edit().putBoolean(KEY_STACK_SPEED_DIAL, enabled).apply()
            WidgetStackPage.ROUTINES -> prefs.edit().putBoolean(KEY_STACK_ROUTINES, enabled).apply()
            WidgetStackPage.SYSTEM_WIDGETS -> Unit
        }
    }

    fun getActiveWidgetStackPages(): List<WidgetStackPage> {
        val list = mutableListOf<WidgetStackPage>()
        if (showGoogleSearchWidget) list.add(WidgetStackPage.GOOGLE_SEARCH)
        if (prefs.getBoolean(KEY_STACK_SPEED_DIAL, true)) list.add(WidgetStackPage.SPEED_DIAL)
        if (prefs.getBoolean(KEY_STACK_ROUTINES, true)) list.add(WidgetStackPage.ROUTINES)
        if (getPinnedWidgets().any { it.zone == WidgetPlacementZone.STACK }) {
            list.add(WidgetStackPage.SYSTEM_WIDGETS)
        }
        if (list.isEmpty()) list.add(WidgetStackPage.SPEED_DIAL)
        return list
    }

    // Smart Flower / Shaped App Cluster Widget (7 slots)
    var flowerShape: FlowerShape
        get() = FlowerShape.fromId(prefs.getString(KEY_FLOWER_SHAPE, FlowerShape.FLOWER.id))
        set(value) {
            prefs.edit().putString(KEY_FLOWER_SHAPE, value.id).apply()
        }

    var flowerZone: WidgetPlacementZone
        get() = WidgetPlacementZone.fromId(prefs.getString(KEY_FLOWER_ZONE, WidgetPlacementZone.OFF.id), WidgetPlacementZone.OFF)
        set(value) {
            prefs.edit().putString(KEY_FLOWER_ZONE, value.id).apply()
        }

    fun getFlowerPackages(): List<String> {
        val raw = prefs.getString(KEY_FLOWER_PACKAGES, "[]") ?: "[]"
        val list = MutableList(7) { "" }
        try {
            val arr = JSONArray(raw)
            for (i in 0 until minOf(arr.length(), 7)) {
                list[i] = arr.optString(i, "").trim()
            }
        } catch (_: Exception) {
            return List(7) { "" }
        }
        return list
    }

    fun setFlowerPackage(slotIndex: Int, packageName: String) {
        if (slotIndex !in 0 until 7) return
        val list = getFlowerPackages().toMutableList()
        list[slotIndex] = packageName.trim()
        prefs.edit().putString(KEY_FLOWER_PACKAGES, JSONArray(list).toString()).apply()
    }

    // Smart Folders
    fun getFolders(): List<LauncherFolder> {
        val raw = prefs.getString(KEY_FOLDERS, "[]") ?: "[]"
        val list = mutableListOf<LauncherFolder>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val pkgArr = obj.optJSONArray("packages")
                val pkgs = mutableListOf<String>()
                if (pkgArr != null) {
                    for (j in 0 until pkgArr.length()) {
                        val p = pkgArr.optString(j)
                        if (p.isNotBlank() && p !in pkgs) pkgs.add(p)
                    }
                }
                    val colorHex = obj.optString("colorHex", "").trim()
                    list.add(LauncherFolder(id = id, name = name, packages = pkgs, colorHex = colorHex))
                }
            } catch (_: Exception) {
                return emptyList()
            }
            return list
        }

        fun createFolder(name: String, initialPackages: List<String>, pinToHome: Boolean = true, colorHex: String = ""): LauncherFolder {
            val folder = LauncherFolder(
                id = UUID.randomUUID().toString().take(8),
                name = name.trim().ifEmpty { "Folder" },
                packages = initialPackages.distinct(),
                colorHex = colorHex
            )
            saveFolders(getFolders() + folder)
            if (pinToHome) {
                val key = "${HomeDockItem.FOLDER_PREFIX}${folder.id}"
                val pinned = getPinnedPackages().toMutableList()
                if (key !in pinned) {
                    if (pinned.size >= MAX_PINNED_APPS) pinned.removeAt(pinned.lastIndex)
                    pinned.add(key)
                    savePinnedPackages(pinned)
                }
            }
            return folder
        }

        fun updateFolder(updated: LauncherFolder) {
            val list = getFolders().map { if (it.id == updated.id) updated else it }
            saveFolders(list)
        }

        fun deleteFolder(folderId: String) {
            saveFolders(getFolders().filterNot { it.id == folderId })
            val key = "${HomeDockItem.FOLDER_PREFIX}$folderId"
            val pinned = getPinnedPackages().toMutableList()
            if (pinned.remove(key)) {
                savePinnedPackages(pinned)
            }
            val p2 = getHomeSlotsForPage(1).toMutableList()
            var changed2 = false
            for (i in p2.indices) {
                if (p2[i] == key) {
                    p2[i] = ""
                    changed2 = true
                }
            }
            if (changed2) setHomeSlotsForPage(1, p2)
        }

        private fun saveFolders(list: List<LauncherFolder>) {
            val arr = JSONArray()
            list.forEach { f ->
                arr.put(
                    JSONObject().apply {
                        put("id", f.id)
                        put("name", f.name)
                        put("packages", JSONArray(f.packages))
                        if (f.colorHex.isNotBlank()) put("colorHex", f.colorHex)
                    }
                )
            }
            prefs.edit().putString(KEY_FOLDERS, arr.toString()).apply()
        }

    // Pinned Android System Widgets
    fun getPinnedWidgets(): List<PinnedWidgetEntry> {
        val raw = prefs.getString(KEY_PINNED_WIDGETS, "[]") ?: "[]"
        val list = mutableListOf<PinnedWidgetEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", -1)
                if (id < 0) continue
                val label = obj.optString("label", "Widget")
                val heightDp = obj.optInt("heightDp", 120).coerceIn(72, 340)
                val zone = WidgetPlacementZone.fromId(obj.optString("zone"), WidgetPlacementZone.STACK)
                list.add(PinnedWidgetEntry(appWidgetId = id, label = label, heightDp = heightDp, zone = zone))
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    fun addPinnedWidget(entry: PinnedWidgetEntry) {
        val updated = getPinnedWidgets().filterNot { it.appWidgetId == entry.appWidgetId } + entry
        savePinnedWidgets(updated)
    }

    fun removePinnedWidget(appWidgetId: Int) {
        savePinnedWidgets(getPinnedWidgets().filterNot { it.appWidgetId == appWidgetId })
    }

    fun updatePinnedWidgetHeight(appWidgetId: Int, heightDp: Int) {
        val updated = getPinnedWidgets().map {
            if (it.appWidgetId == appWidgetId) it.copy(heightDp = heightDp.coerceIn(72, 340)) else it
        }
        savePinnedWidgets(updated)
    }

    fun updatePinnedWidgetZone(appWidgetId: Int, zone: WidgetPlacementZone) {
        val updated = getPinnedWidgets().map {
            if (it.appWidgetId == appWidgetId) it.copy(zone = zone) else it
        }
        savePinnedWidgets(updated)
    }

    private fun savePinnedWidgets(list: List<PinnedWidgetEntry>) {
        val arr = JSONArray()
        list.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("id", w.appWidgetId)
                    put("label", w.label)
                    put("heightDp", w.heightDp)
                    put("zone", w.zone.id)
                }
            )
        }
        prefs.edit().putString(KEY_PINNED_WIDGETS, arr.toString()).apply()
    }

    // Recent Apps tracking
    fun recordAppLaunch(packageName: String) {
        val current = getRecentPackages().toMutableList()
        current.remove(packageName)
        current.add(0, packageName)
        prefs.edit().putString(KEY_RECENT_PACKAGES, JSONArray(current.take(8)).toString()).apply()
    }

    fun getRecentPackages(): List<String> {
        val raw = prefs.getString(KEY_RECENT_PACKAGES, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val pkg = arr.optString(i)
                if (pkg.isNotBlank()) list.add(pkg)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    // Custom App Rename
    fun getCustomAppLabels(): Map<String, String> {
        val raw = prefs.getString(KEY_CUSTOM_APP_LABELS, "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val lbl = obj.optString(pkg)
                if (lbl.isNotBlank()) map[pkg] = lbl
            }
        } catch (_: Exception) {
            return emptyMap()
        }
        return map
    }

    fun setCustomAppLabel(packageName: String, customLabel: String?) {
        val map = getCustomAppLabels().toMutableMap()
        val cleaned = customLabel?.trim().orEmpty()
        if (cleaned.isEmpty()) map.remove(packageName) else map[packageName] = cleaned
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_CUSTOM_APP_LABELS, obj.toString()).apply()
    }

    // Per-App Lock
    fun getLockedPackages(): Set<String> =
        prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun isPackageLocked(packageName: String): Boolean = packageName in getLockedPackages()

    fun setPackageLocked(packageName: String, locked: Boolean) {
        val current = getLockedPackages().toMutableSet()
        if (locked) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, current).apply()
    }

    // Categories (Core + Custom + Order + Rename/Icon Overrides + Hidden)
    fun getCoreCategories(): List<LauncherCategory> = listOf(
        LauncherCategory("social", "Social", CategoryIcons.KEY_SOCIAL, isCustom = false),
        LauncherCategory("games", "Games", CategoryIcons.KEY_GAMES, isCustom = false),
        LauncherCategory("tools", "Tools", CategoryIcons.KEY_TOOLS, isCustom = false),
        LauncherCategory("media", "Media", CategoryIcons.KEY_MEDIA, isCustom = false),
        LauncherCategory("finance", "Finance", CategoryIcons.KEY_FINANCE, isCustom = false)
    )

    fun getCustomCategories(): List<LauncherCategory> {
        val raw = prefs.getString(KEY_CUSTOM_CATEGORIES, "[]") ?: "[]"
        val list = mutableListOf<LauncherCategory>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val iconKey = obj.optString("iconKey", CategoryIcons.KEY_STAR)
                val kwArr = obj.optJSONArray("keywords")
                val keywords = mutableListOf<String>()
                if (kwArr != null) {
                    for (j in 0 until kwArr.length()) {
                        val kw = kwArr.optString(j)
                        if (kw.isNotBlank()) keywords.add(kw)
                    }
                }
                list.add(
                    LauncherCategory(
                        id = id,
                        name = name,
                        iconKey = iconKey,
                        isCustom = true,
                        keywords = keywords
                    )
                )
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    private fun getCategoryMetaOverrides(): Map<String, Pair<String, String>> {
        val raw = prefs.getString(KEY_CATEGORY_META_OVERRIDES, "{}") ?: "{}"
        val map = mutableMapOf<String, Pair<String, String>>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val entry = obj.optJSONObject(id) ?: continue
                map[id] = Pair(entry.optString("name", ""), entry.optString("iconKey", ""))
            }
        } catch (_: Exception) {
            return emptyMap()
        }
        return map
    }

    fun updateCategoryAppearance(categoryId: String, newName: String, newIconKey: String) {
        val cleanedName = newName.trim()
        if (cleanedName.isEmpty()) return

        val customList = getCustomCategories()
        if (customList.any { it.id == categoryId }) {
            val updated = customList.map {
                if (it.id == categoryId) it.copy(name = cleanedName, iconKey = newIconKey) else it
            }
            saveCustomCategories(updated)
        } else {
            val raw = prefs.getString(KEY_CATEGORY_META_OVERRIDES, "{}") ?: "{}"
            val root = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
            root.put(
                categoryId,
                JSONObject().apply {
                    put("name", cleanedName)
                    put("iconKey", newIconKey)
                }
            )
            prefs.edit().putString(KEY_CATEGORY_META_OVERRIDES, root.toString()).apply()
        }
    }

    fun getHiddenCategoryIds(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_CATEGORIES, emptySet())?.toSet() ?: emptySet()

    fun setCategoryHidden(categoryId: String, hidden: Boolean) {
        val set = getHiddenCategoryIds().toMutableSet()
        if (hidden) set.add(categoryId) else set.remove(categoryId)
        prefs.edit().putStringSet(KEY_HIDDEN_CATEGORIES, set).apply()
    }

    fun getCategoryOrder(): List<String> {
        val raw = prefs.getString(KEY_CATEGORY_ORDER, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id.isNotBlank() && id !in list) list.add(id)
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return list
    }

    fun moveCategoryOrder(categoryId: String, delta: Int) {
        val ordered = getAllCategoriesIncludingHidden().map { it.id }.toMutableList()
        val idx = ordered.indexOf(categoryId)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, ordered.lastIndex)
        if (target != idx) {
            val item = ordered.removeAt(idx)
            ordered.add(target, item)
            prefs.edit().putString(KEY_CATEGORY_ORDER, JSONArray(ordered).toString()).apply()
        }
    }

    fun getAllCategoriesIncludingHidden(): List<LauncherCategory> {
        val meta = getCategoryMetaOverrides()
        val hiddenIds = getHiddenCategoryIds()
        val rawAll = (getCoreCategories() + getCustomCategories()).map { cat ->
            val ov = meta[cat.id]
            val finalName = ov?.first?.takeIf { it.isNotBlank() } ?: cat.name
            val finalIcon = ov?.second?.takeIf { it.isNotBlank() } ?: cat.iconKey
            cat.copy(name = finalName, iconKey = finalIcon, isHidden = cat.id in hiddenIds)
        }
        val order = getCategoryOrder()
        if (order.isEmpty()) return rawAll
        val map = rawAll.associateBy { it.id }
        val sorted = mutableListOf<LauncherCategory>()
        order.forEach { id -> map[id]?.let { sorted.add(it) } }
        rawAll.forEach { cat -> if (sorted.none { it.id == cat.id }) sorted.add(cat) }
        return sorted
    }

    fun getAllCategories(): List<LauncherCategory> {
        val visible = getAllCategoriesIncludingHidden().filterNot { it.isHidden }
        return visible.ifEmpty { listOf(getAllCategoriesIncludingHidden().first()) }
    }

    fun addCustomCategory(name: String, iconKey: String): LauncherCategory {
        val trimmed = name.trim()
        val keywords = CategoryIcons.defaultKeywordsForCategoryName(trimmed)
        val newCat = LauncherCategory(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            iconKey = iconKey,
            isCustom = true,
            keywords = keywords
        )
        val updated = getCustomCategories() + newCat
        saveCustomCategories(updated)
        return newCat
    }

    fun removeCustomCategory(categoryId: String) {
        val updated = getCustomCategories().filterNot { it.id == categoryId }
        saveCustomCategories(updated)
        val overrides = getManualCategoryOverrides().toMutableMap()
        val keysToRemove = overrides.filterValues { it == categoryId }.keys
        keysToRemove.forEach { overrides.remove(it) }
        saveManualCategoryOverrides(overrides)
        setCategoryHidden(categoryId, false)
    }

    private fun saveCustomCategories(list: List<LauncherCategory>) {
        val arr = JSONArray()
        list.forEach { cat ->
            val obj = JSONObject().apply {
                put("id", cat.id)
                put("name", cat.name)
                put("iconKey", cat.iconKey)
                put("keywords", JSONArray(cat.keywords))
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_CATEGORIES, arr.toString()).apply()
    }

    fun getManualCategoryOverrides(): Map<String, String> {
        val raw = prefs.getString(KEY_CATEGORY_OVERRIDES, "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val catId = obj.optString(pkg)
                if (catId.isNotBlank()) map[pkg] = catId
            }
        } catch (_: Exception) {
            return emptyMap()
        }
        return map
    }

    fun setAppCategoryOverride(packageName: String, categoryId: String) {
        val map = getManualCategoryOverrides().toMutableMap()
        map[packageName] = categoryId
        saveManualCategoryOverrides(map)
    }

    fun setCategoryApps(categoryId: String, selectedPackages: Set<String>, previousPackages: Set<String>) {
        val map = getManualCategoryOverrides().toMutableMap()
        previousPackages.forEach { pkg ->
            if (pkg !in selectedPackages && map[pkg] == categoryId) {
                map.remove(pkg)
            }
        }
        selectedPackages.forEach { pkg ->
            map[pkg] = categoryId
        }
        saveManualCategoryOverrides(map)
    }

    private fun saveManualCategoryOverrides(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_CATEGORY_OVERRIDES, obj.toString()).apply()
    }

    fun getHiddenPackages(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun setPackageHidden(packageName: String, hidden: Boolean) {
        val current = getHiddenPackages().toMutableSet()
        if (hidden) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_HIDDEN_PACKAGES, current).apply()
        if (hidden) {
            val pinned = getPinnedPackages().toMutableList()
            if (pinned.remove(packageName)) {
                savePinnedPackages(pinned)
            }
        }
    }

    fun setHiddenPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN_PACKAGES, packages.toSet()).apply()
        val pinned = getPinnedPackages().filterNot { it in packages }
        savePinnedPackages(pinned)
    }

    var isLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCK_ENABLED, value).apply()
        }

    var useBiometricUnlock: Boolean
        get() = prefs.getBoolean(KEY_USE_BIOMETRIC, true)
        set(value) {
            prefs.edit().putBoolean(KEY_USE_BIOMETRIC, value).apply()
        }

    fun hasPinSet(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setPin(pin: String) {
        val salt = getOrCreateSalt()
        val hashed = SecurityHelper.hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_HASH, hashed)
            .putBoolean(KEY_LOCK_ENABLED, true)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val stored = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = getOrCreateSalt()
        return SecurityHelper.hashPin(pin, salt) == stored
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_LOCK_ENABLED, false)
            .apply()
    }

    private fun getOrCreateSalt(): String {
        val existing = prefs.getString(KEY_PIN_SALT, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_PIN_SALT, generated).apply()
        return generated
    }

    // Export / Import Backup JSON
    fun exportBackupJson(): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("theme", theme.id)
            put("darkMode", isDarkMode)
            put("transparentScrim", transparentScrim)
            put("transparentWidgets", transparentWidgets)
            put("showGoogleSearchWidget", showGoogleSearchWidget)
            put("weatherCity", weatherCity)
            put("weatherTapAction", weatherTapAction.id)
            put("useFahrenheit", useFahrenheit)
            put("drawerColumns", drawerColumns)
            put("homeColumns", homeColumns)
            put("showNotificationBadges", showNotificationBadges)
            put("lockHomeLayout", lockHomeLayout)
            put("showBottomSearchPill", showBottomSearchPill)
            put("enableSecondHomePage", enableSecondHomePage)
            put("iconShape", iconShape.id)
            put("iconSize", iconSize.id)
            put("iconPackPackage", iconPackPackage)
            put("showAppLabels", showAppLabels)
            put("clockSize", clockSize.id)
            put("clockStyle", clockStyle.id)
            put("timeFormatMode", timeFormatMode.id)
            put("doubleTapAction", doubleTapAction.id)
            put("homeSwipeLeftAction", homeSwipeLeftAction.id)
            put("homeSwipeRightAction", homeSwipeRightAction.id)
            put("twoFingerSwipeAction", twoFingerSwipeAction.id)
            put("quickNotesText", quickNotesText)
            put("homeSlots", JSONArray(getHomeSlots()))
            put("homeSlotsPage2", JSONArray(getHomeSlotsForPage(1)))
            put("pinnedPackages", JSONArray(getPinnedPackages()))
            put("flowerPackages", JSONArray(getFlowerPackages()))
            put("flowerShape", flowerShape.id)
            put("flowerZone", flowerZone.id)
            put("speedDialContacts", JSONArray(prefs.getString(KEY_SPEED_DIAL_CONTACTS, "[]") ?: "[]"))
            put("routineTiles", JSONArray(prefs.getString(KEY_ROUTINE_TILES, "[]") ?: "[]"))
            put("stackSpeedDial", prefs.getBoolean(KEY_STACK_SPEED_DIAL, true))
            put("stackRoutines", prefs.getBoolean(KEY_STACK_ROUTINES, true))
            put("folders", JSONArray(prefs.getString(KEY_FOLDERS, "[]") ?: "[]"))
            put("hiddenPackages", JSONArray(getHiddenPackages().toList()))
            put("lockedPackages", JSONArray(getLockedPackages().toList()))
            put("customCategories", JSONArray(prefs.getString(KEY_CUSTOM_CATEGORIES, "[]") ?: "[]"))
            put("categoryOverrides", JSONObject(prefs.getString(KEY_CATEGORY_OVERRIDES, "{}") ?: "{}"))
            put("categoryOrder", JSONArray(getCategoryOrder()))
            put("hiddenCategories", JSONArray(getHiddenCategoryIds().toList()))
            put("categoryMetaOverrides", JSONObject(prefs.getString(KEY_CATEGORY_META_OVERRIDES, "{}") ?: "{}"))
            put("customAppLabels", JSONObject(prefs.getString(KEY_CUSTOM_APP_LABELS, "{}") ?: "{}"))
        }
        return root.toString(2)
    }

    fun importBackupJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)
            theme = LauncherTheme.fromId(root.optString("theme", theme.id))
            isDarkMode = root.optBoolean("darkMode", theme.isDark)
            transparentScrim = root.optBoolean("transparentScrim", transparentScrim)
            transparentWidgets = root.optBoolean("transparentWidgets", transparentWidgets)
            showGoogleSearchWidget = root.optBoolean("showGoogleSearchWidget", true)
            weatherCity = root.optString("weatherCity", DEFAULT_CITY)
            weatherTapAction = WeatherTapAction.fromId(root.optString("weatherTapAction", weatherTapAction.id))
            useFahrenheit = root.optBoolean("useFahrenheit", false)
            drawerColumns = root.optInt("drawerColumns", 4)
            if (root.has("homeColumns")) {
                prefs.edit().putInt(KEY_HOME_COLUMNS, root.optInt("homeColumns", 4).coerceIn(4, 5)).apply()
            }
            if (root.has("showNotificationBadges")) showNotificationBadges = root.optBoolean("showNotificationBadges", false)
            if (root.has("lockHomeLayout")) lockHomeLayout = root.optBoolean("lockHomeLayout", false)
            if (root.has("showBottomSearchPill")) showBottomSearchPill = root.optBoolean("showBottomSearchPill", false)
            if (root.has("enableSecondHomePage")) enableSecondHomePage = root.optBoolean("enableSecondHomePage", false)
            iconShape = IconShape.fromId(root.optString("iconShape", IconShape.SQUIRCLE.id))
            iconSize = IconSize.fromId(root.optString("iconSize", IconSize.MEDIUM.id))
            iconPackPackage = root.optString("iconPackPackage", "")
            showAppLabels = root.optBoolean("showAppLabels", true)
            clockSize = ClockSize.fromId(root.optString("clockSize", ClockSize.BALANCED.id))
            clockStyle = ClockStyle.fromId(root.optString("clockStyle", ClockStyle.LIGHT.id))
            timeFormatMode = TimeFormatMode.fromId(root.optString("timeFormatMode", TimeFormatMode.SYSTEM.id))
            doubleTapAction = DoubleTapAction.fromId(root.optString("doubleTapAction", DoubleTapAction.LOCK_SCREEN.id))
            homeSwipeLeftAction = HomeSwipeAction.fromId(root.optString("homeSwipeLeftAction"), HomeSwipeAction.OPEN_NOTES)
            homeSwipeRightAction = HomeSwipeAction.fromId(root.optString("homeSwipeRightAction"), HomeSwipeAction.OPEN_VAULT)
            twoFingerSwipeAction = HomeSwipeAction.fromId(root.optString("twoFingerSwipeAction"), HomeSwipeAction.OPEN_VAULT)
            if (root.has("quickNotesText")) quickNotesText = root.optString("quickNotesText", "")
            if (root.has("flowerShape")) flowerShape = FlowerShape.fromId(root.optString("flowerShape"))
            if (root.has("flowerZone")) flowerZone = WidgetPlacementZone.fromId(root.optString("flowerZone"), WidgetPlacementZone.OFF)
            root.optJSONArray("flowerPackages")?.let { arr ->
                prefs.edit().putString(KEY_FLOWER_PACKAGES, arr.toString()).apply()
            }

            if (root.has("stackSpeedDial")) {
                prefs.edit().putBoolean(KEY_STACK_SPEED_DIAL, root.optBoolean("stackSpeedDial", true)).apply()
            }
            if (root.has("stackRoutines")) {
                prefs.edit().putBoolean(KEY_STACK_ROUTINES, root.optBoolean("stackRoutines", true)).apply()
            }
            root.optJSONArray("speedDialContacts")?.let { arr ->
                prefs.edit().putString(KEY_SPEED_DIAL_CONTACTS, arr.toString()).apply()
            }
            root.optJSONArray("routineTiles")?.let { arr ->
                prefs.edit().putString(KEY_ROUTINE_TILES, arr.toString()).apply()
            }

            val homeSlotsArr = root.optJSONArray("homeSlots")
            if (homeSlotsArr != null) {
                val slots = mutableListOf<String>()
                for (i in 0 until homeSlotsArr.length()) {
                    slots.add(homeSlotsArr.optString(i, ""))
                }
                setHomeSlots(slots)
            } else {
                root.optJSONArray("pinnedPackages")?.let { arr ->
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val pkg = arr.optString(i)
                        if (pkg.isNotBlank()) list.add(pkg)
                    }
                    setPinnedPackages(list)
                }
            }
            root.optJSONArray("homeSlotsPage2")?.let { arr ->
                val slots2 = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    slots2.add(arr.optString(i, ""))
                }
                setHomeSlotsForPage(1, slots2)
            }
            root.optJSONArray("folders")?.let { arr ->
                prefs.edit().putString(KEY_FOLDERS, arr.toString()).apply()
            }
            root.optJSONArray("hiddenPackages")?.let { arr ->
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val pkg = arr.optString(i)
                    if (pkg.isNotBlank()) set.add(pkg)
                }
                setHiddenPackages(set)
            }
            root.optJSONArray("lockedPackages")?.let { arr ->
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val pkg = arr.optString(i)
                    if (pkg.isNotBlank()) set.add(pkg)
                }
                prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, set).apply()
            }
            root.optJSONArray("customCategories")?.let { arr ->
                prefs.edit().putString(KEY_CUSTOM_CATEGORIES, arr.toString()).apply()
            }
            root.optJSONObject("categoryOverrides")?.let { obj ->
                prefs.edit().putString(KEY_CATEGORY_OVERRIDES, obj.toString()).apply()
            }
            root.optJSONArray("categoryOrder")?.let { arr ->
                prefs.edit().putString(KEY_CATEGORY_ORDER, arr.toString()).apply()
            }
            root.optJSONArray("hiddenCategories")?.let { arr ->
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) set.add(id)
                }
                prefs.edit().putStringSet(KEY_HIDDEN_CATEGORIES, set).apply()
            }
            root.optJSONObject("categoryMetaOverrides")?.let { obj ->
                prefs.edit().putString(KEY_CATEGORY_META_OVERRIDES, obj.toString()).apply()
            }
            root.optJSONObject("customAppLabels")?.let { obj ->
                prefs.edit().putString(KEY_CUSTOM_APP_LABELS, obj.toString()).apply()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val PREFS_NAME = "lumen_launcher_prefs"
        const val DEFAULT_CITY = "Gujranwala"
        const val HOME_ROWS = 5
        const val MAX_PINNED_APPS = 25

        private const val KEY_THEME = "theme_id"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_WALLPAPER_MODE = "wallpaper_mode"
        private const val KEY_TRANSPARENT_SCRIM = "transparent_scrim"
        private const val KEY_TRANSPARENT_WIDGETS = "transparent_widgets"
        private const val KEY_SHOW_GOOGLE_SEARCH = "show_google_search"
        private const val KEY_WEATHER_TAP_ACTION = "weather_tap_action"
        private const val KEY_WEATHER_CITY = "weather_city"
        private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_DRAWER_COLUMNS = "drawer_columns"
        private const val KEY_HOME_COLUMNS = "home_columns"
        private const val KEY_SHOW_NOTIFICATION_BADGES = "show_notification_badges"
        private const val KEY_LOCK_HOME_LAYOUT = "lock_home_layout"
        private const val KEY_SHOW_BOTTOM_SEARCH_PILL = "show_bottom_search_pill"
        private const val KEY_ENABLE_SECOND_HOME_PAGE = "enable_second_home_page"
        private const val KEY_ICON_SHAPE = "icon_shape"
        private const val KEY_ICON_SIZE = "icon_size"
        private const val KEY_ICON_PACK_PKG = "icon_pack_pkg"
        private const val KEY_SHOW_LABELS = "show_labels"
        private const val KEY_CLOCK_SIZE = "clock_size"
        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_TIME_FORMAT = "time_format"
        private const val KEY_DOUBLE_TAP_ACTION = "double_tap_action"
        private const val KEY_HOME_SWIPE_LEFT = "home_swipe_left"
        private const val KEY_HOME_SWIPE_RIGHT = "home_swipe_right"
        private const val KEY_TWO_FINGER_SWIPE = "two_finger_swipe"
        private const val KEY_QUICK_NOTES = "quick_notes"
        private const val KEY_HOME_SLOTS = "home_slots_v2"
        private const val KEY_HOME_SLOTS_PAGE2 = "home_slots_page2_v1"
        private const val KEY_HOME_SLOTS_EXPANDED_25 = "home_slots_expanded_25"
        private const val KEY_PINNED_PACKAGES = "pinned_packages"
        private const val KEY_FLOWER_PACKAGES = "flower_packages"
        private const val KEY_FLOWER_SHAPE = "flower_shape"
        private const val KEY_FLOWER_ZONE = "flower_zone"
        private const val KEY_SPEED_DIAL_CONTACTS = "speed_dial_contacts"
        private const val KEY_ROUTINE_TILES = "routine_tiles"
        private const val KEY_STACK_SPEED_DIAL = "stack_speed_dial"
        private const val KEY_STACK_ROUTINES = "stack_routines"
        private const val KEY_FOLDERS = "smart_folders"
        private const val KEY_PINNED_WIDGETS = "pinned_widgets"
        private const val KEY_RECENT_PACKAGES = "recent_packages"
        private const val KEY_CUSTOM_APP_LABELS = "custom_app_labels"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_CACHED_WEATHER_CITY = "cached_weather_city"
        private const val KEY_CACHED_WEATHER_TEMP = "cached_weather_temp"
        private const val KEY_CACHED_WEATHER_FEELS = "cached_weather_feels"
        private const val KEY_CACHED_WEATHER_HIGH = "cached_weather_high"
        private const val KEY_CACHED_WEATHER_LOW = "cached_weather_low"
        private const val KEY_CACHED_WEATHER_CODE = "cached_weather_code"
        private const val KEY_CACHED_WEATHER_COND = "cached_weather_cond"
        private const val KEY_CACHED_WEATHER_TIME = "cached_weather_time"
        private const val KEY_CUSTOM_CATEGORIES = "custom_categories"
        private const val KEY_CATEGORY_OVERRIDES = "category_overrides"
        private const val KEY_CATEGORY_ORDER = "category_order"
        private const val KEY_HIDDEN_CATEGORIES = "hidden_categories"
        private const val KEY_CATEGORY_META_OVERRIDES = "category_meta_overrides"
        private const val KEY_HIDDEN_PACKAGES = "hidden_packages"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_USE_BIOMETRIC = "use_biometric"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
    }
}
