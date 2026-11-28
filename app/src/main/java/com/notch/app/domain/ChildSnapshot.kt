package com.notch.app.domain

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

data class MetricReading<T>(
    val value: T,
    val dateIso: String,
    val entryId: String,
    val percentile: PercentileResult? = null
)

data class ActiveNextPurchase(
    val entryId: String,
    val spec: String,
    val dateIso: String
)

data class ChildSnapshot(
    val child: ChildEntity,
    val ageDisplay: String,
    val entryCount: Int,
    val latestHeight: MetricReading<Double>? = null,
    val latestWeight: MetricReading<Double>? = null,
    val latestInseam: MetricReading<Double>? = null,
    val latestClothing: MetricReading<String>? = null,
    val latestShoe: MetricReading<String>? = null,
    val recommendedClothing: SizeRecommendation? = null,
    val activeNextPurchase: ActiveNextPurchase? = null,
    val alerts: List<OutgrownAlert> = emptyList()
)

object SnapshotBuilder {

    fun build(
        child: ChildEntity,
        entries: List<EntryEntity>,
        today: LocalDate = LocalDate.now()
    ): ChildSnapshot {
        val active = entries
            .filter { it.deletedAtEpochMs == null }
            .sortedWith(compareByDescending<EntryEntity> { it.dateIso }.thenByDescending { it.createdAtEpochMs })

        val birthDate = runCatching { LocalDate.parse(child.birthDateIso) }.getOrNull() ?: today
        val sex = child.biologicalSex

        val heightEntry = active.firstOrNull { it.heightIn != null }
        val weightEntry = active.firstOrNull { it.weightLb != null }
        val inseamEntry = active.firstOrNull { it.inseamIn != null }
        val clothingEntry = active.firstOrNull { !it.clothingSize.isNullOrBlank() }
        val shoeEntry = active.firstOrNull { !it.shoeSize.isNullOrBlank() }
        val nextBuyEntry = active.firstOrNull {
            !it.nextPurchaseSpec.isNullOrBlank() && !it.nextPurchaseCompleted
        }

        val latestHeight = heightEntry?.let { entry ->
            val entryDate = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: today
            val pct = GrowthPercentileCalculator.calculateHeightPercentile(
                heightIn = entry.heightIn!!,
                birthDate = birthDate,
                measuredDate = entryDate,
                sex = sex
            )
            MetricReading(entry.heightIn, entry.dateIso, entry.id, pct)
        }

        val latestWeight = weightEntry?.let { entry ->
            val entryDate = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: today
            val pct = GrowthPercentileCalculator.calculateWeightPercentile(
                weightLb = entry.weightLb!!,
                birthDate = birthDate,
                measuredDate = entryDate,
                sex = sex
            )
            MetricReading(entry.weightLb, entry.dateIso, entry.id, pct)
        }

        val latestInseam = inseamEntry?.let {
            MetricReading(it.inseamIn!!, it.dateIso, it.id)
        }

        val latestClothing = clothingEntry?.let {
            MetricReading(it.clothingSize!!.trim(), it.dateIso, it.id)
        }

        val latestShoe = shoeEntry?.let {
            MetricReading(it.shoeSize!!.trim(), it.dateIso, it.id)
        }

        val recommended = ClothingSizeEstimator.estimate(
            heightIn = latestHeight?.value,
            weightLb = latestWeight?.value
        )

        val activeNextPurchase = nextBuyEntry?.let {
            ActiveNextPurchase(
                entryId = it.id,
                spec = it.nextPurchaseSpec!!.trim(),
                dateIso = it.dateIso
            )
        }

        val alerts = OutgrownDetector.detectAlerts(child, active, today)

        return ChildSnapshot(
            child = child,
            ageDisplay = UnitFormatter.formatAge(birthDate, today),
            entryCount = active.size,
            latestHeight = latestHeight,
            latestWeight = latestWeight,
            latestInseam = latestInseam,
            latestClothing = latestClothing,
            latestShoe = latestShoe,
            recommendedClothing = recommended,
            activeNextPurchase = activeNextPurchase,
            alerts = alerts
        )
    }
}

object UnitFormatter {

