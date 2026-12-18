package com.lumen.launcher.ui

import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.databinding.ItemDrawerPageBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.IconShape
import com.lumen.launcher.model.IconSize
import com.lumen.launcher.model.LauncherCategory
import kotlin.math.abs

class DrawerPagerAdapter(
    private val onAppClick: (AppInfo) -> Unit,
    private val onAppLongClick: (AppInfo) -> Unit,
    private val onPullDownToClose: (dy: Float) -> Unit,
    private val onPullRelease: (dy: Float, velocityY: Float) -> Unit
) : RecyclerView.Adapter<DrawerPagerAdapter.PageViewHolder>() {

    private var categories: List<LauncherCategory> = emptyList()
    private var appsByCategory: Map<String, List<AppInfo>> = emptyMap()
    private var columns: Int = 4

    @ColorInt
    private var labelColor: Int = 0xFFFFFFFF.toInt()
    @ColorInt
    private var mutedColor: Int = 0xFF9CA3AF.toInt()
    private var iconShape: IconShape = IconShape.SQUIRCLE
    private var iconSize: IconSize = IconSize.MEDIUM
    private var showLabels: Boolean = true
    private var badgePackages: Set<String> = emptySet()

    fun setBadgePackages(packages: Set<String>) {
        if (badgePackages != packages) {
            badgePackages = packages
            notifyDataSetChanged()
        }
    }

    fun submitData(
        newCategories: List<LauncherCategory>,
        groupedApps: Map<String, List<AppInfo>>,
        columnCount: Int
    ) {
        categories = newCategories
        appsByCategory = groupedApps
        columns = columnCount.coerceIn(4, 5)
        notifyDataSetChanged()
    }

    fun setAppearance(
        @ColorInt primaryColor: Int,
        @ColorInt emptyColor: Int,
        shape: IconShape,
        labelsVisible: Boolean,
        size: IconSize
    ) {
        labelColor = primaryColor
        mutedColor = emptyColor
        iconShape = shape
        showLabels = labelsVisible
        iconSize = size
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val binding = ItemDrawerPageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        val cat = categories.getOrNull(position) ?: return
        val list = appsByCategory[cat.id].orEmpty()
        holder.bind(cat, list)
    }

    override fun getItemCount(): Int = categories.size

    inner class PageViewHolder(
        private val binding: ItemDrawerPageBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val gridAdapter = AppGridAdapter(
            onAppClick = onAppClick,
            onAppLongClick = onAppLongClick
        )
        private val layoutManager = GridLayoutManager(binding.root.context, columns)

        init {
            binding.pageRecycler.layoutManager = layoutManager
            binding.pageRecycler.adapter = gridAdapter
            binding.pageRecycler.itemAnimator = null

            val touchSlop = ViewConfiguration.get(binding.root.context).scaledTouchSlop
            var startX = 0f
            var startY = 0f
            var pullingDown = false
            var lastY = 0f
            var lastTime = 0L
            var velocityY = 0f

            binding.pageRecycler.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = e.rawX
                            startY = e.rawY
                            lastY = e.rawY
                            lastTime = e.eventTime
                            velocityY = 0f
                            pullingDown = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = e.rawX - startX
                            val dy = e.rawY - startY
                            if (!pullingDown &&
                                !rv.canScrollVertically(-1) &&
                                dy > touchSlop * 1.3f &&
                                abs(dy) > abs(dx) * 1.5f
                            ) {
                                pullingDown = true
                                return true
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            pullingDown = false
                        }
                    }
                    return false
                }

                override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
                    when (e.actionMasked) {
                        MotionEvent.ACTION_MOVE -> {
                            val dt = (e.eventTime - lastTime).coerceAtLeast(1L)
                            velocityY = ((e.rawY - lastY) / dt) * 1000f
                            lastY = e.rawY
                            lastTime = e.eventTime
                            onPullDownToClose((e.rawY - startY).coerceAtLeast(0f))
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val dy = (e.rawY - startY).coerceAtLeast(0f)
                            pullingDown = false
                            onPullRelease(dy, velocityY)
                        }
                    }
                }
            })
        }

        fun bind(category: LauncherCategory, apps: List<AppInfo>) {
            if (layoutManager.spanCount != columns) {
                layoutManager.spanCount = columns
            }
            binding.categoryHeaderTitle.text = category.name
            binding.categoryHeaderTitle.setTextColor(labelColor)
            binding.categoryHeaderCount.text = "${apps.size} apps"
            binding.categoryHeaderCount.setTextColor(mutedColor)

            gridAdapter.setAppearance(
                color = labelColor,
                shape = iconShape,
                labelsVisible = showLabels,
                textShadow = false,
                size = iconSize
            )
            gridAdapter.setBadgePackages(badgePackages)
            gridAdapter.submitList(apps)
            binding.pageEmptyText.setTextColor(mutedColor)
            binding.pageEmptyText.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        }
    }
}
