package org.openclaw.occhat

import org.junit.Assert.assertEquals
import org.junit.Test

class MuseReadRequestTest {
    private val request = MuseReadRequest("request", 100)
    private val ownPackage = "org.openclaw.occhat.musebridge"

    @Test fun waitsForMuseAndCancelsUnexpectedWindows() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.transition(ownPackage, ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.READ, request.transition("com.facebook.aura", ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition("another.app", ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(null, ownPackage, 50))
    }

    @Test fun timeoutTakesPrecedenceOverEveryWindow() {
        assertEquals(MuseReadRequest.Transition.READ, request.transition("com.facebook.aura", ownPackage, 99))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.transition("com.facebook.aura", ownPackage, 100))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.transition(ownPackage, ownPackage, 101))
    }

    @Test fun waitsForAnAnswerWhileMuseIsActive() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow(ownPackage, ownPackage, null, 10))
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow("com.facebook.aura", ownPackage, null, 20))
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow("com.facebook.aura", ownPackage, "  ", 30))
        assertEquals(MuseReadRequest.Transition.READ, request.observeWindow("com.facebook.aura", ownPackage, "answer", 99))
    }

    @Test fun pendingReadCancelsOnWindowChangesOrTimesOut() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow("com.facebook.aura", ownPackage, null, 20))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(ownPackage, ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition("another.app", ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.observeWindow("another.app", ownPackage, "answer", 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.observeWindow(ownPackage, ownPackage, null, 30))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.observeWindow("com.facebook.aura", ownPackage, "answer", 100))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.observeWindow(null, ownPackage, null, 101))
    }

    @Test fun cancelsIfBridgeReturnsBeforeMuseRootIsReady() {
        assertEquals(MuseReadRequest.Transition.READ, request.transition("com.facebook.aura", ownPackage, 10))
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow(ownPackage, ownPackage, null, 20))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(ownPackage, ownPackage, 30))
    }
}
