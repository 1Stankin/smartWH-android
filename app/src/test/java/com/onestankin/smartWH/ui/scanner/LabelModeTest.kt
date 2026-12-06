package com.onestankin.smartWH.ui.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelModeTest {
    private val invitation = "smartwh:invite:v1:A61F8C32E490"

    @Test
    fun productModeRejectsOtherWarehouseLabels() {
        assertNull(LabelMode.PRODUCT.decode(invitation))
        assertNull(LabelMode.PRODUCT.decode("A-1-2"))
        assertEquals("2000000000015", LabelMode.PRODUCT.decode("2000000000015"))
        assertEquals("SKU-0001", LabelMode.PRODUCT.decode("SKU-0001"))
    }

    @Test
    fun cellModeOnlyAcceptsAWholeBinAddress() {
        assertEquals("A-1-1", LabelMode.CELL.decode("A-1-1"))
        assertEquals("B-1-20", LabelMode.CELL.decode("B-1-20"))
        assertNull(LabelMode.CELL.decode("SKU-0001"))
        assertNull(LabelMode.CELL.decode(invitation))
        assertNull(LabelMode.CELL.decode("prefix A-1-1"))
        assertNull(LabelMode.CELL.decode("A-1-1-2"))
    }

    @Test
    fun invitationsRemainIndependentOfWarehouseLabels() {
        assertEquals("A61F8C32E490", LabelMode.INVITATION.decode(invitation))
        assertNull(LabelMode.INVITATION.decode("A-1-1"))
    }
}
