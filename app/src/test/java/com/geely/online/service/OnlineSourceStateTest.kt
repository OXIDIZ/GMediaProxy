package com.geely.online.service

import com.geely.lib.oneosapi.mediacenter.constant.MediaCenterConstant.AudioSource.*
import org.junit.Assert.*
import org.junit.Test

class OnlineSourceStateTest {
    private val sources = OnlineSourceState()

    @Test
    fun twoBriefBluetoothTransitionsAfterCallCancelBothPendingPauses() {
        sources.observe(AUDIO_SOURCE_ONLINE)
        val firstExit = requireNotNull(sources.observe(AUDIO_SOURCE_BT))
        sources.observe(AUDIO_SOURCE_ONLINE)
        val secondExit = requireNotNull(sources.observe(AUDIO_SOURCE_BT))
        assertFalse(sources.confirms(firstExit, AUDIO_SOURCE_BT))
        sources.observe(AUDIO_SOURCE_ONLINE)
        assertFalse(sources.confirms(firstExit, AUDIO_SOURCE_ONLINE))
        assertFalse(sources.confirms(secondExit, AUDIO_SOURCE_ONLINE))
    }

    @Test
    fun initialNativeSourceDoesNotPauseAndSustainedExitIsConfirmed() {
        assertNull(sources.observe(AUDIO_SOURCE_BT))
        sources.observe(AUDIO_SOURCE_ONLINE)
        val exit = requireNotNull(sources.observe(AUDIO_SOURCE_BT))
        assertNull(sources.observe(AUDIO_SOURCE_BT))
        assertTrue(sources.confirms(exit, AUDIO_SOURCE_BT))
        assertNull(sources.observe(AUDIO_SOURCE_RADIO))
        assertTrue(sources.confirms(exit, AUDIO_SOURCE_RADIO))
    }

    @Test
    fun freshReadingVetoesPauseBeforeOnlineCallbackArrives() {
        sources.observe(AUDIO_SOURCE_ONLINE)
        val exit = requireNotNull(sources.observe(AUDIO_SOURCE_BT))
        assertFalse(sources.confirms(exit, AUDIO_SOURCE_ONLINE))
        assertFalse(sources.confirms(exit, AUDIO_SOURCE_UNKNOWN))
        assertFalse(sources.confirms(exit, null))
    }

    @Test
    fun unknownSourceAloneDoesNotTriggerExit() {
        sources.observe(AUDIO_SOURCE_ONLINE)
        assertNull(sources.observe(AUDIO_SOURCE_UNKNOWN))
        val realExit = requireNotNull(sources.observe(AUDIO_SOURCE_USB))
        assertTrue(sources.confirms(realExit, AUDIO_SOURCE_USB))
    }

    @Test
    fun previousExitCannotRepauseAfterReturnToOnlineOrServiceRestart() {
        sources.observe(AUDIO_SOURCE_ONLINE)
        val exit = requireNotNull(sources.observe(AUDIO_SOURCE_BT))
        assertTrue(sources.confirms(exit, AUDIO_SOURCE_BT))
        sources.observe(AUDIO_SOURCE_ONLINE)
        assertFalse(sources.confirms(exit, AUDIO_SOURCE_BT))
        val restarted = OnlineSourceState()
        restarted.observe(AUDIO_SOURCE_ONLINE)
        restarted.observe(AUDIO_SOURCE_BT)
        assertFalse(restarted.confirms(exit, AUDIO_SOURCE_BT))
    }
}
