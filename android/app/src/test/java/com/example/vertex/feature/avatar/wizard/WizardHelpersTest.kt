package com.example.vertex.feature.avatar.wizard

import com.example.vertex.testutil.loadSpec
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MeasurementLabelsTest {
    @Test fun `every field the server sends has a label`() {
        val missing = loadSpec().fields.map { it.key }.filter { MeasurementLabels.labelRes(it) == null }
        assertEquals("keys without a label: $missing", emptyList<String>(), missing)
    }

    @Test fun `unknown keys fall back to readable text`() {
        assertNull(MeasurementLabels.labelRes("brand_new_key"))
        assertEquals("Brand new key", MeasurementLabels.prettify("brand_new_key"))
    }

    @Test fun `all labels are distinct resources`() {
        val ids = loadSpec().fields.mapNotNull { MeasurementLabels.labelRes(it.key) }
        assertEquals(ids.size, ids.toSet().size)
        assertNotNull(ids.firstOrNull())
    }
}

class HelpCounterTest {
    private val spec = loadSpec()

    @Test fun `basic fields are numbered across steps 2 and 3`() {
        assertEquals(1 to 14, helpCounter(spec, spec.field("shoulder_width")!!))
        assertEquals(2 to 14, helpCounter(spec, spec.field("chest_circumference")!!))
        assertEquals(14 to 14, helpCounter(spec, spec.field("foot_size_eu")!!))
    }

    @Test fun `advanced fields have no counter`() {
        assertNull(helpCounter(spec, spec.field("bicep_flexed")!!))
    }
}

class DraftTimeLabelTest {
    private val zone = ZoneId.of("Europe/Kyiv")
    private val loc = Locale.US
    private val saved = java.time.ZonedDateTime.of(2026, 12, 4, 12, 40, 0, 0, zone).toInstant().toEpochMilli()

    private fun at(day: Int, hour: Int) =
        java.time.ZonedDateTime.of(2026, 12, day, hour, 5, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun `same day`() {
        assertEquals(DraftTimeLabel.Today("12:40"), DraftTimeLabel.of(saved, at(4, 18), zone, loc))
    }

    @Test fun `previous day, including just after midnight`() {
        assertEquals(DraftTimeLabel.Yesterday("12:40"), DraftTimeLabel.of(saved, at(5, 0), zone, loc))
    }

    @Test fun `older drafts show a date`() {
        assertEquals(DraftTimeLabel.OnDate("4 Dec", "12:40"), DraftTimeLabel.of(saved, at(9, 9), zone, loc))
    }

    @Test fun `unknown time`() {
        assertEquals(DraftTimeLabel.Unknown, DraftTimeLabel.of(0L, saved, zone, loc))
    }
}
