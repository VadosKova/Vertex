package com.example.vertex.domain.validation

import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.testutil.loadSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarValidatorTest {
    private val spec = loadSpec()
    private val valid = AvatarDraft(gender = Gender.MALE, age = 25, heightCm = 180.0, weightKg = 75.0)

    @Test fun `valid general data has no issues`() {
        assertTrue(AvatarValidator.validateGeneral(valid).isEmpty())
    }

    @Test fun `empty general data - everything is required`() {
        val issues = AvatarValidator.validateGeneral(AvatarDraft())
        assertEquals(
            setOf(GeneralField.GENDER, GeneralField.AGE, GeneralField.HEIGHT, GeneralField.WEIGHT),
            issues.keys,
        )
        assertTrue(issues.values.all { it == Issue.Required })
    }

    @Test fun `ranges match the server (age 12-100, height 100-250, weight 30-250)`() {
        fun issues(age: Int = 25, h: Double = 180.0, w: Double = 75.0) =
            AvatarValidator.validateGeneral(valid.copy(age = age, heightCm = h, weightKg = w))
        assertTrue(issues(age = 12).isEmpty()); assertTrue(issues(age = 100).isEmpty())
        assertTrue(issues(age = 11)[GeneralField.AGE] is Issue.OutOfRange)
        assertTrue(issues(age = 101)[GeneralField.AGE] is Issue.OutOfRange)
        assertTrue(issues(h = 99.9)[GeneralField.HEIGHT] is Issue.OutOfRange)
        assertTrue(issues(h = 250.1)[GeneralField.HEIGHT] is Issue.OutOfRange)
        assertTrue(issues(w = 29.0)[GeneralField.WEIGHT] is Issue.OutOfRange)
        assertTrue(issues(w = 251.0)[GeneralField.WEIGHT] is Issue.OutOfRange)
    }

    @Test fun `implausible BMI is reported on the weight field`() {
        val thin = AvatarValidator.validateGeneral(valid.copy(heightCm = 190.0, weightKg = 40.0))
        assertEquals(Issue.ImplausibleBmi, thin[GeneralField.WEIGHT])
        val heavy = AvatarValidator.validateGeneral(valid.copy(heightCm = 120.0, weightKg = 120.0))
        assertEquals(Issue.ImplausibleBmi, heavy[GeneralField.WEIGHT])
        assertNull(AvatarValidator.validateGeneral(valid.copy(heightCm = 180.0, weightKg = 75.0))[GeneralField.WEIGHT])
    }

    @Test fun `measurement ranges come from the server spec`() {
        assertNull(AvatarValidator.validateMeasurement(spec, "chest_circumference", 60.0))
        assertNull(AvatarValidator.validateMeasurement(spec, "chest_circumference", 160.0))
        assertEquals(Issue.OutOfRange(60.0, 160.0), AvatarValidator.validateMeasurement(spec, "chest_circumference", 59.9))
        assertEquals(Issue.OutOfRange(60.0, 160.0), AvatarValidator.validateMeasurement(spec, "chest_circumference", 160.1))
        assertEquals(Issue.OutOfRange(34.0, 50.0), AvatarValidator.validateMeasurement(spec, "foot_size_eu", 51.0))
    }

    @Test fun `empty or unknown measurements are not errors`() {
        assertNull(AvatarValidator.validateMeasurement(spec, "chest_circumference", null))
        assertNull(AvatarValidator.validateMeasurement(spec, "unknown_future_key", 1.0))
    }

    @Test fun `pair relations - error goes to the smaller field`() {
        val issues = AvatarValidator.validateMeasurements(
            spec, mapOf("underbust_circumference" to 100.0, "chest_circumference" to 90.0),
        )
        assertEquals(Issue.Relation("chest_circumference", RelationKind.NOT_GREATER_THAN), issues["underbust_circumference"])
        assertNull(issues["chest_circumference"])
    }

    @Test fun `equal values are allowed for non-strict pairs but not for strict ones`() {
        assertTrue(AvatarValidator.validateMeasurements(spec, mapOf("underbust_circumference" to 90.0, "chest_circumference" to 90.0)).isEmpty())
        assertTrue(AvatarValidator.validateMeasurements(spec, mapOf("inseam" to 80.0, "outseam" to 80.0)).containsKey("inseam"))
        assertEquals(
            Issue.Relation("outseam", RelationKind.SHORTER_THAN),
            AvatarValidator.validateMeasurements(spec, mapOf("inseam" to 95.0, "outseam" to 90.0))["inseam"],
        )
    }

    @Test fun `range errors are reported before relations (as the server does)`() {
        val issues = AvatarValidator.validateMeasurements(
            spec, mapOf("chest_circumference" to 10.0, "underbust_circumference" to 100.0),
        )
        assertEquals(setOf("chest_circumference"), issues.keys)
    }

    @Test fun `all pair rules are wired to real spec fields`() {
        val keys = listOf(
            "underbust_circumference", "chest_circumference", "bicep_relaxed", "bicep_flexed", "inseam",
            "outseam", "foot_width", "foot_length", "wrist_circumference", "forearm_circumference",
        )
        keys.forEach { assertTrue("$it missing in spec", spec.field(it) != null) }
    }

    @Test fun `required measurements are chest, waist and hips`() {
        assertEquals(
            listOf("chest_circumference", "waist_circumference", "hip_circumference"),
            AvatarValidator.missingRequired(emptyMap()),
        )
        assertTrue(AvatarValidator.missingRequired(mapOf("chest_circumference" to 90.0, "waist_circumference" to 70.0, "hip_circumference" to 95.0)).isEmpty())
    }

    @Test fun `step 2 requires chest and waist, step 3 requires hips`() {
        val step2 = AvatarValidator.validateStep(spec, valid, 2)
        assertEquals(setOf("chest_circumference", "waist_circumference"), step2.issues.keys)
        val step3 = AvatarValidator.validateStep(spec, valid, 3)
        assertEquals(setOf("hip_circumference"), step3.issues.keys)
    }

    @Test fun `step 4 requires the front photo only`() {
        assertEquals(setOf(GeneralField.FRONT_PHOTO), AvatarValidator.validateStep(spec, valid, 4).issues.keys)
        val withProfile = valid.copy(photoPaths = mapOf(PhotoKind.PROFILE_LEFT to "/p.jpg"))
        assertFalse(AvatarValidator.validateStep(spec, withProfile, 4).isValid)
        val withFront = valid.copy(photoPaths = mapOf(PhotoKind.FRONT to "/f.jpg"))
        assertTrue(AvatarValidator.validateStep(spec, withFront, 4).isValid)
    }

    @Test fun `a complete draft passes every step`() {
        val full = valid.copy(
            measurements = mapOf("chest_circumference" to 100.0, "waist_circumference" to 80.0, "hip_circumference" to 98.0),
            photoPaths = mapOf(PhotoKind.FRONT to "/f.jpg"),
        )
        assertTrue(AvatarValidator.validateAll(spec, full).isValid)
        assertFalse(AvatarValidator.validateAll(spec, full.copy(age = null)).isValid)
    }

    private fun assertFalse(value: Boolean) = org.junit.Assert.assertFalse(value)
}
