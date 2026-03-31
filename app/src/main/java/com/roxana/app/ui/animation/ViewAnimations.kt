package com.roxana.app.ui.animation

import android.view.View
import android.view.animation.DecelerateInterpolator

fun View.playScreenEnterAnimation(startDelay: Long = 0L) {
    val motion = AnimationPreferences.motionSpec(context)
    alpha = 0f
    translationY = motion.screenEnterOffsetY

    animate()
        .alpha(1f)
        .translationY(0f)
        .setStartDelay(startDelay)
        .setDuration(motion.screenEnterDuration)
        .setInterpolator(DecelerateInterpolator())
        .start()
}