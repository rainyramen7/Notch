package com.notch.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClothingSizeEstimatorTest {

    @Test
    fun returnsNullWhenNoMeasurementsProvided() {
        assertNull(ClothingSizeEstimator.estimate(null, null))
        assertNull(ClothingSizeEstimator.estimate(0.0, -5.0))
    }

    @Test
    fun matchesConsistentHeightAndWeightBand() {
        val rec = ClothingSizeEstimator.estimate(heightIn = 40.5, weightLb = 37.5)
        assertNotNull(rec)
        assertEquals("4T", rec!!.recommendedSize)
        assertEquals("Height & weight", rec.basis)
        assertEquals("5T", rec.nextSize)
    }

    @Test
    fun picksLargerBandWhenTallAndLean() {
        // Height 43.0 in -> 5T, Weight 36.0 lb -> 4T; should recommend 5T for length
        val rec = ClothingSizeEstimator.estimate(heightIn = 43.0, weightLb = 36.0)
        assertNotNull(rec)
        assertEquals("5T", rec!!.recommendedSize)
        assertTrue(rec.basis.contains("By height"))
    }

    @Test
    fun worksWithSingleMetric() {
        val heightOnly = ClothingSizeEstimator.estimate(heightIn = 27.5, weightLb = null)
        assertNotNull(heightOnly)
        assertEquals("6-9M", heightOnly!!.recommendedSize)

        val weightOnly = ClothingSizeEstimator.estimate(heightIn = null, weightLb = 52.0)
        assertNotNull(weightOnly)
        assertEquals("S (6-7)", weightOnly!!.recommendedSize)
    }

    @Test
    fun parsesCommonUserSizeStringsToExpectedOrder() {
        val o4t = ClothingSizeEstimator.parseSizeOrder("4t")
        val o5t = ClothingSizeEstimator.parseSizeOrder("5T")
        val oSmall = ClothingSizeEstimator.parseSizeOrder("S (6-7)")
        val oSmallShort = ClothingSizeEstimator.parseSizeOrder("6")

        assertNotNull(o4t)
        assertNotNull(o5t)
        assertNotNull(oSmall)
        assertEquals(oSmall, oSmallShort)
        assertTrue(o4t!! < o5t!! && o5t < oSmall!!)
    }
}
