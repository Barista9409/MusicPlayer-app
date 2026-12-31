package com.example.ytmp3

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SameSongTest {
    private fun r(title: String, artist: String, vararg ids: String) =
        Searcher.Result(Searcher.Kind.SONG, "x", "", title, artist, 0, null, artistIds = ids.toList())

    @Test fun artistIdWins() {
        assertTrue(InnerTube.sameSong(r("Song", "リック", "UC1"), r("Song", "Rick", "UC1")))
        assertFalse(InnerTube.sameSong(r("Song", "Rick", "UC1"), r("Song", "Rick", "UC2")))
    }

    @Test fun nameWhenNoId() {
        assertTrue(InnerTube.sameSong(r("Song", "Rick"), r("song", "rick", "UC1")))
        assertFalse(InnerTube.sameSong(r("Song", "Rick"), r("Other", "Rick")))
        assertFalse(InnerTube.sameSong(r("Song", ""), r("Song", "")))
    }
}
