package com.kaan.melo.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadSchedulerTest {
    @Test fun trimsUrlBeforeGeneratingUniqueWorkName() {
        assertEquals(
            DownloadScheduler.uniqueWorkName("https://example.com/song.mp3"),
            DownloadScheduler.uniqueWorkName("  https://example.com/song.mp3  ")
        )
    }

    @Test fun differentUrlsProduceDifferentWorkNames() {
        assertNotEquals(
            DownloadScheduler.uniqueWorkName("https://example.com/one.mp3"),
            DownloadScheduler.uniqueWorkName("https://example.com/two.mp3")
        )
    }

    @Test fun workNameHasStableDurkaPrefixAndSha256Digest() {
        val name = DownloadScheduler.uniqueWorkName("https://example.com/song.mp3")
        assertTrue(name.startsWith("durka-download-"))
        assertEquals(64, name.removePrefix("durka-download-").length)
    }
}
