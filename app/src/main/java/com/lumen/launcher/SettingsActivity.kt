package com.lumen.launcher

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.lumen.launcher.data.AppRepository
import com.lumen.launcher.data.LauncherPrefs
import com.lumen.launcher.data.WeatherRepository
import com.lumen.launcher.databinding.ActivitySettingsBinding
import com.lumen.launcher.databinding.DialogAddCategoryBinding
import com.lumen.launcher.databinding.DialogPinPromptBinding
import com.lumen.launcher.databinding.DialogRenameInputBinding
import com.lumen.launcher.databinding.ItemCategoryManageBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.ClockSize
import com.lumen.launcher.model.ClockStyle
import com.lumen.launcher.model.DoubleTapAction
import com.lumen.launcher.model.HomeDockItem
import com.lumen.launcher.model.HomeSwipeAction
import com.lumen.launcher.model.IconShape
import com.lumen.launcher.model.IconSize
import com.lumen.launcher.model.LauncherCategory
import com.lumen.launcher.model.LauncherFolder
import com.lumen.launcher.model.LauncherTheme
import com.lumen.launcher.model.TimeFormatMode
import com.lumen.launcher.model.WallpaperMode
import com.lumen.launcher.model.WeatherTapAction
import com.lumen.launcher.service.LumenLockAccessibilityService
import com.lumen.launcher.service.LumenNotificationListenerService
import com.lumen.launcher.ui.IconPickerAdapter
import com.lumen.launcher.util.CategoryIcons
import com.lumen.launcher.util.IconPackManager
import com.lumen.launcher.util.SecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.FileOutputStream
import java.io.InputStreamReader

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: LauncherPrefs
    private var installedApps: List<AppInfo> = emptyList()
    private var isSyncingTheme = false

    private val pickWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) savePickedWallpaper(uri)
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri != null) writeBackupToUri(uri)
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) readBackupFromUri(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = LauncherPrefs(this)
        AppCompatDelegate.setDefaultNightMode(
            if (prefs.isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        applySettingsSurfaceTheme()
        setupDefaultAndPinnedControls()
        setupThemeAndTransparencyControls()
        setupClockAndLayoutControls()
        setupGestureControls()
        setupWallpaperControls()
        setupWeatherControls()
        setupHiddenLockControls()
        setupBackupControls()
        loadAppsAndRenderCategories()

        binding.addCategoryButton.setOnClickListener {
            showAddCustomCategoryDialog()
        }

        val target = intent.getStringExtra(EXTRA_SCROLL_TARGET)
        if (target == "wallpaper") {
            binding.settingsScroll.post {
                binding.settingsScroll.smoothScrollTo(0, binding.wallpaperSection.top)
            }
        } else if (target == "categories") {
            binding.settingsScroll.post {
                binding.settingsScroll.smoothScrollTo(0, binding.categoriesSection.top)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePinnedCountUi()
        updateHiddenAndLockUi()
    }

    private fun applySettingsSurfaceTheme() {
        val isDark = prefs.isDarkMode
        val bgColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.settings_bg else R.color.settings_bg_light
        )
        val textColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_primary_dark else R.color.text_primary_light
        )
        val mutedColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_muted_dark else R.color.text_muted_light
        )

        binding.settingsRoot.setBackgroundColor(bgColor)
        binding.toolbar.setTitleTextColor(textColor)
        binding.toolbar.setNavigationIconTint(textColor)

        listOf(
            binding.darkModeSwitch,
            binding.transparentScrimSwitch,
            binding.transparentWidgetsSwitch,
            binding.showGoogleSearchSwitch,
            binding.showLabelsSwitch,
            binding.showNotificationBadgesSwitch,
            binding.lockHomeLayoutSwitch,
            binding.showBottomSearchPillSwitch,
            binding.enableSecondHomePageSwitch,
            binding.fahrenheitSwitch,
            binding.pinLockSwitch,
            binding.biometricSwitch
        ).forEach { it.setTextColor(textColor) }

        listOf(
            binding.timeFormatTitle,
            binding.iconPackTitle,
            binding.doubleTapTitle,
            binding.homeSwipeLeftTitle,
            binding.homeSwipeRightTitle,
            binding.twoFingerSwipeTitle,
            binding.weatherTapTitle
        ).forEach { it.setTextColor(textColor) }

        binding.weatherCityInput.setTextColor(textColor)

        listOf(
            binding.pinnedCountText,
            binding.clockSizeLabel,
            binding.clockStyleLabel,
            binding.homeColumnsLabel,
            binding.drawerColumnsLabel,
            binding.iconShapeLabel,
            binding.iconSizeLabel,
            binding.wallpaperModeStatus,
            binding.weatherProviderNote,
            binding.weatherStatusText,
            binding.tapCategoryHint,
            binding.hiddenCountText
        ).forEach { it.setTextColor(mutedColor) }

        val dividerColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.divider_dark else R.color.divider_light
        )
        for (i in 0 until binding.settingsContentLayout.childCount) {
            val child = binding.settingsContentLayout.getChildAt(i)
            if (child.javaClass == View::class.java && child.layoutParams.height <= 4) {
                child.setBackgroundColor(dividerColor)
            }
        }

        window.statusBarColor = bgColor
        window.navigationBarColor = bgColor
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    private fun setupDefaultAndPinnedControls() {
        updatePinnedCountUi()

        binding.defaultLauncherButton.setOnClickListener {
            val intents = listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            for (intent in intents) {
                try {
                    startActivity(intent)
                    return@setOnClickListener
                } catch (_: Exception) {
                }
            }
        }

        binding.managePinnedAppsButton.setOnClickListener {
            showManagePinnedDialog()
        }

        binding.manageFoldersButton.setOnClickListener {
            showManageFoldersDialog()
        }
    }

    private fun updatePinnedCountUi() {
        val count = prefs.getPinnedPackages().size
        binding.pinnedCountText.text =
            resources.getQuantityString(R.plurals.pinned_apps_count, count, count)
    }

    private fun showManagePinnedDialog() {
        if (installedApps.isEmpty()) {
            Toast.makeText(this, R.string.loading_apps_wait, Toast.LENGTH_SHORT).show()
            return
        }
        val hidden = prefs.getHiddenPackages()
        val candidates = installedApps.filter { it.packageName !in hidden }
        val folders = prefs.getFolders()
        val pinned = prefs.getPinnedPackages().toMutableList()

        val keys = mutableListOf<String>()
        val labels = mutableListOf<String>()
        folders.forEach { f ->
            keys.add("${HomeDockItem.FOLDER_PREFIX}${f.id}")
            labels.add("📁 ${f.name}")
        }
        candidates.forEach { app ->
            keys.add(app.packageName)
            labels.add(app.label)
        }
        val checked = BooleanArray(keys.size) { idx -> keys[idx] in pinned }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.select_pinned_apps)
            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, which, isChecked ->
                val key = keys[which]
                if (isChecked) {
                    if (key !in pinned) pinned.add(key)
                } else {
                    pinned.remove(key)
                }
            }
            .setPositiveButton(R.string.save) { _, _ ->
                prefs.setPinnedPackages(pinned)
                updatePinnedCountUi()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showManageFoldersDialog() {
        val folders = prefs.getFolders()
        val items = folders.map { "${it.name} (${it.packages.size})" } + getString(R.string.create_new_folder)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.smart_folders_label)
            .setItems(items.toTypedArray()) { _, which ->
                if (which < folders.size) {
                    showFolderManageActionsDialog(folders[which])
                } else {
                    showCreateFolderFromSettingsDialog()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showFolderManageActionsDialog(folder: LauncherFolder) {
        val options = arrayOf(
            getString(R.string.manage_folder_apps),
            getString(R.string.rename_folder),
            getString(R.string.folder_color_option),
            getString(R.string.delete_folder)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(folder.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val hidden = prefs.getHiddenPackages()
                        val candidates = installedApps.filter { it.packageName !in hidden }
                        val selected = folder.packages.toMutableSet()
                        val labels = candidates.map { it.label }.toTypedArray()
                        val checked = BooleanArray(candidates.size) { candidates[it].packageName in selected }
                        MaterialAlertDialogBuilder(this)
                            .setTitle(folder.name)
                            .setMultiChoiceItems(labels, checked) { _, idx, isChecked ->
                                val pkg = candidates[idx].packageName
                                if (isChecked) selected.add(pkg) else selected.remove(pkg)
                            }
                            .setPositiveButton(R.string.save) { _, _ ->
                                prefs.updateFolder(folder.copy(packages = selected.toList()))
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    1 -> {
                        val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
                        inputBinding.renameInputLayout.hint = getString(R.string.folder_name_hint)
                        inputBinding.renameInput.setText(folder.name)
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.rename_folder)
                            .setView(inputBinding.root)
                            .setPositiveButton(R.string.save) { _, _ ->
                                val name = inputBinding.renameInput.text?.toString()?.trim().orEmpty()
                                if (name.isNotEmpty()) prefs.updateFolder(folder.copy(name = name))
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    2 -> {
                        val colorNames = arrayOf(
                            getString(R.string.folder_color_default),
                            "Sky Blue",
                            "Emerald",
                            "Violet",
                            "Amber",
                            "Rose",
                            "Teal"
                        )
                        val colorHexes = arrayOf("", "#38BDF8", "#10B981", "#8B5CF6", "#F59E0B", "#F43F5E", "#14B8A6")
                        val checked = colorHexes.indexOfFirst { it.equals(folder.colorHex, ignoreCase = true) }.coerceAtLeast(0)
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.folder_color_option)
                            .setSingleChoiceItems(colorNames, checked) { d, cIdx ->
                                prefs.updateFolder(folder.copy(colorHex = colorHexes[cIdx]))
                                d.dismiss()
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    3 -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.delete_folder)
                            .setMessage(getString(R.string.delete_folder_confirm, folder.name))
                            .setPositiveButton(R.string.delete) { _, _ ->
                                prefs.deleteFolder(folder.id)
                                updatePinnedCountUi()
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                }
            }
            .show()
    }

    private fun showCreateFolderFromSettingsDialog() {
        val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
        inputBinding.renameInputLayout.hint = getString(R.string.folder_name_hint)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.create_folder_title)
            .setView(inputBinding.root)
            .setPositiveButton(R.string.create) { _, _ ->
                val name = inputBinding.renameInput.text?.toString()?.trim().orEmpty()
                if (name.isNotEmpty()) {
                    prefs.createFolder(name, emptyList(), pinToHome = true)
                    updatePinnedCountUi()
                    Toast.makeText(this, getString(R.string.folder_created_toast, name), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setupThemeAndTransparencyControls() {
        syncThemeButtons()

        binding.themeAmoledButton.setOnClickListener {
            val prevDark = prefs.isDarkMode
            prefs.theme = LauncherTheme.AMOLED_DARK
            prefs.isDarkMode = true
            syncThemeButtons()
            if (!prevDark) recreateWithThemeMode(true)
        }
        binding.themeLightButton.setOnClickListener {
            val prevDark = prefs.isDarkMode
            prefs.theme = LauncherTheme.LIGHT
            prefs.isDarkMode = false
            syncThemeButtons()
            if (prevDark) recreateWithThemeMode(false)
        }
        binding.themeGreyButton.setOnClickListener {
            val prevDark = prefs.isDarkMode
            prefs.theme = LauncherTheme.MINIMAL_GREY
            prefs.isDarkMode = true
            syncThemeButtons()
            if (!prevDark) recreateWithThemeMode(true)
        }

        binding.darkModeSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isSyncingTheme) return@setOnCheckedChangeListener
            prefs.isDarkMode = isChecked
            syncThemeButtons()
            recreateWithThemeMode(isChecked)
        }

        binding.transparentScrimSwitch.isChecked = prefs.transparentScrim
        binding.transparentScrimSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.transparentScrim = isChecked
        }

        binding.transparentWidgetsSwitch.isChecked = prefs.transparentWidgets
        binding.transparentWidgetsSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.transparentWidgets = isChecked
        }

        binding.showGoogleSearchSwitch.isChecked = prefs.showGoogleSearchWidget
        binding.showGoogleSearchSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.showGoogleSearchWidget = isChecked
        }
    }

    private fun recreateWithThemeMode(dark: Boolean) {
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        recreate()
    }

    private fun syncThemeButtons() {
        isSyncingTheme = true
        val current = prefs.theme
        binding.themeAmoledButton.isChecked = current == LauncherTheme.AMOLED_DARK
        binding.themeLightButton.isChecked = current == LauncherTheme.LIGHT
        binding.themeGreyButton.isChecked = current == LauncherTheme.MINIMAL_GREY
        if (binding.darkModeSwitch.isChecked != prefs.isDarkMode) {
            binding.darkModeSwitch.isChecked = prefs.isDarkMode
        }
        isSyncingTheme = false
    }

    private fun setupClockAndLayoutControls() {
        syncClockButtons()
        binding.clockCompactButton.setOnClickListener {
            prefs.clockSize = ClockSize.COMPACT
            syncClockButtons()
        }
        binding.clockBalancedButton.setOnClickListener {
            prefs.clockSize = ClockSize.BALANCED
            syncClockButtons()
        }
        binding.clockLargeButton.setOnClickListener {
            prefs.clockSize = ClockSize.LARGE
            syncClockButtons()
        }

        binding.clockStyleLightButton.setOnClickListener {
            prefs.clockStyle = ClockStyle.LIGHT
            syncClockButtons()
        }
        binding.clockStyleBoldButton.setOnClickListener {
            prefs.clockStyle = ClockStyle.BOLD
            syncClockButtons()
        }
        binding.clockStyleMonoButton.setOnClickListener {
            prefs.clockStyle = ClockStyle.MONO
            syncClockButtons()
        }

        binding.timeFormatValueText.text = prefs.timeFormatMode.displayName
        binding.timeFormatRow.setOnClickListener {
            val modes = TimeFormatMode.entries
            val names = modes.map { it.displayName }.toTypedArray()
            val checked = modes.indexOf(prefs.timeFormatMode).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.time_format_label)
                .setSingleChoiceItems(names, checked) { d, which ->
                    val chosen = modes[which]
                    prefs.timeFormatMode = chosen
                    binding.timeFormatValueText.text = chosen.displayName
                    d.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.homeColumns4Button.isChecked = prefs.homeColumns == 4
        binding.homeColumns5Button.isChecked = prefs.homeColumns == 5
        binding.homeColumns4Button.setOnClickListener {
            prefs.homeColumns = 4
            binding.homeColumns4Button.isChecked = true
            binding.homeColumns5Button.isChecked = false
            updatePinnedCountUi()
        }
        binding.homeColumns5Button.setOnClickListener {
            prefs.homeColumns = 5
            binding.homeColumns4Button.isChecked = false
            binding.homeColumns5Button.isChecked = true
            updatePinnedCountUi()
        }

        binding.columns4Button.isChecked = prefs.drawerColumns == 4
        binding.columns5Button.isChecked = prefs.drawerColumns == 5
        binding.columns4Button.setOnClickListener {
            prefs.drawerColumns = 4
            binding.columns4Button.isChecked = true
            binding.columns5Button.isChecked = false
        }
        binding.columns5Button.setOnClickListener {
            prefs.drawerColumns = 5
            binding.columns4Button.isChecked = false
            binding.columns5Button.isChecked = true
        }

        syncIconShapeAndSizeButtons()
        binding.shapeOriginalButton.setOnClickListener {
            prefs.iconShape = IconShape.ORIGINAL
            syncIconShapeAndSizeButtons()
        }
        binding.shapeCircleButton.setOnClickListener {
            prefs.iconShape = IconShape.CIRCLE
            syncIconShapeAndSizeButtons()
        }
        binding.shapeSquircleButton.setOnClickListener {
            prefs.iconShape = IconShape.SQUIRCLE
            syncIconShapeAndSizeButtons()
        }

        binding.iconSmallButton.setOnClickListener {
            prefs.iconSize = IconSize.SMALL
            syncIconShapeAndSizeButtons()
        }
        binding.iconMediumButton.setOnClickListener {
            prefs.iconSize = IconSize.MEDIUM
            syncIconShapeAndSizeButtons()
        }
        binding.iconLargeButton.setOnClickListener {
            prefs.iconSize = IconSize.LARGE
            syncIconShapeAndSizeButtons()
        }

        updateIconPackLabel()
        binding.iconPackRow.setOnClickListener {
            showIconPackPickerDialog()
        }

        binding.showLabelsSwitch.isChecked = prefs.showAppLabels
        binding.showLabelsSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.showAppLabels = isChecked
        }

        binding.showNotificationBadgesSwitch.isChecked = prefs.showNotificationBadges
        binding.showNotificationBadgesSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.showNotificationBadges = isChecked
            if (isChecked && !LumenNotificationListenerService.isPermissionGranted(this)) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.enable_notif_access_title)
                    .setMessage(R.string.enable_notif_access_msg)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        try {
                            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: Exception) {
                        }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        }

        binding.lockHomeLayoutSwitch.isChecked = prefs.lockHomeLayout
        binding.lockHomeLayoutSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.lockHomeLayout = isChecked
        }

        binding.showBottomSearchPillSwitch.isChecked = prefs.showBottomSearchPill
        binding.showBottomSearchPillSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.showBottomSearchPill = isChecked
        }

        binding.enableSecondHomePageSwitch.isChecked = prefs.enableSecondHomePage
        binding.enableSecondHomePageSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.enableSecondHomePage = isChecked
        }
    }

    private fun syncClockButtons() {
        binding.clockCompactButton.isChecked = prefs.clockSize == ClockSize.COMPACT
        binding.clockBalancedButton.isChecked = prefs.clockSize == ClockSize.BALANCED
        binding.clockLargeButton.isChecked = prefs.clockSize == ClockSize.LARGE

        binding.clockStyleLightButton.isChecked = prefs.clockStyle == ClockStyle.LIGHT
        binding.clockStyleBoldButton.isChecked = prefs.clockStyle == ClockStyle.BOLD
        binding.clockStyleMonoButton.isChecked = prefs.clockStyle == ClockStyle.MONO
    }

    private fun syncIconShapeAndSizeButtons() {
        val currentShape = prefs.iconShape
        binding.shapeOriginalButton.isChecked = currentShape == IconShape.ORIGINAL
        binding.shapeCircleButton.isChecked = currentShape == IconShape.CIRCLE
        binding.shapeSquircleButton.isChecked = currentShape == IconShape.SQUIRCLE

        val currentSize = prefs.iconSize
        binding.iconSmallButton.isChecked = currentSize == IconSize.SMALL
        binding.iconMediumButton.isChecked = currentSize == IconSize.MEDIUM
        binding.iconLargeButton.isChecked = currentSize == IconSize.LARGE
    }

    private fun updateIconPackLabel() {
        val pkg = prefs.iconPackPackage
        if (pkg.isBlank()) {
            binding.iconPackValueText.text = getString(R.string.icon_pack_system)
        } else {
            val pack = IconPackManager.getInstalledIconPacks(this).firstOrNull { it.packageName == pkg }
            binding.iconPackValueText.text = pack?.label ?: pkg
        }
    }

    private fun showIconPackPickerDialog() {
        val packs = IconPackManager.getInstalledIconPacks(this)
        if (packs.isEmpty()) {
            Toast.makeText(this, R.string.no_icon_packs_found, Toast.LENGTH_SHORT).show()
            if (prefs.iconPackPackage.isNotBlank()) {
                prefs.iconPackPackage = ""
                IconPackManager.clearCache()
                updateIconPackLabel()
            }
            return
        }
        val names = (listOf(getString(R.string.icon_pack_system)) + packs.map { it.label }).toTypedArray()
        val pkgList = listOf("") + packs.map { it.packageName }
        val checked = pkgList.indexOf(prefs.iconPackPackage).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.icon_pack_label)
            .setSingleChoiceItems(names, checked) { d, which ->
                prefs.iconPackPackage = pkgList[which]
                IconPackManager.clearCache()
                updateIconPackLabel()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setupGestureControls() {
        binding.doubleTapValueText.text = prefs.doubleTapAction.displayName
        binding.doubleTapRow.setOnClickListener {
            val actions = DoubleTapAction.entries
            val names = actions.map { it.displayName }.toTypedArray()
            val checked = actions.indexOf(prefs.doubleTapAction).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.double_tap_label)
                .setSingleChoiceItems(names, checked) { dialog, which ->
                    val chosen = actions[which]
                    prefs.doubleTapAction = chosen
                    binding.doubleTapValueText.text = chosen.displayName
                    dialog.dismiss()
                    if (chosen == DoubleTapAction.LOCK_SCREEN &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        !LumenLockAccessibilityService.isEnabled()
                    ) {
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.enable_lock_service_title)
                            .setMessage(R.string.enable_lock_service_msg)
                            .setPositiveButton(R.string.enable) { _, _ ->
                                try {
                                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                } catch (_: Exception) {
                                }
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.homeSwipeLeftValueText.text = prefs.homeSwipeLeftAction.displayName
        binding.homeSwipeLeftRow.setOnClickListener {
            showSwipeActionPicker(
                titleRes = R.string.home_swipe_left_label,
                current = prefs.homeSwipeLeftAction
            ) { chosen ->
                prefs.homeSwipeLeftAction = chosen
                binding.homeSwipeLeftValueText.text = chosen.displayName
            }
        }

        binding.homeSwipeRightValueText.text = prefs.homeSwipeRightAction.displayName
        binding.homeSwipeRightRow.setOnClickListener {
            showSwipeActionPicker(
                titleRes = R.string.home_swipe_right_label,
                current = prefs.homeSwipeRightAction
            ) { chosen ->
                prefs.homeSwipeRightAction = chosen
                binding.homeSwipeRightValueText.text = chosen.displayName
            }
        }

        binding.twoFingerSwipeValueText.text = prefs.twoFingerSwipeAction.displayName
        binding.twoFingerSwipeRow.setOnClickListener {
            showSwipeActionPicker(
                titleRes = R.string.two_finger_swipe_label,
                current = prefs.twoFingerSwipeAction
            ) { chosen ->
                prefs.twoFingerSwipeAction = chosen
                binding.twoFingerSwipeValueText.text = chosen.displayName
            }
        }
    }

    private fun showSwipeActionPicker(
        titleRes: Int,
        current: HomeSwipeAction,
        onSelected: (HomeSwipeAction) -> Unit
    ) {
        val actions = HomeSwipeAction.entries
        val names = actions.map { it.displayName }.toTypedArray()
        val checked = actions.indexOf(current).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setSingleChoiceItems(names, checked) { d, which ->
                onSelected(actions[which])
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setupWallpaperControls() {
        updateWallpaperSummary()

        binding.wallpaperGalleryButton.setOnClickListener {
            pickWallpaperLauncher.launch("image/*")
        }
        binding.wallpaperSystemButton.setOnClickListener {
            prefs.wallpaperMode = WallpaperMode.SYSTEM
            updateWallpaperSummary()
            Toast.makeText(this, R.string.wallpaper_system_applied, Toast.LENGTH_SHORT).show()
        }
        binding.wallpaperThemeButton.setOnClickListener {
            prefs.wallpaperMode = WallpaperMode.THEME_SOLID
            updateWallpaperSummary()
            Toast.makeText(this, R.string.wallpaper_theme_applied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateWallpaperSummary() {
        binding.wallpaperModeStatus.text = when (prefs.wallpaperMode) {
            WallpaperMode.SYSTEM -> getString(R.string.wallpaper_mode_system)
            WallpaperMode.CUSTOM_IMAGE -> getString(R.string.wallpaper_mode_custom)
            WallpaperMode.THEME_SOLID -> getString(R.string.wallpaper_mode_solid)
        }
    }

    private fun savePickedWallpaper(uri: Uri) {
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val optionsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, optionsBounds)
                    }

                    val targetW = resources.displayMetrics.widthPixels.coerceAtLeast(720)
                    val targetH = resources.displayMetrics.heightPixels.coerceAtLeast(1280)
                    var sampleSize = 1
                    while (optionsBounds.outWidth / sampleSize > targetW * 2 ||
                        optionsBounds.outHeight / sampleSize > targetH * 2
                    ) {
                        sampleSize *= 2
                    }

                    val decodeOptions = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                    }
                    val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOptions)
                    } ?: return@withContext false

                    val dest = prefs.getCustomWallpaperFile()
                    FileOutputStream(dest).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    bitmap.recycle()
                    true
                } catch (_: Exception) {
                    false
                }
            }

            if (saved) {
                prefs.wallpaperMode = WallpaperMode.CUSTOM_IMAGE
                updateWallpaperSummary()
                Toast.makeText(this@SettingsActivity, R.string.wallpaper_custom_saved, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@SettingsActivity, R.string.wallpaper_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupWeatherControls() {
        binding.weatherCityInput.setText(prefs.weatherCity)
        binding.fahrenheitSwitch.isChecked = prefs.useFahrenheit
        updateWeatherPreviewText()

        binding.fahrenheitSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.useFahrenheit = isChecked
            updateWeatherPreviewText()
        }

        binding.weatherTapValueText.text = prefs.weatherTapAction.displayName
        binding.weatherTapRow.setOnClickListener {
            val actions = WeatherTapAction.entries
            val names = actions.map { it.displayName }.toTypedArray()
            val checked = actions.indexOf(prefs.weatherTapAction).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.weather_tap_action_label)
                .setSingleChoiceItems(names, checked) { d, which ->
                    val chosen = actions[which]
                    prefs.weatherTapAction = chosen
                    binding.weatherTapValueText.text = chosen.displayName
                    d.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.saveCityButton.setOnClickListener {
            val city = binding.weatherCityInput.text?.toString()?.trim().orEmpty()
            if (city.isEmpty()) {
                binding.weatherCityInputLayout.error = getString(R.string.city_required)
                return@setOnClickListener
            }
            binding.weatherCityInputLayout.error = null
            binding.weatherStatusText.text = getString(R.string.fetching_weather)
            lifecycleScope.launch {
                val result = WeatherRepository.fetchWeatherForCity(city)
                result.onSuccess { data ->
                    prefs.weatherCity = data.city
                    prefs.saveCachedWeather(data)
                    binding.weatherCityInput.setText(data.city)
                    updateWeatherPreviewText()
                    Toast.makeText(
                        this@SettingsActivity,
                        getString(R.string.city_saved_toast, data.city),
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure {
                    prefs.weatherCity = city
                    binding.weatherStatusText.text = getString(R.string.weather_city_not_found, city)
                }
            }
        }
    }

    private fun updateWeatherPreviewText() {
        val cached = prefs.getCachedWeather()
        if (cached != null) {
            val tempStr = WeatherRepository.formatTemp(cached.temperatureC, prefs.useFahrenheit)
            binding.weatherStatusText.text = "$tempStr · ${cached.conditionLabel} (${cached.city})"
        }
    }

    private fun loadAppsAndRenderCategories() {
        lifecycleScope.launch {
            installedApps = AppRepository.loadLaunchableApps(
                context = this@SettingsActivity,
                customLabels = prefs.getCustomAppLabels(),
                iconPackPackage = prefs.iconPackPackage
            )
            renderCategoryList()
            updateHiddenAndLockUi()
        }
    }

    private fun renderCategoryList() {
        binding.categoryListContainer.removeAllViews()
        val categories = prefs.getAllCategoriesIncludingHidden()
        val customCategories = prefs.getCustomCategories()
        val overrides = prefs.getManualCategoryOverrides()
        val inflater = LayoutInflater.from(this)

        val isDark = prefs.isDarkMode
        val cardSurface = ContextCompat.getColor(
            this,
            if (isDark) R.color.settings_surface else R.color.settings_surface_light
        )
        val primaryText = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_primary_dark else R.color.text_primary_light
        )
        val mutedText = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_muted_dark else R.color.text_muted_light
        )

        categories.forEachIndexed { index, category ->
            val itemBinding = ItemCategoryManageBinding.inflate(
                inflater,
                binding.categoryListContainer,
                false
            )
            val count = installedApps.count {
                AppRepository.resolveCategoryId(it, customCategories, overrides) == category.id
            }
            itemBinding.root.backgroundTintList = ColorStateList.valueOf(cardSurface)
            itemBinding.root.alpha = if (category.isHidden) 0.58f else 1f
            itemBinding.categoryIcon.setImageResource(CategoryIcons.drawableForKey(category.iconKey))

            val displayTitle = if (category.isHidden) {
                "${category.name} (${getString(R.string.hidden_category_badge)})"
            } else {
                category.name
            }
            itemBinding.categoryName.text = displayTitle
            itemBinding.categoryName.setTextColor(primaryText)
            itemBinding.categoryCount.text =
                resources.getQuantityString(R.plurals.apps_count, count, count)
            itemBinding.categoryCount.setTextColor(mutedText)

            itemBinding.moveUpButton.isEnabled = index > 0
            itemBinding.moveUpButton.alpha = if (index > 0) 1f else 0.3f
            itemBinding.moveUpButton.setOnClickListener {
                prefs.moveCategoryOrder(category.id, -1)
                renderCategoryList()
            }

            itemBinding.moveDownButton.isEnabled = index < categories.lastIndex
            itemBinding.moveDownButton.alpha = if (index < categories.lastIndex) 1f else 0.3f
            itemBinding.moveDownButton.setOnClickListener {
                prefs.moveCategoryOrder(category.id, 1)
                renderCategoryList()
            }

            itemBinding.editCategoryButton.setOnClickListener {
                showEditCategoryStyleDialog(category, categories)
            }

            itemBinding.deleteCategoryButton.visibility =
                if (category.isCustom) View.VISIBLE else View.GONE

            itemBinding.deleteCategoryButton.setOnClickListener {
                MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.delete_category_title, category.name))
                    .setMessage(R.string.delete_category_message)
                    .setPositiveButton(R.string.delete) { _, _ ->
                        prefs.removeCustomCategory(category.id)
                        renderCategoryList()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }

            itemBinding.root.setOnClickListener {
                showEditCategoryAppsDialog(category)
            }

            binding.categoryListContainer.addView(itemBinding.root)
        }
    }

    private fun showEditCategoryStyleDialog(
        category: LauncherCategory,
        allCategories: List<LauncherCategory>
    ) {
        val dialogBinding = DialogAddCategoryBinding.inflate(LayoutInflater.from(this))
        dialogBinding.categoryNameInput.setText(category.name)
        var chosenIconKey = category.iconKey

        val iconAdapter = IconPickerAdapter(
            options = CategoryIcons.pickerOptions,
            selectedKey = chosenIconKey
        ) { option ->
            chosenIconKey = option.key
        }
        dialogBinding.iconPickerRecycler.layoutManager = GridLayoutManager(this, 5)
        dialogBinding.iconPickerRecycler.adapter = iconAdapter

        val hideCheckBox = CheckBox(this).apply {
            text = getString(R.string.hide_category_label)
            isChecked = category.isHidden
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (10 * resources.displayMetrics.density).toInt()
            }
        }
        dialogBinding.root.addView(hideCheckBox)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.edit_category_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newName = dialogBinding.categoryNameInput.text?.toString()?.trim().orEmpty()
                if (newName.isEmpty()) {
                    dialogBinding.categoryNameInputLayout.error = getString(R.string.category_name_required)
                    return@setOnClickListener
                }
                val wantHidden = hideCheckBox.isChecked
                val visibleOthers = allCategories.count { it.id != category.id && !it.isHidden }
                if (wantHidden && visibleOthers == 0) {
                    Toast.makeText(this, R.string.cannot_hide_all_categories, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.updateCategoryAppearance(category.id, newName, chosenIconKey)
                prefs.setCategoryHidden(category.id, wantHidden)
                renderCategoryList()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showAddCustomCategoryDialog() {
        val dialogBinding = DialogAddCategoryBinding.inflate(LayoutInflater.from(this))
        var chosenIconKey = CategoryIcons.KEY_SHOPPING

        val iconAdapter = IconPickerAdapter(
            options = CategoryIcons.pickerOptions,
            selectedKey = chosenIconKey
        ) { option ->
            chosenIconKey = option.key
        }
        dialogBinding.iconPickerRecycler.layoutManager = GridLayoutManager(this, 5)
        dialogBinding.iconPickerRecycler.adapter = iconAdapter

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_custom_category)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.create, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = dialogBinding.categoryNameInput.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    dialogBinding.categoryNameInputLayout.error = getString(R.string.category_name_required)
                    return@setOnClickListener
                }
                val newCat = prefs.addCustomCategory(name, chosenIconKey)
                val customCategories = prefs.getCustomCategories()
                val overrides = prefs.getManualCategoryOverrides()
                val matchedCount = installedApps.count {
                    AppRepository.resolveCategoryId(it, customCategories, overrides) == newCat.id
                }
                renderCategoryList()
                dialog.dismiss()
                Toast.makeText(
                    this,
                    getString(R.string.category_created_toast, newCat.name, matchedCount),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        dialog.show()
    }

    private fun showEditCategoryAppsDialog(category: LauncherCategory) {
        if (installedApps.isEmpty()) {
            Toast.makeText(this, R.string.loading_apps_wait, Toast.LENGTH_SHORT).show()
            return
        }
        val customCategories = prefs.getCustomCategories()
        val overrides = prefs.getManualCategoryOverrides()

        val labels = installedApps.map { it.label }.toTypedArray()
        val checked = BooleanArray(installedApps.size) { index ->
            AppRepository.resolveCategoryId(
                installedApps[index],
                customCategories,
                overrides
            ) == category.id
        }
        val initialSet = installedApps.filterIndexed { i, _ -> checked[i] }
            .map { it.packageName }
            .toSet()

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.edit_category_apps_title, category.name))
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton(R.string.save) { _, _ ->
                val selected = installedApps.filterIndexed { i, _ -> checked[i] }
                    .map { it.packageName }
                    .toSet()
                prefs.setCategoryApps(category.id, selected, initialSet)
                renderCategoryList()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setupHiddenLockControls() {
        updateHiddenAndLockUi()

        binding.manageHiddenAppsButton.setOnClickListener {
            showManageHiddenAppsDialog()
        }

        binding.openHiddenVaultButton.setOnClickListener {
            startActivity(Intent(this, HiddenAppsActivity::class.java))
        }

        binding.manageLockedAppsButton.setOnClickListener {
            showManageLockedAppsDialog()
        }

        binding.pinLockSwitch.setOnClickListener {
            val wantLock = binding.pinLockSwitch.isChecked
            if (wantLock) {
                showSetPinDialog()
            } else {
                verifyBeforeDisablePin()
            }
        }

        binding.biometricSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.useBiometricUnlock = isChecked
        }
    }

    private fun updateHiddenAndLockUi() {
        val hiddenCount = prefs.getHiddenPackages().size
        binding.hiddenCountText.text =
            resources.getQuantityString(R.plurals.hidden_apps_count, hiddenCount, hiddenCount)
        binding.pinLockSwitch.isChecked = prefs.isLockEnabled && prefs.hasPinSet()
        binding.biometricSwitch.isEnabled = SecurityHelper.canUseBiometric(this)
        binding.biometricSwitch.isChecked = prefs.useBiometricUnlock && binding.biometricSwitch.isEnabled
    }

    private fun showManageHiddenAppsDialog() {
        if (installedApps.isEmpty()) {
            Toast.makeText(this, R.string.loading_apps_wait, Toast.LENGTH_SHORT).show()
            return
        }
        val hidden = prefs.getHiddenPackages()
        val labels = installedApps.map { it.label }.toTypedArray()
        val checked = BooleanArray(installedApps.size) { index ->
            installedApps[index].packageName in hidden
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.select_hidden_apps)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton(R.string.save) { _, _ ->
                val updated = installedApps.filterIndexed { i, _ -> checked[i] }
                    .map { it.packageName }
                    .toSet()
                prefs.setHiddenPackages(updated)
                updateHiddenAndLockUi()
                updatePinnedCountUi()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showManageLockedAppsDialog() {
        if (installedApps.isEmpty()) {
            Toast.makeText(this, R.string.loading_apps_wait, Toast.LENGTH_SHORT).show()
            return
        }
        if (!prefs.hasPinSet()) {
            Toast.makeText(this, R.string.set_pin_first, Toast.LENGTH_LONG).show()
            showSetPinDialog()
            return
        }
        val locked = prefs.getLockedPackages()
        val labels = installedApps.map { it.label }.toTypedArray()
        val checked = BooleanArray(installedApps.size) { index ->
            installedApps[index].packageName in locked
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.select_locked_apps)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton(R.string.save) { _, _ ->
                installedApps.forEachIndexed { idx, app ->
                    prefs.setPackageLocked(app.packageName, checked[idx])
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSetPinDialog() {
        val dialogBinding = DialogPinPromptBinding.inflate(LayoutInflater.from(this))
        dialogBinding.pinSubtitle.text = getString(R.string.set_pin_subtitle)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.set_pin_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                updateHiddenAndLockUi()
            }
            .setCancelable(false)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pin = dialogBinding.pinInput.text?.toString()?.trim().orEmpty()
                if (pin.length < 4) {
                    dialogBinding.pinInputLayout.error = getString(R.string.pin_min_digits)
                    return@setOnClickListener
                }
                prefs.setPin(pin)
                dialog.dismiss()
                updateHiddenAndLockUi()
                Toast.makeText(this, R.string.pin_enabled_toast, Toast.LENGTH_SHORT).show()
            }
        }
        dialog.show()
    }

    private fun verifyBeforeDisablePin() {
        val dialogBinding = DialogPinPromptBinding.inflate(LayoutInflater.from(this))
        dialogBinding.pinSubtitle.text = getString(R.string.confirm_pin_disable)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.disable_pin_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.disable, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                updateHiddenAndLockUi()
            }
            .setCancelable(false)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pin = dialogBinding.pinInput.text?.toString()?.trim().orEmpty()
                if (prefs.verifyPin(pin)) {
                    prefs.clearPin()
                    dialog.dismiss()
                    updateHiddenAndLockUi()
                    Toast.makeText(this, R.string.pin_disabled_toast, Toast.LENGTH_SHORT).show()
                } else {
                    dialogBinding.pinInputLayout.error = getString(R.string.incorrect_pin)
                }
            }
        }
        dialog.show()
    }

    private fun setupBackupControls() {
        binding.exportBackupButton.setOnClickListener {
            exportBackupLauncher.launch("lumen-launcher-backup.json")
        }
        binding.importBackupButton.setOnClickListener {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
        }
    }

    private fun writeBackupToUri(uri: Uri) {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = prefs.exportBackupJson()
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            Toast.makeText(
                this@SettingsActivity,
                if (ok) R.string.backup_exported else R.string.backup_export_failed,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun readBackupFromUri(uri: Uri) {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).readText()
                    } ?: return@withContext false
                    prefs.importBackupJson(json)
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                IconPackManager.clearCache()
                Toast.makeText(this@SettingsActivity, R.string.backup_restored, Toast.LENGTH_SHORT).show()
                recreateWithThemeMode(prefs.isDarkMode)
            } else {
                Toast.makeText(this@SettingsActivity, R.string.backup_restore_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val EXTRA_SCROLL_TARGET = "scroll_target"
    }
}
