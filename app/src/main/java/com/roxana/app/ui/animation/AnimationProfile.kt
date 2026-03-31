package com.roxana.app.ui.animation

import android.content.Context
import com.roxana.app.R

enum class AnimationProfile(val key: String) {
    SOFT("soft"),
    ULTRA("ultra"),
    CINEMATIC("cinematic");

    companion object {
        fun fromKey(key: String?): AnimationProfile {
            return entries.firstOrNull { it.key == key } ?: ULTRA
        }
    }
}

data class MotionSpec(
    val screenEnterDuration: Long,
    val screenEnterOffsetY: Float,
    val cardEnterDuration: Long,
    val cardStagger: Long,
    val heartRateValueDuration: Long,
    val heartPulseDuration: Long,
    val heartColorDuration: Long,
    val textSwapDuration: Long
)

object AnimationPreferences {
    private const val PREFS_NAME = "settings"
    private const val KEY_ANIMATION_PROFILE = "animation_profile"

    fun getProfile(context: Context): AnimationProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AnimationProfile.fromKey(prefs.getString(KEY_ANIMATION_PROFILE, AnimationProfile.ULTRA.key))
    }

    fun setProfile(context: Context, profile: AnimationProfile) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ANIMATION_PROFILE, profile.key).apply()
    }

    fun openTransition(context: Context): Pair<Int, Int> {
        return when (getProfile(context)) {
            AnimationProfile.SOFT -> R.anim.slide_in_right_soft to R.anim.slide_out_left_soft
            AnimationProfile.ULTRA -> R.anim.slide_in_right to R.anim.slide_out_left
            AnimationProfile.CINEMATIC -> R.anim.slide_in_right_cinematic to R.anim.slide_out_left_cinematic
        }
    }

    fun closeTransition(context: Context): Pair<Int, Int> {
        return when (getProfile(context)) {
            AnimationProfile.SOFT -> R.anim.slide_in_left_soft to R.anim.slide_out_right_soft
            AnimationProfile.ULTRA -> R.anim.slide_in_left to R.anim.slide_out_right
            AnimationProfile.CINEMATIC -> R.anim.slide_in_left_cinematic to R.anim.slide_out_right_cinematic
        }
    }

    fun fragmentTransition(context: Context, isForward: Boolean): IntArray {
        val (forwardEnter, forwardExit) = openTransition(context)
        val (backEnter, backExit) = closeTransition(context)
        return if (isForward) {
            intArrayOf(forwardEnter, forwardExit, backEnter, backExit)
        } else {
            intArrayOf(backEnter, backExit, forwardEnter, forwardExit)
        }
    }

    fun motionSpec(context: Context): MotionSpec {
        return when (getProfile(context)) {
            AnimationProfile.SOFT -> MotionSpec(
                screenEnterDuration = 280L,
                screenEnterOffsetY = 16f,
                cardEnterDuration = 320L,
                cardStagger = 80L,
                heartRateValueDuration = 620L,
                heartPulseDuration = 280L,
                heartColorDuration = 360L,
                textSwapDuration = 170L
            )

            AnimationProfile.ULTRA -> MotionSpec(
                screenEnterDuration = 220L,
                screenEnterOffsetY = 12f,
                cardEnterDuration = 260L,
                cardStagger = 55L,
                heartRateValueDuration = 440L,
                heartPulseDuration = 220L,
                heartColorDuration = 260L,
                textSwapDuration = 140L
            )

            AnimationProfile.CINEMATIC -> MotionSpec(
                screenEnterDuration = 360L,
                screenEnterOffsetY = 24f,
                cardEnterDuration = 400L,
                cardStagger = 100L,
                heartRateValueDuration = 760L,
                heartPulseDuration = 320L,
                heartColorDuration = 460L,
                textSwapDuration = 190L
            )
        }
    }
}