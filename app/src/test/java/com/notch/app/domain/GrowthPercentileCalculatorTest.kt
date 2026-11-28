package com.notch.app.domain

import com.notch.app.data.model.BiologicalSex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GrowthPercentileCalculatorTest {

    @Test
    fun medianHeightAndWeightReturnNear50thPercentile() {
        val birth = LocalDate.of(2022, 1, 1)
        val atFourYears = LocalDate.of(2026, 1, 1) // ~48 months

        // CDC 48-month boy median height ~102.3 cm (~40.28 in), median weight ~16.3 kg (~35.94 lb)
        val heightPct = GrowthPercentileCalculator.calculateHeightPercentile(
            heightIn = 102.3 / 2.54,
            birthDate = birth,
            measuredDate = atFourYears,
            sex = BiologicalSex.MALE
        )
        val weightPct = GrowthPercentileCalculator.calculateWeightPercentile(
            weightLb = 16.3 / 0.45359237,
            birthDate = birth,
            measuredDate = atFourYears,
            sex = BiologicalSex.MALE
        )

        assertNotNull(heightPct)
        assertNotNull(weightPct)
        assertEquals(50.0, heightPct!!.percentile, 2.0)
        assertEquals(50.0, weightPct!!.percentile, 2.0)
    }

    @Test
    fun infantWhoPercentilesReflectTallAndPetiteMeasurements() {
        val birth = LocalDate.of(2025, 6, 1)
        val atTwelveMonths = LocalDate.of(2026, 6, 1)

        val tallGirl = GrowthPercentileCalculator.calculateHeightPercentile(
            heightIn = 31.5, // ~80 cm at 12m (well above ~74 cm median)
            birthDate = birth,
            measuredDate = atTwelveMonths,
            sex = BiologicalSex.FEMALE
        )
        val petiteGirl = GrowthPercentileCalculator.calculateHeightPercentile(
            heightIn = 27.0, // ~68.6 cm at 12m (well below median)
            birthDate = birth,
            measuredDate = atTwelveMonths,
            sex = BiologicalSex.FEMALE
        )

        assertNotNull(tallGirl)
        assertNotNull(petiteGirl)
        assertTrue("Expected tall infant > 85th %ile, got ${tallGirl!!.percentile}", tallGirl.percentile > 85.0)
        assertTrue("Expected petite infant < 15th %ile, got ${petiteGirl!!.percentile}", petiteGirl.percentile < 15.0)
    }

    @Test
    fun referenceCurvesAreOrderedP10LessThanP50LessThanP90() {
        val p10 = GrowthPercentileCalculator.referenceImperialValueAtZ(60.0, BiologicalSex.UNSPECIFIED, GrowthMetric.HEIGHT, -1.2816)
        val p50 = GrowthPercentileCalculator.referenceImperialValueAtZ(60.0, BiologicalSex.UNSPECIFIED, GrowthMetric.HEIGHT, 0.0)
        val p90 = GrowthPercentileCalculator.referenceImperialValueAtZ(60.0, BiologicalSex.UNSPECIFIED, GrowthMetric.HEIGHT, 1.2816)

        assertNotNull(p10)
        assertNotNull(p50)
        assertNotNull(p90)
        assertTrue(p10!! < p50!! && p50 < p90!!)
    }

    @Test
    fun formattingProducesCleanOrdinalStrings() {
        assertEquals("<1st %ile", PercentileResult(0.4, -2.6).formatted())
        assertEquals(">99th %ile", PercentileResult(99.6, 2.6).formatted())
        assertEquals("~72nd %ile", PercentileResult(72.1, 0.58).formatted())
        assertEquals("~11th %ile", PercentileResult(11.0, -1.22).formatted())
    }
}
