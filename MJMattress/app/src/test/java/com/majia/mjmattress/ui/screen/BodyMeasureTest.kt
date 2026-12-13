package com.majia.mjmattress.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BodyMeasureTest {

    @Test
    fun keepsIntegersAndDropsFractions() {
        assertEquals("65", wholeNumberInput("65.5", BodyMeasure.WEIGHT_MAX))
        assertEquals("170", wholeNumberInput("170cm", BodyMeasure.HEIGHT_MAX))
        assertEquals("", wholeNumberInput("", BodyMeasure.AGE_MAX))
    }

    @Test
    fun rejectsValuesAboveTheMaximum() {
        assertNull(wholeNumberInput("251", BodyMeasure.HEIGHT_MAX))
        assertNull(wholeNumberInput("301", BodyMeasure.WEIGHT_MAX))
        assertNull(wholeNumberInput("121", BodyMeasure.AGE_MAX))
    }

    @Test
    fun allowsTypingUpToTheMaximum() {
        assertEquals("25", wholeNumberInput("25", BodyMeasure.HEIGHT_MAX))
        assertEquals("250", wholeNumberInput("250", BodyMeasure.HEIGHT_MAX))
        assertEquals("8", wholeNumberInput("08", BodyMeasure.AGE_MAX))
    }

    @Test
    fun blankIsUnsetAndOutOfRangeIsRejected() {
        assertEquals(0, bodyMeasure("  ", BodyMeasure.HEIGHT_MIN, BodyMeasure.HEIGHT_MAX))
        assertEquals(170, bodyMeasure("170", BodyMeasure.HEIGHT_MIN, BodyMeasure.HEIGHT_MAX))
        assertNull(bodyMeasure("49", BodyMeasure.HEIGHT_MIN, BodyMeasure.HEIGHT_MAX))
        assertNull(bodyMeasure("0", BodyMeasure.AGE_MIN, BodyMeasure.AGE_MAX))
        assertEquals(120, bodyMeasure("120", BodyMeasure.AGE_MIN, BodyMeasure.AGE_MAX))
        assertNull(bodyMeasure("9", BodyMeasure.WEIGHT_MIN, BodyMeasure.WEIGHT_MAX))
        assertEquals(300, bodyMeasure("300", BodyMeasure.WEIGHT_MIN, BodyMeasure.WEIGHT_MAX))
    }
}
