package com.example.vertex.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test

class SliderMathTest {
    @Test fun `fraction inside the range`() {
        assertEquals(0.5f, SliderMath.fraction(175f, 100f, 250f), 0.0001f)
        assertEquals(0f, SliderMath.fraction(100f, 100f, 250f), 0f)
        assertEquals(1f, SliderMath.fraction(250f, 100f, 250f), 0f)
    }

    @Test fun `values outside the range stick to the edge (error state in the mockup)`() {
        assertEquals(1f, SliderMath.fraction(300f, 100f, 250f), 0f)
        assertEquals(0f, SliderMath.fraction(10f, 100f, 250f), 0f)
    }

    @Test fun `degenerate range does not divide by zero`() {
        assertEquals(0f, SliderMath.fraction(5f, 5f, 5f), 0f)
    }

    @Test fun `tap position becomes a rounded value`() {
        assertEquals(175f, SliderMath.valueAt(0.5f, 100f, 250f, 1f), 0f)
        assertEquals(100f, SliderMath.valueAt(0f, 100f, 250f, 1f), 0f)
        assertEquals(250f, SliderMath.valueAt(1f, 100f, 250f, 1f), 0f)
        assertEquals(176f, SliderMath.valueAt(0.5067f, 100f, 250f, 1f), 0f)
    }

    @Test fun `positions outside 0-1 are clamped and step is honoured`() {
        assertEquals(250f, SliderMath.valueAt(1.7f, 100f, 250f, 1f), 0f)
        assertEquals(100f, SliderMath.valueAt(-0.4f, 100f, 250f, 1f), 0f)
        assertEquals(105f, SliderMath.valueAt(0.04f, 100f, 250f, 5f), 0f)
    }
}
