package com.example.vertex.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberTextTest {
    @Test fun `parse accepts comma and dot`() {
        assertEquals(98.5, NumberText.parse("98,5")!!, 0.0)
        assertEquals(98.5, NumberText.parse("98.5")!!, 0.0)
        assertEquals(98.0, NumberText.parse(" 98 ")!!, 0.0)
    }

    @Test fun `empty and meaningless input is null`() {
        assertNull(NumberText.parse(""))
        assertNull(NumberText.parse("   "))
        assertNull(NumberText.parse("."))
        assertNull(NumberText.parse("abc"))
    }

    @Test fun `sanitize keeps digits and one separator`() {
        assertEquals("98.5", NumberText.sanitize("98,5"))
        assertEquals("985", NumberText.sanitize("9a8-5"))
        assertEquals("98.5", NumberText.sanitize("98.5.7"))
    }

    @Test fun `sanitize limits integer digits and one decimal digit`() {
        assertEquals("123", NumberText.sanitize("123456"))
        assertEquals("123.4", NumberText.sanitize("123.456"))
        assertEquals("99", NumberText.sanitize("999", maxIntDigits = 2))
    }

    @Test fun `separator cannot come first and can be disabled`() {
        assertEquals("5", NumberText.sanitize(".5"))
        assertEquals("985", NumberText.sanitize("98.5", allowDecimal = false))
    }

    @Test fun `format drops a pointless trailing zero`() {
        assertEquals("98", NumberText.format(98.0))
        assertEquals("98.5", NumberText.format(98.5))
        assertEquals("", NumberText.format(null))
        assertEquals("98.5", NumberText.format(98.46))
    }
}
