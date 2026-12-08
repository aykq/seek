package org.aykq.quicksearch.ui.viewholder

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aykq.quicksearch.R
import org.aykq.quicksearch.data.contacts.ContactEntry
import org.aykq.quicksearch.data.contacts.ContactPhotoCache
import org.aykq.quicksearch.databinding.ItemContactBinding
import org.aykq.quicksearch.ui.EaseOutCubic
import org.aykq.quicksearch.ui.SearchItem

class ContactViewHolder(
    private val binding: ItemContactBinding,
    private val photoCache: ContactPhotoCache,
    private val scope: CoroutineScope,
    private val isWhatsAppInstalled: () -> Boolean,
    private val onCardClick: (ContactEntry) -> Unit,
    private val onWhatsAppClick: (ContactEntry) -> Unit,
    private val onSmsClick: (ContactEntry) -> Unit,
    private val onCallClick: (ContactEntry) -> Unit,
    private val onLongClick: (View, ContactEntry) -> Unit,
    private val onToggleActions: (ContactViewHolder) -> Unit,
) : RecyclerView.ViewHolder(binding.root) {

    var boundKey: String? = null
        private set

    private var extraCount = 0
    private var animator: ValueAnimator? = null

    init {
        // ConstraintLayout truncates android:minHeight (60dp = 168.75px -> 168); rounding keeps the intended row height.
        binding.root.minHeight = binding.root.resources.getDimensionPixelSize(R.dimen.contact_row_height)
        binding.avatarPhoto.clipToOutline = true
    }

    fun bind(item: SearchItem.Contact, expanded: Boolean) {
        val entry = item.entry
        boundKey = entry.lookupKey
        binding.avatar.text = entry.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        binding.contactName.setHighlightedText(entry.name, item.query)
        binding.contactNumber.text = entry.phoneNumberE164
        binding.starBadge.isVisible = entry.starred

        bindPhoto(entry)

        binding.root.setOnClickListener { onCardClick(entry) }
        binding.root.setOnLongClickListener { onLongClick(it, entry); true }
        binding.actionCall.setOnClickListener { onCallClick(entry) }
        binding.actionSms.setOnClickListener { onSmsClick(entry) }
        binding.actionWhatsapp.setOnClickListener { onWhatsAppClick(entry) }

        val showWhatsApp = entry.isMobile && isWhatsAppInstalled()
        binding.actionWhatsapp.isVisible = showWhatsApp
        extraCount = if (showWhatsApp) 2 else 1
        binding.actionChevron.setOnClickListener { onToggleActions(this) }

        setExpanded(expanded, animate = false)
    }

    fun setExpanded(expanded: Boolean, animate: Boolean) {
        animator?.cancel()
        val extra = binding.actionsExtra
        val chevron = binding.actionChevron
        val res = binding.root.resources
        val targetWidth = if (expanded) {
            extraCount * res.getDimensionPixelSize(R.dimen.contact_action_size) +
                res.getDimensionPixelSize(R.dimen.contact_actions_gap)
        } else {
            0
        }
        val targetAlpha = if (expanded) 1f else 0f
        chevron.setImageResource(if (expanded) R.drawable.ic_chevron_right else R.drawable.ic_chevron_left)

        if (!animate) {
            extra.updateLayoutParams { width = targetWidth }
            extra.alpha = targetAlpha
            extra.isVisible = expanded
            return
        }

        val startWidth = extra.layoutParams.width
        val startAlpha = extra.alpha
        if (expanded) extra.isVisible = true
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = EXPAND_DURATION_MS
            interpolator = EaseOutCubic
            addUpdateListener {
                val f = it.animatedValue as Float
                extra.updateLayoutParams { width = (startWidth + (targetWidth - startWidth) * f).toInt() }
                extra.alpha = startAlpha + (targetAlpha - startAlpha) * f
            }
            if (!expanded) {
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }
                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled) extra.isVisible = false
                    }
                })
            }
            start()
        }
    }

    private fun bindPhoto(entry: ContactEntry) {
        // Rows are recycled: the tag stops a late photo load from painting another contact.
        val tag = entry.lookupKey
        binding.avatarPhoto.tag = tag
        binding.avatarPhoto.setImageDrawable(null)
        binding.avatarPhoto.isVisible = false
        if (entry.photoUri == null) return

        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { photoCache.get(entry.lookupKey, entry.id) }
            if (bitmap != null && binding.avatarPhoto.tag == tag) {
                binding.avatarPhoto.setImageBitmap(bitmap)
                binding.avatarPhoto.isVisible = true
            }
        }
    }

    private companion object {
        const val EXPAND_DURATION_MS = 300L
    }
}
