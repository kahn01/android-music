package com.kaan.melo.core.links

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LinkParserTest {
    @Test fun recognizesSupportedPlatforms() {
        assertEquals(MusicSource.YOUTUBE, LinkParser.parse("https://youtu.be/abc123"))
        assertEquals(MusicSource.YOUTUBE, LinkParser.parse("https://music.youtube.com/watch?v=abc123"))
        assertEquals(MusicSource.SPOTIFY, LinkParser.parse("https://open.spotify.com/track/abc123"))
        assertEquals(MusicSource.DEEZER, LinkParser.parse("https://www.deezer.com/track/123"))
    }

    @Test fun recognizesDirectAudioExtensionsCaseInsensitively() {
        assertEquals(MusicSource.DIRECT, LinkParser.parse("https://cdn.example.com/song.MP3?download=1"))
        assertEquals(MusicSource.DIRECT, LinkParser.parse("https://cdn.example.com/song.flac"))
    }

    @Test fun rejectsUnsupportedSchemesAndLookalikeHosts() {
        assertNull(LinkParser.parse("file:///storage/emulated/0/song.mp3"))
        assertNull(LinkParser.parse("http://cdn.example.com/song.mp3"))
        assertNull(LinkParser.parse("javascript:alert(1)"))
        assertNull(LinkParser.parse("https://youtube.com.evil.example/watch?v=abc"))
        assertNull(LinkParser.parse("https://notspotify.com/track/abc"))
        assertNull(LinkParser.parse("not a url"))
    }
}
