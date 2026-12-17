package com.example.audio

import android.content.Context

/**
 * SoundEffects delegates to SoundManager (powered by Android's SoundPool)
 */
object SoundEffects {

    fun init(context: Context) {
        SoundManager.init(context)
    }

    fun setMuted(muted: Boolean) {
        SoundManager.setMuted(muted)
    }

    fun isMuted(): Boolean = SoundManager.isMuted()

    fun playUnitPlacement() = SoundManager.playUnitPlacement()

    fun playMove() = SoundManager.playMove()

    fun playCapture() = SoundManager.playCapture()

    fun playTurnTransition() = SoundManager.playTurnTransition()

    fun playDraft() = SoundManager.playDraft()

    fun playSpecialAbility() = SoundManager.playSpecialAbility()

    fun playCheck() = SoundManager.playCheck()

    fun playVictory() = SoundManager.playVictory()

    fun playTimerTick() = SoundManager.playTimerTick()

    fun playTimerWarning() = SoundManager.playTimerWarning()
}
