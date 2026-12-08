package org.aykq.quicksearch.ui.viewholder

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import org.aykq.quicksearch.databinding.ItemComputeBinding
import org.aykq.quicksearch.ui.SearchItem

class ComputeViewHolder(
    private val binding: ItemComputeBinding,
    private val onCopy: (String) -> Unit,
) : RecyclerView.ViewHolder(binding.root) {
    fun bind(item: SearchItem.Compute) {
        binding.computeIcon.setImageResource(item.iconRes)
        binding.computeResult.text = item.displayText
        binding.computeSource.text = item.sourceText
        binding.computeSource.visibility = if (item.sourceText != null) View.VISIBLE else View.GONE
        binding.enterBadge.visibility = if (item.copyText != null) View.VISIBLE else View.GONE
        binding.root.setOnClickListener {
            item.copyText?.let(onCopy)
        }
    }
}
