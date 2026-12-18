package com.lumen.launcher.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.databinding.ItemCategoryIconBinding
import com.lumen.launcher.model.LauncherCategory
import com.lumen.launcher.util.CategoryIcons

class CategoryBarAdapter(
    private val onCategoryClick: (LauncherCategory) -> Unit,
    private val onCategoryLongClick: ((LauncherCategory) -> Unit)? = null
) : RecyclerView.Adapter<CategoryBarAdapter.CategoryViewHolder>() {

    private var categories: List<LauncherCategory> = emptyList()
    private var selectedCategoryId: String = "social"

    @ColorInt
    private var activeTint: Int = 0xFFFFFFFF.toInt()
    @ColorInt
    private var inactiveTint: Int = 0x88FFFFFF.toInt()
    @ColorInt
    private var activeBgTint: Int = 0x26FFFFFF.toInt()

    private var lastRecyclerWidth: Int = 0

    fun submitCategories(list: List<LauncherCategory>, selectedId: String) {
        categories = list
        selectedCategoryId = selectedId
        notifyDataSetChanged()
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnLayoutChangeListener { v, left, _, right, _, oldLeft, _, oldRight, _ ->
            val newWidth = (right - left) - v.paddingStart - v.paddingEnd
            val oldWidth = (oldRight - oldLeft) - v.paddingStart - v.paddingEnd
            if (newWidth > 0 && newWidth != oldWidth && newWidth != lastRecyclerWidth) {
                lastRecyclerWidth = newWidth
                notifyDataSetChanged()
            }
        }
    }

    fun setSelectedCategory(categoryId: String) {
        if (selectedCategoryId == categoryId) return
        val oldIndex = categories.indexOfFirst { it.id == selectedCategoryId }
        val newIndex = categories.indexOfFirst { it.id == categoryId }
        selectedCategoryId = categoryId
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (newIndex >= 0) notifyItemChanged(newIndex)
    }

    fun setColors(@ColorInt active: Int, @ColorInt inactive: Int, @ColorInt activeBg: Int) {
        activeTint = active
        inactiveTint = inactive
        activeBgTint = activeBg
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryIconBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val totalCount = categories.size.coerceAtLeast(1)
        val parent = holder.itemView.parent as? ViewGroup
        val availWidth = if (parent != null && parent.measuredWidth > 0) {
            parent.measuredWidth - parent.paddingStart - parent.paddingEnd
        } else {
            lastRecyclerWidth
        }

        if (availWidth > 0) {
            val dynamicWidth = (availWidth / totalCount).coerceAtLeast(1)
            val lp = holder.itemView.layoutParams
            if (lp != null && lp.width != dynamicWidth) {
                lp.width = dynamicWidth
                holder.itemView.layoutParams = lp
            }
        }

        holder.bind(categories[position], totalCount)
    }

    override fun getItemCount(): Int = categories.size

    inner class CategoryViewHolder(
        private val binding: ItemCategoryIconBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(category: LauncherCategory, totalCount: Int) {
            val isSelected = category.id == selectedCategoryId
            binding.categoryIcon.setImageResource(CategoryIcons.drawableForKey(category.iconKey))
            binding.categoryIcon.imageTintList =
                ColorStateList.valueOf(if (isSelected) activeTint else inactiveTint)
            binding.categoryIcon.contentDescription = category.name
            binding.categoryButton.backgroundTintList =
                ColorStateList.valueOf(if (isSelected) activeBgTint else 0x00000000)

            val iconDp = when {
                totalCount >= 8 -> 18
                totalCount in 6..7 -> 20
                else -> 22
            }
            val density = binding.root.resources.displayMetrics.density
            val iconPx = (iconDp * density + 0.5f).toInt()
            val iconLp = binding.categoryIcon.layoutParams
            if (iconLp != null && (iconLp.width != iconPx || iconLp.height != iconPx)) {
                iconLp.width = iconPx
                iconLp.height = iconPx
                binding.categoryIcon.layoutParams = iconLp
            }

            binding.categoryButton.setOnClickListener {
                onCategoryClick(category)
            }
            binding.categoryButton.setOnLongClickListener {
                onCategoryLongClick?.invoke(category)
                onCategoryLongClick != null
            }
        }
    }
}
