package com.lumen.launcher.util

import com.lumen.launcher.R

data class CategoryIconOption(
    val key: String,
    val label: String,
    val drawableRes: Int
)

object CategoryIcons {

    const val KEY_SOCIAL = "social"
    const val KEY_GAMES = "games"
    const val KEY_TOOLS = "tools"
    const val KEY_MEDIA = "media"
    const val KEY_FINANCE = "finance"
    const val KEY_SHOPPING = "shopping"
    const val KEY_WORK = "work"
    const val KEY_HEALTH = "health"
    const val KEY_EDUCATION = "education"
    const val KEY_TRAVEL = "travel"
    const val KEY_FOOD = "food"
    const val KEY_NEWS = "news"
    const val KEY_PHOTO = "photo"
    const val KEY_MUSIC = "music"
    const val KEY_HOME = "home"
    const val KEY_SECURITY = "security"
    const val KEY_CODE = "code"
    const val KEY_FITNESS = "fitness"
    const val KEY_COMPASS = "compass"
    const val KEY_STAR = "star"

    val pickerOptions: List<CategoryIconOption> = listOf(
        CategoryIconOption(KEY_SHOPPING, "Shopping", R.drawable.ic_cat_shopping),
        CategoryIconOption(KEY_WORK, "Work", R.drawable.ic_cat_work),
        CategoryIconOption(KEY_HEALTH, "Health", R.drawable.ic_cat_health),
        CategoryIconOption(KEY_EDUCATION, "Study", R.drawable.ic_cat_education),
        CategoryIconOption(KEY_TRAVEL, "Travel", R.drawable.ic_cat_travel),
        CategoryIconOption(KEY_FOOD, "Food", R.drawable.ic_cat_food),
        CategoryIconOption(KEY_NEWS, "News", R.drawable.ic_cat_news),
        CategoryIconOption(KEY_PHOTO, "Photo", R.drawable.ic_cat_photo),
        CategoryIconOption(KEY_MUSIC, "Music", R.drawable.ic_cat_music),
        CategoryIconOption(KEY_HOME, "Home", R.drawable.ic_cat_home),
        CategoryIconOption(KEY_SECURITY, "Security", R.drawable.ic_cat_security),
        CategoryIconOption(KEY_CODE, "Developer", R.drawable.ic_cat_code),
        CategoryIconOption(KEY_FITNESS, "Fitness", R.drawable.ic_cat_fitness),
        CategoryIconOption(KEY_COMPASS, "Explore", R.drawable.ic_cat_compass),
        CategoryIconOption(KEY_STAR, "Favorites", R.drawable.ic_cat_star),
        CategoryIconOption(KEY_SOCIAL, "Social", R.drawable.ic_cat_social),
        CategoryIconOption(KEY_GAMES, "Games", R.drawable.ic_cat_games),
        CategoryIconOption(KEY_TOOLS, "Tools", R.drawable.ic_cat_tools),
        CategoryIconOption(KEY_MEDIA, "Media", R.drawable.ic_cat_media),
        CategoryIconOption(KEY_FINANCE, "Finance", R.drawable.ic_cat_finance)
    )

    fun drawableForKey(key: String): Int =
        pickerOptions.firstOrNull { it.key == key }?.drawableRes ?: R.drawable.ic_cat_star

    fun defaultKeywordsForCategoryName(name: String): List<String> {
        val lower = name.lowercase().trim()
        val builtIn = when {
            lower.contains("shop") || lower.contains("buy") || lower.contains("store") || lower.contains("mall") ->
                listOf("shop", "store", "mall", "cart", "amazon", "daraz", "ebay", "aliexpress", "flipkart", "shein", "temu", "olx", "market", "buy", "retail")
            lower.contains("work") || lower.contains("office") || lower.contains("prod") || lower.contains("business") ->
                listOf("work", "office", "slack", "teams", "zoom", "meet", "docs", "sheets", "drive", "outlook", "gmail", "calendar", "notion", "trello", "jira", "linkedin", "pdf")
            lower.contains("health") || lower.contains("med") || lower.contains("fit") || lower.contains("gym") ->
                listOf("health", "fit", "step", "run", "gym", "workout", "sleep", "med", "doctor", "pharmacy", "strava", "yoga", "water", "heart")
            lower.contains("edu") || lower.contains("study") || lower.contains("learn") || lower.contains("book") ->
                listOf("learn", "study", "course", "duolingo", "khan", "udemy", "coursera", "quiz", "book", "kindle", "dictionary", "wiki", "classroom", "school", "notes")
            lower.contains("travel") || lower.contains("trip") || lower.contains("ride") || lower.contains("nav") ->
                listOf("maps", "uber", "indrive", "careem", "flight", "hotel", "booking", "airbnb", "rail", "bus", "transit", "trip", "nav", "waze")
            lower.contains("food") || lower.contains("eat") || lower.contains("drink") ->
                listOf("food", "eat", "foodpanda", "zomato", "swiggy", "ubereats", "recipe", "coffee", "cafe", "deliver", "kfc", "mcdonald")
            lower.contains("news") || lower.contains("read") ->
                listOf("news", "bbc", "cnn", "dawn", "reddit", "medium", "rss", "feed", "flipboard", "substack")
            lower.contains("photo") || lower.contains("cam") ->
                listOf("camera", "photo", "gallery", "snapseed", "lightroom", "vsco", "picsart", "canva", "edit")
            lower.contains("music") || lower.contains("audio") ->
                listOf("music", "spotify", "soundcloud", "deezer", "tidal", "apple.music", "podcast", "audible", "shazam", "radio")
            lower.contains("dev") || lower.contains("code") || lower.contains("tech") ->
                listOf("github", "gitlab", "termux", "code", "ssh", "adb", "studio", "json", "http")
            else -> emptyList()
        }
        val words = lower.split(Regex("\\s+")).filter { it.length >= 3 }
        return (builtIn + words).distinct()
    }
}
