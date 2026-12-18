package com.lumen.launcher.model

import android.graphics.drawable.Drawable

data class AppInfo(
    val label: String,
    val originalLabel: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable?,
    val androidCategory: Int,
    val isSystemApp: Boolean,
    val isSecureProfile: Boolean = false,
    val uniqueKey: String = packageName
)

data class LauncherCategory(
    val id: String,
    val name: String,
    val iconKey: String,
    val isCustom: Boolean = false,
    val keywords: List<String> = emptyList(),
    val isHidden: Boolean = false
)

data class LauncherFolder(
    val id: String,
    val name: String,
    val packages: List<String>,
    val colorHex: String = ""
)

data class PhoneContact(
    val id: String,
    val name: String,
    val phone: String,
    val normalizedPhone: String
)

sealed class HomeDockItem {
    data class AppEntry(val app: AppInfo) : HomeDockItem()
    data class FolderEntry(val folder: LauncherFolder, val apps: List<AppInfo>) : HomeDockItem()
    data class EmptySlot(val slotIndex: Int) : HomeDockItem()

    val itemKey: String
        get() = when (this) {
            is AppEntry -> app.uniqueKey
            is FolderEntry -> "$FOLDER_PREFIX${folder.id}"
            is EmptySlot -> ""
        }

    companion object {
        const val FOLDER_PREFIX = "folder:"
    }
}

data class SpeedDialContact(
    val slotIndex: Int,
    val name: String,
    val phone: String
)

enum class RoutineActionType(
    val id: String,
    val defaultLabel: String,
    val subtitle: String
) {
    RECENT_SCREENSHOTS("recent_screenshots", "Screenshots", "Latest captures"),
    SAMSUNG_MODES("samsung_modes", "Modes & Routines", "Open Routines"),
    SLEEP_DND("sleep_dnd", "Sleep / DND", "Do Not Disturb"),
    SILENT_MODE("silent_mode", "Silent / Sound", "Sound & Vibrate"),
    WIFI_PANEL("wifi_panel", "Wi-Fi", "Quick toggle"),
    BLUETOOTH_SETTINGS("bluetooth", "Bluetooth", "Paired devices"),
    WORK_FOCUS("work_focus", "Work Mode", "Focus & Apps"),
    CAMERA_QUICK("camera_quick", "Camera", "Quick snap"),
    BATTERY_CARE("battery_care", "Device Care", "Battery & RAM"),
    FLASHLIGHT_DISPLAY("display_settings", "Display", "Brightness & Eye"),
    TORCH_FLASHLIGHT("torch_flashlight", "Flashlight", "Torch ON / OFF"),
    NOTIFICATIONS("notifications", "Notifications", "Pull down shade");

    companion object {
        fun fromId(id: String?): RoutineActionType =
            entries.firstOrNull { it.id == id } ?: SAMSUNG_MODES
    }
}

data class RoutineTile(
    val slotIndex: Int,
    val label: String,
    val action: RoutineActionType
)

enum class WidgetStackPage(val id: String, val title: String) {
    GOOGLE_SEARCH("google_search", "Google Search"),
    SPEED_DIAL("speed_dial", "Speed Dial"),
    ROUTINES("routines", "Modes & Routines"),
    SYSTEM_WIDGETS("system_widgets", "Android Widgets");

    companion object {
        fun fromId(id: String?): WidgetStackPage? = entries.firstOrNull { it.id == id }
    }
}

enum class FlowerShape(val id: String, val displayName: String) {
    FLOWER("flower", "Flower Petals"),
    HEXAGON("hexagon", "Honeycomb"),
    RING("ring", "Open Ring");

    companion object {
        fun fromId(id: String?): FlowerShape =
            entries.firstOrNull { it.id == id } ?: FLOWER
    }
}

enum class WidgetPlacementZone(val id: String, val displayName: String) {
    OFF("off", "Off"),
    STACK("stack", "Inside Widget Stack"),
    TOP("top", "Top (Below Clock)"),
    MIDDLE("middle", "Middle (Above Apps)"),
    BOTTOM("bottom", "Bottom (Below Apps)");

    companion object {
        fun fromId(id: String?, default: WidgetPlacementZone = STACK): WidgetPlacementZone =
            entries.firstOrNull { it.id == id } ?: default
    }
}

