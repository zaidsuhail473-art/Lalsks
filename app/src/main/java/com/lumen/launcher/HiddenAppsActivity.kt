package com.lumen.launcher

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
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
import com.lumen.launcher.databinding.ActivityHiddenAppsBinding
import com.lumen.launcher.databinding.DialogPinPromptBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.ui.AppGridAdapter
import com.lumen.launcher.util.SecurityHelper
import kotlinx.coroutines.launch

class HiddenAppsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHiddenAppsBinding
    private lateinit var prefs: LauncherPrefs
    private lateinit var adapter: AppGridAdapter
    private var unlocked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = LauncherPrefs(this)
        AppCompatDelegate.setDefaultNightMode(
            if (prefs.isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
        binding = ActivityHiddenAppsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySurfaceTheme()
        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = AppGridAdapter(
            onAppClick = { app ->
                AppRepository.launchApp(this, app, prefs)
            },
            onAppLongClick = { app ->
                MaterialAlertDialogBuilder(this)
                    .setTitle(app.label)
                    .setItems(
                        arrayOf(
                            getString(R.string.option_launch),
                            getString(R.string.option_unhide_app),
                            getString(R.string.option_app_info)
                        )
                    ) { _, which ->
                        when (which) {
                            0 -> AppRepository.launchApp(this, app, prefs)
                            1 -> {
                                prefs.setPackageHidden(app.packageName, false)
                                loadHiddenApps()
                            }
                            2 -> AppRepository.openAppInfo(this, app.packageName)
                        }
                    }
                    .show()
            }
        )

        binding.hiddenRecycler.layoutManager = GridLayoutManager(this, prefs.drawerColumns)
        binding.hiddenRecycler.adapter = adapter

        if (prefs.isLockEnabled && prefs.hasPinSet()) {
            binding.lockedPlaceholder.visibility = View.VISIBLE
            binding.hiddenRecycler.visibility = View.GONE
            binding.unlockButton.setOnClickListener { startUnlockFlow() }
            startUnlockFlow()
        } else {
            unlockAndLoad()
        }
    }

    private fun applySurfaceTheme() {
        val isDark = prefs.isDarkMode
        val bg = ContextCompat.getColor(
            this,
            if (isDark) R.color.settings_bg else R.color.settings_bg_light
        )
        val primary = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_primary_dark else R.color.text_primary_light
        )
        val muted = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_muted_dark else R.color.text_muted_light
        )
        binding.root.setBackgroundColor(bg)
        binding.toolbar.setTitleTextColor(primary)
        binding.toolbar.setNavigationIconTint(primary)
        binding.emptyHiddenText.setTextColor(muted)
        binding.lockedTitleText.setTextColor(primary)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    private fun startUnlockFlow() {
        if (prefs.useBiometricUnlock && SecurityHelper.canUseBiometric(this)) {
            SecurityHelper.showBiometricPrompt(
                activity = this,
                title = getString(R.string.unlock_hidden_title),
                subtitle = getString(R.string.unlock_hidden_subtitle),
                onSuccess = { unlockAndLoad() },
                onUsePinFallback = { showPinDialog() }
            )
        } else {
            showPinDialog()
        }
    }

    private fun showPinDialog() {
        val dialogBinding = DialogPinPromptBinding.inflate(LayoutInflater.from(this))
        dialogBinding.pinSubtitle.text = getString(R.string.enter_pin_prompt)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.unlock_hidden_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.unlock, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                if (!unlocked) finish()
            }
            .setCancelable(false)
            .create()

        dialog.setOnShowListener {
            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positive.setOnClickListener {
                val entered = dialogBinding.pinInput.text?.toString()?.trim().orEmpty()
                if (prefs.verifyPin(entered)) {
                    dialog.dismiss()
                    unlockAndLoad()
                } else {
                    dialogBinding.pinInputLayout.error = getString(R.string.incorrect_pin)
                }
            }
        }
        dialog.show()
    }

    private fun unlockAndLoad() {
        unlocked = true
        binding.lockedPlaceholder.visibility = View.GONE
        loadHiddenApps()
    }

    private fun loadHiddenApps() {
        lifecycleScope.launch {
            val hiddenSet = prefs.getHiddenPackages()
            val allApps = AppRepository.loadLaunchableApps(
                context = this@HiddenAppsActivity,
                customLabels = prefs.getCustomAppLabels(),
                iconPackPackage = prefs.iconPackPackage
            )
            val hiddenApps: List<AppInfo> = allApps.filter { it.packageName in hiddenSet }
            val textColor = ContextCompat.getColor(
                this@HiddenAppsActivity,
                if (prefs.isDarkMode) R.color.text_primary_dark else R.color.text_primary_light
            )
            adapter.submitList(hiddenApps)
            adapter.setAppearance(textColor, prefs.iconShape, prefs.showAppLabels, size = prefs.iconSize)
            if (hiddenApps.isEmpty()) {
                binding.emptyHiddenText.visibility = View.VISIBLE
                binding.hiddenRecycler.visibility = View.GONE
            } else {
                binding.emptyHiddenText.visibility = View.GONE
                binding.hiddenRecycler.visibility = View.VISIBLE
            }
        }
    }
}
