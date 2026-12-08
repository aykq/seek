package org.aykq.quicksearch.ui.viewholder

import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import org.aykq.quicksearch.R
import org.aykq.quicksearch.databinding.ItemHeaderBinding
import org.aykq.quicksearch.ui.SearchItem
import org.aykq.quicksearch.ui.Section

class HeaderViewHolder(
    private val binding: ItemHeaderBinding,
    private val onShowMoreClick: (Section) -> Unit,
) : RecyclerView.ViewHolder(binding.root) {
    fun bind(item: SearchItem.Header) {
        binding.sectionTitle.setText(item.titleRes)
        val section = item.showMore
        binding.showMore.isVisible = section != null
        if (section != null) {
            binding.showMore.setText(if (item.expanded) R.string.show_less else R.string.show_more)
            binding.showMore.setOnClickListener { onShowMoreClick(section) }
        } else {
            binding.showMore.setOnClickListener(null)
        }
    }
}