data class PinnedWidgetEntry(
    val appWidgetId: Int,
    val label: String,
    val heightDp: Int = 120,
    val zone: WidgetPlacementZone = WidgetPlacementZone.STACK
)

data class IconPackInfo(
    val packageName: String,
    val label: String
)

enum class LauncherTheme(val id: String, val displayName: String, val isDark: Boolean) {
    AMOLED_DARK("amoled_dark", "AMOLED Dark", true),
    LIGHT("light", "Light", false),
    MINIMAL_GREY("minimal_grey", "Minimal Grey", true);

    companion object {
        fun fromId(id: String?): LauncherTheme =
            entries.firstOrNull { it.id == id } ?: AMOLED_DARK
    }
}

enum class WallpaperMode(val id: String) {
    THEME_SOLID("theme_solid"),
    SYSTEM("system"),
    CUSTOM_IMAGE("custom_image");

    companion object {
        fun fromId(id: String?): WallpaperMode =
            entries.firstOrNull { it.id == id } ?: THEME_SOLID
    }
}

enum class IconShape(val id: String, val displayName: String) {
    ORIGINAL("original", "Original"),
    CIRCLE("circle", "Circle"),
    SQUIRCLE("squircle", "Rounded");

    companion object {
        fun fromId(id: String?): IconShape =
            entries.firstOrNull { it.id == id } ?: SQUIRCLE
    }
}

enum class IconSize(val id: String, val displayName: String, val dpSize: Int) {
    SMALL("small", "Small", 42),
    MEDIUM("medium", "Medium", 48),
    LARGE("large", "Large", 56);

    companion object {
        fun fromId(id: String?): IconSize =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class ClockSize(val id: String, val displayName: String, val spSize: Float) {
    COMPACT("compact", "Compact", 40f),
    BALANCED("balanced", "Balanced", 50f),
    LARGE("large", "Large", 62f);

    companion object {
        fun fromId(id: String?): ClockSize =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class ClockStyle(val id: String, val displayName: String) {
    LIGHT("light", "Clean Light"),
    BOLD("bold", "Modern Bold"),
    MONO("mono", "Tech Mono");

    companion object {
        fun fromId(id: String?): ClockStyle =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class TimeFormatMode(val id: String, val displayName: String) {
    SYSTEM("system", "System Default"),
    H12("h12", "12-Hour"),
    H24("h24", "24-Hour");

    companion object {
        fun fromId(id: String?): TimeFormatMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class DoubleTapAction(val id: String, val displayName: String) {
    NONE("none", "Off"),
    LOCK_SCREEN("lock_screen", "Lock Screen"),
    OPEN_SEARCH("open_search", "Open Search"),
    OPEN_VAULT("open_vault", "Hidden Apps"),
    OPEN_NOTES("open_notes", "Quick Notes");

    companion object {
        fun fromId(id: String?): DoubleTapAction =
            entries.firstOrNull { it.id == id } ?: LOCK_SCREEN
    }
}

enum class HomeSwipeAction(val id: String, val displayName: String) {
    NONE("none", "Off"),
    OPEN_NOTES("open_notes", "Quick Notes"),
    OPEN_VAULT("open_vault", "Hidden Vault"),
    OPEN_SEARCH("open_search", "App Search"),
    OPEN_DRAWER("open_drawer", "App Drawer"),
    OPEN_WEATHER("open_weather", "Weather App"),
    EXPAND_NOTIFICATIONS("expand_notifications", "Notifications");

    companion object {
        fun fromId(id: String?, default: HomeSwipeAction = NONE): HomeSwipeAction =
            entries.firstOrNull { it.id == id } ?: default
    }
}

enum class WeatherTapAction(val id: String, val displayName: String) {
    APP_FIRST("app_first", "Open Weather App (Samsung / System)"),
    REFRESH_ONLY("refresh_only", "Refresh Weather Only");

    companion object {
        fun fromId(id: String?): WeatherTapAction =
            entries.firstOrNull { it.id == id } ?: APP_FIRST
    }
}

data class WeatherData(
    val city: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val highC: Double,
    val lowC: Double,
    val weatherCode: Int,
    val conditionLabel: String,
    val updatedAtMillis: Long
)
