package com.example.ytmp3

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepPlayingTest {
    @Test fun stopsOnlyForCalls() {
        assertTrue(KeepPlaying.inCall(AudioManager.MODE_RINGTONE))
        assertTrue(KeepPlaying.inCall(AudioManager.MODE_IN_CALL))
        assertTrue(KeepPlaying.inCall(AudioManager.MODE_IN_COMMUNICATION))
        assertFalse(KeepPlaying.inCall(AudioManager.MODE_NORMAL))
    }
}
