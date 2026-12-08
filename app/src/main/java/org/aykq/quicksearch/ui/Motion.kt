package org.aykq.quicksearch.ui

import android.animation.TimeInterpolator

internal val EaseOutCubic = TimeInterpolator { t -> 1f - (1f - t) * (1f - t) * (1f - t) }
