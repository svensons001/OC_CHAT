package org.openclaw.occhat

import org.junit.Assert.assertEquals
import org.junit.Test

class MuseReadRequestTest {
    private val request = MuseReadRequest("request", 100)
    private val ownPackage = "org.openclaw.occhat.musebridge"

    @Test fun waitsForMuseAndCancelsUnexpectedWindows() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.transition(ownPackage, ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.CHECK_WINDOW, request.transition("com.facebook.aura", ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition("another.app", ownPackage, 50))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(null, ownPackage, 50))
    }

    @Test fun timeoutTakesPrecedenceOverEveryWindow() {
        assertEquals(MuseReadRequest.Transition.CHECK_WINDOW, request.transition("com.facebook.aura", ownPackage, 99))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.transition("com.facebook.aura", ownPackage, 100))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.transition(ownPackage, ownPackage, 101))
    }

    @Test fun waitsForMuseButFailsClosedWithoutConversationIdentity() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow(ownPackage, ownPackage, 10))
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow(null, ownPackage, 20))
        assertEquals(MuseReadRequest.Transition.UNVERIFIABLE, request.observeWindow("com.facebook.aura", ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.UNVERIFIABLE, request.observeWindow("com.facebook.aura", ownPackage, 99))
    }

    @Test fun pendingReadCancelsOnWindowChangesOrTimesOut() {
        assertEquals(MuseReadRequest.Transition.UNVERIFIABLE, request.observeWindow("com.facebook.aura", ownPackage, 20))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(ownPackage, ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition("another.app", ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.observeWindow("another.app", ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.observeWindow(ownPackage, ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.observeWindow("com.facebook.aura", ownPackage, 100))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.observeWindow(null, ownPackage, 101))
    }

    @Test fun cancelsIfBridgeReturnsBeforeMuseRootIsReady() {
        assertEquals(MuseReadRequest.Transition.CHECK_WINDOW, request.transition("com.facebook.aura", ownPackage, 10))
        assertEquals(MuseReadRequest.Transition.WAIT, request.observeWindow(ownPackage, ownPackage, 20))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition(ownPackage, ownPackage, 30))
    }

    @Test fun cancelsSamePackageNavigationAndContentChanges() {
        assertEquals(MuseReadRequest.Transition.WAIT, request.contentChanged("com.facebook.aura", 5))
        assertEquals(MuseReadRequest.Transition.CHECK_WINDOW, request.transition("com.facebook.aura", ownPackage, 10))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.contentChanged("com.facebook.aura", 20))
        assertEquals(MuseReadRequest.Transition.CANCEL, request.transition("com.facebook.aura", ownPackage, 30))
        assertEquals(MuseReadRequest.Transition.TIMEOUT, request.contentChanged("com.facebook.aura", 100))
    }
}
