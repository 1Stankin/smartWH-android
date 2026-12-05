package com.onestankin.smartWH.ui.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenCellAddressTest {
    @Test
    fun recognizesTheDemoCommandWithRussianNumbers() {
        assertEquals("A-1-1", parseSpokenCellAddress("Остатки в ячейке А один один"))
        assertEquals("B-1-16", parseSpokenCellAddress("Остатки в ячейке бэ один шестнадцать"))
        assertEquals("B-1-20", parseSpokenCellAddress("Б-1-двадцать"))
        assertEquals("A-1-21", parseSpokenCellAddress("а один двадцать один"))
    }

    @Test
    fun keepsTypedAndMixedAddressesWorking() {
        assertEquals("A-1-1", parseSpokenCellAddress("А-1-1"))
        assertEquals("B-1-16", parseSpokenCellAddress("B 1 16"))
        assertEquals("B-1-16", parseSpokenCellAddress("Бэ, 1, шестнадцать"))
        assertEquals("C-2-3", parseSpokenCellAddress("ячейка С2–3"))
    }

    @Test
    fun rejectsMissingZonesAndTruncatedAddresses() {
        assertNull(parseSpokenCellAddress("Остатки в ячейке 1 1"))
        assertNull(parseSpokenCellAddress("Остатки в ячейке А один"))
        assertNull(parseSpokenCellAddress("А-1-123"))
        assertNull(parseSpokenCellAddress("А-1-2-3"))
    }
}
