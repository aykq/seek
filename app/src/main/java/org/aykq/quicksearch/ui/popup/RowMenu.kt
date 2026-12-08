package org.aykq.quicksearch.ui.popup

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import org.aykq.quicksearch.R
import org.aykq.quicksearch.databinding.ItemRowMenuBinding
import org.aykq.quicksearch.databinding.PopupRowMenuBinding

object RowMenu {

    class Item(
        val label: CharSequence,
        val bitmapIcon: Bitmap? = null,
        val iconRes: Int = 0,
        val danger: Boolean = false,
        val dividerBefore: Boolean = false,
        val action: () -> Unit,
    )

    private var current: PopupWindow? = null

    fun show(anchor: View, title: CharSequence, onInfo: (() -> Unit)?, items: List<Item>) {
        dismiss()
        val context = anchor.context
        val res = context.resources
        val binding = PopupRowMenuBinding.inflate(LayoutInflater.from(context))
        val popup = PopupWindow(binding.root, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)

        binding.title.text = title
        binding.infoButton.isVisible = onInfo != null
        binding.infoButton.setOnClickListener {
            popup.dismiss()
            onInfo?.invoke()
        }

        val inflater = LayoutInflater.from(context)
        items.forEach { item ->
            if (item.dividerBefore) {
                binding.items.addView(
                    View(context).apply { setBackgroundColor(ContextCompat.getColor(context, R.color.menu_divider)) },
                    ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, res.getDimensionPixelSize(R.dimen.row_menu_divider)).apply {
                        topMargin = res.getDimensionPixelSize(R.dimen.row_menu_divider_margin)
                        bottomMargin = topMargin
                    },
                )
            }
            val row = ItemRowMenuBinding.inflate(inflater, binding.items, false)
            row.label.text = item.label
            when {
                item.bitmapIcon != null -> row.icon.setImageBitmap(item.bitmapIcon)
                item.iconRes != 0 -> {
                    row.icon.setImageResource(item.iconRes)
                    row.icon.setColorFilter(ContextCompat.getColor(context, if (item.danger) R.color.menu_danger else R.color.menu_text))
                }
                else -> row.icon.isVisible = false
            }
            if (item.danger) row.label.setTextColor(ContextCompat.getColor(context, R.color.menu_danger))
            row.root.setOnClickListener {
                popup.dismiss()
                item.action()
            }
            binding.items.addView(row.root)
        }

        val window = anchor.rootView
        val margin = res.getDimensionPixelSize(R.dimen.row_menu_screen_margin)
        val overlap = res.getDimensionPixelSize(R.dimen.row_menu_anchor_overlap)
        val bottomInset = ViewCompat.getRootWindowInsets(window)
            ?.getInsets(WindowInsetsCompat.Type.systemBars())?.bottom ?: 0

        binding.root.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val width = binding.root.measuredWidth
        // Both arrows are measured; only one is shown.
        val height = binding.root.measuredHeight - binding.arrowTop.measuredHeight

        val location = IntArray(2).also(anchor::getLocationInWindow)
        val anchorCenterX = location[0] + anchor.width / 2
        val x = (anchorCenterX - width / 2).coerceIn(margin, maxOf(margin, window.width - margin - width))
        val belowY = location[1] + anchor.height - overlap
        val fitsBelow = belowY + height <= window.height - bottomInset - margin
        val y = if (fitsBelow) belowY else location[1] - height + overlap

        binding.arrowTop.isVisible = fitsBelow
        binding.arrowBottom.isVisible = !fitsBelow
        val arrow = if (fitsBelow) binding.arrowTop else binding.arrowBottom
        val arrowWidth = arrow.measuredWidth
        val corner = res.getDimensionPixelSize(R.dimen.row_menu_corner)
        arrow.translationX = (anchorCenterX - x - arrowWidth / 2f)
            .coerceIn(corner.toFloat(), maxOf(corner, width - corner - arrowWidth).toFloat())

        // Exact width: a match_parent divider would otherwise stretch the panel to the screen.
        popup.width = width
        popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.isOutsideTouchable = true
        popup.animationStyle = R.style.RowMenuAnimation
        popup.setOnDismissListener { if (current === popup) current = null }
        current = popup
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
    }

    // A popup left open across onStop reappears over the next, reset session.
    fun dismiss() {
        current?.dismiss()
        current = null
    }
}
