package com.geely.online.service

import com.geely.lib.oneosapi.mediacenter.constant.MediaCenterConstant.AudioSource

/** Accessed under OnlineAudioSourceGate's lock by both OneOS and the media worker. */
internal class OnlineSourceState {
    class Exit

    var current: AudioSource? = null
        private set
    var exit: Exit? = null
        private set
    private var wasOnline = false

    /** Returns a new ticket only on the first known non-ONLINE source after ONLINE. */
    fun observe(source: AudioSource): Exit? {
        current = source
        if (source == AudioSource.AUDIO_SOURCE_UNKNOWN) return null
        if (source == AudioSource.AUDIO_SOURCE_ONLINE) {
            wasOnline = true
            exit = null
            return null
        }
        if (!wasOnline) return null
        wasOnline = false
        return Exit().also { exit = it }
    }

    fun confirms(ticket: Exit, liveSource: AudioSource?): Boolean =
        ticket === exit && liveSource != null &&
            liveSource != AudioSource.AUDIO_SOURCE_UNKNOWN && liveSource != AudioSource.AUDIO_SOURCE_ONLINE
}
