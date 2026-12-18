package com.lumen.launcher.ui

import android.graphics.Outline
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.R
import com.lumen.launcher.databinding.ItemAppGridBinding
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.IconShape
import com.lumen.launcher.model.IconSize

class AppGridAdapter(
    private val onAppClick: (AppInfo) -> Unit,
    private val onAppLongClick: (AppInfo) -> Unit
) : ListAdapter<AppInfo, AppGridAdapter.AppViewHolder>(DiffCallback) {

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
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun setAppearance(
        @ColorInt color: Int,
        shape: IconShape,
        labelsVisible: Boolean,
        textShadow: Boolean = false,
        size: IconSize = iconSize
    ) {
        var changed = false
        if (labelColor != color) {
            labelColor = color
            changed = true
        }
        if (iconShape != shape) {
            iconShape = shape
            changed = true
        }
        if (iconSize != size) {
            iconSize = size
            changed = true
        }
        if (showLabels != labelsVisible) {
            showLabels = labelsVisible
            changed = true
        }
        if (useTextShadow != textShadow) {
            useTextShadow = textShadow
            changed = true
        }
        if (changed) {
            notifyItemRangeChanged(0, itemCount)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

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

            when (iconShape) {
                IconShape.ORIGINAL -> {
                    binding.appIcon.clipToOutline = false
                    binding.appIcon.outlineProvider = ViewOutlineProvider.BACKGROUND
                }
                IconShape.CIRCLE -> {
                    binding.appIcon.outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setOval(0, 0, view.width, view.height)
                        }
                    }
                    binding.appIcon.clipToOutline = true
                }
                IconShape.SQUIRCLE -> {
                    val radius = 14f * density
                    binding.appIcon.outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, radius)
                        }
                    }
                    binding.appIcon.clipToOutline = true
                }
            }

            binding.root.setOnClickListener { onAppClick(app) }
            binding.root.setOnLongClickListener {
                onAppLongClick(app)
                true
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<AppInfo>() {
        override fun areItemsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean =
            oldItem.packageName == newItem.packageName && oldItem.activityName == newItem.activityName

        override fun areContentsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean =
            oldItem.label == newItem.label &&
                oldItem.packageName == newItem.packageName &&
                oldItem.icon == newItem.icon
    }
}
