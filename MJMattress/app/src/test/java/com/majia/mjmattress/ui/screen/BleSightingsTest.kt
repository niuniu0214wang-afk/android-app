package com.majia.mjmattress.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BleSightingsTest {

    @Test
    fun carryKeepsDevicesThatWouldHaveExpiredWhileAway() {
        val sightings = BleSightings()
        sightings.note("AA", 0L)
        assertTrue(sightings.prune(70_000L, 60_000L))
        assertEquals(emptySet<String>(), sightings.keys())

        sightings.note("AA", 0L)
        sightings.carry(100_000L)
        assertFalse(sightings.prune(110_000L, 60_000L))
        assertEquals(setOf("AA"), sightings.keys())
    }

    @Test
    fun unseenDeviceExpiresAfterTheCarriedWindow() {
        val sightings = BleSightings()
        sightings.note("AA", 0L)
        sightings.note("BB", 0L)
        sightings.carry(1_000L)
        sightings.note("AA", 2_000L)
        assertTrue(sightings.prune(62_000L, 60_000L))
        assertEquals(setOf("AA"), sightings.keys())
    }

    @Test
    fun retainDropsDevicesNoLongerOnTheList() {
        val sightings = BleSightings()
        sightings.note("AA", 0L)
        sightings.note("BB", 0L)
        sightings.retain(setOf("BB"))
        assertEquals(setOf("BB"), sightings.keys())
    }
}

class ScanStopTest {

    @Test
    fun stoppedScanKeepsNearbyUntilTheSystemReportsFailure() {
        assertFalse(clearsNearby(started = true, classifyScanStop(aborted = false, scanning = false)))
        assertFalse(clearsNearby(started = true, classifyScanStop(aborted = false, scanning = true)))
        assertTrue(clearsNearby(started = true, classifyScanStop(aborted = true, scanning = false)))
        assertTrue(clearsNearby(started = true, classifyScanStop(aborted = true, scanning = true)))
        assertTrue(clearsNearby(started = false, classifyScanStop(aborted = false, scanning = false)))
    }
}
