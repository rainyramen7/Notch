package com.notch.app.domain

import com.notch.app.data.model.BiologicalSex
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class GrowthMetric {
    HEIGHT,
    WEIGHT
}

data class PercentileResult(
    val percentile: Double, // 0.0..100.0
    val zScore: Double
) {
    fun formatted(): String {
        return when {
            percentile < 1.0 -> "<1st %ile"
            percentile > 99.0 -> ">99th %ile"
            else -> "~${ordinal(percentile.roundToInt())} %ile"
        }
    }

    private fun ordinal(n: Int): String {
        val mod100 = n % 100
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when (n % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$n$suffix"
    }
}

/**
 * Offline approximate pediatric growth percentile calculator using WHO (0-24 months)
 * and CDC (2-18 years) LMS reference curves.
 *
 * Uses the Box-Cox LMS method:
 *   Z = ((X / M)^L - 1) / (L * S)   for L != 0
 *   Z = ln(X / M) / S               for L == 0
 *
 * Intended for casual family tracking only, not medical evaluation.
 */
object GrowthPercentileCalculator {

    private data class LmsPoint(val ageMonths: Double, val l: Double, val m: Double, val s: Double)

    private const val INCHES_TO_CM = 2.54
    private const val POUNDS_TO_KG = 0.45359237
    private const val DAYS_PER_MONTH = 30.4375

    // Height/length-for-age in cm (WHO 0-24m, CDC 24-216m)
    private val heightBoys = listOf(
        LmsPoint(0.0, 1.0, 49.9, 0.03795),
        LmsPoint(3.0, 1.0, 61.4, 0.03281),
        LmsPoint(6.0, 1.0, 67.6, 0.03156),
        LmsPoint(9.0, 1.0, 72.0, 0.03140),
        LmsPoint(12.0, 1.0, 75.7, 0.03172),
        LmsPoint(18.0, 1.0, 82.3, 0.03294),
        LmsPoint(24.0, 1.0, 86.5, 0.03650),
        LmsPoint(36.0, 0.85, 95.2, 0.03850),
        LmsPoint(48.0, 0.75, 102.3, 0.04020),
        LmsPoint(60.0, 0.68, 109.2, 0.04150),
        LmsPoint(72.0, 0.64, 115.5, 0.04230),
        LmsPoint(84.0, 0.62, 121.9, 0.04300),
        LmsPoint(96.0, 0.60, 128.0, 0.04370),
        LmsPoint(108.0, 0.58, 133.7, 0.04450),
        LmsPoint(120.0, 0.55, 138.8, 0.04540),
        LmsPoint(132.0, 0.52, 143.5, 0.04680),
        LmsPoint(144.0, 0.48, 149.1, 0.04880),
        LmsPoint(156.0, 0.44, 156.2, 0.05040),
        LmsPoint(168.0, 0.42, 163.8, 0.04880),
        LmsPoint(180.0, 0.45, 170.1, 0.04540),
        LmsPoint(192.0, 0.50, 173.4, 0.04260),
        LmsPoint(204.0, 0.55, 175.2, 0.04100),
        LmsPoint(216.0, 0.60, 176.1, 0.04020)
    )

    private val heightGirls = listOf(
        LmsPoint(0.0, 1.0, 49.1, 0.03790),
        LmsPoint(3.0, 1.0, 59.8, 0.03421),
        LmsPoint(6.0, 1.0, 65.7, 0.03348),
        LmsPoint(9.0, 1.0, 70.1, 0.03356),
        LmsPoint(12.0, 1.0, 74.0, 0.03417),
        LmsPoint(18.0, 1.0, 80.7, 0.03539),
        LmsPoint(24.0, 1.0, 85.5, 0.03750),
        LmsPoint(36.0, 0.85, 94.1, 0.03940),
        LmsPoint(48.0, 0.75, 101.6, 0.04100),
        LmsPoint(60.0, 0.68, 108.4, 0.04220),
        LmsPoint(72.0, 0.64, 115.1, 0.04300),
        LmsPoint(84.0, 0.62, 121.3, 0.04370),
        LmsPoint(96.0, 0.60, 127.4, 0.04450),
        LmsPoint(108.0, 0.56, 133.3, 0.04560),
        LmsPoint(120.0, 0.50, 138.6, 0.04680),
        LmsPoint(132.0, 0.45, 144.8, 0.04780),
        LmsPoint(144.0, 0.42, 151.2, 0.04650),
        LmsPoint(156.0, 0.45, 157.1, 0.04350),
        LmsPoint(168.0, 0.50, 160.4, 0.04100),
        LmsPoint(180.0, 0.55, 161.8, 0.03980),
        LmsPoint(192.0, 0.58, 162.5, 0.03920),
        LmsPoint(204.0, 0.60, 162.9, 0.03900),
        LmsPoint(216.0, 0.62, 163.1, 0.03890)
    )

    // Weight-for-age in kg (WHO 0-24m, CDC 24-216m)
    private val weightBoys = listOf(
        LmsPoint(0.0, 0.3487, 3.346, 0.1460),
        LmsPoint(3.0, 0.1738, 6.376, 0.1173),
        LmsPoint(6.0, 0.1395, 7.934, 0.1096),
        LmsPoint(9.0, 0.0820, 8.901, 0.1078),
        LmsPoint(12.0, 0.0005, 9.648, 0.1082),
        LmsPoint(18.0, -0.1190, 10.94, 0.1105),
        LmsPoint(24.0, -0.20, 12.6, 0.114),
        LmsPoint(36.0, -0.30, 14.3, 0.120),
        LmsPoint(48.0, -0.42, 16.3, 0.126),
        LmsPoint(60.0, -0.55, 18.4, 0.134),
        LmsPoint(72.0, -0.68, 20.7, 0.144),
        LmsPoint(84.0, -0.78, 23.1, 0.155),
        LmsPoint(96.0, -0.85, 25.6, 0.168),
        LmsPoint(108.0, -0.88, 28.6, 0.181),
        LmsPoint(120.0, -0.88, 32.0, 0.193),
        LmsPoint(132.0, -0.85, 35.6, 0.202),
        LmsPoint(144.0, -0.80, 39.9, 0.205),
        LmsPoint(156.0, -0.75, 45.3, 0.202),
        LmsPoint(168.0, -0.72, 50.8, 0.194),
        LmsPoint(180.0, -0.70, 56.0, 0.183),
        LmsPoint(192.0, -0.70, 60.8, 0.172),
        LmsPoint(204.0, -0.72, 64.4, 0.163),
        LmsPoint(216.0, -0.75, 66.9, 0.157)
    )

    private val weightGirls = listOf(
        LmsPoint(0.0, 0.3809, 3.232, 0.1417),
        LmsPoint(3.0, 0.0702, 5.846, 0.1262),
        LmsPoint(6.0, -0.0756, 7.297, 0.1220),
        LmsPoint(9.0, -0.1620, 8.225, 0.1208),
        LmsPoint(12.0, -0.2200, 8.948, 0.1211),
        LmsPoint(18.0, -0.2850, 10.23, 0.1228),
        LmsPoint(24.0, -0.35, 12.1, 0.122),
        LmsPoint(36.0, -0.45, 13.9, 0.126),
        LmsPoint(48.0, -0.56, 15.9, 0.133),
        LmsPoint(60.0, -0.68, 17.9, 0.142),
        LmsPoint(72.0, -0.78, 20.2, 0.154),
        LmsPoint(84.0, -0.85, 22.8, 0.168),
        LmsPoint(96.0, -0.90, 25.6, 0.181),
        LmsPoint(108.0, -0.92, 28.8, 0.193),
        LmsPoint(120.0, -0.92, 32.5, 0.201),
        LmsPoint(132.0, -0.90, 36.9, 0.203),
        LmsPoint(144.0, -0.88, 41.5, 0.199),
        LmsPoint(156.0, -0.88, 45.8, 0.190),
        LmsPoint(168.0, -0.90, 49.4, 0.180),
        LmsPoint(180.0, -0.92, 52.1, 0.172),
        LmsPoint(192.0, -0.95, 53.9, 0.166),
        LmsPoint(204.0, -0.98, 55.1, 0.162),
        LmsPoint(216.0, -1.00, 56.2, 0.159)
    )

    private val heightCombined: List<LmsPoint> by lazy { averageTables(heightBoys, heightGirls) }
    private val weightCombined: List<LmsPoint> by lazy { averageTables(weightBoys, weightGirls) }

    fun ageInMonths(birthDate: LocalDate, onDate: LocalDate): Double {
        val days = ChronoUnit.DAYS.between(birthDate, onDate)
        return days / DAYS_PER_MONTH
    }

    fun calculateHeightPercentile(
        heightIn: Double,
        birthDate: LocalDate,
        measuredDate: LocalDate,
        sex: BiologicalSex
    ): PercentileResult? {
        if (heightIn <= 0.0) return null
        val ageMonths = ageInMonths(birthDate, measuredDate)
        return calculatePercentile(
            valueMetric = heightIn * INCHES_TO_CM,
            ageMonths = ageMonths,
            sex = sex,
            metric = GrowthMetric.HEIGHT
        )
    }

    fun calculateWeightPercentile(
        weightLb: Double,
        birthDate: LocalDate,
        measuredDate: LocalDate,
        sex: BiologicalSex
    ): PercentileResult? {
        if (weightLb <= 0.0) return null
        val ageMonths = ageInMonths(birthDate, measuredDate)
        return calculatePercentile(
            valueMetric = weightLb * POUNDS_TO_KG,
            ageMonths = ageMonths,
            sex = sex,
            metric = GrowthMetric.WEIGHT
        )
    }

    /**
     * Returns reference curve value in Imperial units (inches for HEIGHT, pounds for WEIGHT)
     * at a given age in months and z-score (e.g. -1.2816 for 10th, 0.0 for 50th, +1.2816 for 90th).
     */
    fun referenceImperialValueAtZ(
        ageMonths: Double,
        sex: BiologicalSex,
        metric: GrowthMetric,
        zScore: Double
    ): Double? {
        if (ageMonths < 0.0 || ageMonths > 216.0) return null
        val lms = interpolateLms(tableFor(sex, metric), ageMonths) ?: return null
        val metricValue = if (abs(lms.l) < 1e-6) {
            lms.m * exp(lms.s * zScore)
        } else {
            val inner = 1.0 + lms.l * lms.s * zScore
            if (inner <= 0.0) return null
            lms.m * inner.pow(1.0 / lms.l)
        }
        return when (metric) {
            GrowthMetric.HEIGHT -> metricValue / INCHES_TO_CM
            GrowthMetric.WEIGHT -> metricValue / POUNDS_TO_KG
        }
    }

    private fun calculatePercentile(
        valueMetric: Double,
        ageMonths: Double,
        sex: BiologicalSex,
        metric: GrowthMetric
    ): PercentileResult? {
        if (valueMetric <= 0.0 || ageMonths < 0.0 || ageMonths > 216.0) return null
        val lms = interpolateLms(tableFor(sex, metric), ageMonths) ?: return null
        val z = if (abs(lms.l) < 1e-6) {
            ln(valueMetric / lms.m) / lms.s
        } else {
            ((valueMetric / lms.m).pow(lms.l) - 1.0) / (lms.l * lms.s)
        }
        val percentile = (normalCdf(z) * 100.0).coerceIn(0.0, 100.0)
        return PercentileResult(percentile = percentile, zScore = z)
    }

    private fun tableFor(sex: BiologicalSex, metric: GrowthMetric): List<LmsPoint> {
        return when (metric) {
            GrowthMetric.HEIGHT -> when (sex) {
                BiologicalSex.MALE -> heightBoys
                BiologicalSex.FEMALE -> heightGirls
                BiologicalSex.UNSPECIFIED -> heightCombined
            }
            GrowthMetric.WEIGHT -> when (sex) {
                BiologicalSex.MALE -> weightBoys
                BiologicalSex.FEMALE -> weightGirls
                BiologicalSex.UNSPECIFIED -> weightCombined
            }
        }
    }

    private fun averageTables(a: List<LmsPoint>, b: List<LmsPoint>): List<LmsPoint> {
        return a.zip(b).map { (p1, p2) ->
            LmsPoint(
                ageMonths = p1.ageMonths,
                l = (p1.l + p2.l) / 2.0,
                m = (p1.m + p2.m) / 2.0,
                s = (p1.s + p2.s) / 2.0
            )
        }
    }

    private fun interpolateLms(table: List<LmsPoint>, ageMonths: Double): LmsPoint? {
        if (table.isEmpty()) return null
        if (ageMonths <= table.first().ageMonths) return table.first()
        if (ageMonths >= table.last().ageMonths) return table.last()

        for (i in 0 until table.lastIndex) {
            val lo = table[i]
            val hi = table[i + 1]
            if (ageMonths in lo.ageMonths..hi.ageMonths) {
                val span = hi.ageMonths - lo.ageMonths
                val t = if (span <= 0.0) 0.0 else (ageMonths - lo.ageMonths) / span
                return LmsPoint(
                    ageMonths = ageMonths,
                    l = lo.l + (hi.l - lo.l) * t,
                    m = lo.m + (hi.m - lo.m) * t,
                    s = lo.s + (hi.s - lo.s) * t
                )
            }
        }
        return table.last()
    }

    // Standard normal CDF using Abramowitz & Stegun 7.1.26 (error < 1.5e-7)
    private fun normalCdf(z: Double): Double {
        val x = z / sqrt(2.0)
        val sign = if (x < 0.0) -1.0 else 1.0
        val ax = abs(x)
        val t = 1.0 / (1.0 + 0.3275911 * ax)
        val poly = (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t
        val erf = sign * (1.0 - poly * exp(-ax * ax))
        return 0.5 * (1.0 + erf)
    }
}
