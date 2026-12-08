package org.aykq.quicksearch.ui

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import org.aykq.quicksearch.data.apps.AppEntry
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.contacts.ContactPhotoCache
import org.aykq.quicksearch.data.icons.IconCache
import org.aykq.quicksearch.databinding.ItemAppGridBinding
import org.aykq.quicksearch.databinding.ItemAppStripBinding
import org.aykq.quicksearch.databinding.ItemComputeBinding
import org.aykq.quicksearch.databinding.ItemContactBinding
import org.aykq.quicksearch.databinding.ItemEmptyStateBinding
import org.aykq.quicksearch.databinding.ItemHeaderBinding
import org.aykq.quicksearch.databinding.ItemSeparatorBinding
import org.aykq.quicksearch.ui.viewholder.AppGridViewHolder
import org.aykq.quicksearch.ui.viewholder.AppStripViewHolder
import org.aykq.quicksearch.ui.viewholder.ComputeViewHolder
import org.aykq.quicksearch.ui.viewholder.ContactViewHolder
import org.aykq.quicksearch.ui.viewholder.EmptyStateViewHolder
import org.aykq.quicksearch.ui.viewholder.HeaderViewHolder
import org.aykq.quicksearch.ui.viewholder.SeparatorViewHolder

class ContactCallbacks(
    val isWhatsAppInstalled: () -> Boolean,
    val onCardClick: (ContactEntry) -> Unit,
    val onWhatsAppClick: (ContactEntry) -> Unit,
    val onSmsClick: (ContactEntry) -> Unit,
    val onCallClick: (ContactEntry) -> Unit,
    val onLongClick: (View, ContactEntry) -> Unit,
)

class SearchAdapter(
    private val iconCache: IconCache,
    private val contactPhotoCache: ContactPhotoCache,
    private val packageManager: PackageManager,
    private val onAppClick: (AppEntry) -> Unit,
    private val onAppLongClick: (View, AppEntry) -> Unit,
    private val onAppDragOut: (AppEntry) -> Unit,
    private val contactCallbacks: ContactCallbacks,
    private val onComputeCopy: (String) -> Unit,
    private val onShowMoreClick: (Section) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<SearchItem> = emptyList()

    // Single-open rule: the key survives recycling, the holder reference may not.
    private var expandedContactKey: String? = null
    private var expandedHolder: ContactViewHolder? = null

    private val imageScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        imageScope.coroutineContext.cancelChildren()
    }

    fun submitItems(newItems: List<SearchItem>) {
        items = newItems
        expandedContactKey = null
        expandedHolder = null
        notifyDataSetChanged()
    }

    init {
        setHasStableIds(true)
    }

    // Distinct high-bit prefix per type; reusing one would make rows of different types collide.
    override fun getItemId(position: Int): Long = when (val item = items[position]) {
        is SearchItem.Header -> (1L shl 40) or item.titleRes.toLong()
        is SearchItem.Contact -> (2L shl 40) or (item.entry.lookupKey.hashCode().toLong() and 0xffffffffL)
        is SearchItem.AppStrip -> 3L shl 40
        is SearchItem.AppGrid -> 4L shl 40
        is SearchItem.Compute -> 6L shl 40
        is SearchItem.Separator -> (5L shl 40) or item.id.toLong()
        SearchItem.EmptyState -> 7L shl 40
    }

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is SearchItem.Header -> VIEW_TYPE_HEADER
        is SearchItem.Contact -> VIEW_TYPE_CONTACT
        is SearchItem.AppStrip -> VIEW_TYPE_APP_STRIP
        is SearchItem.AppGrid -> VIEW_TYPE_APP_GRID
        is SearchItem.Compute -> VIEW_TYPE_COMPUTE
        is SearchItem.Separator -> VIEW_TYPE_SEPARATOR
        SearchItem.EmptyState -> VIEW_TYPE_EMPTY_STATE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(ItemHeaderBinding.inflate(inflater, parent, false), onShowMoreClick)
            VIEW_TYPE_CONTACT -> ContactViewHolder(
                ItemContactBinding.inflate(inflater, parent, false),
                contactPhotoCache,
                imageScope,
                contactCallbacks.isWhatsAppInstalled,
                contactCallbacks.onCardClick,
                contactCallbacks.onWhatsAppClick,
                contactCallbacks.onSmsClick,
                contactCallbacks.onCallClick,
                contactCallbacks.onLongClick,
                ::toggleContactActions,
            )
            VIEW_TYPE_APP_STRIP -> AppStripViewHolder(
                ItemAppStripBinding.inflate(inflater, parent, false), iconCache, packageManager, imageScope, onAppClick, onAppLongClick, onAppDragOut,
            )
            VIEW_TYPE_APP_GRID -> AppGridViewHolder(
                ItemAppGridBinding.inflate(inflater, parent, false), iconCache, packageManager, imageScope, onAppClick, onAppLongClick, onAppDragOut,
            )
            VIEW_TYPE_COMPUTE -> ComputeViewHolder(ItemComputeBinding.inflate(inflater, parent, false), onComputeCopy)
            VIEW_TYPE_SEPARATOR -> SeparatorViewHolder(ItemSeparatorBinding.inflate(inflater, parent, false))
            VIEW_TYPE_EMPTY_STATE -> EmptyStateViewHolder(ItemEmptyStateBinding.inflate(inflater, parent, false))
            else -> error("Unknown view type: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is SearchItem.Header -> (holder as HeaderViewHolder).bind(item)
            is SearchItem.Contact -> {
                val contactHolder = holder as ContactViewHolder
                val expanded = item.entry.lookupKey == expandedContactKey
                contactHolder.bind(item, expanded)
                if (expanded) expandedHolder = contactHolder
            }
            is SearchItem.AppStrip -> (holder as AppStripViewHolder).bind(item)
            is SearchItem.AppGrid -> (holder as AppGridViewHolder).bind(item)
            is SearchItem.Compute -> (holder as ComputeViewHolder).bind(item)
            is SearchItem.Separator -> Unit
            SearchItem.EmptyState -> Unit
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder === expandedHolder) expandedHolder = null
    }

    private fun toggleContactActions(holder: ContactViewHolder) {
        val key = holder.boundKey ?: return
        if (key == expandedContactKey) {
            holder.setExpanded(false, animate = true)
            expandedContactKey = null
            expandedHolder = null
            return
        }
        expandedHolder?.takeIf { it.boundKey == expandedContactKey }?.setExpanded(false, animate = true)
        holder.setExpanded(true, animate = true)
        expandedContactKey = key
        expandedHolder = holder
    }

    private companion object {
        const val VIEW_TYPE_HEADER = 0
        const val VIEW_TYPE_CONTACT = 1
        const val VIEW_TYPE_APP_GRID = 2
        const val VIEW_TYPE_APP_STRIP = 3
        const val VIEW_TYPE_COMPUTE = 5
        const val VIEW_TYPE_SEPARATOR = 6
        const val VIEW_TYPE_EMPTY_STATE = 8
    }
}
