package org.openclaw.occhat

internal class MuseReadRequest(val id: String, private val deadline: Long) {
    enum class Transition { WAIT, READ, CANCEL, TIMEOUT }
    private var museActive = false
    private var museTransitionSeen = false

    fun transition(packageName: String?, ownPackage: String, now: Long): Transition = when {
        now >= deadline -> Transition.TIMEOUT
        packageName == ownPackage -> if (museActive || museTransitionSeen) Transition.CANCEL else Transition.WAIT
        packageName == MUSE_PACKAGE -> {
            museTransitionSeen = true
            Transition.READ
        }
        else -> Transition.CANCEL
    }

    fun observeWindow(packageName: String?, ownPackage: String, answer: String?, now: Long): Transition {
        if (now >= deadline) return Transition.TIMEOUT
        if (packageName == null) return Transition.WAIT
        if (packageName == ownPackage && !museActive) return Transition.WAIT
        if (packageName != MUSE_PACKAGE) return Transition.CANCEL
        museActive = true
        return if (answer.isNullOrBlank()) Transition.WAIT else Transition.READ
    }

    companion object {
        const val MUSE_PACKAGE = "com.facebook.aura"
    }
}
