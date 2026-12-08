package org.aykq.quicksearch.ui.viewholder

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.icons.IconCache
import org.aykq.quicksearch.databinding.ItemAppStripBinding
import org.aykq.quicksearch.databinding.ItemAppStripSlotBinding
import org.aykq.quicksearch.ui.SearchItem

class AppStripViewHolder(
    private val binding: ItemAppStripBinding,
    private val iconCache: IconCache,
    private val packageManager: PackageManager,
    private val scope: CoroutineScope,
    private val onAppClick: (AppEntry) -> Unit,
    private val onAppLongClick: (View, AppEntry) -> Unit,
    private val onAppDragOut: (AppEntry) -> Unit,
) : RecyclerView.ViewHolder(binding.root) {

    private val inflater = LayoutInflater.from(binding.root.context)

    private val slots = mutableListOf<ItemAppStripSlotBinding>()

    // Rebinds on every keystroke: reuse slots, inflating fresh ones costs ~2.3 ms each.
    fun bind(item: SearchItem.AppStrip) {
        val row = binding.stripRow
        binding.root.scrollTo(0, 0)
        while (slots.size > item.entries.size) {
            row.removeView(slots.removeAt(slots.lastIndex).root)
        }
        while (slots.size < item.entries.size) {
            val slot = ItemAppStripSlotBinding.inflate(inflater, row, false)
            row.addView(slot.root)
            slots += slot
        }
        item.entries.forEachIndexed { index, entry ->
            val slot = slots[index]
            slot.label.setHighlightedText(entry.label, item.query)
            slot.icon.bindAppIcon(entry.packageName, iconCache, packageManager, scope)
            val enterIcon = if (index == item.enterTargetIndex) R.drawable.ic_enter_arrow else 0
            slot.label.setCompoundDrawablesRelativeWithIntrinsicBounds(enterIcon, 0, 0, 0)
            slot.root.setOnClickListener { onAppClick(entry) }
            slot.root.setLongPressDrag({ onAppLongClick(it, entry) }, { onAppDragOut(entry) })
        }
    }
}
