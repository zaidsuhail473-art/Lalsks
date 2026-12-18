package com.lumen.launcher.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.R
import com.lumen.launcher.databinding.ItemAppGridBinding
import com.lumen.launcher.databinding.ItemHomeEmptySlotBinding
import com.lumen.launcher.databinding.ItemHomeFolderBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.HomeDockItem
import com.lumen.launcher.model.IconShape
import com.lumen.launcher.model.IconSize
import com.lumen.launcher.model.LauncherFolder
import java.util.Collections

class HomeDockAdapter(
    private val onAppClick: (AppInfo) -> Unit,
    private val onAppLongClick: (AppInfo) -> Unit,
    private val onFolderClick: (LauncherFolder) -> Unit,
    private val onFolderLongClick: (LauncherFolder) -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<HomeDockItem>()
    private var isReorderMode = false
    private var rowHeightPx: Int = 0

    @ColorInt
    private var labelColor: Int = 0xFFFFFFFF.toInt()
    private var iconShape: IconShape = IconShape.SQUIRCLE
    private var iconSize: IconSize = IconSize.MEDIUM
    private var showLabels: Boolean = true
    private var useTextShadow: Boolean = false
    private var badgePackages: Set<String> = emptySet()

    fun setBadgePackages(packages: Set<String>) {
        if (badgePackages != packages) {
            badgePackages = packages
            notifyDataSetChanged()
        }
    }

    fun submitItems(newItems: List<HomeDockItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun getSlotKeys(): List<String> = items.map { it.itemKey }

    fun isSlotOccupiedAt(position: Int): Boolean {
        val item = items.getOrNull(position) ?: return false
        return item !is HomeDockItem.EmptySlot
    }

    fun setRowHeightPx(heightPx: Int) {
        if (heightPx > 0 && rowHeightPx != heightPx) {
            rowHeightPx = heightPx
            notifyDataSetChanged()
        }
    }

    fun setReorderMode(enabled: Boolean) {
        if (isReorderMode != enabled) {
            isReorderMode = enabled
            notifyDataSetChanged()
        }
    }

    fun onItemMove(fromPosition: Int, toPosition: Int): Boolean {
        if (fromPosition !in items.indices || toPosition !in items.indices) return false
        Collections.swap(items, fromPosition, toPosition)
        notifyItemMoved(fromPosition, toPosition)
        return true
    }

    fun setAppearance(
        @ColorInt color: Int,
        shape: IconShape,
        labelsVisible: Boolean,
        textShadow: Boolean = false,
        size: IconSize = iconSize
    ) {
        labelColor = color
        iconShape = shape
        iconSize = size
        showLabels = labelsVisible
        useTextShadow = textShadow
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is HomeDockItem.AppEntry -> VIEW_TYPE_APP
        is HomeDockItem.FolderEntry -> VIEW_TYPE_FOLDER
        is HomeDockItem.EmptySlot -> VIEW_TYPE_EMPTY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_FOLDER -> FolderViewHolder(ItemHomeFolderBinding.inflate(inflater, parent, false))
            VIEW_TYPE_EMPTY -> EmptyViewHolder(ItemHomeEmptySlotBinding.inflate(inflater, parent, false))
            else -> AppViewHolder(ItemAppGridBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        applyRowHeight(holder.itemView)
        when (val entry = items[position]) {
            is HomeDockItem.AppEntry -> (holder as AppViewHolder).bind(entry.app)
            is HomeDockItem.FolderEntry -> (holder as FolderViewHolder).bind(entry)
            is HomeDockItem.EmptySlot -> (holder as EmptyViewHolder).bind()
        }
    }

    override fun getItemCount(): Int = items.size

    private fun applyRowHeight(view: View) {
        if (rowHeightPx <= 0) return
        val lp = view.layoutParams ?: return
        if (lp.height != rowHeightPx) {
            lp.height = rowHeightPx
            view.layoutParams = lp
        }
    }

    inner class EmptyViewHolder(
        private val binding: ItemHomeEmptySlotBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            val density = binding.root.resources.displayMetrics.density
            val px = (iconSize.dpSize * density).toInt()
            val lp = binding.emptySlotBox.layoutParams
            if (lp.width != px || lp.height != px) {
                lp.width = px
                lp.height = px
                binding.emptySlotBox.layoutParams = lp
            }
            binding.emptySlotBox.visibility = if (isReorderMode) View.VISIBLE else View.INVISIBLE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    inner class AppViewHolder(
        private val binding: ItemAppGridBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(app: AppInfo) {
            val density = binding.root.resources.displayMetrics.density
            val px = (iconSize.dpSize * density).toInt()
            val lp = binding.appIcon.layoutParams
            if (lp.width != px || lp.height != px) {
                lp.width = px
                lp.height = px
                binding.appIcon.layoutParams = lp
            }

            binding.appLabel.text = app.label
            binding.appLabel.setTextColor(labelColor)
            binding.appLabel.visibility = if (showLabels) View.VISIBLE else View.GONE
            if (useTextShadow) {
                binding.appLabel.setShadowLayer(4f, 0f, 1f, 0x80000000.toInt())
            } else {
                binding.appLabel.setShadowLayer(0f, 0f, 0f, 0)
            }

            if (app.icon != null) {
                binding.appIcon.setImageDrawable(app.icon)
            } else {
                binding.appIcon.setImageResource(R.drawable.ic_cat_tools)
            }
            binding.appBadgeDot.visibility = if (app.packageName in badgePackages) View.VISIBLE else View.GONE
            binding.appProfileBadge.visibility = if (app.isSecureProfile) View.VISIBLE else View.GONE
            if (app.isSecureProfile) {
                binding.appProfileBadge.imageTintList = android.content.res.ColorStateList.valueOf(0xFF38BDF8.toInt())
            }

            applyShape(binding.appIcon, density)
            binding.root.alpha = if (isReorderMode) 0.92f else 1f
            binding.root.scaleX = if (isReorderMode) 0.94f else 1f
            binding.root.scaleY = if (isReorderMode) 0.94f else 1f

            if (isReorderMode) {
                binding.root.setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        onStartDrag(this)
                    }
                    false
                }
                binding.root.setOnClickListener(null)
                binding.root.setOnLongClickListener(null)
            } else {
                binding.root.setOnTouchListener(null)
                binding.root.setOnClickListener { onAppClick(app) }
                binding.root.setOnLongClickListener {
                    onAppLongClick(app)
                    true
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    inner class FolderViewHolder(
        private val binding: ItemHomeFolderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: HomeDockItem.FolderEntry) {
            val density = binding.root.resources.displayMetrics.density
            val px = (iconSize.dpSize * density).toInt()
            val lp = binding.folderPreviewGrid.layoutParams
            if (lp.width != px || lp.height != px) {
                lp.width = px
                lp.height = px
                binding.folderPreviewGrid.layoutParams = lp
            }

            binding.folderLabel.text = entry.folder.name
            binding.folderLabel.setTextColor(labelColor)
            binding.folderLabel.visibility = if (showLabels) View.VISIBLE else View.GONE
            if (useTextShadow) {
                binding.folderLabel.setShadowLayer(4f, 0f, 1f, 0x80000000.toInt())
            } else {
                binding.folderLabel.setShadowLayer(0f, 0f, 0f, 0)
            }

            val miniViews = listOf(binding.miniIcon1, binding.miniIcon2, binding.miniIcon3, binding.miniIcon4)
            miniViews.forEachIndexed { idx, img ->
                val app = entry.apps.getOrNull(idx)
                if (app?.icon != null) {
                    img.visibility = View.VISIBLE
                    img.setImageDrawable(app.icon)
                } else {
                    img.visibility = View.INVISIBLE
                }
            }

            val folderHasBadge = entry.folder.packages.any { it in badgePackages }
            binding.folderBadgeDot.visibility = if (folderHasBadge) View.VISIBLE else View.GONE

            val customHex = entry.folder.colorHex
            if (customHex.isNotBlank()) {
                val parsed = try { Color.parseColor(customHex) } catch (_: Exception) { 0 }
                if (parsed != 0) {
                    val fillColor = Color.argb(82, Color.red(parsed), Color.green(parsed), Color.blue(parsed))
                    val strokeColor = Color.argb(180, Color.red(parsed), Color.green(parsed), Color.blue(parsed))
                    binding.folderPreviewGrid.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 14f * density
                        setColor(fillColor)
                        setStroke((1.5f * density).toInt().coerceAtLeast(1), strokeColor)
                    }
                } else {
                    binding.folderPreviewGrid.setBackgroundResource(R.drawable.bg_folder_tile)
                }
            } else {
                binding.folderPreviewGrid.setBackgroundResource(R.drawable.bg_folder_tile)
            }

            binding.root.scaleX = if (isReorderMode) 0.94f else 1f
            binding.root.scaleY = if (isReorderMode) 0.94f else 1f

            if (isReorderMode) {
                binding.root.setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        onStartDrag(this)
                    }
                    false
                }
                binding.root.setOnClickListener(null)
                binding.root.setOnLongClickListener(null)
            } else {
                binding.root.setOnTouchListener(null)
                binding.root.setOnClickListener { onFolderClick(entry.folder) }
                binding.root.setOnLongClickListener {
                    onFolderLongClick(entry.folder)
                    true
                }
            }
        }
    }

    private fun applyShape(view: View, density: Float) {
        when (iconShape) {
            IconShape.ORIGINAL -> {
                view.clipToOutline = false
                view.outlineProvider = ViewOutlineProvider.BACKGROUND
            }
            IconShape.CIRCLE -> {
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setOval(0, 0, v.width, v.height)
                    }
                }
                view.clipToOutline = true
            }
            IconShape.SQUIRCLE -> {
                val radius = 14f * density
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, radius)
                    }
                }
                view.clipToOutline = true
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_APP = 0
        private const val VIEW_TYPE_FOLDER = 1
        private const val VIEW_TYPE_EMPTY = 2
    }
}
