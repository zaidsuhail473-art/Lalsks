package com.lumen.launcher.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.lumen.launcher.R
import com.lumen.launcher.databinding.ItemIconPickerBinding
import com.lumen.launcher.util.CategoryIconOption

class IconPickerAdapter(
    private val options: List<CategoryIconOption>,
    private var selectedKey: String,
    private val onSelect: (CategoryIconOption) -> Unit
) : RecyclerView.Adapter<IconPickerAdapter.IconViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): IconViewHolder {
        val binding = ItemIconPickerBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return IconViewHolder(binding)
    }

    override fun onBindViewHolder(holder: IconViewHolder, position: Int) {
        holder.bind(options[position])
    }

    override fun getItemCount(): Int = options.size

    inner class IconViewHolder(
        private val binding: ItemIconPickerBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(option: CategoryIconOption) {
            val context = binding.root.context
            val isSelected = option.key == selectedKey
            binding.pickerIcon.setImageResource(option.drawableRes)
            binding.pickerIcon.contentDescription = option.label

            val bgColor = if (isSelected) {
                ContextCompat.getColor(context, R.color.accent_blue)
            } else {
                ContextCompat.getColor(context, R.color.surface_card_subtle)
            }
            val iconColor = if (isSelected) {
                ContextCompat.getColor(context, R.color.white)
            } else {
                ContextCompat.getColor(context, R.color.text_primary_dark)
            }
            binding.pickerButton.backgroundTintList = ColorStateList.valueOf(bgColor)
            binding.pickerIcon.imageTintList = ColorStateList.valueOf(iconColor)

            binding.pickerButton.setOnClickListener {
                val oldIdx = options.indexOfFirst { it.key == selectedKey }
                selectedKey = option.key
                if (oldIdx >= 0) notifyItemChanged(oldIdx)
                notifyItemChanged(bindingAdapterPosition)
                onSelect(option)
            }
        }
    }
}
