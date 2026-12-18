package com.lumen.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import com.lumen.launcher.R
import com.lumen.launcher.model.AppInfo
import com.lumen.launcher.model.FlowerShape
import com.lumen.launcher.model.IconShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class FlowerWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var slots: List<AppInfo?> = List(7) { null }
    private var shape: FlowerShape = FlowerShape.FLOWER
    private var iconShape: IconShape = IconShape.SQUIRCLE
    private var showLabels: Boolean = false
    private var transparentCard: Boolean = false
    private var isLightSolid: Boolean = false
    @ColorInt
    private var textColor: Int = Color.WHITE
    @ColorInt
    private var mutedColor: Int = 0xFFE2E8F0.toInt()

    var onSlotClick: ((Int, AppInfo?) -> Unit)? = null
    var onSlotLongClick: ((Int, AppInfo?) -> Unit)? = null
    var onContainerLongClick: (() -> Unit)? = null

    private val slotViews = mutableListOf<View>()

    init {
        isClickable = true
        isLongClickable = true
        setOnLongClickListener {
            onContainerLongClick?.invoke()
            true
        }
    }

    fun bind(
        slotApps: List<AppInfo?>,
        flowerShape: FlowerShape,
        appIconShape: IconShape,
        labelsVisible: Boolean,
        transparent: Boolean,
        lightSolid: Boolean,
        @ColorInt primaryColor: Int,
        @ColorInt subColor: Int
    ) {
        slots = List(7) { idx -> slotApps.getOrNull(idx) }
        shape = flowerShape
        iconShape = appIconShape
        showLabels = labelsVisible
        transparentCard = transparent
        isLightSolid = lightSolid
        textColor = primaryColor
        mutedColor = subColor

        val density = resources.displayMetrics.density
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 26f * density
            if (transparentCard) {
                setColor(Color.TRANSPARENT)
                setStroke((1 * density).toInt().coerceAtLeast(1), if (isLightSolid) 0x300F172A else 0x30FFFFFF)
            } else {
                setColor(if (isLightSolid) 0x160F172A else 0x300F172A)
                setStroke((1 * density).toInt().coerceAtLeast(1), if (isLightSolid) 0x220F172A else 0x2CFFFFFF)
            }
        }

        rebuildSlotViews()
    }

    private fun rebuildSlotViews() {
        removeAllViews()
        slotViews.clear()
        val density = resources.displayMetrics.density
        val iconPx = (44 * density).roundToInt()
        val itemW = (58 * density).roundToInt()
        val itemH = if (showLabels) (64 * density).roundToInt() else (48 * density).roundToInt()

        for (idx in 0 until 7) {
            val app = slots[idx]
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LayoutParams(itemW, itemH)
                isClickable = true
                isLongClickable = true
                setOnClickListener { onSlotClick?.invoke(idx, app) }
                setOnLongClickListener {
                    onSlotLongClick?.invoke(idx, app)
                    true
                }
            }

            if (app != null) {
                val iconView = ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    if (app.icon != null) {
                        setImageDrawable(app.icon)
                    } else {
                        setImageResource(R.drawable.ic_cat_tools)
                    }
                    applyIconShape(this, density)
                }
                container.addView(iconView)

                if (showLabels) {
                    val labelView = TextView(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = (2 * density).roundToInt() }
                        text = app.label
                        textSize = 10f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        gravity = Gravity.CENTER
                        setTextColor(textColor)
                    }
                    container.addView(labelView)
                }
            } else {
                val emptyCircle = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isLightSolid) 0x120F172A else 0x1EFFFFFF)
                        setStroke(
                            (1.2f * density).roundToInt().coerceAtLeast(1),
                            if (isLightSolid) 0x350F172A else 0x45FFFFFF
                        )
                    }
                }
                val plusIcon = ImageView(context).apply {
                    val pSize = (18 * density).roundToInt()
                    layoutParams = LayoutParams(pSize, pSize, Gravity.CENTER)
                    setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_add))
                    imageTintList = ColorStateList.valueOf(mutedColor)
                }
                emptyCircle.addView(plusIcon)
                container.addView(emptyCircle)
            }

            addView(container)
            slotViews.add(container)
        }
        requestLayout()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = (right - left).toFloat()
        val h = (bottom - top).toFloat()
        if (w <= 0f || h <= 0f || slotViews.size != 7) return

        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = minOf(w * 0.29f, h * 0.32f)

        val positions: List<Pair<Float, Float>> = when (shape) {
            FlowerShape.FLOWER -> {
                val pts = mutableListOf(cx to cy)
                for (i in 0 until 6) {
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    pts.add(
                        (cx + radius * cos(angle).toFloat()) to
                            (cy + radius * sin(angle).toFloat())
                    )
                }
                pts
            }
            FlowerShape.HEXAGON -> {
                listOf(
                    cx to cy,
                    cx to (cy - radius * 0.98f),
                    (cx + radius * 1.05f) to (cy - radius * 0.48f),
                    (cx + radius * 1.05f) to (cy + radius * 0.48f),
                    cx to (cy + radius * 0.98f),
                    (cx - radius * 1.05f) to (cy + radius * 0.48f),
                    (cx - radius * 1.05f) to (cy - radius * 0.48f)
                )
            }
            FlowerShape.RING -> {
                val rx = minOf(w * 0.36f, radius * 1.38f)
                val ry = radius * 0.92f
                (0 until 7).map { i ->
                    val angle = (-90.0 + i * (360.0 / 7.0)) * PI / 180.0
                    (cx + rx * cos(angle).toFloat()) to (cy + ry * sin(angle).toFloat())
                }
            }
        }

        slotViews.forEachIndexed { idx, child ->
            val cw = child.measuredWidth
            val ch = child.measuredHeight
            val (px, py) = positions[idx]
            val l = (px - cw * 0.5f).roundToInt()
            val t = (py - ch * 0.5f).roundToInt()
            child.layout(l, t, l + cw, t + ch)
        }
    }

    private fun applyIconShape(view: View, density: Float) {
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
                val r = 13f * density
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, r)
                    }
                }
                view.clipToOutline = true
            }
        }
    }
}
