package com.example.vertex.data.measurements

import com.example.vertex.domain.model.MeasurementGroup
import com.example.vertex.domain.model.MeasurementUnit
import com.example.vertex.testutil.loadSpec
import com.example.vertex.testutil.loadSpecDtos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test


class MeasurementSpecTest {
    private val spec = loadSpec()

    @Test fun `server payload has 25 fields in display order`() {
        assertEquals(25, loadSpecDtos().size)
        assertEquals(25, spec.fields.size)
        assertEquals(spec.fields.sortedBy { it.order }, spec.fields)
    }

    @Test fun `fields are split between wizard steps 2 and 3`() {
        assertEquals(15, spec.fields.count { it.wizardStep == 2 })
        assertEquals(10, spec.fields.count { it.wizardStep == 3 })
        assertEquals(11, spec.fields.count { it.isAdvanced })
    }

    @Test fun `basic mode hides advanced fields, extended mode shows them`() {
        val basic = spec.fieldsForStep(2, includeAdvanced = false)
        val extended = spec.fieldsForStep(2, includeAdvanced = true)
        assertEquals(8, basic.size)
        assertEquals(15, extended.size)
        assertTrue(basic.none { it.isAdvanced })
    }

    @Test fun `field details are mapped`() {
        val chest = spec.field("chest_circumference")!!
        assertEquals(60.0, chest.min, 0.0); assertEquals(160.0, chest.max, 0.0)
        assertEquals(MeasurementGroup.TORSO, chest.group)
        assertEquals(MeasurementUnit.CM, chest.unit)
        assertEquals(3, chest.guide.uk.size)
        assertTrue(chest.hint.uk.isNotBlank() && chest.hint.en.isNotBlank())
    }

    @Test fun `shoe size is in EU units`() {
        assertEquals(MeasurementUnit.EU, spec.field("foot_size_eu")!!.unit)
    }

    @Test fun `hints follow the language, anything but uk falls back to English`() {
        val shoulder = spec.field("shoulder_width")!!
        assertEquals("Між кістковими точками плечей ззаду", shoulder.hint.forLanguage("uk"))
        assertEquals("Between the shoulder bone points across the back", shoulder.hint.forLanguage("en"))
        assertEquals(shoulder.hint.en, shoulder.hint.forLanguage("de"))
    }

    @Test fun `unknown group and unknown extra json fields do not break parsing`() {
        val json = """[{"key":"new_one","group":"brand_new","min":1,"max":2,"unit":"cm","step":2,"advanced":false,"order":1,
            "hint":{"uk":"a","en":"b"},"steps":{"uk":[],"en":[]},"some_future_field":123}]"""
        val dtos = com.example.vertex.core.network.ApiClient.json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(MeasurementFieldDto.serializer()), json,
        )
        assertEquals(MeasurementGroup.OTHER, dtos.toDomain().fields.single().group)
    }
}
