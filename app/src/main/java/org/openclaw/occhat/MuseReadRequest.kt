package org.openclaw.occhat

internal class MuseReadRequest(val id: String, private val deadline: Long) {
    enum class Transition { WAIT, CHECK_WINDOW, CANCEL, TIMEOUT, UNVERIFIABLE }
    private var museActive = false
    private var museTransitionSeen = false

    fun transition(packageName: String?, ownPackage: String, now: Long): Transition = when {
        now >= deadline -> Transition.TIMEOUT
        packageName == ownPackage -> if (museActive || museTransitionSeen) Transition.CANCEL else Transition.WAIT
        packageName == MUSE_PACKAGE -> {
            if (museTransitionSeen) Transition.CANCEL else {
                museTransitionSeen = true
                Transition.CHECK_WINDOW
            }
        }
        else -> Transition.CANCEL
    }

    fun contentChanged(packageName: String?, now: Long): Transition = when {
        now >= deadline -> Transition.TIMEOUT
        museTransitionSeen && packageName == MUSE_PACKAGE -> Transition.CANCEL
        else -> Transition.WAIT
    }

    fun observeWindow(packageName: String?, ownPackage: String, now: Long): Transition {
        if (now >= deadline) return Transition.TIMEOUT
        if (packageName == null) return Transition.WAIT
        if (packageName == ownPackage && !museActive) return Transition.WAIT
        if (packageName != MUSE_PACKAGE) return Transition.CANCEL
        museActive = true
        return Transition.UNVERIFIABLE
    }

    companion object {
        const val MUSE_PACKAGE = "com.facebook.aura"
    }
}
