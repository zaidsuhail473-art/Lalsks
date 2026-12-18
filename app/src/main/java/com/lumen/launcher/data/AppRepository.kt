package com.lumen.launcher.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.LauncherCategory
import com.lumen.launcher.util.IconPackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppRepository {

    suspend fun loadLaunchableApps(
        context: Context,
        customLabels: Map<String, String> = emptyMap(),
        iconPackPackage: String = ""
    ): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val myUser = Process.myUserHandle()
        val profiles = try {
            userManager?.userProfiles ?: listOf(myUser)
        } catch (_: Exception) {
            listOf(myUser)
        }

        val seenKeys = HashSet<String>()
        val result = ArrayList<AppInfo>()

        // 1. Query via LauncherApps across all user profiles (Personal + Samsung Secure Folder + Private Space + Work Profile)
        if (launcherApps != null) {
            for (profile in profiles) {
                val isSecure = (profile != myUser)
                val userSerial = try {
                    userManager?.getSerialNumberForUser(profile) ?: 0L
                } catch (_: Exception) {
                    0L
                }

                val activities = try {
                    launcherApps.getActivityList(null, profile)
                } catch (_: Exception) {
                    emptyList()
                }

                for (lai in activities) {
                    val activityInfo = lai.applicationInfo ?: continue
                    val pkg = activityInfo.packageName ?: continue
                    if (pkg == context.packageName) continue

                    val uniqueKey = if (isSecure) "$pkg#u$userSerial" else pkg
                    if (!seenKeys.add(uniqueKey)) continue

                    val rawLabel = try {
                        lai.label?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                    } catch (_: Exception) {
                        pkg
                    }
                    val originalLabel = if (isSecure) "$rawLabel (Secure)" else rawLabel
                    val label = customLabels[uniqueKey]?.takeIf { it.isNotBlank() }
                        ?: customLabels[pkg]?.takeIf { it.isNotBlank() }
                        ?: originalLabel

                    val packIcon = if (iconPackPackage.isNotBlank() && !isSecure) {
                        IconPackManager.loadIconForComponent(context, iconPackPackage, pkg, lai.name)
                    } else {
                        null
                    }

                    val baseIcon = try {
                        lai.getIcon(context.resources.displayMetrics.densityDpi)
                    } catch (_: Exception) {
                        null
                    }

                    val icon = packIcon ?: try {
                        if (baseIcon != null) {
                            pm.getUserBadgedIcon(baseIcon, profile)
                        } else {
                            null
                        }
                    } catch (_: Exception) {
                        baseIcon
                    }

                    val isSystem = (activityInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                    result.add(
                        AppInfo(
                            label = label,
                            originalLabel = originalLabel,
                            packageName = pkg,
                            activityName = lai.name,
                            icon = icon,
                            androidCategory = activityInfo.category,
                            isSystemApp = isSystem,
                            isSecureProfile = isSecure,
                            uniqueKey = uniqueKey
                        )
                    )
                }
            }
        }

        // 2. Fallback via PackageManager for main user if LauncherApps didn't return any primary apps
        if (result.none { !it.isSecureProfile }) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            for (ri in resolveInfos) {
                val activityInfo = ri.activityInfo ?: continue
                val pkg = activityInfo.packageName ?: continue
                if (pkg == context.packageName) continue
                if (!seenKeys.add(pkg)) continue

                val appInfo = activityInfo.applicationInfo
                val originalLabel = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                val label = customLabels[pkg]?.takeIf { it.isNotBlank() } ?: originalLabel
                val packIcon = if (iconPackPackage.isNotBlank()) {
                    IconPackManager.loadIconForComponent(context, iconPackPackage, pkg, activityInfo.name)
                } else {
                    null
                }
                val icon = packIcon ?: try {
                    ri.loadIcon(pm)
                } catch (_: Exception) {
                    null
                }
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                result.add(
                    AppInfo(
                        label = label,
                        originalLabel = originalLabel,
                        packageName = pkg,
                        activityName = activityInfo.name,
                        icon = icon,
                        androidCategory = appInfo.category,
                        isSystemApp = isSystem,
                        isSecureProfile = false,
                        uniqueKey = pkg
                    )
                )
            }
        }

        result.sortBy { it.label.lowercase() }
        result
    }

    fun resolveCategoryId(
        app: AppInfo,
        customCategories: List<LauncherCategory>,
        manualOverrides: Map<String, String>
    ): String {
        val override = manualOverrides[app.uniqueKey] ?: manualOverrides[app.packageName]
        if (!override.isNullOrBlank()) {
            val validCore = override in setOf("social", "games", "tools", "media", "finance")
            val validCustom = customCategories.any { it.id == override }
            if (validCore || validCustom) return override
        }

        val labelLower = app.label.lowercase()
        val pkgLower = app.packageName.lowercase()
        val haystack = "$labelLower $pkgLower"
        val tokens = extractTokens(app.label, app.packageName)

        for (custom in customCategories) {
            if (custom.keywords.any { kw ->
                    val k = kw.lowercase()
                    if (k.length <= 3) k in tokens else haystack.contains(k)
                }
            ) {
                return custom.id
            }
        }

        return categorizeCore(app, haystack, pkgLower, tokens)
    }

    private fun extractTokens(label: String, packageName: String): Set<String> {
        // Split CamelCase (e.g. "JazzCash" -> "Jazz Cash", "myABL" -> "my ABL") + delimiters
        val camelExpanded = label.replace(CAMEL_CASE_REGEX, "$1 $2")
        val combined = "${camelExpanded.lowercase()} ${packageName.lowercase()}"
        return TOKEN_SPLIT_REGEX.split(combined).filter { it.isNotEmpty() }.toSet()
    }

    private fun categorizeCore(
        app: AppInfo,
        haystack: String,
        pkgLower: String,
        tokens: Set<String>
    ): String {
        // 1. Finance & Banking FIRST (Android has no CATEGORY_FINANCE; banks often declare PRODUCTIVITY)
        if (matchesFinance(haystack, pkgLower, tokens)) return "finance"

        // 2. Games
        if (app.androidCategory == ApplicationInfo.CATEGORY_GAME ||
            GAME_KEYWORDS.any { haystack.contains(it) } ||
            GAME_TOKENS.any { it in tokens }
        ) {
            return "games"
        }

        // 3. Social & Communication
        if (app.androidCategory == ApplicationInfo.CATEGORY_SOCIAL ||
            SOCIAL_KEYWORDS.any { haystack.contains(it) } ||
            SOCIAL_TOKENS.any { it in tokens }
        ) {
            return "social"
        }

        // 4. Media & Entertainment
        if (app.androidCategory == ApplicationInfo.CATEGORY_AUDIO ||
            app.androidCategory == ApplicationInfo.CATEGORY_VIDEO ||
            app.androidCategory == ApplicationInfo.CATEGORY_IMAGE ||
            MEDIA_KEYWORDS.any { haystack.contains(it) }
        ) {
            return "media"
        }

        // 5. Tools & Productivity fallback
        return "tools"
    }

    private fun matchesFinance(haystack: String, pkgLower: String, tokens: Set<String>): Boolean {
        if (FINANCE_PACKAGES.any { pkgLower.startsWith(it) || pkgLower.contains(it) }) return true
        if (FINANCE_TOKENS.any { it in tokens }) return true
        if (FINANCE_KEYWORDS.any { haystack.contains(it) }) return true
        return false
    }

    fun launchApp(context: Context, app: AppInfo, prefs: LauncherPrefs? = null): Boolean {
        if (app.isSecureProfile) {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            val myUser = Process.myUserHandle()
            val profiles = try { userManager?.userProfiles ?: emptyList() } catch (_: Exception) { emptyList() }
            val targetProfile = profiles.firstOrNull { it != myUser }
            if (launcherApps != null && targetProfile != null) {
                try {
                    val comp = ComponentName(app.packageName, app.activityName)
                    launcherApps.startMainActivity(comp, targetProfile, null, null)
                    prefs?.recordAppLaunch(app.uniqueKey)
                    return true
                } catch (_: Exception) {
                }
            }
        }

        val launched = try {
            val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            context.startActivity(launchIntent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
        if (launched) {
            prefs?.recordAppLaunch(app.uniqueKey)
        }
        return launched
    }

    fun openSecureFolder(context: Context): Boolean {
        // 1. Try Samsung Knox Secure Folder main launch
        val sfPackage = "com.samsung.knox.securefolder"
        val pm = context.packageManager
        val sfIntent = try { pm.getLaunchIntentForPackage(sfPackage) } catch (_: Exception) { null }
        if (sfIntent != null) {
            sfIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(sfIntent)
                return true
            } catch (_: Exception) {
            }
        }
        // 2. Try Samsung Knox Switcher Presentation Activity
        try {
            val compIntent = Intent().apply {
                component = ComponentName(sfPackage, "com.samsung.knox.securefolder.presentation.switcher.SwitchActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(compIntent)
            return true
        } catch (_: Exception) {
        }
        // 3. Try Android 15 Private Space Settings or Privacy Settings
        val settingsCandidates = listOf(
            Intent("android.settings.PRIVATE_SPACE_SETTINGS"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        )
        for (cand in settingsCandidates) {
            try {
                cand.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(cand)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun uninstallApp(context: Context, packageName: String): Boolean {
        val packageUri = Uri.parse("package:$packageName")
        val candidates = listOf(
            Intent(Intent.ACTION_DELETE, packageUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_UNINSTALL_PACKAGE, packageUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private val CAMEL_CASE_REGEX = Regex("([a-z])([A-Z])")
    private val TOKEN_SPLIT_REGEX = Regex("[^a-z0-9]+")

    // Exact Pakistani & Global Finance/Banking package identifiers
    private val FINANCE_PACKAGES = listOf(
        "pk.com.telenor.phoenix",          // Easypaisa
        "com.techlogix.mobilinkcustomer",  // JazzCash
        "com.sadapay",                     // SadaPay
        "com.nayapay",                     // NayaPay
        "com.hbl",                         // HBL Mobile
        "com.konnect.hbl",                 // Konnect by HBL
        "com.ubldigital",                  // UBL Digital
        "com.meezanbank",                  // Meezan Mobile
        "com.paysys.meezan",               // Meezan variants
        "com.bankalfalah",                 // Alfa / Bank Alfalah
        "com.bop",                         // Bank of Punjab / digiBOP
        "com.mcb",                         // MCB Live
        "com.abl",                         // myABL (Allied Bank)
        "com.faysalbank",                  // Faysal DigiBank
        "com.askaribank",                  // Askari Digital
        "com.jsbl",                        // JS Bank / Zindigi
        "com.nbp",                         // NBP Digital
        "com.soneri",                      // Soneri Digital
        "com.habibmetro",                  // HabibMetro
        "com.bankislami",                  // BankIslami / aik
        "com.albaraka",                    // Al Baraka
        "com.dubaiislamic",                // DIB Pakistan
        "com.samba",                       // Samba Smart
        "com.silkbank",                    // Silkbank
        "com.summitbank",                  // Bank Makramah / Summit
        "com.firstwomenbank",              // FWBL
        "com.ufone.upaisa",                // UPaisa
        "com.telenorbank",                 // Easypaisa Merchant
        "com.firstpay",                    // FirstPay (HBL Microfinance)
        "com.keenu",                       // Keenu Wallet
        "com.finja",                       // SimSim / Finja
        "com.udhaar",                      // Udhaar Book
        "com.creditbook",                  // CreditBook
        "com.transferwise",                // Wise
        "com.paypal",                      // PayPal
        "com.payoneer",                    // Payoneer
        "com.binance",                     // Binance
        "com.okinc.okex",                  // OKX
        "com.coinbase",                    // Coinbase
        "com.bybit",                       // Bybit
        "com.wallet.crypto.trustapp",      // Trust Wallet
        "io.metamask",                     // MetaMask
        "com.revolut",                     // Revolut
        "com.remitly",                     // Remitly
        "com.westernunion",                // Western Union
        "com.google.android.apps.walletnfcrel", // Google Wallet
        "com.google.android.apps.nbu.paisa"     // GPay
    )

    // Short unambiguous banking/finance word tokens (safe via word-boundary token matching)
    private val FINANCE_TOKENS = setOf(
        "hbl", "ubl", "mcb", "abl", "myabl", "bop", "digibop", "nbp", "fbl", "jsbl",
        "scb", "hsbc", "citi", "alfa", "konnect", "raast", "psx", "fbr", "iris",
        "okx", "wise", "zelle", "venmo", "bhim", "upaisa", "aik", "finja", "simsim",
        "pay", "cash", "bank", "loan", "emi", "tax", "ibft", "pos", "atm"
    )

    // Longer finance substrings (Pakistani & International)
    private val FINANCE_KEYWORDS = listOf(
        "easypaisa", "jazzcash", "sadapay", "nayapay", "zindigi", "firstpay", "paymax",
        "meezan", "alfalah", "digibank", "habibmetro", "habib bank", "askari", "faysal",
        "soneri", "bankislami", "albaraka", "al meezan", "almeezan", "khushhali",
        "mobilinkcustomer", "microfinance", "keenu", "udhaar", "creditbook", "khatabook",
        "digikhata", "barwaqt", "pakistan stock", "banking", "mobile bank", "ebanking",
        "internet bank", "netbanking", "digital bank", "islamic bank", "wallet",
        "paypal", "payoneer", "revolut", "monzo", "chase", "citibank", "barclays",
        "remitly", "western union", "westernunion", "moneygram", "skrill", "stripe",
        "binance", "coinbase", "bybit", "kucoin", "metamask", "trustwallet", "trust wallet",
        "blockchain", "bitcoin", "crypto", "forex", "trading", "stock", "broker",
        "finance", "financial", "money", "paisa", "rupee", "budget", "expense",
        "ledger", "khata", "invoice", "accounting", "taxpayer", "takaful", "insurance",
        "gpay", "google pay", "samsung pay", "apple pay", "phonepe", "paytm", "cashapp",
        "alipay", "wechat pay"
    )

    private val SOCIAL_TOKENS = setOf(
        "x", "imo", "sms", "mms", "line", "bip", "chat", "talk", "call", "dialer", "phone"
    )

    private val SOCIAL_KEYWORDS = listOf(
        "whatsapp", "instagram", "facebook", "messenger", "telegram", "snapchat",
        "twitter", "x.com", "threads", "discord", "signal", "viber", "wechat",
        "skype", "reddit", "linkedin", "tinder", "bumble", "truecaller", "botim",
        "pinterest", "bluesky", "mastodon", "social", "message", "messaging",
        "contacts", "hangouts", "duo", "meet"
    )

    private val GAME_TOKENS = setOf(
        "pubg", "bgmi", "codm", "cod", "ludo", "chess", "fifa", "pes", "efootball"
    )

    private val GAME_KEYWORDS = listOf(
        "game", "gaming", "freefire", "free fire", "roblox", "minecraft",
        "clash", "brawl", "candy crush", "candy", "subway", "genshin",
        "supercell", "gameloft", "ea.gp", "zynga", "rovio", "play.games",
        "miniclip", "gameberry", "teen patti", "teenpatti", "yalla", "carrom",
        "cricket", "puzzle", "arcade", "racing", "solitaire", "sudoku", "8ball",
        "8 ball", "snooker", "pool", "asphalt", "valorant", "fortnite"
    )

    private val MEDIA_KEYWORDS = listOf(
        "youtube", "netflix", "spotify", "music", "video", "gallery", "photos",
        "camera", "tiktok", "mxplayer", "mx player", "vlc", "primevideo", "prime video",
        "hotstar", "disney", "twitch", "podcast", "audible", "soundcloud", "player",
        "radio", "snapseed", "capcut", "inshot", "cinema", "plex", "kodi",
        "tamasha", "tapmad", "ary zap", "aryzap", "myco", "hum tv", "geo news",
        "lightroom", "picsart", "kinemaster", "vn video", "shazam", "anghami"
    )
}
