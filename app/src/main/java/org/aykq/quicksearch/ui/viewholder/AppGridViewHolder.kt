package org.aykq.quicksearch.ui.viewholder

import android.content.pm.PackageManager
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.GridLayout
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.icons.IconCache
import org.aykq.quicksearch.databinding.ItemAppGridBinding
import org.aykq.quicksearch.databinding.ItemAppStripSlotBinding
import org.aykq.quicksearch.ui.SearchItem

class AppGridViewHolder(
    private val binding: ItemAppGridBinding,
    private val iconCache: IconCache,
    private val packageManager: PackageManager,
    private val scope: CoroutineScope,
    private val onAppClick: (AppEntry) -> Unit,
    private val onAppLongClick: (View, AppEntry) -> Unit,
    private val onAppDragOut: (AppEntry) -> Unit,
) : RecyclerView.ViewHolder(binding.root) {

    private val inflater = LayoutInflater.from(binding.root.context)
    private val slotHeight = binding.root.resources.getDimensionPixelSize(R.dimen.app_grid_slot_height)
    private val slotTopPadding = binding.root.resources.getDimensionPixelSize(R.dimen.app_grid_slot_top_padding)

    private val slots = mutableListOf<ItemAppStripSlotBinding>()

    // Reuse slots, never recreate them: recreating fades the whole grid out and back in on show more/less.
    fun bind(item: SearchItem.AppGrid) {
        val grid = binding.grid
        while (slots.size > item.entries.size) {
            grid.removeView(slots.removeAt(slots.lastIndex).root)
        }
        while (slots.size < item.entries.size) {
            val slot = ItemAppStripSlotBinding.inflate(inflater, grid, false)
            slot.root.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
            slot.root.setPadding(slot.root.paddingLeft, slotTopPadding, slot.root.paddingRight, slot.root.paddingBottom)
            slot.root.minimumHeight = slotHeight
            slot.root.layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            grid.addView(slot.root)
            slots += slot
        }
        item.entries.forEachIndexed { index, entry ->
            val slot = slots[index]
            slot.label.text = entry.label
            slot.icon.bindAppIcon(entry.packageName, iconCache, packageManager, scope)
            slot.root.setOnClickListener { onAppClick(entry) }
            slot.root.setLongPressDrag({ onAppLongClick(it, entry) }, { onAppDragOut(entry) })
        }
    }
}
