package com.tumbil.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing

/** Motion curves shared by the app. */
object TumbilEasing {
    /** Enter curve: quick to leave, soft to land. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Exit curve. */
    val Standard: Easing = FastOutSlowInEasing
}
