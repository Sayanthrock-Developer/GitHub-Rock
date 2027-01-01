package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.download.isValidResumeRange
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadResumeIntegrityTest {

    @Test
    fun resumeContinuingAtPartialWithSameTotalIsValid() {
        assertTrue(isValidResumeRange(start = 400L, end = 999L, total = 1000L, existingBytes = 400L, expectedTotal = 1000L))
    }

    @Test
    fun resumeWithUnknownRecordedTotalIsValid() {
        assertTrue(isValidResumeRange(start = 400L, end = 999L, total = 1000L, existingBytes = 400L, expectedTotal = 0L))
    }

    @Test
    fun resumeAfterServerFileChangedSizeIsRejected() {
        // Paused at 400 of 1000 bytes; the stable URL now serves a 1200-byte
        // build. Appending would mix two files, so this must restart.
        assertFalse(isValidResumeRange(start = 400L, end = 1199L, total = 1200L, existingBytes = 400L, expectedTotal = 1000L))
    }

    @Test
    fun resumeNotContinuingAtPartialIsRejected() {
        assertFalse(isValidResumeRange(start = 0L, end = 999L, total = 1000L, existingBytes = 400L, expectedTotal = 1000L))
        assertFalse(isValidResumeRange(start = 400L, end = 399L, total = 1000L, existingBytes = 400L, expectedTotal = 1000L))
    }
}
