package com.majia.mjmattress.ui.screen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutUsScreenTest {

    @Test
    fun fiveTapsInsideFiveSecondsUnlocksExport() {
        val taps = ArrayDeque<Long>()
        assertFalse(recordTitleTap(taps, 0))
        assertFalse(recordTitleTap(taps, 1_000))
        assertFalse(recordTitleTap(taps, 2_000))
        assertFalse(recordTitleTap(taps, 3_000))
        assertTrue(recordTitleTap(taps, 4_900))
    }

    @Test
    fun fifthTapExactlyFiveSecondsAfterTheFirstStillCounts() {
        val taps = ArrayDeque<Long>()
        repeat(4) { index -> recordTitleTap(taps, index * 1_000L) }
        assertTrue(recordTitleTap(taps, 5_000))
    }

    @Test
    fun tapsOlderThanFiveSecondsDoNotCount() {
        val taps = ArrayDeque<Long>()
        repeat(4) { index -> assertFalse(recordTitleTap(taps, index * 1_000L)) }
        assertFalse(recordTitleTap(taps, 5_001))
        assertFalse(recordTitleTap(taps, 10_000))
        assertFalse(recordTitleTap(taps, 10_100))
        assertFalse(recordTitleTap(taps, 10_200))
        assertFalse(recordTitleTap(taps, 10_300))
        assertTrue(recordTitleTap(taps, 10_400))
    }
}
