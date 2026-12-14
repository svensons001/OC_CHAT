package org.openclaw.occhat

internal class MuseReadRequest(val id: String, private val deadline: Long) {
    enum class Transition { WAIT, READ, CANCEL, TIMEOUT }

    fun transition(packageName: String?, ownPackage: String, now: Long): Transition = when {
        now >= deadline -> Transition.TIMEOUT
        packageName == ownPackage -> Transition.WAIT
        packageName == MUSE_PACKAGE -> Transition.READ
        else -> Transition.CANCEL
    }

    companion object {
        const val MUSE_PACKAGE = "com.facebook.aura"
    }
}
