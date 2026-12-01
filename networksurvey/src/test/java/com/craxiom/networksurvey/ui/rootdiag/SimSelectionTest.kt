package com.craxiom.networksurvey.ui.rootdiag

import org.junit.Assert.assertEquals
import org.junit.Test

class SimSelectionTest {
    private val both: (Int) -> Boolean = { it == 1 || it == 2 }
    private val onlySim1: (Int) -> Boolean = { it == 1 }

    @Test
    fun pinnedSlotWinsWhenTaggedAndServing() {
        assertEquals(2, SimSelection.resolve(true, 2, 1, both))
        assertEquals(1, SimSelection.resolve(true, 1, 2, both))
    }

    @Test
    fun followModeUsesAutoPick() {
        assertEquals(2, SimSelection.resolve(true, 0, 2, both))
    }

    @Test
    fun untaggedRecordsIgnoreSelection() {
        assertEquals(1, SimSelection.resolve(false, 2, 1, both))
    }

    @Test
    fun idleSelectedCardFallsBackInsteadOfBlank() {
        assertEquals(1, SimSelection.resolve(true, 2, 1, onlySim1))
    }

    @Test
    fun outOfRangeSlotFallsBack() {
        assertEquals(1, SimSelection.resolve(true, 3, 1, both))
    }
}
