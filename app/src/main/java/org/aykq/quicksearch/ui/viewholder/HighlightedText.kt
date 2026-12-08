package org.aykq.quicksearch.ui.viewholder

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.aykq.quicksearch.R
import org.aykq.quicksearch.search.MatchHighlight

internal fun TextView.setHighlightedText(label: String, query: String) {
    val range = MatchHighlight.range(query, label)
    if (range == null) {
        setTextColor(ContextCompat.getColor(context, R.color.text_primary))
        text = label
        return
    }
    setTextColor(ContextCompat.getColor(context, R.color.text_match_rest))
    text = SpannableString(label).apply {
        setSpan(
            ForegroundColorSpan(ContextCompat.getColor(context, R.color.text_primary)),
            range.first,
            range.last + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }
}
