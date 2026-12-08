package org.aykq.quicksearch.ui.viewholder

import android.content.pm.PackageManager
import android.widget.ImageView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.aykq.quicksearch.data.icons.IconCache

internal fun ImageView.bindAppIcon(
    packageName: String,
    iconCache: IconCache,
    packageManager: PackageManager,
    scope: CoroutineScope,
) {
    // Grid slots are reused: the tag stops a late load from painting another app's icon.
    tag = packageName
    val cached = iconCache.getCached(packageName)
    if (cached != null) {
        setImageBitmap(cached)
        return
    }
    setImageDrawable(null)
    scope.launch {
        val bitmap = withContext(Dispatchers.IO) { iconCache.get(packageName, packageManager) }
        if (tag == packageName) setImageBitmap(bitmap)
    }
}
