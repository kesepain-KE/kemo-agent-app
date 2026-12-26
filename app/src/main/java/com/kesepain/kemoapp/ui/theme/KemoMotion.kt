package com.kesepain.kemoapp.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

internal object KemoMotion {
    const val Press = 120
    const val Icon = 180
    const val Card = 300
    const val Panel = 450

    // Compose applies the system duration scale. Never multiply it a second time.
    fun duration(ms: Int, enabled: Boolean) = if (enabled) ms else 0

    fun press(pressed: Boolean) = if (pressed || !ValueAnimator.areAnimatorsEnabled()) {
        ease<Float>(Press)
    } else {
        spring<Float>(dampingRatio = .68f, stiffness = 1200f)
    }

    fun <T> ease(ms: Int = Icon) = tween<T>(
        durationMillis = duration(ms, ValueAnimator.areAnimatorsEnabled()),
        easing = FastOutSlowInEasing,
    )
}
