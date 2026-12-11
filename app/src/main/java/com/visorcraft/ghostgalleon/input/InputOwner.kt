package com.visorcraft.ghostgalleon.input

import com.visorcraft.ghostgalleon.rom.SessionPolicy

enum class InputOwner { GAME, HOST, NONE }

object InputOwnerPolicy {
    fun inputOwner(
        dualMode: Boolean,
        policy: SessionPolicy?,
        greedy: Boolean,
        playHostAllowed: Boolean,
    ): InputOwner {
        if (!dualMode) return InputOwner.NONE
        if (policy == SessionPolicy.YIELD_BOTH || greedy) return InputOwner.NONE
        if (policy == SessionPolicy.KEEP_COMPANION && playHostAllowed) return InputOwner.GAME
        return InputOwner.NONE
    }

    fun effectiveOwner(base: InputOwner, hostClaimed: Boolean): InputOwner {
        if (base == InputOwner.NONE) return InputOwner.NONE
        if (base == InputOwner.HOST) return InputOwner.HOST
        return if (hostClaimed) InputOwner.HOST else InputOwner.GAME
    }

    fun focusLockAllowed(owner: InputOwner, playHostAllowed: Boolean): Boolean =
        owner == InputOwner.GAME && playHostAllowed

    /**
     * Setting [android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE] on a
     * top-resumed Activity window leaves that display with zero focusable
     * windows; on Android 15+ (API 35+), InputDispatcher triggers a 5s ANR
     * ("Application does not have a focused window") on any key/gamepad event
     * sent to that display. Never set it on PRIMARY decks or on API 35+.
     */
    fun shouldSetNotFocusableFlag(
        lock: Boolean,
        isCompanionRole: Boolean,
        sdkInt: Int,
    ): Boolean = lock && isCompanionRole && sdkInt < 35

    /** Skip window flag / listener / hint writes when the applied triple is unchanged. */
    fun applyIsNoop(
        prevLock: Boolean?,
        prevOwner: InputOwner?,
        prevAllowed: Boolean?,
        lock: Boolean,
        owner: InputOwner,
        allowed: Boolean,
    ): Boolean = prevLock == lock && prevOwner == owner && prevAllowed == allowed
}
