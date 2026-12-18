package com.lumen.launcher

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.app.SearchManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.lumen.launcher.data.AppRepository
import com.lumen.launcher.data.ContactsRepository
import com.lumen.launcher.data.LauncherPrefs
import com.lumen.launcher.data.WeatherRepository
import com.lumen.launcher.databinding.ActivityMainBinding
import com.lumen.launcher.databinding.BottomSheetHomeMenuBinding
import com.lumen.launcher.databinding.DialogFolderPopupBinding
import com.lumen.launcher.databinding.DialogPinPromptBinding
import com.lumen.launcher.databinding.DialogRenameInputBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.ClockStyle
import com.lumen.launcher.model.DoubleTapAction
import com.lumen.launcher.model.FlowerShape
import com.lumen.launcher.model.HomeDockItem
import com.lumen.launcher.model.HomeSwipeAction
import com.lumen.launcher.model.LauncherCategory
import com.lumen.launcher.model.LauncherFolder
import com.lumen.launcher.model.LauncherTheme
import com.lumen.launcher.model.PhoneContact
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
import com.lumen.launcher.service.LumenLockAccessibilityService
import com.lumen.launcher.service.LumenNotificationListenerService
import com.lumen.launcher.ui.AppGridAdapter
import com.lumen.launcher.ui.CategoryBarAdapter
import com.lumen.launcher.ui.DrawerPagerAdapter
import com.lumen.launcher.ui.FlowerWidgetView
import com.lumen.launcher.ui.HomeDockAdapter
import com.lumen.launcher.ui.WidgetStackAdapter
import com.lumen.launcher.util.MathEvaluator
import com.lumen.launcher.util.SecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: LauncherPrefs

    private lateinit var homeDockAdapter: HomeDockAdapter
    private lateinit var homeItemTouchHelper: ItemTouchHelper
    private lateinit var drawerPagerAdapter: DrawerPagerAdapter
    private lateinit var widgetStackAdapter: WidgetStackAdapter
    private lateinit var searchAdapter: AppGridAdapter
    private lateinit var categoryBarAdapter: CategoryBarAdapter

    private var appWidgetManager: AppWidgetManager? = null
    private var appWidgetHost: AppWidgetHost? = null
    private var pendingBindWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingBindProvider: AppWidgetProviderInfo? = null
    private var pendingConfigureWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingConfigureLabel: String = "Widget"
    private var pendingContactSlotIndex: Int = -1
    private var pendingContactsPermissionForSearch: Boolean = false

    private var allApps: List<AppInfo> = emptyList()
    private var cachedPhoneContacts: List<PhoneContact> = emptyList()
    private var categories: List<LauncherCategory> = emptyList()
    private var activeStackPages: List<WidgetStackPage> = emptyList()
    private var selectedCategoryId: String = "social"
    private var currentHomePage: Int = 0
    private var lastLoadedCity: String = ""
    private var isSyncingDrawerPage = false

    private var isTorchEnabled = false
    private var torchCameraId: String? = null
    private var torchCallback: CameraManager.TorchCallback? = null

    private var cachedWallpaperDrawable: BitmapDrawable? = null
    private var cachedWallpaperModified: Long = -1L

    private var isDrawerOpen = false
    private var isSearchOpen = false
    private var isNotesOpen = false
    private var isReorderMode = false
    private var isSyncingNotes = false

    private val popupHandler = Handler(Looper.getMainLooper())
    private val hidePopupRunnable = Runnable {
        binding.categoryPopupText.animate()
            .alpha(0f)
            .setDuration(180L)
            .withEndAction { binding.categoryPopupText.visibility = View.GONE }
            .start()
    }

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadAppsAndCategories()
        }
    }

    private val bindWidgetLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val widgetId = pendingBindWidgetId
            val provider = pendingBindProvider
            pendingBindWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingBindProvider = null
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID || provider == null) return@registerForActivityResult

            if (result.resultCode == Activity.RESULT_OK) {
                configureOrSaveWidget(widgetId, provider)
            } else {
                try {
                    appWidgetHost?.deleteAppWidgetId(widgetId)
                } catch (_: Exception) {
                }
            }
        }

    private val voiceSearchLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    openGoogleSearchQuery(spoken)
                }
            }
        }

    private val pickContactLauncher =
        registerForActivityResult(ActivityResultContracts.PickContact()) { contactUri: Uri? ->
            val slotIdx = pendingContactSlotIndex
            pendingContactSlotIndex = -1
            if (contactUri != null && slotIdx in 0..3) {
                resolvePickedContact(slotIdx, contactUri)
            }
        }

    private val requestContactsPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (pendingContactsPermissionForSearch) {
                pendingContactsPermissionForSearch = false
                if (granted) {
                    loadContactsForSearch()
                }
                return@registerForActivityResult
            }
            val slotIdx = pendingContactSlotIndex
            if (granted && slotIdx in 0..3) {
                try {
                    pickContactLauncher.launch(null)
                } catch (_: Exception) {
                    pendingContactSlotIndex = -1
                    showManualContactDialog(slotIdx, null)
                }
            } else if (slotIdx in 0..3) {
                pendingContactSlotIndex = -1
                showManualContactDialog(slotIdx, null)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = LauncherPrefs(this)
        AppCompatDelegate.setDefaultNightMode(
            if (prefs.isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initWidgetHost()
        initTorchManager()
        setupInsets()
        setupClockWeatherAndGoogleWidgets()
        setupPinnedHomeGrid()
        setupDrawer()
        setupSearch()
        setupNotesOverlay()
        setupGestures()
        setupBackHandler()
        registerPackageListener()
        LumenNotificationListenerService.setOnBadgesChangedListener {
            runOnUiThread { applyNotificationBadges() }
        }

        applyThemeAndWallpaper()
        loadCachedWeather()
        renderHomeWidgets()
        reloadAppsAndCategories()
        refreshWeather(showFeedback = false)
    }

    override fun onStart() {
        super.onStart()
        try {
            appWidgetHost?.startListening()
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            appWidgetHost?.stopListening()
        } catch (_: Exception) {
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isReorderMode) exitReorderMode()
        if (isNotesOpen) closeNotesOverlay()
        if (isSearchOpen) closeSearchOverlay()
        if (isDrawerOpen) closeAppDrawer()
    }

    override fun onResume() {
        super.onResume()
        applyThemeAndWallpaper()
        renderHomeWidgets()
        reloadAppsAndCategories()

        val currentCity = prefs.weatherCity
        val cached = prefs.getCachedWeather()
        val isStale = cached == null ||
            System.currentTimeMillis() - cached.updatedAtMillis > 30 * 60 * 1000L
        if (currentCity != lastLoadedCity || isStale) {
            refreshWeather(showFeedback = false)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        popupHandler.removeCallbacks(hidePopupRunnable)
        LumenNotificationListenerService.setOnBadgesChangedListener(null)
        torchCallback?.let { cb ->
            try {
                val cm = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                cm?.unregisterTorchCallback(cb)
            } catch (_: Exception) {
            }
        }
        try {
            unregisterReceiver(packageChangeReceiver)
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingConfigureWidgetId
            val label = pendingConfigureLabel
            pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                if (resultCode == Activity.RESULT_OK) {
                    finalizeWidgetAdd(widgetId, label)
                } else {
                    try {
                        appWidgetHost?.deleteAppWidgetId(widgetId)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun initWidgetHost() {
        try {
            appWidgetManager = AppWidgetManager.getInstance(this)
            appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)
        } catch (_: Exception) {
            appWidgetManager = null
            appWidgetHost = null
        }
    }

    private fun initTorchManager() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            val cb = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) {
                        isTorchEnabled = enabled
                    }
                }
            }
            torchCallback = cb
            cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
            torchCameraId = null
        }
    }

    private fun toggleFlashlightTorch() {
        val cm = getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val camId = torchCameraId
        if (cm == null || camId == null) {
            Toast.makeText(this, R.string.torch_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val next = !isTorchEnabled
            cm.setTorchMode(camId, next)
            isTorchEnabled = next
            Toast.makeText(
                this,
                if (next) R.string.torch_on_toast else R.string.torch_off_toast,
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.torch_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomSafe = maxOf(sysBars.bottom, gestures.bottom)

            binding.homeClockWeatherContainer.setPadding(
                dp(22),
                sysBars.top + dp(24),
                dp(22),
                bottomSafe + dp(4)
            )
            binding.drawerContentContainer.setPadding(
                0,
                sysBars.top + dp(12),
                0,
                bottomSafe
            )
            binding.searchContentContainer.setPadding(
                dp(20),
                sysBars.top + dp(16),
                dp(20),
                maxOf(bottomSafe, ime.bottom) + dp(12)
            )
            binding.notesContentContainer.setPadding(
                dp(20),
                sysBars.top + dp(16),
                dp(20),
                maxOf(bottomSafe, ime.bottom) + dp(16)
            )
            insets
        }
    }

    private fun setupClockWeatherAndGoogleWidgets() {
        binding.clockContainer.setOnClickListener {
            openSystemClock()
        }
        binding.weatherContainer.setOnClickListener {
            handleWeatherTap()
        }
        binding.weatherContainer.setOnLongClickListener {
            refreshWeather(showFeedback = true)
            true
        }
        binding.reorderDoneButton.setOnClickListener {
            exitReorderMode()
        }

        widgetStackAdapter = WidgetStackAdapter(
            onGoogleSearchClick = { openGoogleAppSearch() },
            onVoiceSearchClick = { launchVoiceSearch() },
            onFindAppsClick = { openSearchOverlay() },
            onQuickNotesClick = { openNotesOverlay() },
            onScreenshotsChipClick = { openRecentScreenshots() },
            onContactClick = { slotIdx, contact ->
                if (contact != null) {
                    dialPhoneNumber(contact.phone)
                } else {
                    showEditContactChooser(slotIdx, null)
                }
            },
            onContactLongClick = { slotIdx, contact ->
                showContactOptionsDialog(slotIdx, contact)
            },
            onRoutineClick = { tile ->
                executeRoutineTile(tile)
            },
            onRoutineLongClick = { tile ->
                showCustomizeRoutineTileDialog(tile)
            },
            onSystemWidgetManageClick = { entry ->
                showWidgetOptionsDialog(entry)
            }
        )
        binding.widgetStackPager.adapter = widgetStackAdapter
        binding.widgetStackPager.offscreenPageLimit = 1
        binding.widgetStackPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateWidgetStackDots(position)
            }
        })
        binding.widgetStackCustomizeBtn.setOnClickListener {
            showWidgetStackCustomizeDialog()
        }
    }

    private fun setupPinnedHomeGrid() {
        homeDockAdapter = HomeDockAdapter(
            onAppClick = { app ->
                launchAppWithLockCheck(app)
            },
            onAppLongClick = { app ->
                showPinnedAppOptionsDialog(app)
            },
            onFolderClick = { folder ->
                showFolderPopupDialog(folder)
            },
            onFolderLongClick = { folder ->
                showFolderOptionsDialog(folder)
            },
            onStartDrag = { vh ->
                homeItemTouchHelper.startDrag(vh)
            }
        )

        val callback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
            0
        ) {
            override fun isLongPressDragEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return homeDockAdapter.onItemMove(
                    viewHolder.bindingAdapterPosition,
                    target.bindingAdapterPosition
                )
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                prefs.setHomeSlotsForPage(currentHomePage, homeDockAdapter.getSlotKeys())
            }
        }
        homeItemTouchHelper = ItemTouchHelper(callback)
        homeItemTouchHelper.attachToRecyclerView(binding.homePinnedRecycler)

        binding.homePinnedRecycler.layoutManager = GridLayoutManager(this, prefs.homeColumns)
        binding.homePinnedRecycler.adapter = homeDockAdapter
        binding.homePinnedRecycler.itemAnimator = null
        binding.homePinnedRecycler.isSlotOccupied = { pos -> homeDockAdapter.isSlotOccupiedAt(pos) }
        binding.homePinnedRecycler.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            val newH = bottom - top
            val oldH = oldBottom - oldTop
            if (newH > 0 && newH != oldH) {
                homeDockAdapter.setRowHeightPx((newH / LauncherPrefs.HOME_ROWS).coerceIn(dp(54), dp(98)))
            }
        }
        binding.homePinnedRecycler.post {
            val h = binding.homePinnedRecycler.height
            if (h > 0) {
                homeDockAdapter.setRowHeightPx((h / LauncherPrefs.HOME_ROWS).coerceIn(dp(54), dp(98)))
            }
        }

        binding.homeBottomSearchPill.setOnClickListener {
            openSearchOverlay()
        }
        binding.homePageDot1.setOnClickListener { switchHomePage(0) }
        binding.homePageDot2.setOnClickListener { switchHomePage(1) }
        binding.homePageDotsRow.setOnClickListener {
            switchHomePage(if (currentHomePage == 0) 1 else 0)
        }
    }

    private fun switchHomePage(targetPage: Int) {
        if (!prefs.enableSecondHomePage) {
            currentHomePage = 0
            return
        }
        val clamped = targetPage.coerceIn(0, 1)
        if (clamped == currentHomePage) return
        val slideOutDir = if (clamped > currentHomePage) -dp(36).toFloat() else dp(36).toFloat()
        currentHomePage = clamped
        binding.homePinnedRecycler.animate()
            .alpha(0.25f)
            .translationX(slideOutDir)
            .setDuration(105L)
            .withEndAction {
                renderPinnedHomeApps()
                binding.homePinnedRecycler.translationX = -slideOutDir
                binding.homePinnedRecycler.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(150L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun enterReorderMode() {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        if (prefs.getHomeSlotsForPage(currentHomePage).all { it.isBlank() }) {
            Toast.makeText(this, R.string.manage_pinned_apps, Toast.LENGTH_SHORT).show()
            return
        }
        isReorderMode = true
        binding.homePinnedRecycler.isReorderActive = true
        binding.reorderBanner.visibility = View.VISIBLE
        homeDockAdapter.setReorderMode(true)
    }

    private fun exitReorderMode() {
        isReorderMode = false
        binding.homePinnedRecycler.isReorderActive = false
        binding.reorderBanner.visibility = View.GONE
        homeDockAdapter.setReorderMode(false)
        prefs.setHomeSlotsForPage(currentHomePage, homeDockAdapter.getSlotKeys())
    }

    private fun setupDrawer() {
        drawerPagerAdapter = DrawerPagerAdapter(
            onAppClick = { app ->
                launchAppWithLockCheck(app)
            },
            onAppLongClick = { app ->
                showAppOptionsDialog(app)
            },
            onPullDownToClose = { dy ->
                val height = binding.root.height.takeIf { it > 0 }?.toFloat() ?: 1600f
                binding.drawerOverlay.translationY = dy * 0.78f
                binding.drawerOverlay.alpha = (1f - (dy / height) * 0.35f).coerceIn(0.6f, 1f)
            },
            onPullRelease = { dy, velocityY ->
                if (dy > dp(86) || velocityY > 520f) {
                    closeAppDrawer()
                } else {
                    binding.drawerOverlay.animate().cancel()
                    binding.drawerOverlay.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(170L)
                        .setInterpolator(DecelerateInterpolator(1.6f))
                        .setListener(null)
                        .start()
                }
            }
        )
        binding.drawerViewPager.adapter = drawerPagerAdapter
        binding.drawerViewPager.offscreenPageLimit = 1
        binding.drawerViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (isSyncingDrawerPage) return
                val cat = categories.getOrNull(position) ?: return
                if (selectedCategoryId != cat.id) {
                    selectedCategoryId = cat.id
                    categoryBarAdapter.setSelectedCategory(cat.id)
                    binding.categoryBarRecycler.smoothScrollToPosition(position)
                    if (isDrawerOpen) {
                        showCategoryPopup(cat.name)
                    }
                }
            }
        })

        categoryBarAdapter = CategoryBarAdapter(
            onCategoryClick = { category ->
                selectCategory(category, showPopup = true)
            },
            onCategoryLongClick = { category ->
                showCategoryBarLongPressMenu(category)
            }
        )
        binding.categoryBarRecycler.layoutManager =
            LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        binding.categoryBarRecycler.adapter = categoryBarAdapter

        setupDrawerHandleTouch()
        binding.drawerSearchButton.setOnClickListener {
            closeAppDrawer()
            openSearchOverlay()
        }
    }

    private fun setupDrawerHandleTouch() {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startY = 0f
        var dragging = false

        binding.drawerHandleArea.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - startY).coerceAtLeast(0f)
                    if (dy > touchSlop) dragging = true
                    if (dragging) {
                        val height = binding.root.height.takeIf { it > 0 }?.toFloat() ?: 1600f
                        binding.drawerOverlay.translationY = dy * 0.78f
                        binding.drawerOverlay.alpha = (1f - (dy / height) * 0.35f).coerceIn(0.6f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = (event.rawY - startY).coerceAtLeast(0f)
                    if (!dragging) {
                        v.performClick()
                        closeAppDrawer()
                    } else if (dy > dp(72)) {
                        closeAppDrawer()
                    } else {
                        binding.drawerOverlay.animate()
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(170L)
                            .setInterpolator(DecelerateInterpolator(1.6f))
                            .setListener(null)
                            .start()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun selectCategory(category: LauncherCategory, showPopup: Boolean) {
        val targetIdx = categories.indexOfFirst { it.id == category.id }
        if (targetIdx >= 0) {
            selectedCategoryId = category.id
            categoryBarAdapter.setSelectedCategory(category.id)
            binding.categoryBarRecycler.smoothScrollToPosition(targetIdx)
            if (binding.drawerViewPager.currentItem != targetIdx) {
                binding.drawerViewPager.setCurrentItem(targetIdx, true)
            }
        }
        if (showPopup) {
            showCategoryPopup(category.name)
        }
    }

    private fun setupSearch() {
        searchAdapter = AppGridAdapter(
            onAppClick = { app ->
                closeSearchOverlay()
                launchAppWithLockCheck(app)
            },
            onAppLongClick = { app ->
                showAppOptionsDialog(app)
            }
        )
        binding.searchResultsRecycler.layoutManager = GridLayoutManager(this, 4)
        binding.searchResultsRecycler.adapter = searchAdapter

        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterSearchResults(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.searchEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_GO) {
                val first = searchAdapter.currentList.firstOrNull()
                if (first != null) {
                    closeSearchOverlay()
                    launchAppWithLockCheck(first)
                } else {
                    val q = binding.searchEditText.text?.toString()?.trim().orEmpty()
                    if (q.isNotEmpty()) openWebSearch(q)
                }
                true
            } else {
                false
            }
        }

        binding.searchClearButton.setOnClickListener {
            if (binding.searchEditText.text.isNullOrEmpty()) {
                closeSearchOverlay()
            } else {
                binding.searchEditText.setText("")
            }
        }

        binding.searchPlayStoreButton.setOnClickListener {
            val q = binding.searchEditText.text?.toString()?.trim().orEmpty()
            if (q.isNotEmpty()) openPlayStoreSearch(q)
        }
        binding.searchWebButton.setOnClickListener {
            val q = binding.searchEditText.text?.toString()?.trim().orEmpty()
            if (q.isNotEmpty()) openWebSearch(q)
        }

        binding.searchContactsPermissionBtn.setOnClickListener {
            pendingContactsPermissionForSearch = true
            requestContactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
        }

        binding.searchScrim.setOnClickListener { closeSearchOverlay() }
    }

    private fun setupNotesOverlay() {
        binding.notesCloseButton.setOnClickListener { closeNotesOverlay() }
        binding.notesEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!isSyncingNotes) {
                    prefs.quickNotesText = s?.toString().orEmpty()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun openNotesOverlay() {
        if (isNotesOpen) return
        isNotesOpen = true
        isSyncingNotes = true
        binding.notesEditText.setText(prefs.quickNotesText)
        binding.notesEditText.setSelection(binding.notesEditText.text?.length ?: 0)
        isSyncingNotes = false

        binding.notesOverlay.visibility = View.VISIBLE
        binding.notesOverlay.alpha = 0f
        binding.notesOverlay.animate().alpha(1f).setDuration(180L).start()
    }

    private fun closeNotesOverlay() {
        if (!isNotesOpen) return
        isNotesOpen = false
        WindowInsetsControllerCompat(window, binding.notesEditText).hide(WindowInsetsCompat.Type.ime())
        binding.notesEditText.clearFocus()
        binding.notesOverlay.animate()
            .alpha(0f)
            .setDuration(150L)
            .withEndAction {
                if (!isNotesOpen) binding.notesOverlay.visibility = View.GONE
            }
            .start()
    }

    private fun setupGestures() {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var downY = 0f
        var downX = 0f
        var gestureHandled = false
        var startedInSystemEdge = false
        var twoFingerActive = false
        var twoFingerStartY = 0f

        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onLongPress(e: MotionEvent) {
                    if (!isDrawerOpen && !isSearchOpen && !isNotesOpen && !startedInSystemEdge && !twoFingerActive) {
                        gestureHandled = true
                        binding.homeCanvas.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        val emptySlot = findEmptyHomeSlotAt(e.rawX, e.rawY)
                        openHomeLongPressMenu(emptySlot)
                    }
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (!isDrawerOpen && !isSearchOpen && !isNotesOpen && !startedInSystemEdge) {
                        gestureHandled = true
                        handleHomeDoubleTap()
                        return true
                    }
                    return false
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null || isDrawerOpen || isSearchOpen || isNotesOpen || startedInSystemEdge || twoFingerActive) {
                        return false
                    }
                    val dy = e2.rawY - e1.rawY
                    val dx = e2.rawX - e1.rawX
                    if (abs(dy) > abs(dx) && abs(dy) > dp(48) && abs(velocityY) > 200f) {
                        gestureHandled = true
                        if (dy < 0) openAppDrawer() else openSearchOverlay()
                        return true
                    }
                    if (abs(dx) > abs(dy) && abs(dx) > dp(52) && abs(velocityX) > 240f) {
                        gestureHandled = true
                        if (prefs.enableSecondHomePage) {
                            if (dx < 0 && currentHomePage == 0) {
                                switchHomePage(1)
                                return true
                            } else if (dx > 0 && currentHomePage == 1) {
                                switchHomePage(0)
                                return true
                            }
                        }
                        val action = if (dx < 0) prefs.homeSwipeLeftAction else prefs.homeSwipeRightAction
                        executeHomeSwipeAction(action)
                        return true
                    }
                    return false
                }
            }
        )

        binding.homeGestureSurface.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    downX = event.rawX
                    gestureHandled = false
                    twoFingerActive = false
                    val width = binding.root.width
                    val height = binding.root.height
                    val edgeGuard = dp(24)
                    startedInSystemEdge =
                        downX < edgeGuard ||
                            (width > 0 && downX > width - edgeGuard) ||
                            (height > 0 && downY > height - dp(20))
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount >= 2 && !isDrawerOpen && !isSearchOpen && !isNotesOpen) {
                        twoFingerActive = true
                        twoFingerStartY = (event.getY(0) + event.getY(1)) * 0.5f
                    }
                }
                MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (event.pointerCount <= 1) twoFingerActive = false
                }
            }

            if (!twoFingerActive) {
                gestureDetector.onTouchEvent(event)
            }

            if (event.actionMasked == MotionEvent.ACTION_MOVE &&
                !gestureHandled &&
                !isDrawerOpen &&
                !isSearchOpen &&
                !isNotesOpen &&
                !startedInSystemEdge
            ) {
                if (twoFingerActive && event.pointerCount >= 2) {
                    val midY = (event.getY(0) + event.getY(1)) * 0.5f
                    if (twoFingerStartY - midY > dp(56)) {
                        gestureHandled = true
                        executeHomeSwipeAction(prefs.twoFingerSwipeAction)
                    }
                } else {
                    val dy = event.rawY - downY
                    val dx = event.rawX - downX
                    if (abs(dy) > maxOf(touchSlop * 4, dp(64)) && abs(dy) > abs(dx) * 1.3f) {
                        gestureHandled = true
                        if (dy < 0) openAppDrawer() else openSearchOverlay()
                    } else if (abs(dx) > maxOf(touchSlop * 4, dp(72)) && abs(dx) > abs(dy) * 1.35f) {
                        gestureHandled = true
                        if (prefs.enableSecondHomePage) {
                            if (dx < 0 && currentHomePage == 0) {
                                switchHomePage(1)
                                return@setOnTouchListener true
                            } else if (dx > 0 && currentHomePage == 1) {
                                switchHomePage(0)
                                return@setOnTouchListener true
                            }
                        }
                        val action = if (dx < 0) prefs.homeSwipeLeftAction else prefs.homeSwipeRightAction
                        executeHomeSwipeAction(action)
                    }
                }
            }
            true
        }
    }

    private fun executeHomeSwipeAction(action: HomeSwipeAction) {
        when (action) {
            HomeSwipeAction.NONE -> Unit
            HomeSwipeAction.OPEN_NOTES -> openNotesOverlay()
            HomeSwipeAction.OPEN_VAULT -> startActivity(Intent(this, HiddenAppsActivity::class.java))
            HomeSwipeAction.OPEN_SEARCH -> openSearchOverlay()
            HomeSwipeAction.OPEN_DRAWER -> openAppDrawer()
            HomeSwipeAction.OPEN_WEATHER -> handleWeatherTap()
            HomeSwipeAction.EXPAND_NOTIFICATIONS -> expandNotificationShade()
        }
    }

    @SuppressLint("WrongConstant")
    private fun expandNotificationShade() {
        try {
            val sbService = getSystemService("statusbar") ?: return
            val statusbarManager = Class.forName("android.app.StatusBarManager")
            val method = statusbarManager.getMethod("expandNotificationsPanel")
            method.invoke(sbService)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.notifications_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleHomeDoubleTap() {
        when (prefs.doubleTapAction) {
            DoubleTapAction.NONE -> Unit
            DoubleTapAction.OPEN_SEARCH -> openSearchOverlay()
            DoubleTapAction.OPEN_VAULT -> startActivity(Intent(this, HiddenAppsActivity::class.java))
            DoubleTapAction.OPEN_NOTES -> openNotesOverlay()
            DoubleTapAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                    Toast.makeText(this, R.string.lock_unsupported_android, Toast.LENGTH_SHORT).show()
                    return
                }
                if (!LumenLockAccessibilityService.lockScreenNow()) {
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
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        isReorderMode -> exitReorderMode()
                        isNotesOpen -> closeNotesOverlay()
                        isSearchOpen -> closeSearchOverlay()
                        isDrawerOpen -> closeAppDrawer()
                    }
                }
            }
        )
    }

    private fun registerPackageListener() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            this,
            packageChangeReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun reloadAppsAndCategories() {
        lifecycleScope.launch {
            categories = prefs.getAllCategories()
            if (categories.none { it.id == selectedCategoryId }) {
                selectedCategoryId = categories.firstOrNull()?.id ?: "social"
            }
            categoryBarAdapter.submitCategories(categories, selectedCategoryId)

            allApps = AppRepository.loadLaunchableApps(
                context = this@MainActivity,
                customLabels = prefs.getCustomAppLabels(),
                iconPackPackage = prefs.iconPackPackage
            )
            renderPinnedHomeApps()
            renderHomeWidgets()
            renderDrawerPages()
            if (isSearchOpen) {
                filterSearchResults(binding.searchEditText.text?.toString().orEmpty())
            }
        }
    }

    private fun renderPinnedHomeApps() {
        if (!prefs.enableSecondHomePage) {
            currentHomePage = 0
        }
        val hidden = prefs.getHiddenPackages()
        val rawSlots = prefs.getHomeSlotsForPage(currentHomePage)
        val visibleCount = prefs.getVisibleHomeSlotCount()
        val appMap = buildMap<String, AppInfo> {
            for (app in allApps) {
                put(app.uniqueKey, app)
                if (!containsKey(app.packageName)) {
                    put(app.packageName, app)
                }
            }
        }
        val folderMap = prefs.getFolders().associateBy { it.id }

        val cleanedSlots = MutableList(LauncherPrefs.MAX_PINNED_APPS) { "" }
        val dockItems = mutableListOf<HomeDockItem>()
        var hasAnyItem = false

        for (i in 0 until LauncherPrefs.MAX_PINNED_APPS) {
            val key = rawSlots.getOrNull(i).orEmpty()
            var resolvedItem: HomeDockItem = HomeDockItem.EmptySlot(i)
            if (key.startsWith(HomeDockItem.FOLDER_PREFIX)) {
                val folderId = key.removePrefix(HomeDockItem.FOLDER_PREFIX)
                val folder = folderMap[folderId]
                if (folder != null) {
                    val folderApps = folder.packages
                        .filterNot { it in hidden }
                        .mapNotNull { appMap[it] }
                    cleanedSlots[i] = key
                    resolvedItem = HomeDockItem.FolderEntry(folder, folderApps)
                    if (i < visibleCount) hasAnyItem = true
                }
            } else if (key.isNotBlank() && key !in hidden) {
                val app = appMap[key]
                if (app != null) {
                    cleanedSlots[i] = key
                    resolvedItem = HomeDockItem.AppEntry(app)
                    if (i < visibleCount) hasAnyItem = true
                }
            }
            if (i < visibleCount) {
                dockItems.add(resolvedItem)
            }
        }

        if (cleanedSlots != rawSlots && allApps.isNotEmpty()) {
            prefs.setHomeSlotsForPage(currentHomePage, cleanedSlots)
        }

        homeDockAdapter.submitItems(dockItems)
        binding.homePinnedRecycler.visibility = View.VISIBLE
        updateHomePageDotsUi()
        if (!hasAnyItem && isReorderMode) {
            exitReorderMode()
        }
    }

    private fun updateHomePageDotsUi() {
        if (!prefs.enableSecondHomePage) {
            binding.homePageDotsRow.visibility = View.GONE
            return
        }
        binding.homePageDotsRow.visibility = View.VISIBLE
        val hasPhoto = prefs.wallpaperMode != WallpaperMode.THEME_SOLID
        val activeColor = if (hasPhoto || prefs.theme.isDark) Color.WHITE else Color.parseColor("#0F172A")
        val inactiveColor = if (hasPhoto || prefs.theme.isDark) 0x55FFFFFF else 0x440F172A

        val lp1 = binding.homePageDot1.layoutParams
        val lp2 = binding.homePageDot2.layoutParams
        lp1.width = dp(if (currentHomePage == 0) 14 else 6)
        lp1.height = dp(6)
        lp2.width = dp(if (currentHomePage == 1) 14 else 6)
        lp2.height = dp(6)
        binding.homePageDot1.layoutParams = lp1
        binding.homePageDot2.layoutParams = lp2
        binding.homePageDot1.backgroundTintList = ColorStateList.valueOf(if (currentHomePage == 0) activeColor else inactiveColor)
        binding.homePageDot2.backgroundTintList = ColorStateList.valueOf(if (currentHomePage == 1) activeColor else inactiveColor)
    }

    private fun renderDrawerPages() {
        val hidden = prefs.getHiddenPackages()
        val customCategories = prefs.getCustomCategories()
        val overrides = prefs.getManualCategoryOverrides()
        val cols = prefs.drawerColumns

        val grouped = HashMap<String, MutableList<AppInfo>>(categories.size)
        categories.forEach { grouped[it.id] = mutableListOf() }

        for (app in allApps) {
            if (app.packageName in hidden) continue
            val catId = AppRepository.resolveCategoryId(app, customCategories, overrides)
            grouped[catId]?.add(app)
        }

        isSyncingDrawerPage = true
        drawerPagerAdapter.submitData(categories, grouped, cols)
        val targetIdx = categories.indexOfFirst { it.id == selectedCategoryId }.coerceAtLeast(0)
        if (categories.isNotEmpty() && binding.drawerViewPager.currentItem != targetIdx) {
            binding.drawerViewPager.setCurrentItem(targetIdx, false)
        }
        isSyncingDrawerPage = false
    }

    private fun showCategoryPopup(categoryName: String) {
        popupHandler.removeCallbacks(hidePopupRunnable)
        binding.categoryPopupText.text = categoryName
        binding.categoryPopupText.visibility = View.VISIBLE
        binding.categoryPopupText.alpha = 0f
        binding.categoryPopupText.animate()
            .alpha(1f)
            .setDuration(120L)
            .start()
        popupHandler.postDelayed(hidePopupRunnable, 1000L)
    }

    private fun showCategoryBarLongPressMenu(category: LauncherCategory) {
        val options = arrayOf(
            getString(R.string.edit_category_apps_title, category.name),
            getString(R.string.open_hidden_vault)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(category.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> startActivity(Intent(this, SettingsActivity::class.java).apply {
                        putExtra(SettingsActivity.EXTRA_SCROLL_TARGET, "categories")
                    })
                    1 -> startActivity(Intent(this, HiddenAppsActivity::class.java))
                }
            }
            .show()
    }

    private fun openAppDrawer() {
        if (isDrawerOpen) return
        if (isReorderMode) exitReorderMode()
        isDrawerOpen = true
        renderDrawerPages()
        val height = binding.root.height.takeIf { it > 0 }?.toFloat() ?: 1600f
        binding.drawerOverlay.visibility = View.VISIBLE
        binding.drawerOverlay.translationY = height * 0.35f
        binding.drawerOverlay.alpha = 0f
        binding.drawerOverlay.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(230L)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .setListener(null)
            .start()
    }

    private fun closeAppDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        val height = binding.root.height.takeIf { it > 0 }?.toFloat() ?: 1600f
        binding.drawerOverlay.animate()
            .translationY(height * 0.35f)
            .alpha(0f)
            .setDuration(190L)
            .setInterpolator(DecelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!isDrawerOpen) {
                        binding.drawerOverlay.visibility = View.GONE
                        binding.drawerOverlay.translationY = 0f
                        binding.drawerOverlay.alpha = 1f
                    }
                }
            })
            .start()
    }

    private fun openSearchOverlay() {
        if (isSearchOpen) return
        if (isReorderMode) exitReorderMode()
        isSearchOpen = true
        binding.searchEditText.setText("")
        loadContactsForSearch()
        filterSearchResults("")
        binding.searchOverlay.visibility = View.VISIBLE
        binding.searchOverlay.alpha = 0f
        binding.searchOverlay.translationY = -dp(24).toFloat()
        binding.searchOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(180L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                binding.searchEditText.requestFocus()
                WindowInsetsControllerCompat(window, binding.searchEditText)
                    .show(WindowInsetsCompat.Type.ime())
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(binding.searchEditText, InputMethodManager.SHOW_IMPLICIT)
            }
            .start()
    }

    private fun closeSearchOverlay() {
        if (!isSearchOpen) return
        isSearchOpen = false
        WindowInsetsControllerCompat(window, binding.searchEditText)
            .hide(WindowInsetsCompat.Type.ime())
        binding.searchEditText.clearFocus()
        binding.searchOverlay.animate()
            .alpha(0f)
            .translationY(-dp(20).toFloat())
            .setDuration(150L)
            .withEndAction {
                if (!isSearchOpen) {
                    binding.searchOverlay.visibility = View.GONE
                }
            }
            .start()
    }

    private fun loadContactsForSearch() {
        if (!ContactsRepository.hasReadContactsPermission(this)) {
            cachedPhoneContacts = emptyList()
            if (isSearchOpen) filterSearchResults(binding.searchEditText.text?.toString().orEmpty())
            return
        }
        lifecycleScope.launch {
            cachedPhoneContacts = ContactsRepository.loadPhoneContacts(this@MainActivity)
            if (isSearchOpen) {
                filterSearchResults(binding.searchEditText.text?.toString().orEmpty())
            }
        }
    }

    private fun filterSearchResults(query: String) {
        val hidden = prefs.getHiddenPackages()
        val trimmed = query.trim()
        val lower = trimmed.lowercase()

        val theme = prefs.theme
        val primaryText = when (theme) {
            LauncherTheme.LIGHT -> Color.parseColor("#0F172A")
            LauncherTheme.MINIMAL_GREY -> Color.parseColor("#F4F4F5")
            LauncherTheme.AMOLED_DARK -> Color.WHITE
        }
        val mutedText = when (theme) {
            LauncherTheme.LIGHT -> Color.parseColor("#475569")
            LauncherTheme.MINIMAL_GREY -> Color.parseColor("#A1A1AA")
            LauncherTheme.AMOLED_DARK -> Color.parseColor("#9CA3AF")
        }
        val activeTint = when (theme) {
            LauncherTheme.LIGHT -> Color.parseColor("#0284C7")
            LauncherTheme.MINIMAL_GREY -> Color.WHITE
            LauncherTheme.AMOLED_DARK -> Color.parseColor("#38BDF8")
        }
        val cardSurface = when (theme) {
            LauncherTheme.LIGHT -> Color.parseColor("#E2E8F0")
            LauncherTheme.MINIMAL_GREY -> Color.parseColor("#2B2F36")
            LauncherTheme.AMOLED_DARK -> Color.parseColor("#141418")
        }

        // 1. Instant Calculator
        val mathResult = MathEvaluator.tryEvaluate(trimmed)
        if (mathResult != null) {
            binding.searchCalcCard.visibility = View.VISIBLE
            binding.searchCalcCard.backgroundTintList = ColorStateList.valueOf(cardSurface)
            binding.searchCalcIcon.imageTintList = ColorStateList.valueOf(activeTint)
            binding.searchCalcExpression.setTextColor(mutedText)
            binding.searchCalcResult.setTextColor(primaryText)
            binding.searchCalcExpression.text = mathResult.expression
            binding.searchCalcResult.text = "= ${mathResult.formattedResult}"
            binding.searchCalcCard.setOnClickListener {
                val cb = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cb?.setPrimaryClip(ClipData.newPlainText("Result", mathResult.formattedResult))
                Toast.makeText(
                    this,
                    getString(R.string.search_calc_copied, mathResult.formattedResult),
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            binding.searchCalcCard.visibility = View.GONE
        }

        // 2. Direct Phone Number Card (e.g. 03001234567)
        val digitsOnly = trimmed.replace(Regex("[^0-9+]"), "")
        val isPhoneLike = digitsOnly.length >= 4 && trimmed.none { it.isLetter() } && mathResult == null
        if (isPhoneLike) {
            binding.searchDirectDialCard.visibility = View.VISIBLE
            binding.searchDirectDialCard.backgroundTintList = ColorStateList.valueOf(cardSurface)
            binding.searchDialTitle.setTextColor(primaryText)
            binding.searchDialTitle.text = getString(R.string.search_dial_number, trimmed)
            binding.searchDialCallBtn.imageTintList = ColorStateList.valueOf(activeTint)
            binding.searchDialWhatsAppBtn.imageTintList = ColorStateList.valueOf(Color.parseColor("#22C55E"))
            binding.searchDialSmsBtn.imageTintList = ColorStateList.valueOf(mutedText)
            binding.searchDialCallBtn.setOnClickListener {
                closeSearchOverlay()
                dialPhoneNumber(digitsOnly)
            }
            binding.searchDialWhatsAppBtn.setOnClickListener {
                closeSearchOverlay()
                openWhatsAppContact(digitsOnly)
            }
            binding.searchDialSmsBtn.setOnClickListener {
                closeSearchOverlay()
                openSmsContact(digitsOnly)
            }
        } else {
            binding.searchDirectDialCard.visibility = View.GONE
        }

        // 3. Quick System Shortcuts
        binding.searchShortcutsContainer.removeAllViews()
        val shortcuts = if (lower.isNotEmpty()) buildMatchingShortcuts(lower) else emptyList()
        if (shortcuts.isNotEmpty()) {
            binding.searchShortcutsHeader.visibility = View.VISIBLE
            binding.searchShortcutsContainer.visibility = View.VISIBLE
            binding.searchShortcutsHeader.setTextColor(activeTint)
            shortcuts.forEach { (title, iconRes, onRun) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_search_card)
                    backgroundTintList = ColorStateList.valueOf(cardSurface)
                    setOnClickListener {
                        closeSearchOverlay()
                        onRun()
                    }
                }
                val icon = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
                    setImageResource(iconRes)
                    imageTintList = ColorStateList.valueOf(activeTint)
                }
                val labelView = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(10)
                    }
                    text = title
                    textSize = 14f
                    setTextColor(primaryText)
                }
                row.addView(icon)
                row.addView(labelView)
                binding.searchShortcutsContainer.addView(row)
            }
        } else {
            binding.searchShortcutsHeader.visibility = View.GONE
            binding.searchShortcutsContainer.visibility = View.GONE
        }

        // 4. Contacts Search (Name or Number + Call / WhatsApp / SMS)
        binding.searchContactsContainer.removeAllViews()
        val hasContactsPerm = ContactsRepository.hasReadContactsPermission(this)
        if (!hasContactsPerm) {
            binding.searchContactsPermissionCard.visibility = View.VISIBLE
            binding.searchContactsPermissionCard.backgroundTintList = ColorStateList.valueOf(cardSurface)
            binding.searchContactsPermIcon.imageTintList = ColorStateList.valueOf(activeTint)
            binding.searchContactsPermissionTitle.setTextColor(primaryText)
            binding.searchContactsPermissionBtn.setTextColor(activeTint)
            binding.searchContactsHeader.visibility = View.GONE
            binding.searchContactsContainer.visibility = View.GONE
        } else {
            binding.searchContactsPermissionCard.visibility = View.GONE
            val contactMatches = if (lower.isEmpty()) {
                emptyList()
            } else {
                val queryDigits = lower.replace(Regex("[^0-9+]"), "")
                cachedPhoneContacts.filter { contact ->
                    contact.name.lowercase().contains(lower) ||
                        (queryDigits.length >= 2 && contact.normalizedPhone.contains(queryDigits))
                }.take(6)
            }
            if (contactMatches.isNotEmpty()) {
                binding.searchContactsHeader.visibility = View.VISIBLE
                binding.searchContactsContainer.visibility = View.VISIBLE
                binding.searchContactsHeader.setTextColor(activeTint)
                contactMatches.forEachIndexed { idx, contact ->
                    binding.searchContactsContainer.addView(
                        buildSearchContactRow(contact, idx, cardSurface, primaryText, mutedText, activeTint)
                    )
                }
            } else {
                binding.searchContactsHeader.visibility = View.GONE
                binding.searchContactsContainer.visibility = View.GONE
            }
        }

        // 5. Fuzzy + Initials App Search
        if (lower.isEmpty()) {
            val recentPkgs = prefs.getRecentPackages()
            val visibleMap = allApps.filter { it.packageName !in hidden }.associateBy { it.packageName }
            val recentApps = recentPkgs.mapNotNull { visibleMap[it] }
            val displayList = if (recentApps.isNotEmpty()) {
                binding.searchSectionHeader.visibility = View.VISIBLE
                recentApps
            } else {
                binding.searchSectionHeader.visibility = View.GONE
                allApps.filter { it.packageName !in hidden }.take(12)
            }
            searchAdapter.submitList(displayList)
            binding.searchEmptyText.visibility = if (displayList.isEmpty()) View.VISIBLE else View.GONE
            binding.searchExternalContainer.visibility = View.GONE
        } else {
            binding.searchSectionHeader.visibility = View.GONE
            val matches = allApps
                .filter { it.packageName !in hidden }
                .mapNotNull { app ->
                    val score = scoreAppSearchMatch(app, lower)
                    if (score > 0) Pair(app, score) else null
                }
                .sortedWith(compareByDescending<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() })
                .map { it.first }

            searchAdapter.submitList(matches)
            val hasAnything = matches.isNotEmpty() ||
                mathResult != null ||
                isPhoneLike ||
                shortcuts.isNotEmpty() ||
                binding.searchContactsContainer.childCount > 0
            binding.searchEmptyText.visibility = if (hasAnything) View.GONE else View.VISIBLE
            binding.searchExternalContainer.visibility = View.VISIBLE
            binding.searchPlayStoreButton.text = getString(R.string.search_play_store, trimmed)
            binding.searchWebButton.text = getString(R.string.search_web, trimmed)
        }
    }

    private fun buildSearchContactRow(
        contact: PhoneContact,
        idx: Int,
        cardSurface: Int,
        primaryText: Int,
        mutedText: Int,
        activeTint: Int
    ): View {
        val avatarColors = listOf(
            Color.parseColor("#0284C7"),
            Color.parseColor("#059669"),
            Color.parseColor("#7C3AED"),
            Color.parseColor("#D97706")
        )
        val initials = contact.name
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "?" }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_search_card)
            backgroundTintList = ColorStateList.valueOf(cardSurface)
            setOnClickListener {
                closeSearchOverlay()
                dialPhoneNumber(contact.phone)
            }
        }

        val avatar = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            gravity = Gravity.CENTER
            text = initials
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(avatarColors[idx % avatarColors.size])
            }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            }
        }
        val nameTv = TextView(this).apply {
            text = contact.name
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val phoneTv = TextView(this).apply {
            text = contact.phone
            textSize = 12f
            setTextColor(mutedText)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        textCol.addView(nameTv)
        textCol.addView(phoneTv)

        val callBtn = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setImageResource(R.drawable.ic_phone)
            imageTintList = ColorStateList.valueOf(activeTint)
            background = null
            contentDescription = getString(R.string.contact_call)
            setOnClickListener {
                closeSearchOverlay()
                dialPhoneNumber(contact.phone)
            }
        }
        val waBtn = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setImageResource(R.drawable.ic_cat_social)
            imageTintList = ColorStateList.valueOf(Color.parseColor("#22C55E"))
            background = null
            contentDescription = getString(R.string.contact_whatsapp)
            setOnClickListener {
                closeSearchOverlay()
                openWhatsAppContact(contact.phone)
            }
        }
        val smsBtn = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setImageResource(R.drawable.ic_sms)
            imageTintList = ColorStateList.valueOf(mutedText)
            background = null
            contentDescription = getString(R.string.contact_sms)
            setOnClickListener {
                closeSearchOverlay()
                openSmsContact(contact.phone)
            }
        }

        row.addView(avatar)
        row.addView(textCol)
        row.addView(callBtn)
        row.addView(waBtn)
        row.addView(smsBtn)
        return row
    }

    private fun buildMatchingShortcuts(lowerQuery: String): List<Triple<String, Int, () -> Unit>> {
        val all = listOf(
            Triple(listOf("torch", "flash", "flashlight", "light"), Pair("Toggle Flashlight", R.drawable.ic_flashlight)) {
                toggleFlashlightTorch()
            },
            Triple(listOf("wifi", "wi-fi", "internet", "network"), Pair("Wi-Fi Settings / Panel", R.drawable.ic_cat_compass)) {
                openWifiQuickPanel()
            },
            Triple(listOf("bluetooth", "bt", "earbuds", "buds"), Pair("Bluetooth Settings", R.drawable.ic_cat_tools)) {
                startSafeSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            },
            Triple(listOf("battery", "power", "charging", "ram"), Pair("Battery & Device Care", R.drawable.ic_cat_health)) {
                startSafeSettings("android.intent.action.POWER_USAGE_SUMMARY")
            },
            Triple(listOf("sound", "silent", "vibrate", "volume", "ring"), Pair("Toggle Silent / Sound", R.drawable.ic_cat_music)) {
                toggleSilentOrSound()
            },
            Triple(listOf("dnd", "sleep", "disturb"), Pair("Toggle Sleep / DND", R.drawable.ic_lock)) {
                toggleSleepDnd()
            },
            Triple(listOf("display", "brightness", "screen"), Pair("Display Settings", R.drawable.ic_weather_sun)) {
                startSafeSettings(Settings.ACTION_DISPLAY_SETTINGS)
            },
            Triple(listOf("hotspot", "tether", "data"), Pair("Mobile Hotspot & Tethering", R.drawable.ic_cat_compass)) {
                startSafeSettings(Settings.ACTION_WIRELESS_SETTINGS)
            },
            Triple(listOf("notifications", "shade", "panel"), Pair("Expand Notifications", R.drawable.ic_notifications)) {
                expandNotificationShade()
            },
            Triple(listOf("notes", "memo", "reminder"), Pair("Quick Notes", R.drawable.ic_notes)) {
                openNotesOverlay()
            },
            Triple(listOf("vault", "hidden", "lock", "privacy"), Pair("Hidden Apps Vault", R.drawable.ic_lock)) {
                startActivity(Intent(this, HiddenAppsActivity::class.java))
            },
            Triple(listOf("settings", "launcher", "customize", "theme"), Pair("Launcher Settings", R.drawable.ic_cat_tools)) {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        )
        return all.filter { (keywords, _, _) ->
            keywords.any { it.contains(lowerQuery) || lowerQuery.contains(it) }
        }.take(3).map { (_, meta, action) -> Triple(meta.first, meta.second, action) }
    }

    private fun scoreAppSearchMatch(app: AppInfo, lowerQuery: String): Int {
        val labelLower = app.label.lowercase()
        val origLower = app.originalLabel.lowercase()
        val pkgLower = app.packageName.lowercase()

        if (labelLower.startsWith(lowerQuery) || origLower.startsWith(lowerQuery)) return 100
        if (labelLower.contains(lowerQuery) || origLower.contains(lowerQuery)) return 80
        if (pkgLower.contains(lowerQuery)) return 65

        val initials = extractAppInitials(app.originalLabel) + " " + extractAppInitials(app.label)
        if (lowerQuery.length >= 2 && initials.split(" ").any { it.startsWith(lowerQuery) }) {
            return 60
        }
        if (lowerQuery.length >= 2 && isSubsequence(lowerQuery, labelLower)) {
            return 35
        }
        return 0
    }

    private fun extractAppInitials(label: String): String {
        val sb = StringBuilder()
        var prevLower = false
        var startOfWord = true
        for (ch in label) {
            if (!ch.isLetterOrDigit()) {
                startOfWord = true
                prevLower = false
                continue
            }
            if (startOfWord || (prevLower && ch.isUpperCase())) {
                sb.append(ch.lowercaseChar())
            }
            prevLower = ch.isLowerCase()
            startOfWord = false
        }
        return sb.toString()
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var ni = 0
        for (ch in haystack) {
            if (ni < needle.length && ch == needle[ni]) ni++
        }
        return ni == needle.length
    }

    private fun openGoogleAppSearch() {
        val googleCandidates = listOf(
            Intent("android.search.action.GLOBAL_SEARCH").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(it)
                return
            } catch (_: Exception) {
            }
        }
        for (intent in googleCandidates) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        openSearchOverlay()
    }

    private fun launchVoiceSearch() {
        val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.google_search_hint))
        }
        try {
            voiceSearchLauncher.launch(voiceIntent)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.voice_search_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openGoogleSearchQuery(query: String) {
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(webSearchIntent)
        } catch (_: Exception) {
            openWebSearch(query)
        }
    }

    private fun openPlayStoreSearch(query: String) {
        closeSearchOverlay()
        val encoded = Uri.encode(query)
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(marketIntent)
        } catch (_: Exception) {
            try {
                startActivity(webIntent)
            } catch (_: Exception) {
            }
        }
    }

    private fun openWebSearch(query: String) {
        closeSearchOverlay()
        val encoded = Uri.encode(query)
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=$encoded")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    // Per-App Lock verification before launch
    private fun launchAppWithLockCheck(app: AppInfo) {
        if (!prefs.isPackageLocked(app.packageName) || !prefs.hasPinSet()) {
            AppRepository.launchApp(this, app, prefs)
            return
        }
        if (prefs.useBiometricUnlock && SecurityHelper.canUseBiometric(this)) {
            SecurityHelper.showBiometricPrompt(
                activity = this,
                title = getString(R.string.unlock_app_title, app.label),
                subtitle = getString(R.string.unlock_app_subtitle, app.label),
                onSuccess = { AppRepository.launchApp(this, app, prefs) },
                onUsePinFallback = { showAppPinUnlockDialog(app) }
            )
        } else {
            showAppPinUnlockDialog(app)
        }
    }

    private fun showAppPinUnlockDialog(app: AppInfo) {
        val dialogBinding = DialogPinPromptBinding.inflate(LayoutInflater.from(this))
        dialogBinding.pinSubtitle.text = getString(R.string.enter_app_pin_prompt, app.label)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.unlock_app_title, app.label))
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.unlock, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val entered = dialogBinding.pinInput.text?.toString()?.trim().orEmpty()
                if (prefs.verifyPin(entered)) {
                    dialog.dismiss()
                    AppRepository.launchApp(this, app, prefs)
                } else {
                    dialogBinding.pinInputLayout.error = getString(R.string.incorrect_pin)
                }
            }
        }
        dialog.show()
    }

    // Real Android System Widgets (Modes & Routines, Contacts, Weather, etc.)
    private fun showAddWidgetPickerDialog() {
        val mgr = appWidgetManager
        val host = appWidgetHost
        if (mgr == null || host == null) {
            Toast.makeText(this, R.string.widget_bind_failed, Toast.LENGTH_SHORT).show()
            return
        }

        val providers = try {
            mgr.installedProviders.sortedBy {
                (it.loadLabel(packageManager) ?: it.provider.className).lowercase()
            }
        } catch (_: Exception) {
            emptyList()
        }

        if (providers.isEmpty()) {
            Toast.makeText(this, R.string.no_widgets_installed, Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        val searchBox = EditText(this).apply {
            hint = getString(R.string.search_apps_hint)
            setSingleLine(true)
        }
        val listView = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(320)
            ).apply { topMargin = dp(8) }
        }
        container.addView(searchBox)
        container.addView(listView)

        var filtered = providers
        fun formatItems(list: List<AppWidgetProviderInfo>): List<String> = list.map { info ->
            val lbl = info.loadLabel(packageManager) ?: info.provider.shortClassName
            val appName = try {
                val ai = packageManager.getApplicationInfo(info.provider.packageName, 0)
                packageManager.getApplicationLabel(ai).toString()
            } catch (_: Exception) {
                info.provider.packageName
            }
            if (lbl.equals(appName, ignoreCase = true)) lbl else "$lbl ($appName)"
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, formatItems(filtered).toMutableList())
        listView.adapter = adapter

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filtered = if (q.isEmpty()) {
                    providers
                } else {
                    providers.filter { info ->
                        val lbl = (info.loadLabel(packageManager) ?: "").lowercase()
                        val pkg = info.provider.packageName.lowercase()
                        lbl.contains(q) || pkg.contains(q)
                    }
                }
                adapter.clear()
                adapter.addAll(formatItems(filtered))
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_home_widget)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .show()

        listView.setOnItemClickListener { _, _, position, _ ->
            val chosen = filtered.getOrNull(position) ?: return@setOnItemClickListener
            dialog.dismiss()
            tryAddWidget(chosen)
        }
    }

    private fun tryAddWidget(info: AppWidgetProviderInfo) {
        val mgr = appWidgetManager ?: return
        val host = appWidgetHost ?: return
        val widgetId = try {
            host.allocateAppWidgetId()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.widget_bind_failed, Toast.LENGTH_SHORT).show()
            return
        }

        val allowed = try {
            mgr.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, null)
        } catch (_: Exception) {
            false
        }

        if (allowed) {
            configureOrSaveWidget(widgetId, info)
        } else {
            pendingBindWidgetId = widgetId
            pendingBindProvider = info
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            }
            try {
                bindWidgetLauncher.launch(bindIntent)
            } catch (_: Exception) {
                pendingBindWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingBindProvider = null
                try {
                    host.deleteAppWidgetId(widgetId)
                } catch (_: Exception) {
                }
                Toast.makeText(this, R.string.widget_bind_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configureOrSaveWidget(widgetId: Int, info: AppWidgetProviderInfo) {
        val host = appWidgetHost ?: return
        val label = (info.loadLabel(packageManager) ?: "Widget").toString()
        if (info.configure != null) {
            pendingConfigureWidgetId = widgetId
            pendingConfigureLabel = label
            try {
                host.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null
                )
                return
            } catch (_: Exception) {
                pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            }
        }
        finalizeWidgetAdd(widgetId, label)
    }

    private fun finalizeWidgetAdd(widgetId: Int, label: String) {
        val info = appWidgetManager?.getAppWidgetInfo(widgetId)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val defaultHeightDp = info?.minHeight
            ?.takeIf { it > 0 }
            ?.let { (it / density).toInt().coerceIn(88, 220) }
            ?: 120
        val zones = listOf(
            WidgetPlacementZone.STACK,
            WidgetPlacementZone.TOP,
            WidgetPlacementZone.MIDDLE,
            WidgetPlacementZone.BOTTOM
        )
        val zoneLabels = zones.map { it.displayName }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.widget_choose_zone_title)
            .setItems(zoneLabels) { _, which ->
                val chosenZone = zones[which]
                prefs.addPinnedWidget(PinnedWidgetEntry(widgetId, label, defaultHeightDp, chosenZone))
                renderHomeWidgets()
                if (chosenZone == WidgetPlacementZone.STACK) {
                    val sysIndex = activeStackPages.indexOf(WidgetStackPage.SYSTEM_WIDGETS)
                    if (sysIndex >= 0) binding.widgetStackPager.setCurrentItem(sysIndex, true)
                }
            }
            .setOnCancelListener {
                prefs.addPinnedWidget(PinnedWidgetEntry(widgetId, label, defaultHeightDp, WidgetPlacementZone.STACK))
                renderHomeWidgets()
            }
            .show()
    }

    private fun renderHomeWidgets() {
        val theme = prefs.theme
        val hasPhotoWallpaper = prefs.wallpaperMode != WallpaperMode.THEME_SOLID
        val isLightSolid = !hasPhotoWallpaper && theme == LauncherTheme.LIGHT
        val homeTextColor = if (hasPhotoWallpaper) {
            Color.parseColor("#FFFFFF")
        } else {
            when (theme) {
                LauncherTheme.LIGHT -> Color.parseColor("#0F172A")
                LauncherTheme.MINIMAL_GREY -> Color.parseColor("#F4F4F5")
                LauncherTheme.AMOLED_DARK -> Color.parseColor("#FFFFFF")
            }
        }
        val homeSubColor = if (hasPhotoWallpaper) {
            Color.parseColor("#E2E8F0")
        } else {
            when (theme) {
                LauncherTheme.LIGHT -> Color.parseColor("#475569")
                LauncherTheme.MINIMAL_GREY -> Color.parseColor("#A1A1AA")
                LauncherTheme.AMOLED_DARK -> Color.parseColor("#9CA3AF")
            }
        }

        val widgets = prefs.getPinnedWidgets()
        val mgr = appWidgetManager
        if (mgr != null) {
            widgets.forEach { w ->
                val valid = try { mgr.getAppWidgetInfo(w.appWidgetId) != null } catch (_: Exception) { false }
                if (!valid) prefs.removePinnedWidget(w.appWidgetId)
            }
        }

        val validWidgets = prefs.getPinnedWidgets()
        activeStackPages = prefs.getActiveWidgetStackPages()
        widgetStackAdapter.updateState(
            newPages = activeStackPages,
            newContacts = prefs.getSpeedDialContacts(),
            newRoutines = prefs.getRoutineTiles(),
            systemWidget = validWidgets.firstOrNull { it.zone == WidgetPlacementZone.STACK },
            mgr = appWidgetManager,
            host = appWidgetHost,
            transparent = prefs.transparentWidgets,
            lightSolid = isLightSolid,
            primaryTextColor = homeTextColor,
            mutedTextColor = homeSubColor
        )
        binding.widgetStackCustomizeBtn.setTextColor(homeSubColor)
        updateWidgetStackDots(binding.widgetStackPager.currentItem.coerceIn(0, (activeStackPages.size - 1).coerceAtLeast(0)))
        renderPlacedHomeWidgets(validWidgets, isLightSolid, homeTextColor, homeSubColor)
    }

    private fun renderPlacedHomeWidgets(
        widgets: List<PinnedWidgetEntry>,
        isLightSolid: Boolean,
        homeTextColor: Int,
        homeSubColor: Int
    ) {
        val zoneContainers = mapOf(
            WidgetPlacementZone.TOP to binding.homeWidgetZoneTop,
            WidgetPlacementZone.MIDDLE to binding.homeWidgetZoneMiddle,
            WidgetPlacementZone.BOTTOM to binding.homeWidgetZoneBottom
        )
        zoneContainers.values.forEach { it.removeAllViews() }

        // Flower / Shaped App Cluster Widget
        val flowerZone = prefs.flowerZone
        zoneContainers[flowerZone]?.let { targetContainer ->
            val hidden = prefs.getHiddenPackages()
            val appMap = allApps.associateBy { it.packageName }
            val flowerApps = prefs.getFlowerPackages().map { pkg ->
                if (pkg.isBlank() || pkg in hidden) null else appMap[pkg]
            }
            val flowerView = FlowerWidgetView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(if (prefs.showAppLabels) 204 else 184)
                ).apply { bottomMargin = dp(6) }
                bind(
                    slotApps = flowerApps,
                    flowerShape = prefs.flowerShape,
                    appIconShape = prefs.iconShape,
                    labelsVisible = prefs.showAppLabels,
                    transparent = prefs.transparentWidgets,
                    lightSolid = isLightSolid,
                    primaryColor = homeTextColor,
                    subColor = homeSubColor
                )
                onSlotClick = { slotIdx, app ->
                    if (app != null) {
                        launchAppWithLockCheck(app)
                    } else {
                        showPickAppForFlowerPetal(slotIdx)
                    }
                }
                onSlotLongClick = { slotIdx, app ->
                    showFlowerWidgetMenu(slotIdx, app)
                }
                onContainerLongClick = {
                    showFlowerWidgetMenu(null, null)
                }
            }
            targetContainer.addView(flowerView)
        }

        // System AppWidgets placed directly in Top / Middle / Bottom zones
        val mgr = appWidgetManager
        val host = appWidgetHost
        if (mgr != null && host != null) {
            widgets.filter { it.zone in zoneContainers.keys }.forEach { entry ->
                val targetContainer = zoneContainers[entry.zone] ?: return@forEach
                val info = try { mgr.getAppWidgetInfo(entry.appWidgetId) } catch (_: Exception) { null } ?: return@forEach
                val hostView = try { host.createView(this, entry.appWidgetId, info) } catch (_: Exception) { null } ?: return@forEach
                hostView.setAppWidget(entry.appWidgetId, info)

                val card = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(entry.heightDp)
                    ).apply { bottomMargin = dp(6) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(20).toFloat()
                        if (prefs.transparentWidgets) {
                            setColor(Color.TRANSPARENT)
                            setStroke(dp(1).coerceAtLeast(1), if (isLightSolid) 0x2A0F172A else 0x2AFFFFFF)
                        } else {
                            setColor(if (isLightSolid) 0x1A0F172A else 0x340F172A)
                            setStroke(dp(1).coerceAtLeast(1), if (isLightSolid) 0x240F172A else 0x2EFFFFFF)
                        }
                    }
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    setOnLongClickListener {
                        showWidgetOptionsDialog(entry)
                        true
                    }
                }
                hostView.layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                val manageBtn = ImageView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(26), dp(26)).apply {
                        gravity = android.view.Gravity.TOP or android.view.Gravity.END
                    }
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    setImageResource(R.drawable.ic_widgets)
                    imageTintList = ColorStateList.valueOf(homeSubColor)
                    alpha = 0.72f
                    setOnClickListener { showWidgetOptionsDialog(entry) }
                }
                card.addView(hostView)
                card.addView(manageBtn)
                targetContainer.addView(card)
            }
        }

        zoneContainers.values.forEach { container ->
            container.visibility = if (container.childCount > 0) View.VISIBLE else View.GONE
        }
    }

    private fun updateWidgetStackDots(selectedIndex: Int) {
        binding.widgetStackDots.removeAllViews()
        val count = activeStackPages.size
        if (count <= 1) return

        val hasPhoto = prefs.wallpaperMode != WallpaperMode.THEME_SOLID
        val activeColor = if (hasPhoto || prefs.theme.isDark) Color.WHITE else Color.parseColor("#0F172A")
        val inactiveColor = if (hasPhoto || prefs.theme.isDark) 0x55FFFFFF else 0x440F172A

        for (i in 0 until count) {
            val dot = View(this).apply {
                val size = if (i == selectedIndex) dp(7) else dp(5)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (i == selectedIndex) activeColor else inactiveColor)
                }
            }
            binding.widgetStackDots.addView(dot)
        }
    }

    private fun showWidgetStackCustomizeDialog() {
        val options = arrayOf(
            getString(R.string.stack_toggle_search) + " (${if (prefs.showGoogleSearchWidget) "ON" else "OFF"})",
            getString(R.string.stack_toggle_speed_dial) + " (${if (prefs.isWidgetStackPageEnabled(WidgetStackPage.SPEED_DIAL)) "ON" else "OFF"})",
            getString(R.string.stack_toggle_routines) + " (${if (prefs.isWidgetStackPageEnabled(WidgetStackPage.ROUTINES)) "ON" else "OFF"})",
            getString(R.string.stack_add_system_widget),
            getString(R.string.stack_manage_widgets)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.widget_stack_title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        prefs.setWidgetStackPageEnabled(WidgetStackPage.GOOGLE_SEARCH, !prefs.showGoogleSearchWidget)
                        renderHomeWidgets()
                    }
                    1 -> {
                        val next = !prefs.isWidgetStackPageEnabled(WidgetStackPage.SPEED_DIAL)
                        prefs.setWidgetStackPageEnabled(WidgetStackPage.SPEED_DIAL, next)
                        renderHomeWidgets()
                    }
                    2 -> {
                        val next = !prefs.isWidgetStackPageEnabled(WidgetStackPage.ROUTINES)
                        prefs.setWidgetStackPageEnabled(WidgetStackPage.ROUTINES, next)
                        renderHomeWidgets()
                    }
                    3 -> showAddWidgetPickerDialog()
                    4 -> {
                        val first = prefs.getPinnedWidgets().firstOrNull()
                        if (first != null) showWidgetOptionsDialog(first) else showAddWidgetPickerDialog()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showEditContactChooser(slotIndex: Int, existing: SpeedDialContact?) {
        val items = arrayOf(
            getString(R.string.pick_from_contacts),
            getString(R.string.enter_contact_manually)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.speed_dial_title) + " #${slotIndex + 1}")
            .setItems(items) { _, which ->
                if (which == 0) {
                    pendingContactSlotIndex = slotIndex
                    val permGranted = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (permGranted) {
                        try {
                            pickContactLauncher.launch(null)
                        } catch (_: Exception) {
                            pendingContactSlotIndex = -1
                            showManualContactDialog(slotIndex, existing)
                        }
                    } else {
                        requestContactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                } else {
                    showManualContactDialog(slotIndex, existing)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun resolvePickedContact(slotIndex: Int, contactUri: Uri) {
        var displayName = ""
        var phoneNumber = ""
        try {
            contentResolver.query(
                contactUri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val contactId = cursor.getString(0)
                    displayName = cursor.getString(1).orEmpty()
                    contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                        arrayOf(contactId),
                        null
                    )?.use { phoneCursor ->
                        if (phoneCursor.moveToFirst()) {
                            phoneNumber = phoneCursor.getString(0).orEmpty()
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        if (displayName.isNotBlank() && phoneNumber.isNotBlank()) {
            prefs.setSpeedDialContact(slotIndex, displayName, phoneNumber)
            renderHomeWidgets()
        } else {
            showManualContactDialog(
                slotIndex,
                SpeedDialContact(slotIndex, displayName, phoneNumber)
            )
        }
    }

    private fun showManualContactDialog(slotIndex: Int, prefill: SpeedDialContact?) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(12), dp(22), dp(4))
        }
        val nameInput = EditText(this).apply {
            hint = getString(R.string.contact_name_hint)
            setText(prefill?.name.orEmpty())
            setSingleLine(true)
        }
        val phoneInput = EditText(this).apply {
            hint = getString(R.string.contact_phone_hint)
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setText(prefill?.phone.orEmpty())
            setSingleLine(true)
        }
        container.addView(nameInput)
        container.addView(phoneInput)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.enter_contact_manually)
            .setView(container)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = nameInput.text?.toString()?.trim().orEmpty()
                val phone = phoneInput.text?.toString()?.trim().orEmpty()
                if (name.isNotEmpty() && phone.isNotEmpty()) {
                    prefs.setSpeedDialContact(slotIndex, name, phone)
                    renderHomeWidgets()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showContactOptionsDialog(slotIndex: Int, contact: SpeedDialContact?) {
        if (contact == null) {
            showEditContactChooser(slotIndex, null)
            return
        }
        val options = arrayOf(
            getString(R.string.contact_call),
            getString(R.string.contact_whatsapp),
            getString(R.string.contact_sms),
            getString(R.string.contact_edit),
            getString(R.string.contact_clear)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle("${contact.name} · ${contact.phone}")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> dialPhoneNumber(contact.phone)
                    1 -> openWhatsAppContact(contact.phone)
                    2 -> openSmsContact(contact.phone)
                    3 -> showEditContactChooser(slotIndex, contact)
                    4 -> {
                        prefs.clearSpeedDialContact(slotIndex)
                        renderHomeWidgets()
                    }
                }
            }
            .show()
    }

    private fun dialPhoneNumber(phone: String) {
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openWhatsAppContact(phone: String) {
        val cleaned = phone.replace(Regex("[^0-9+]"), "").removePrefix("+")
        val uri = Uri.parse("https://wa.me/$cleaned")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            dialPhoneNumber(phone)
        }
    }

    private fun openSmsContact(phone: String) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun executeRoutineTile(tile: RoutineTile) {
        when (tile.action) {
            RoutineActionType.RECENT_SCREENSHOTS -> openRecentScreenshots()
            RoutineActionType.SAMSUNG_MODES -> openModesAndRoutines()
            RoutineActionType.SLEEP_DND -> toggleSleepDnd()
            RoutineActionType.SILENT_MODE -> toggleSilentOrSound()
            RoutineActionType.WIFI_PANEL -> openWifiQuickPanel()
            RoutineActionType.BLUETOOTH_SETTINGS -> startSafeSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            RoutineActionType.WORK_FOCUS -> openWorkFocus()
            RoutineActionType.CAMERA_QUICK -> {
                try {
                    startActivity(
                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                }
            }
            RoutineActionType.BATTERY_CARE -> {
                val deviceCare = packageManager.getLaunchIntentForPackage("com.samsung.android.lool")
                if (deviceCare != null) {
                    deviceCare.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        startActivity(deviceCare)
                        return
                    } catch (_: Exception) {
                    }
                }
                startSafeSettings("android.intent.action.POWER_USAGE_SUMMARY")
            }
            RoutineActionType.FLASHLIGHT_DISPLAY -> startSafeSettings(Settings.ACTION_DISPLAY_SETTINGS)
            RoutineActionType.TORCH_FLASHLIGHT -> toggleFlashlightTorch()
            RoutineActionType.NOTIFICATIONS -> expandNotificationShade()
        }
    }

    private fun openRecentScreenshots() {
        val candidates = listOfNotNull(
            packageManager.getLaunchIntentForPackage("com.sec.android.gallery3d"),
            packageManager.getLaunchIntentForPackage("com.google.android.apps.photos"),
            Intent(Intent.ACTION_VIEW).apply { setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*") },
            Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
        )
        for (intent in candidates) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(this, R.string.screenshots_unavailable, Toast.LENGTH_SHORT).show()
    }

    private fun openModesAndRoutines() {
        val routinePkgs = listOf(
            "com.samsung.android.app.routines",
            "com.samsung.android.bixby.routines"
        )
        for (pkg in routinePkgs) {
            packageManager.getLaunchIntentForPackage(pkg)?.let {
                try {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(it)
                    return
                } catch (_: Exception) {
                }
            }
        }
        val matching = allApps.firstOrNull {
            it.label.contains("routine", ignoreCase = true) ||
                it.label.contains("mode", ignoreCase = true)
        }
        if (matching != null && AppRepository.launchApp(this, matching, prefs)) return
        startSafeSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }

    private fun toggleSleepDnd() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null && nm.isNotificationPolicyAccessGranted) {
            val current = nm.currentInterruptionFilter
            val next = if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            nm.setInterruptionFilter(next)
            val label = if (next == NotificationManager.INTERRUPTION_FILTER_ALL) "DND Off" else "DND On"
            Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.dnd_permission_needed, Toast.LENGTH_SHORT).show()
            startSafeSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
    }

    private fun toggleSilentOrSound() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            try {
                val next = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    AudioManager.RINGER_MODE_VIBRATE
                } else {
                    AudioManager.RINGER_MODE_NORMAL
                }
                am.ringerMode = next
                val label = if (next == AudioManager.RINGER_MODE_NORMAL) "Sound: Normal" else "Sound: Vibrate"
                Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
                return
            } catch (_: Exception) {
            }
        }
        startSafeSettings(Settings.ACTION_SOUND_SETTINGS)
    }

    private fun openWifiQuickPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startActivity(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
        startSafeSettings(Settings.ACTION_WIFI_SETTINGS)
    }

    private fun openWorkFocus() {
        val wellbeingPkgs = listOf(
            "com.samsung.android.forest",
            "com.google.android.apps.wellbeing"
        )
        for (pkg in wellbeingPkgs) {
            packageManager.getLaunchIntentForPackage(pkg)?.let {
                try {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(it)
                    return
                } catch (_: Exception) {
                }
            }
        }
        openModesAndRoutines()
    }

    private fun startSafeSettings(action: String) {
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    private fun showCustomizeRoutineTileDialog(tile: RoutineTile) {
        val presets = RoutineActionType.entries
        val labels = presets.map { "${it.defaultLabel} — ${it.subtitle}" }.toTypedArray()
        val checked = presets.indexOf(tile.action).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.choose_routine_action, tile.slotIndex + 1))
            .setSingleChoiceItems(labels, checked) { d, which ->
                val chosen = presets[which]
                d.dismiss()
                val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
                inputBinding.renameInputLayout.hint = getString(R.string.routine_custom_label_hint)
                inputBinding.renameInput.setText(chosen.defaultLabel)
                MaterialAlertDialogBuilder(this)
                    .setTitle(chosen.defaultLabel)
                    .setView(inputBinding.root)
                    .setPositiveButton(R.string.save) { _, _ ->
                        val custom = inputBinding.renameInput.text?.toString()?.trim()
                        prefs.updateRoutineTile(tile.slotIndex, chosen, custom)
                        renderHomeWidgets()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showWidgetOptionsDialog(entry: PinnedWidgetEntry) {
        val options = arrayOf(
            getString(R.string.widget_move_zone),
            getString(R.string.widget_height_compact),
            getString(R.string.widget_height_medium),
            getString(R.string.widget_height_tall),
            getString(R.string.widget_height_xlarge),
            getString(R.string.remove_widget)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(entry.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val zones = listOf(
                            WidgetPlacementZone.STACK,
                            WidgetPlacementZone.TOP,
                            WidgetPlacementZone.MIDDLE,
                            WidgetPlacementZone.BOTTOM
                        )
                        val checked = zones.indexOf(entry.zone).coerceAtLeast(0)
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.widget_choose_zone_title)
                            .setSingleChoiceItems(zones.map { it.displayName }.toTypedArray(), checked) { d, idx ->
                                prefs.updatePinnedWidgetZone(entry.appWidgetId, zones[idx])
                                renderHomeWidgets()
                                d.dismiss()
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    1 -> {
                        prefs.updatePinnedWidgetHeight(entry.appWidgetId, 90)
                        renderHomeWidgets()
                    }
                    2 -> {
                        prefs.updatePinnedWidgetHeight(entry.appWidgetId, 140)
                        renderHomeWidgets()
                    }
                    3 -> {
                        prefs.updatePinnedWidgetHeight(entry.appWidgetId, 200)
                        renderHomeWidgets()
                    }
                    4 -> {
                        prefs.updatePinnedWidgetHeight(entry.appWidgetId, 260)
                        renderHomeWidgets()
                    }
                    5 -> {
                        prefs.removePinnedWidget(entry.appWidgetId)
                        try {
                            appWidgetHost?.deleteAppWidgetId(entry.appWidgetId)
                        } catch (_: Exception) {
                        }
                        renderHomeWidgets()
                    }
                }
            }
            .show()
    }

    private fun findEmptyHomeSlotAt(rawX: Float, rawY: Float): Int? {
        val rv = binding.homePinnedRecycler
        if (rv.width <= 0 || rv.height <= 0) return null
        val loc = IntArray(2)
        rv.getLocationOnScreen(loc)
        val localX = rawX - loc[0]
        val localY = rawY - loc[1]
        if (localX < 0f || localX > rv.width || localY < 0f || localY > rv.height) return null
        val cols = prefs.homeColumns
        val rows = LauncherPrefs.HOME_ROWS
        val col = ((localX / rv.width) * cols).toInt().coerceIn(0, cols - 1)
        val row = ((localY / rv.height) * rows).toInt().coerceIn(0, rows - 1)
        val slotIndex = row * cols + col
        return if (slotIndex in 0 until prefs.getVisibleHomeSlotCount() && !homeDockAdapter.isSlotOccupiedAt(slotIndex)) {
            slotIndex
        } else {
            null
        }
    }

    private fun openHomeLongPressMenu(targetSlotIndex: Int? = null) {
        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetHomeMenuBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        val isDark = prefs.isDarkMode
        val surfaceColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.settings_surface else R.color.settings_surface_light
        )
        val primaryColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_primary_dark else R.color.text_primary_light
        )
        val mutedColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.text_muted_dark else R.color.text_muted_light
        )
        sheetBinding.sheetRoot.setBackgroundColor(surfaceColor)
        sheetBinding.sheetTitle.setTextColor(primaryColor)
        sheetBinding.titlePinHere.setTextColor(primaryColor)
        sheetBinding.titleReorderHome.setTextColor(primaryColor)
        sheetBinding.titleManagePinned.setTextColor(primaryColor)
        sheetBinding.titleCreateFolder.setTextColor(primaryColor)
        sheetBinding.titleAddWidget.setTextColor(primaryColor)
        sheetBinding.titleFlowerWidget.setTextColor(primaryColor)
        sheetBinding.titleThemes.setTextColor(primaryColor)
        sheetBinding.titleWallpaper.setTextColor(primaryColor)
        sheetBinding.titleHiddenApps.setTextColor(primaryColor)
        sheetBinding.titleSecureFolder.setTextColor(primaryColor)
        sheetBinding.secureFolderSubtitle.setTextColor(mutedColor)
        sheetBinding.titleAllSettings.setTextColor(primaryColor)
        sheetBinding.currentThemeSubtitle.setTextColor(mutedColor)
        sheetBinding.currentCitySubtitle.setTextColor(mutedColor)

        sheetBinding.currentThemeSubtitle.text = prefs.theme.displayName
        sheetBinding.currentCitySubtitle.text = prefs.weatherCity

        if (targetSlotIndex != null && !prefs.lockHomeLayout) {
            sheetBinding.actionPinHere.visibility = View.VISIBLE
            sheetBinding.actionPinHere.setOnClickListener {
                dialog.dismiss()
                showPickAppForHomeSlot(targetSlotIndex)
            }
        } else {
            sheetBinding.actionPinHere.visibility = View.GONE
        }

        sheetBinding.actionReorderHome.setOnClickListener {
            dialog.dismiss()
            enterReorderMode()
        }
        sheetBinding.actionManagePinned.setOnClickListener {
            dialog.dismiss()
            showManagePinnedHomeDialog()
        }
        sheetBinding.actionCreateFolder.setOnClickListener {
            dialog.dismiss()
            showCreateFolderDialog()
        }
        sheetBinding.actionAddWidget.setOnClickListener {
            dialog.dismiss()
            showAddWidgetPickerDialog()
        }
        sheetBinding.actionFlowerWidget.setOnClickListener {
            dialog.dismiss()
            if (prefs.flowerZone == WidgetPlacementZone.OFF) {
                showFlowerPlacementAndShapeWizard()
            } else {
                showFlowerWidgetMenu(null, null)
            }
        }
        sheetBinding.actionThemes.setOnClickListener {
            dialog.dismiss()
            showQuickThemeDialog()
        }
        sheetBinding.actionWallpaper.setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, SettingsActivity::class.java).apply {
                putExtra(SettingsActivity.EXTRA_SCROLL_TARGET, "wallpaper")
            })
        }
        sheetBinding.actionHiddenApps.setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, HiddenAppsActivity::class.java))
        }
        sheetBinding.actionSecureFolder.setOnClickListener {
            dialog.dismiss()
            showSecureFolderDialog()
        }
        sheetBinding.actionAllSettings.setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        dialog.show()
    }

    private fun showSecureFolderDialog() {
        val secureApps = allApps.filter { it.isSecureProfile }
        val options = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        options.add("🔓 ${getString(R.string.open_secure_folder_action)}")
        actions.add {
            val opened = AppRepository.openSecureFolder(this)
            if (!opened) {
                Toast.makeText(this, R.string.secure_folder_not_setup, Toast.LENGTH_SHORT).show()
            }
        }

        if (secureApps.isNotEmpty()) {
            options.add("📌 ${getString(R.string.pin_secure_app_action)} (${secureApps.size})")
            actions.add {
                showPickSecureAppToPinDialog(secureApps)
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.secure_folder_title)
            .setItems(options.toTypedArray()) { _, which ->
                actions[which].invoke()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showPickSecureAppToPinDialog(secureApps: List<AppInfo>) {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        val names = secureApps.map { "🔒 ${it.label}" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pin_secure_app_action)
            .setItems(names) { _, which ->
                val app = secureApps[which]
                pinAppToNextAvailableHomeSlot(app.uniqueKey)
                Toast.makeText(this, getString(R.string.app_pinned_toast, app.label), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pinAppToNextAvailableHomeSlot(itemKey: String) {
        val slots = prefs.getHomeSlotsForPage(currentHomePage).toMutableList()
        val emptyIdx = slots.indexOfFirst { it.isBlank() }
        val targetIdx = if (emptyIdx >= 0) emptyIdx else (slots.size - 1).coerceAtLeast(0)
        prefs.setHomeSlotAt(targetIdx, itemKey, currentHomePage)
        renderPinnedHomeApps()
    }

    private fun showPickAppForHomeSlot(slotIndex: Int) {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        val hidden = prefs.getHiddenPackages()
        val candidates = allApps.filter { it.packageName !in hidden }
        val folders = prefs.getFolders()
        val keys = mutableListOf<String>()
        val labels = mutableListOf<String>()
        folders.forEach { f ->
            keys.add("${HomeDockItem.FOLDER_PREFIX}${f.id}")
            labels.add("📁 ${f.name}")
        }
        candidates.forEach { app ->
            keys.add(app.uniqueKey)
            labels.add(if (app.isSecureProfile) "🔒 ${app.label}" else app.label)
        }
        if (keys.isEmpty()) return

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pin_app_here)
            .setItems(labels.toTypedArray()) { _, which ->
                prefs.setHomeSlotAt(slotIndex, keys[which], currentHomePage)
                renderPinnedHomeApps()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showFlowerPlacementAndShapeWizard() {
        val shapes = FlowerShape.entries
        val shapeNames = shapes.map { it.displayName }.toTypedArray()
        val checkedShape = shapes.indexOf(prefs.flowerShape).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.flower_widget_title)
            .setSingleChoiceItems(shapeNames, checkedShape) { d, which ->
                prefs.flowerShape = shapes[which]
                d.dismiss()
                val zones = listOf(
                    WidgetPlacementZone.MIDDLE,
                    WidgetPlacementZone.TOP,
                    WidgetPlacementZone.BOTTOM
                )
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.widget_choose_zone_title)
                    .setItems(zones.map { it.displayName }.toTypedArray()) { _, zIdx ->
                        prefs.flowerZone = zones[zIdx]
                        renderHomeWidgets()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showPickAppForFlowerPetal(slotIndex: Int) {
        val hidden = prefs.getHiddenPackages()
        val candidates = allApps.filter { it.packageName !in hidden }
        if (candidates.isEmpty()) return
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.flower_pick_app, slotIndex + 1))
            .setItems(candidates.map { it.label }.toTypedArray()) { _, which ->
                prefs.setFlowerPackage(slotIndex, candidates[which].packageName)
                renderHomeWidgets()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showFlowerWidgetMenu(slotIndex: Int?, existingApp: AppInfo?) {
        val options = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        if (slotIndex != null) {
            options.add(getString(R.string.flower_pick_app, slotIndex + 1))
            actions.add { showPickAppForFlowerPetal(slotIndex) }
            if (existingApp != null) {
                options.add(getString(R.string.flower_clear_petal))
                actions.add {
                    prefs.setFlowerPackage(slotIndex, "")
                    renderHomeWidgets()
                }
            }
        }
        options.add(getString(R.string.flower_change_shape))
        actions.add {
            val shapes = FlowerShape.entries
            val checked = shapes.indexOf(prefs.flowerShape).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.flower_change_shape)
                .setSingleChoiceItems(shapes.map { it.displayName }.toTypedArray(), checked) { d, idx ->
                    prefs.flowerShape = shapes[idx]
                    renderHomeWidgets()
                    d.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        options.add(getString(R.string.flower_move_zone))
        actions.add {
            val zones = listOf(
                WidgetPlacementZone.TOP,
                WidgetPlacementZone.MIDDLE,
                WidgetPlacementZone.BOTTOM
            )
            val checked = zones.indexOf(prefs.flowerZone).coerceAtLeast(0)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.widget_choose_zone_title)
                .setSingleChoiceItems(zones.map { it.displayName }.toTypedArray(), checked) { d, idx ->
                    prefs.flowerZone = zones[idx]
                    renderHomeWidgets()
                    d.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        options.add(getString(R.string.flower_remove))
        actions.add {
            prefs.flowerZone = WidgetPlacementZone.OFF
            renderHomeWidgets()
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.flower_widget_title)
            .setItems(options.toTypedArray()) { _, which ->
                actions[which].invoke()
            }
            .show()
    }

    private fun showManagePinnedHomeDialog() {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        val hidden = prefs.getHiddenPackages()
        val candidates = allApps.filter { it.packageName !in hidden }
        val folders = prefs.getFolders()
        val pageSlots = prefs.getHomeSlotsForPage(currentHomePage).toMutableList()
        val pinned = pageSlots.filter { it.isNotBlank() }.toMutableList()

        val keys = mutableListOf<String>()
        val labels = mutableListOf<String>()
        folders.forEach { f ->
            keys.add("${HomeDockItem.FOLDER_PREFIX}${f.id}")
            labels.add("📁 ${f.name}")
        }
        candidates.forEach { app ->
            keys.add(app.uniqueKey)
            labels.add(if (app.isSecureProfile) "🔒 ${app.label}" else app.label)
        }
        if (keys.isEmpty()) return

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
                if (currentHomePage == 0) {
                    prefs.setPinnedPackages(pinned)
                } else {
                    val desired = pinned.distinct().take(LauncherPrefs.MAX_PINNED_APPS)
                    for (i in pageSlots.indices) {
                        if (pageSlots[i].isNotBlank() && pageSlots[i] !in desired) pageSlots[i] = ""
                    }
                    for (k in desired) {
                        if (k !in pageSlots) {
                            val idx = pageSlots.indexOfFirst { it.isBlank() }
                            if (idx >= 0) pageSlots[idx] = k
                        }
                    }
                    prefs.setHomeSlotsForPage(1, pageSlots)
                }
                renderPinnedHomeApps()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // Smart Folders
    private fun showCreateFolderDialog(preSelectedPackage: String? = null) {
        val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
        inputBinding.renameInputLayout.hint = getString(R.string.folder_name_hint)

        val hidden = prefs.getHiddenPackages()
        val candidates = allApps.filter { it.packageName !in hidden }
        val selectedPkgs = mutableSetOf<String>()
        if (!preSelectedPackage.isNullOrBlank()) selectedPkgs.add(preSelectedPackage)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.create_folder_title)
            .setView(inputBinding.root)
            .setPositiveButton(R.string.create, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = inputBinding.renameInput.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    inputBinding.renameInputLayout.error = getString(R.string.folder_name_required)
                    return@setOnClickListener
                }
                dialog.dismiss()
                if (candidates.isEmpty()) {
                    val created = prefs.createFolder(name, selectedPkgs.toList(), pinToHome = true)
                    renderPinnedHomeApps()
                    Toast.makeText(this, getString(R.string.folder_created_toast, created.name), Toast.LENGTH_SHORT).show()
                } else {
                    val appLabels = candidates.map { it.label }.toTypedArray()
                    val checked = BooleanArray(candidates.size) { candidates[it].packageName in selectedPkgs }
                    MaterialAlertDialogBuilder(this)
                        .setTitle(name)
                        .setMultiChoiceItems(appLabels, checked) { _, which, isChecked ->
                            val pkg = candidates[which].packageName
                            if (isChecked) selectedPkgs.add(pkg) else selectedPkgs.remove(pkg)
                        }
                        .setPositiveButton(R.string.save) { _, _ ->
                            val created = prefs.createFolder(name, selectedPkgs.toList(), pinToHome = true)
                            renderPinnedHomeApps()
                            Toast.makeText(this, getString(R.string.folder_created_toast, created.name), Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }
            }
        }
        dialog.show()
    }

    private fun showFolderPopupDialog(folder: LauncherFolder) {
        val popupBinding = DialogFolderPopupBinding.inflate(LayoutInflater.from(this))
        val hidden = prefs.getHiddenPackages()
        val appMap = allApps.associateBy { it.packageName }
        val folderApps = folder.packages.filterNot { it in hidden }.mapNotNull { appMap[it] }

        lateinit var popupDialog: AlertDialog
        val folderAdapter = AppGridAdapter(
            onAppClick = { app ->
                popupDialog.dismiss()
                launchAppWithLockCheck(app)
            },
            onAppLongClick = { app ->
                popupDialog.dismiss()
                showAppOptionsDialog(app)
            }
        )
        val primaryText = ContextCompat.getColor(
            this,
            if (prefs.isDarkMode) R.color.text_primary_dark else R.color.text_primary_light
        )
        folderAdapter.setAppearance(
            color = primaryText,
            shape = prefs.iconShape,
            labelsVisible = prefs.showAppLabels,
            textShadow = false,
            size = prefs.iconSize
        )
        folderAdapter.submitList(folderApps)

        popupBinding.folderAppsRecycler.layoutManager = GridLayoutManager(this, 3)
        popupBinding.folderAppsRecycler.adapter = folderAdapter
        popupBinding.folderEmptyText.visibility = if (folderApps.isEmpty()) View.VISIBLE else View.GONE

        popupDialog = MaterialAlertDialogBuilder(this)
            .setTitle(folder.name)
            .setView(popupBinding.root)
            .setPositiveButton(R.string.manage_folder_apps) { _, _ ->
                showEditFolderAppsDialog(folder)
            }
            .setNeutralButton(R.string.rename_folder) { _, _ ->
                showRenameFolderDialog(folder)
            }
            .setNegativeButton(R.string.cancel, null)
            .create()

        popupDialog.show()
    }

    private fun showFolderOptionsDialog(folder: LauncherFolder) {
        val folderKey = "${HomeDockItem.FOLDER_PREFIX}${folder.id}"
        val options = mutableListOf(
            getString(R.string.option_move_up),
            getString(R.string.option_move_down),
            getString(R.string.option_move_left),
            getString(R.string.option_move_right),
            getString(R.string.option_move_top),
            getString(R.string.option_drag_reorder),
            getString(R.string.manage_folder_apps),
            getString(R.string.rename_folder),
            getString(R.string.folder_color_option),
            getString(R.string.delete_folder)
        )
        if (prefs.enableSecondHomePage) {
            options.add(
                getString(if (currentHomePage == 0) R.string.move_to_home_page_2 else R.string.move_to_home_page_1)
            )
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(folder.name)
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> shiftHomeKey(folderKey, -prefs.homeColumns)
                    1 -> shiftHomeKey(folderKey, prefs.homeColumns)
                    2 -> shiftHomeKey(folderKey, -1)
                    3 -> shiftHomeKey(folderKey, 1)
                    4 -> movePinnedItemToTop(folderKey)
                    5 -> enterReorderMode()
                    6 -> showEditFolderAppsDialog(folder)
                    7 -> showRenameFolderDialog(folder)
                    8 -> showFolderColorPickerDialog(folder)
                    9 -> confirmDeleteFolder(folder)
                    10 -> {
                        if (prefs.lockHomeLayout) {
                            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
                        } else {
                            val targetPage = if (currentHomePage == 0) 1 else 0
                            if (prefs.moveItemToOtherHomePage(folderKey, currentHomePage, targetPage)) {
                                currentHomePage = targetPage
                                renderPinnedHomeApps()
                            }
                        }
                    }
                }
            }
            .show()
    }

    private fun showFolderColorPickerDialog(folder: LauncherFolder) {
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
            .setSingleChoiceItems(colorNames, checked) { d, idx ->
                prefs.updateFolder(folder.copy(colorHex = colorHexes[idx]))
                renderPinnedHomeApps()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showEditFolderAppsDialog(folder: LauncherFolder) {
        val hidden = prefs.getHiddenPackages()
        val candidates = allApps.filter { it.packageName !in hidden }
        if (candidates.isEmpty()) return
        val selected = folder.packages.toMutableSet()
        val labels = candidates.map { it.label }.toTypedArray()
        val checked = BooleanArray(candidates.size) { candidates[it].packageName in selected }

        MaterialAlertDialogBuilder(this)
            .setTitle(folder.name)
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = candidates[which].packageName
                if (isChecked) selected.add(pkg) else selected.remove(pkg)
            }
            .setPositiveButton(R.string.save) { _, _ ->
                prefs.updateFolder(folder.copy(packages = selected.toList()))
                renderPinnedHomeApps()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showRenameFolderDialog(folder: LauncherFolder) {
        val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
        inputBinding.renameInputLayout.hint = getString(R.string.folder_name_hint)
        inputBinding.renameInput.setText(folder.name)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.rename_folder)
            .setView(inputBinding.root)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = inputBinding.renameInput.text?.toString()?.trim().orEmpty()
                if (name.isNotEmpty()) {
                    prefs.updateFolder(folder.copy(name = name))
                    renderPinnedHomeApps()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDeleteFolder(folder: LauncherFolder) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_folder)
            .setMessage(getString(R.string.delete_folder_confirm, folder.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                prefs.deleteFolder(folder.id)
                renderPinnedHomeApps()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAddToFolderDialog(app: AppInfo) {
        val folders = prefs.getFolders()
        val items = folders.map { it.name } + getString(R.string.create_new_folder)
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.add_to_which_folder, app.label))
            .setItems(items.toTypedArray()) { _, which ->
                if (which < folders.size) {
                    val target = folders[which]
                    val updatedPkgs = (target.packages + app.packageName).distinct()
                    prefs.updateFolder(target.copy(packages = updatedPkgs))
                    renderPinnedHomeApps()
                    Toast.makeText(this, target.name, Toast.LENGTH_SHORT).show()
                } else {
                    showCreateFolderDialog(preSelectedPackage = app.packageName)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showQuickThemeDialog() {
        val themes = LauncherTheme.entries
        val names = themes.map { it.displayName }.toTypedArray()
        val checked = themes.indexOf(prefs.theme).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.choose_theme)
            .setSingleChoiceItems(names, checked) { d, which ->
                val chosen = themes[which]
                prefs.theme = chosen
                prefs.isDarkMode = chosen.isDark
                applyThemeAndWallpaper()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showPinnedAppOptionsDialog(app: AppInfo) {
        val isLocked = prefs.isPackageLocked(app.packageName)
        val badgeInfo = if (prefs.showNotificationBadges) {
            LumenNotificationListenerService.getBadgeInfo(app.packageName)
        } else {
            null
        }
        val titleText = if (badgeInfo != null && badgeInfo.latestPreview.isNotEmpty()) {
            "${app.label} · ${badgeInfo.latestPreview}"
        } else {
            app.label
        }

        val options = mutableListOf(
            getString(R.string.option_launch),
            getString(R.string.option_move_up),
            getString(R.string.option_move_down),
            getString(R.string.option_move_left),
            getString(R.string.option_move_right),
            getString(R.string.option_move_top),
            getString(R.string.option_drag_reorder),
            getString(R.string.option_add_to_folder),
            getString(R.string.option_rename_app),
            getString(if (isLocked) R.string.option_unlock_app else R.string.option_lock_app),
            getString(R.string.option_unpin_home),
            getString(R.string.option_app_info)
        )
        val actions = mutableListOf<() -> Unit>(
            { launchAppWithLockCheck(app) },
            { shiftHomeKey(app.packageName, -prefs.homeColumns) },
            { shiftHomeKey(app.packageName, prefs.homeColumns) },
            { shiftHomeKey(app.packageName, -1) },
            { shiftHomeKey(app.packageName, 1) },
            { movePinnedItemToTop(app.packageName) },
            { enterReorderMode() },
            { showAddToFolderDialog(app) },
            { showRenameAppDialog(app) },
            { togglePerAppLock(app) },
            {
                if (prefs.lockHomeLayout) {
                    Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
                } else {
                    prefs.togglePinPackage(app.packageName, currentHomePage)
                    renderPinnedHomeApps()
                    Toast.makeText(
                        this,
                        getString(R.string.app_unpinned_toast, app.label),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            { AppRepository.openAppInfo(this, app.packageName) }
        )
        if (prefs.enableSecondHomePage) {
            options.add(
                getString(if (currentHomePage == 0) R.string.move_to_home_page_2 else R.string.move_to_home_page_1)
            )
            actions.add {
                if (prefs.lockHomeLayout) {
                    Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
                } else {
                    val targetPage = if (currentHomePage == 0) 1 else 0
                    if (prefs.moveItemToOtherHomePage(app.packageName, currentHomePage, targetPage)) {
                        currentHomePage = targetPage
                        renderPinnedHomeApps()
                    }
                }
            }
        }
        if (!app.isSystemApp) {
            options.add(getString(R.string.option_uninstall))
            actions.add { triggerAppUninstall(app) }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(titleText)
            .setItems(options.toTypedArray()) { _, which ->
                actions[which].invoke()
            }
            .show()
    }

    private fun movePinnedItemToTop(itemKey: String) {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        if (prefs.moveHomeKeyToTop(itemKey, currentHomePage)) {
            renderPinnedHomeApps()
        }
    }

    private fun shiftHomeKey(itemKey: String, delta: Int) {
        if (prefs.lockHomeLayout) {
            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
            return
        }
        if (prefs.shiftHomeKey(itemKey, delta, currentHomePage)) {
            renderPinnedHomeApps()
        }
    }

    private fun triggerAppUninstall(app: AppInfo) {
        if (!AppRepository.uninstallApp(this, app.packageName)) {
            Toast.makeText(this, R.string.uninstall_not_supported, Toast.LENGTH_SHORT).show()
            AppRepository.openAppInfo(this, app.packageName)
        }
    }

    private fun showAppOptionsDialog(app: AppInfo) {
        val isPinned = prefs.isPackagePinned(app.packageName)
        val isLocked = prefs.isPackageLocked(app.packageName)
        val options = mutableListOf(
            getString(R.string.option_launch),
            getString(if (isPinned) R.string.option_unpin_home else R.string.option_pin_home),
            getString(R.string.option_add_to_folder),
            getString(R.string.option_move_category),
            getString(R.string.option_rename_app),
            getString(if (isLocked) R.string.option_unlock_app else R.string.option_lock_app),
            getString(R.string.option_hide_app),
            getString(R.string.option_app_info)
        )
        if (!app.isSystemApp) options.add(getString(R.string.option_uninstall))

        MaterialAlertDialogBuilder(this)
            .setTitle(app.label)
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> launchAppWithLockCheck(app)
                    1 -> {
                        if (prefs.lockHomeLayout) {
                            Toast.makeText(this, R.string.home_layout_locked_toast, Toast.LENGTH_SHORT).show()
                        } else {
                            val pinnedNow = prefs.togglePinPackage(app.packageName, currentHomePage)
                            renderPinnedHomeApps()
                            val msgRes = if (pinnedNow) R.string.app_pinned_toast else R.string.app_unpinned_toast
                            Toast.makeText(this, getString(msgRes, app.label), Toast.LENGTH_SHORT).show()
                        }
                    }
                    2 -> showAddToFolderDialog(app)
                    3 -> showMoveCategoryDialog(app)
                    4 -> showRenameAppDialog(app)
                    5 -> togglePerAppLock(app)
                    6 -> {
                        prefs.setPackageHidden(app.packageName, true)
                        renderPinnedHomeApps()
                        renderDrawerPages()
                        if (isSearchOpen) {
                            filterSearchResults(binding.searchEditText.text?.toString().orEmpty())
                        }
                        Toast.makeText(
                            this,
                            getString(R.string.app_hidden_toast, app.label),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    7 -> AppRepository.openAppInfo(this, app.packageName)
                    8 -> triggerAppUninstall(app)
                }
            }
            .show()
    }

    private fun showRenameAppDialog(app: AppInfo) {
        val inputBinding = DialogRenameInputBinding.inflate(LayoutInflater.from(this))
        inputBinding.renameInputLayout.hint = getString(R.string.rename_app_hint)
        inputBinding.renameInput.setText(if (app.label == app.originalLabel) "" else app.label)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.rename_app_title, app.originalLabel))
            .setView(inputBinding.root)
            .setPositiveButton(R.string.save) { _, _ ->
                val custom = inputBinding.renameInput.text?.toString()?.trim().orEmpty()
                prefs.setCustomAppLabel(app.packageName, custom.ifEmpty { null })
                reloadAppsAndCategories()
                val finalName = custom.ifEmpty { app.originalLabel }
                Toast.makeText(this, getString(R.string.app_renamed_toast, finalName), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun togglePerAppLock(app: AppInfo) {
        if (!prefs.hasPinSet()) {
            Toast.makeText(this, R.string.set_pin_first, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, SettingsActivity::class.java))
            return
        }
        val willLock = !prefs.isPackageLocked(app.packageName)
        prefs.setPackageLocked(app.packageName, willLock)
        val msg = if (willLock) {
            getString(R.string.app_locked_toast, app.label)
        } else {
            getString(R.string.app_unlocked_toast, app.label)
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun showMoveCategoryDialog(app: AppInfo) {
        val cats = prefs.getAllCategories()
        val names = cats.map { it.name }.toTypedArray()
        val currentId = AppRepository.resolveCategoryId(
            app,
            prefs.getCustomCategories(),
            prefs.getManualCategoryOverrides()
        )
        val checked = cats.indexOfFirst { it.id == currentId }.coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.move_to_category, app.label))
            .setSingleChoiceItems(names, checked) { d, which ->
                prefs.setAppCategoryOverride(app.packageName, cats[which].id)
                renderDrawerPages()
                d.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openSystemClock() {
        val intents = mutableListOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(AlarmClock.ACTION_SHOW_TIMERS)
        )
        val clockPackages = listOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.coloros.alarmclock",
            "com.miui.clock"
        )
        for (pkg in clockPackages) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
        }
        allApps.firstOrNull { app ->
            app.packageName.contains("clock", ignoreCase = true) ||
                app.label.equals("Clock", ignoreCase = true)
        }?.let { app ->
            packageManager.getLaunchIntentForPackage(app.packageName)?.let { intents.add(it) }
        }
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(this, R.string.clock_unavailable, Toast.LENGTH_SHORT).show()
    }

    private fun handleWeatherTap() {
        if (prefs.weatherTapAction == WeatherTapAction.REFRESH_ONLY) {
            refreshWeather(showFeedback = true)
            return
        }
        // Silently refresh cached temp if stale, then open Samsung / system Weather app
        val cached = prefs.getCachedWeather()
        if (cached == null || System.currentTimeMillis() - cached.updatedAtMillis > 15 * 60 * 1000L) {
            refreshWeather(showFeedback = false)
        }
        if (!openSystemWeatherApp()) {
            refreshWeather(showFeedback = true)
        }
    }

    private fun openSystemWeatherApp(): Boolean {
        val intents = mutableListOf<Intent>()
        val weatherPackages = listOf(
            "com.sec.android.daemonapp",               // Official Samsung Weather
            "com.samsung.android.weather",           // Samsung Weather variant
            "com.sec.android.widgetapp.ap.hero.accuweather",
            "com.google.android.apps.weather",       // Pixel Weather
            "com.miui.weather2",
            "com.coloros.weather2",
            "net.oneplus.weather",
            "com.accuweather.android",
            "com.weather.Weather"
        )
        for (pkg in weatherPackages) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { intents.add(it) }
        }
        // Samsung daemonapp explicit activity fallback when hidden from launcher drawer
        intents.add(Intent("com.samsung.android.weather.intent.action.DETAIL"))
        intents.add(Intent().setClassName("com.sec.android.daemonapp", "com.sec.android.daemonapp.app.MainActivity"))

        allApps.firstOrNull { app ->
            app.packageName.contains("weather", ignoreCase = true) ||
                app.packageName == "com.sec.android.daemonapp" ||
                app.label.contains("weather", ignoreCase = true)
        }?.let { app ->
            packageManager.getLaunchIntentForPackage(app.packageName)?.let { intents.add(it) }
        }

        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun loadCachedWeather() {
        val cached = prefs.getCachedWeather()
        if (cached != null) {
            lastLoadedCity = cached.city
            renderWeather(cached)
        } else {
            binding.weatherTempText.text = "--°"
            binding.weatherConditionText.text = "${prefs.weatherCity} · Tap"
            binding.weatherSubText.visibility = View.GONE
        }
    }

    private fun refreshWeather(showFeedback: Boolean) {
        val city = prefs.weatherCity
        lastLoadedCity = city
        binding.weatherContainer.animate().alpha(0.55f).setDuration(120L).start()

        lifecycleScope.launch {
            val result = WeatherRepository.fetchWeatherForCity(city)
            binding.weatherContainer.animate().alpha(1f).setDuration(160L).start()
            result.onSuccess { data ->
                prefs.saveCachedWeather(data)
                renderWeather(data)
                if (showFeedback) {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.weather_updated, data.city),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.onFailure {
                val cached = prefs.getCachedWeather()
                if (cached != null) {
                    renderWeather(cached)
                } else {
                    binding.weatherTempText.text = "--°"
                    binding.weatherConditionText.text = "$city · Offline"
                    binding.weatherSubText.visibility = View.GONE
                }
                if (showFeedback) {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.weather_error),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun renderWeather(data: WeatherData) {
        val useF = prefs.useFahrenheit
        binding.weatherTempText.text = WeatherRepository.formatTemp(data.temperatureC, useF)
        binding.weatherConditionText.text = "${data.conditionLabel} · ${data.city}"
        val feels = WeatherRepository.formatTemp(data.feelsLikeC, useF)
        val high = WeatherRepository.formatTemp(data.highC, useF)
        val low = WeatherRepository.formatTemp(data.lowC, useF)
        binding.weatherSubText.text = "Feels $feels · H $high · L $low"
        binding.weatherSubText.visibility = View.VISIBLE
        binding.weatherIcon.setImageResource(WeatherRepository.mapWmoCodeToIconRes(data.weatherCode))
    }

    private fun applyClockAppearance() {
        binding.clockTimeText.textSize = prefs.clockSize.spSize
        binding.clockTimeText.typeface = when (prefs.clockStyle) {
            ClockStyle.LIGHT -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            ClockStyle.BOLD -> Typeface.create("sans-serif-medium", Typeface.BOLD)
            ClockStyle.MONO -> Typeface.MONOSPACE
        }
        when (prefs.timeFormatMode) {
            TimeFormatMode.SYSTEM -> {
                binding.clockTimeText.format12Hour = "h:mm"
                binding.clockTimeText.format24Hour = "HH:mm"
            }
            TimeFormatMode.H12 -> {
                binding.clockTimeText.format12Hour = "h:mm"
                binding.clockTimeText.format24Hour = "h:mm"
            }
            TimeFormatMode.H24 -> {
                binding.clockTimeText.format12Hour = "HH:mm"
                binding.clockTimeText.format24Hour = "HH:mm"
            }
        }
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
        val datePattern = if (pct != null) "EEE, MMM d '· ${pct}%'" else "EEE, MMM d"
        binding.clockDateText.format12Hour = datePattern
        binding.clockDateText.format24Hour = datePattern
    }

    private fun applyThemeAndWallpaper() {
        val theme = prefs.theme
        val isDark = theme.isDark
        val iconShape = prefs.iconShape
        val iconSize = prefs.iconSize
        val showLabels = prefs.showAppLabels
        val transparentScrim = prefs.transparentScrim

        val canvasColor: Int
        val drawerSurface: Int
        val primaryText: Int
        val mutedText: Int
        val barSurface: Int
        val activeTint: Int
        val inactiveTint: Int
        val activeBgTint: Int

        when (theme) {
            LauncherTheme.AMOLED_DARK -> {
                canvasColor = Color.parseColor("#000000")
                drawerSurface = Color.parseColor("#EE08080A")
                barSurface = Color.parseColor("#141418")
                primaryText = Color.parseColor("#FFFFFF")
                mutedText = Color.parseColor("#9CA3AF")
                activeTint = Color.parseColor("#38BDF8")
                inactiveTint = Color.parseColor("#71717A")
                activeBgTint = Color.parseColor("#2638BDF8")
            }
            LauncherTheme.LIGHT -> {
                canvasColor = Color.parseColor("#F8FAFC")
                drawerSurface = Color.parseColor("#F2FFFFFF")
                barSurface = Color.parseColor("#E2E8F0")
                primaryText = Color.parseColor("#0F172A")
                mutedText = Color.parseColor("#475569")
                activeTint = Color.parseColor("#0284C7")
                inactiveTint = Color.parseColor("#64748B")
                activeBgTint = Color.parseColor("#220284C7")
            }
            LauncherTheme.MINIMAL_GREY -> {
                canvasColor = Color.parseColor("#1C1E22")
                drawerSurface = Color.parseColor("#F023262B")
                barSurface = Color.parseColor("#2B2F36")
                primaryText = Color.parseColor("#F4F4F5")
                mutedText = Color.parseColor("#A1A1AA")
                activeTint = Color.parseColor("#FFFFFF")
                inactiveTint = Color.parseColor("#71717A")
                activeBgTint = Color.parseColor("#26FFFFFF")
            }
        }

        val wallpaperFile = prefs.getCustomWallpaperFile()
        when (prefs.wallpaperMode) {
            WallpaperMode.SYSTEM -> {
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                window.setBackgroundDrawableResource(android.R.color.transparent)
                binding.homeWallpaperImage.setImageDrawable(null)
                binding.homeCanvas.setBackgroundColor(Color.TRANSPARENT)
                binding.homeScrim.setBackgroundColor(
                    when {
                        transparentScrim -> Color.TRANSPARENT
                        isDark -> Color.parseColor("#36000000")
                        else -> Color.parseColor("#26000000")
                    }
                )
            }
            WallpaperMode.CUSTOM_IMAGE -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                if (wallpaperFile.exists()) {
                    val mod = wallpaperFile.lastModified()
                    if (cachedWallpaperDrawable != null && cachedWallpaperModified == mod) {
                        binding.homeWallpaperImage.setImageDrawable(cachedWallpaperDrawable)
                    } else {
                        lifecycleScope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                BitmapFactory.decodeFile(wallpaperFile.absolutePath)
                            }
                            if (decoded != null) {
                                val drawable = BitmapDrawable(resources, decoded)
                                cachedWallpaperDrawable = drawable
                                cachedWallpaperModified = mod
                                if (prefs.wallpaperMode == WallpaperMode.CUSTOM_IMAGE) {
                                    binding.homeWallpaperImage.setImageDrawable(drawable)
                                }
                            }
                        }
                    }
                    binding.homeCanvas.setBackgroundColor(Color.BLACK)
                    binding.homeScrim.setBackgroundColor(
                        when {
                            transparentScrim -> Color.TRANSPARENT
                            isDark -> Color.parseColor("#44000000")
                            else -> Color.parseColor("#26000000")
                        }
                    )
                } else {
                    binding.homeWallpaperImage.setImageDrawable(null)
                    binding.homeCanvas.setBackgroundColor(canvasColor)
                    binding.homeScrim.setBackgroundColor(Color.TRANSPARENT)
                }
            }
            WallpaperMode.THEME_SOLID -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                binding.homeWallpaperImage.setImageDrawable(null)
                binding.homeCanvas.setBackgroundColor(canvasColor)
                binding.homeScrim.setBackgroundColor(Color.TRANSPARENT)
            }
        }

        val hasPhotoWallpaper = prefs.wallpaperMode != WallpaperMode.THEME_SOLID
        val homeTextColor = if (hasPhotoWallpaper) Color.parseColor("#FFFFFF") else primaryText
        val homeSubColor = if (hasPhotoWallpaper) Color.parseColor("#E2E8F0") else mutedText

        applyClockAppearance()

        binding.clockTimeText.setTextColor(homeTextColor)
        binding.clockDateText.setTextColor(homeSubColor)
        binding.weatherTempText.setTextColor(homeTextColor)
        binding.weatherConditionText.setTextColor(homeSubColor)
        binding.weatherSubText.setTextColor(homeSubColor)
        binding.weatherIcon.imageTintList = ColorStateList.valueOf(homeTextColor)

        if (hasPhotoWallpaper) {
            binding.clockTimeText.setShadowLayer(6f, 0f, 2f, 0x80000000.toInt())
            binding.weatherTempText.setShadowLayer(5f, 0f, 1f, 0x80000000.toInt())
        } else {
            binding.clockTimeText.setShadowLayer(0f, 0f, 0f, 0)
            binding.weatherTempText.setShadowLayer(0f, 0f, 0f, 0)
        }

        // Drawer, Search, and Quick Notes surfaces
        binding.drawerOverlay.setBackgroundColor(drawerSurface)
        binding.drawerSearchButton.imageTintList = ColorStateList.valueOf(mutedText)
        binding.categoryBarSurface.backgroundTintList = ColorStateList.valueOf(barSurface)
        binding.categoryPopupText.backgroundTintList = ColorStateList.valueOf(barSurface)
        binding.categoryPopupText.setTextColor(primaryText)

        binding.searchOverlay.setBackgroundColor(drawerSurface)
        binding.searchCard.backgroundTintList = ColorStateList.valueOf(barSurface)
        binding.searchEditText.setTextColor(primaryText)
        binding.searchEditText.setHintTextColor(mutedText)
        binding.searchIcon.imageTintList = ColorStateList.valueOf(mutedText)
        binding.searchClearButton.imageTintList = ColorStateList.valueOf(mutedText)
        binding.searchEmptyText.setTextColor(mutedText)
        binding.searchSectionHeader.setTextColor(activeTint)
        binding.searchPlayStoreButton.setTextColor(activeTint)
        binding.searchWebButton.setTextColor(primaryText)

        binding.notesOverlay.setBackgroundColor(drawerSurface)
        binding.notesHeaderTitle.setTextColor(primaryText)
        binding.notesCloseButton.imageTintList = ColorStateList.valueOf(primaryText)
        binding.notesEditText.backgroundTintList = ColorStateList.valueOf(barSurface)
        binding.notesEditText.setTextColor(primaryText)
        binding.notesEditText.setHintTextColor(mutedText)

        homeDockAdapter.setAppearance(
            color = homeTextColor,
            shape = iconShape,
            labelsVisible = showLabels,
            textShadow = hasPhotoWallpaper,
            size = iconSize
        )
        val lm = binding.homePinnedRecycler.layoutManager as? GridLayoutManager
        val targetCols = prefs.homeColumns
        if (lm != null && lm.spanCount != targetCols) {
            lm.spanCount = targetCols
            binding.homePinnedRecycler.post {
                val h = binding.homePinnedRecycler.height
                if (h > 0) {
                    homeDockAdapter.setRowHeightPx((h / LauncherPrefs.HOME_ROWS).coerceIn(dp(54), dp(98)))
                }
            }
        }
        binding.homeBottomSearchPill.visibility = if (prefs.showBottomSearchPill) View.VISIBLE else View.GONE
        binding.homeBottomSearchPill.backgroundTintList = ColorStateList.valueOf(barSurface)
        binding.homeBottomSearchIcon.imageTintList = ColorStateList.valueOf(mutedText)
        binding.homeBottomSearchText.setTextColor(mutedText)

        drawerPagerAdapter.setAppearance(primaryText, mutedText, iconShape, showLabels, iconSize)
        searchAdapter.setAppearance(primaryText, iconShape, showLabels, textShadow = false, size = iconSize)
        categoryBarAdapter.setColors(activeTint, inactiveTint, activeBgTint)
        applyNotificationBadges()

        renderPinnedHomeApps()
        renderHomeWidgets()
        prefs.getCachedWeather()?.let { renderWeather(it) }

        val controller = WindowInsetsControllerCompat(window, binding.root)
        val lightBars = theme == LauncherTheme.LIGHT && prefs.wallpaperMode == WallpaperMode.THEME_SOLID
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
    }

    private fun applyNotificationBadges() {
        val badges = if (prefs.showNotificationBadges) {
            LumenNotificationListenerService.getBadgePackages()
        } else {
            emptySet()
        }
        homeDockAdapter.setBadgePackages(badges)
        drawerPagerAdapter.setBadgePackages(badges)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
        private const val REQUEST_CONFIGURE_WIDGET = 4091
    }
}
