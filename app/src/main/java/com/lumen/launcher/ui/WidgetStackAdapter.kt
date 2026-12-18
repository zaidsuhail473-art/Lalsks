package com.lumen.launcher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.R
import com.lumen.launcher.databinding.WidgetPageRoutinesBinding
import com.lumen.launcher.databinding.WidgetPageSearchBinding
import com.lumen.launcher.databinding.WidgetPageSpeedDialBinding
import com.lumen.launcher.databinding.WidgetPageSystemBinding
import com.lumen.launcher.model.PinnedWidgetEntry
import com.lumen.launcher.model.RoutineActionType
import com.lumen.launcher.model.RoutineTile
import com.lumen.launcher.model.SpeedDialContact
import com.lumen.launcher.model.WidgetStackPage

class WidgetStackAdapter(
    private val onGoogleSearchClick: () -> Unit,
    private val onVoiceSearchClick: () -> Unit,
    private val onFindAppsClick: () -> Unit,
    private val onQuickNotesClick: () -> Unit,
    private val onScreenshotsChipClick: () -> Unit,
    private val onContactClick: (Int, SpeedDialContact?) -> Unit,
    private val onContactLongClick: (Int, SpeedDialContact?) -> Unit,
    private val onRoutineClick: (RoutineTile) -> Unit,
    private val onRoutineLongClick: (RoutineTile) -> Unit,
    private val onSystemWidgetManageClick: (PinnedWidgetEntry) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var pages: List<WidgetStackPage> = listOf(
        WidgetStackPage.GOOGLE_SEARCH,
        WidgetStackPage.SPEED_DIAL,
        WidgetStackPage.ROUTINES
    )
    private var contacts: List<SpeedDialContact?> = List(4) { null }
    private var routines: List<RoutineTile> = emptyList()
    private var primarySystemWidget: PinnedWidgetEntry? = null
    private var appWidgetManager: AppWidgetManager? = null
    private var appWidgetHost: AppWidgetHost? = null

    private var transparentWidgets: Boolean = false
    private var isLightSolid: Boolean = false
    @ColorInt
    private var textColor: Int = Color.WHITE
    @ColorInt
    private var subColor: Int = 0xFFE2E8F0.toInt()

    fun updateState(
        newPages: List<WidgetStackPage>,
        newContacts: List<SpeedDialContact?>,
        newRoutines: List<RoutineTile>,
        systemWidget: PinnedWidgetEntry?,
        mgr: AppWidgetManager?,
        host: AppWidgetHost?,
        transparent: Boolean,
        lightSolid: Boolean,
        @ColorInt primaryTextColor: Int,
        @ColorInt mutedTextColor: Int
    ) {
        pages = newPages
        contacts = newContacts
        routines = newRoutines
        primarySystemWidget = systemWidget
        appWidgetManager = mgr
        appWidgetHost = host
        transparentWidgets = transparent
        isLightSolid = lightSolid
        textColor = primaryTextColor
        subColor = mutedTextColor
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (pages[position]) {
        WidgetStackPage.GOOGLE_SEARCH -> TYPE_SEARCH
        WidgetStackPage.SPEED_DIAL -> TYPE_SPEED_DIAL
        WidgetStackPage.ROUTINES -> TYPE_ROUTINES
        WidgetStackPage.SYSTEM_WIDGETS -> TYPE_SYSTEM_WIDGET
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_SPEED_DIAL -> SpeedDialViewHolder(WidgetPageSpeedDialBinding.inflate(inflater, parent, false))
            TYPE_ROUTINES -> RoutinesViewHolder(WidgetPageRoutinesBinding.inflate(inflater, parent, false))
            TYPE_SYSTEM_WIDGET -> SystemWidgetViewHolder(WidgetPageSystemBinding.inflate(inflater, parent, false))
            else -> SearchViewHolder(WidgetPageSearchBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (pages[position]) {
            WidgetStackPage.GOOGLE_SEARCH -> (holder as SearchViewHolder).bind()
            WidgetStackPage.SPEED_DIAL -> (holder as SpeedDialViewHolder).bind()
            WidgetStackPage.ROUTINES -> (holder as RoutinesViewHolder).bind()
            WidgetStackPage.SYSTEM_WIDGETS -> (holder as SystemWidgetViewHolder).bind()
        }
    }

    override fun getItemCount(): Int = pages.size

    private fun cardBackground(view: View, radiusDp: Int = 22, innerChip: Boolean = false): GradientDrawable {
        val density = view.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            if (transparentWidgets) {
                setColor(if (innerChip) (if (isLightSolid) 0x100F172A else 0x18FFFFFF) else Color.TRANSPARENT)
                setStroke((1 * density).toInt().coerceAtLeast(1), if (isLightSolid) 0x330F172A else 0x33FFFFFF)
            } else {
                val fill = when {
                    innerChip && isLightSolid -> 0x140F172A
                    innerChip -> 0x1CFFFFFF
                    isLightSolid -> 0x1A0F172A
                    else -> 0x340F172A
                }
                setColor(fill)
                setStroke((1 * density).toInt().coerceAtLeast(1), if (isLightSolid) 0x240F172A else 0x2EFFFFFF)
            }
        }
    }

    inner class SearchViewHolder(
        private val binding: WidgetPageSearchBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            binding.widgetSearchRoot.background = cardBackground(binding.root, radiusDp = 22)
            binding.googleSearchBarRow.background = cardBackground(binding.root, radiusDp = 20, innerChip = true)
            binding.googleSearchIcon.imageTintList = ColorStateList.valueOf(subColor)
            binding.googleSearchLabel.setTextColor(subColor)
            binding.googleMicButton.imageTintList = ColorStateList.valueOf(textColor)

            listOf(binding.chipSearchApps, binding.chipQuickNotes, binding.chipScreenshots).forEach { chip ->
                chip.background = cardBackground(binding.root, radiusDp = 16, innerChip = true)
                chip.setTextColor(textColor)
            }

            binding.googleSearchBarRow.setOnClickListener { onGoogleSearchClick() }
            binding.googleMicButton.setOnClickListener { onVoiceSearchClick() }
            binding.chipSearchApps.setOnClickListener { onFindAppsClick() }
            binding.chipQuickNotes.setOnClickListener { onQuickNotesClick() }
            binding.chipScreenshots.setOnClickListener { onScreenshotsChipClick() }
        }
    }

    inner class SpeedDialViewHolder(
        private val binding: WidgetPageSpeedDialBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            binding.widgetSpeedDialRoot.background = cardBackground(binding.root, radiusDp = 22)
            binding.speedDialHeaderText.setTextColor(textColor)
            binding.speedDialHintText.setTextColor(subColor)

            val slots = listOf(
                Triple(binding.contactSlot1, binding.contactAvatar1, Pair(binding.contactAddIcon1, binding.contactName1)),
                Triple(binding.contactSlot2, binding.contactAvatar2, Pair(binding.contactAddIcon2, binding.contactName2)),
                Triple(binding.contactSlot3, binding.contactAvatar3, Pair(binding.contactAddIcon3, binding.contactName3)),
                Triple(binding.contactSlot4, binding.contactAvatar4, Pair(binding.contactAddIcon4, binding.contactName4))
            )
            val avatarColors = listOf(
                0xFF0284C7.toInt(),
                0xFF059669.toInt(),
                0xFF7C3AED.toInt(),
                0xFFD97706.toInt()
            )

            slots.forEachIndexed { idx, (slotLayout, avatarText, iconAndName) ->
                val (addIcon, nameView) = iconAndName
                val contact = contacts.getOrNull(idx)
                nameView.setTextColor(textColor)

                if (contact != null) {
                    val initials = contact.name
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifEmpty { "?" }
                    avatarText.text = initials
                    avatarText.setTextColor(Color.WHITE)
                    avatarText.backgroundTintList = ColorStateList.valueOf(avatarColors[idx % avatarColors.size])
                    addIcon.visibility = View.GONE
                    nameView.text = contact.name
                    nameView.alpha = 1f
                } else {
                    avatarText.text = ""
                    avatarText.backgroundTintList = ColorStateList.valueOf(
                        if (isLightSolid) 0x1A0F172A else 0x24FFFFFF
                    )
                    addIcon.visibility = View.VISIBLE
                    addIcon.imageTintList = ColorStateList.valueOf(subColor)
                    nameView.text = binding.root.context.getString(R.string.speed_dial_add)
                    nameView.alpha = 0.72f
                }

                slotLayout.setOnClickListener { onContactClick(idx, contact) }
                slotLayout.setOnLongClickListener {
                    onContactLongClick(idx, contact)
                    true
                }
            }
        }
    }

    inner class RoutinesViewHolder(
        private val binding: WidgetPageRoutinesBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            binding.widgetRoutinesRoot.background = cardBackground(binding.root, radiusDp = 22)
            binding.routinesHeaderText.setTextColor(textColor)
            binding.routinesHintText.setTextColor(subColor)

            val slots = listOf(
                Triple(binding.routineSlot1, binding.routineIcon1, binding.routineLabel1),
                Triple(binding.routineSlot2, binding.routineIcon2, binding.routineLabel2),
                Triple(binding.routineSlot3, binding.routineIcon3, binding.routineLabel3),
                Triple(binding.routineSlot4, binding.routineIcon4, binding.routineLabel4)
            )

            slots.forEachIndexed { idx, (tileLayout, iconView, labelView) ->
                val tile = routines.getOrNull(idx) ?: return@forEachIndexed
                tileLayout.background = cardBackground(binding.root, radiusDp = 16, innerChip = true)
                labelView.text = tile.label
                labelView.setTextColor(textColor)
                iconView.setImageResource(mapRoutineIcon(tile.action))
                iconView.imageTintList = ColorStateList.valueOf(textColor)

                tileLayout.setOnClickListener { onRoutineClick(tile) }
                tileLayout.setOnLongClickListener {
                    onRoutineLongClick(tile)
                    true
                }
            }
        }

        private fun mapRoutineIcon(action: RoutineActionType): Int = when (action) {
            RoutineActionType.RECENT_SCREENSHOTS -> R.drawable.ic_screenshot
            RoutineActionType.SAMSUNG_MODES -> R.drawable.ic_routine
            RoutineActionType.SLEEP_DND -> R.drawable.ic_lock
            RoutineActionType.SILENT_MODE -> R.drawable.ic_cat_music
            RoutineActionType.WIFI_PANEL -> R.drawable.ic_cat_compass
            RoutineActionType.BLUETOOTH_SETTINGS -> R.drawable.ic_cat_tools
            RoutineActionType.WORK_FOCUS -> R.drawable.ic_cat_work
            RoutineActionType.CAMERA_QUICK -> R.drawable.ic_cat_photo
            RoutineActionType.BATTERY_CARE -> R.drawable.ic_cat_health
            RoutineActionType.FLASHLIGHT_DISPLAY -> R.drawable.ic_weather_sun
            RoutineActionType.TORCH_FLASHLIGHT -> R.drawable.ic_flashlight
            RoutineActionType.NOTIFICATIONS -> R.drawable.ic_notifications
        }
    }

    inner class SystemWidgetViewHolder(
        private val binding: WidgetPageSystemBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            binding.widgetSystemRoot.background = cardBackground(binding.root, radiusDp = 22)
            binding.systemWidgetManageBtn.imageTintList = ColorStateList.valueOf(subColor)
            binding.systemWidgetHostContainer.removeAllViews()

            val entry = primarySystemWidget ?: return
            val mgr = appWidgetManager ?: return
            val host = appWidgetHost ?: return
            val info = try {
                mgr.getAppWidgetInfo(entry.appWidgetId)
            } catch (_: Exception) {
                null
            } ?: return

            val hostView = try {
                host.createView(binding.root.context, entry.appWidgetId, info)
            } catch (_: Exception) {
                null
            } ?: return

            hostView.setAppWidget(entry.appWidgetId, info)
            hostView.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            binding.systemWidgetHostContainer.addView(hostView)
            binding.systemWidgetManageBtn.setOnClickListener {
                onSystemWidgetManageClick(entry)
            }
        }
    }

    companion object {
        private const val TYPE_SEARCH = 0
        private const val TYPE_SPEED_DIAL = 1
        private const val TYPE_ROUTINES = 2
        private const val TYPE_SYSTEM_WIDGET = 3
    }
}