    const val INCHES_TO_CM = 2.54
    const val POUNDS_TO_KG = 0.45359237

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    private val compactDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun formatHeight(heightIn: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> {
                if (heightIn >= 36.0) {
                    val feet = floor(heightIn / 12.0).toInt()
                    val remIn = heightIn - feet * 12.0
                    val roundedIn = (remIn * 10.0).roundToInt() / 10.0
                    val inStr = if (roundedIn % 1.0 == 0.0) "${roundedIn.toInt()}" else "%.1f".format(roundedIn)
                    "$feet' $inStr\" (${formatNumber(heightIn)} in)"
                } else {
                    "${formatNumber(heightIn)} in"
                }
            }
            UnitSystem.METRIC -> "${formatNumber(heightIn * INCHES_TO_CM)} cm"
        }
    }

    fun formatHeightCompact(heightIn: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> "${formatNumber(heightIn)} in"
            UnitSystem.METRIC -> "${formatNumber(heightIn * INCHES_TO_CM)} cm"
        }
    }

    fun formatWeight(weightLb: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> "${formatNumber(weightLb)} lb"
            UnitSystem.METRIC -> "${formatNumber(weightLb * POUNDS_TO_KG)} kg"
        }
    }

    fun formatInseam(inseamIn: Double, unitSystem: UnitSystem): String {
        return when (unitSystem) {
            UnitSystem.IMPERIAL -> "${formatNumber(inseamIn)} in"
            UnitSystem.METRIC -> "${formatNumber(inseamIn * INCHES_TO_CM)} cm"
        }
    }

    fun toDisplayLength(inches: Double, unitSystem: UnitSystem): Double =
        when (unitSystem) {
            UnitSystem.IMPERIAL -> inches
            UnitSystem.METRIC -> inches * INCHES_TO_CM
        }

    fun fromInputLength(input: Double, unitSystem: UnitSystem): Double =
        when (unitSystem) {
            UnitSystem.IMPERIAL -> input
            UnitSystem.METRIC -> input / INCHES_TO_CM
        }

    fun toDisplayWeight(pounds: Double, unitSystem: UnitSystem): Double =
        when (unitSystem) {
            UnitSystem.IMPERIAL -> pounds
            UnitSystem.METRIC -> pounds * POUNDS_TO_KG
        }

    fun fromInputWeight(input: Double, unitSystem: UnitSystem): Double =
        when (unitSystem) {
            UnitSystem.IMPERIAL -> input
            UnitSystem.METRIC -> input / POUNDS_TO_KG
        }

    fun lengthUnitLabel(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.IMPERIAL) "in" else "cm"

    fun weightUnitLabel(unitSystem: UnitSystem): String =
        if (unitSystem == UnitSystem.IMPERIAL) "lb" else "kg"

    fun formatNumber(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else "%.1f".format(Locale.US, rounded)
    }

    fun formatAge(birthDate: LocalDate, onDate: LocalDate = LocalDate.now()): String {
        if (onDate.isBefore(birthDate)) return "Newborn"
        val period = Period.between(birthDate, onDate)
        return when {
            period.years == 0 && period.months == 0 -> {
                val weeks = (period.days / 7).coerceAtLeast(0)
                if (weeks > 0) "${weeks}w" else "${period.days}d"
            }
            period.years == 0 -> "${period.months}m"
            period.months == 0 -> "${period.years}y"
            else -> "${period.years}y ${period.months}m"
        }
    }

    fun formatRelativeDate(dateIso: String, today: LocalDate = LocalDate.now()): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        val days = ChronoUnit.DAYS.between(date, today)
        return when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days < 14L -> "${days}d ago"
            days < 45L -> "${days / 7}w ago"
            days < 365L -> "${(days / 30.4375).roundToInt().coerceAtLeast(1)} mo ago"
            else -> {
                val yrs = (days / 365.25).roundToInt().coerceAtLeast(1)
                "${yrs}y ago"
            }
        }
    }

    fun formatReadableDate(dateIso: String): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        return date.format(shortDateFormatter)
    }

    fun formatCompactDate(dateIso: String): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        return date.format(compactDateFormatter)
    }
}
