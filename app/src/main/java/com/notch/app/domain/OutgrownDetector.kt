package com.notch.app.domain

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class AlertCategory {
    CLOTHING,
    SHOES
}

data class OutgrownAlert(
    val category: AlertCategory,
    val title: String,
    val detail: String
)

object OutgrownDetector {

    fun detectAlerts(
        child: ChildEntity,
        entries: List<EntryEntity>,
        today: LocalDate = LocalDate.now()
    ): List<OutgrownAlert> {
        val active = entries
            .filter { it.deletedAtEpochMs == null }
            .sortedWith(compareByDescending<EntryEntity> { it.dateIso }.thenByDescending { it.createdAtEpochMs })
        if (active.isEmpty()) return emptyList()

        val birthDate = runCatching { LocalDate.parse(child.birthDateIso) }.getOrNull() ?: today
        val ageYears = (ChronoUnit.DAYS.between(birthDate, today) / 365.25).coerceAtLeast(0.0)

        val alerts = mutableListOf<OutgrownAlert>()

        val clothingSnoozed = child.snoozedClothingUntilIso
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.isAfter(today) == true

        val shoeSnoozed = child.snoozedShoeUntilIso
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.isAfter(today) == true

        val latestHeightEntry = active.firstOrNull { it.heightIn != null }
        val latestWeightEntry = active.firstOrNull { it.weightLb != null }
        val latestInseamEntry = active.firstOrNull { it.inseamIn != null }
        val latestClothingEntry = active.firstOrNull { !it.clothingSize.isNullOrBlank() }
        val latestShoeEntry = active.firstOrNull { !it.shoeSize.isNullOrBlank() }

        val recommendation = ClothingSizeEstimator.estimate(
            heightIn = latestHeightEntry?.heightIn,
            weightLb = latestWeightEntry?.weightLb
        )

        // --- Clothing alert ---
        if (!clothingSnoozed && latestClothingEntry != null) {
            val loggedSize = latestClothingEntry.clothingSize!!.trim()
            val loggedOrder = ClothingSizeEstimator.parseSizeOrder(loggedSize)
            val loggedDate = runCatching { LocalDate.parse(latestClothingEntry.dateIso) }.getOrNull() ?: today
            val monthsSinceLogged = ChronoUnit.DAYS.between(loggedDate, today) / 30.4375

            // 1. Recommended size strictly larger than logged size
            if (recommendation != null && loggedOrder != null && recommendation.order > loggedOrder) {
                alerts += OutgrownAlert(
                    category = AlertCategory.CLOTHING,
                    title = "Clothes likely outgrown",
                    detail = "Height/weight suggests ${recommendation.recommendedSize} (logged: $loggedSize)"
                )
            } else {
                // 2. Significant height or inseam jump since clothing size was logged
                val heightAtClothing = active
                    .filter { it.heightIn != null && it.dateIso <= latestClothingEntry.dateIso }
                    .maxByOrNull { it.dateIso }
                    ?.heightIn
                val heightDelta = if (latestHeightEntry?.heightIn != null && heightAtClothing != null) {
                    latestHeightEntry.heightIn - heightAtClothing
                } else {
                    0.0
                }

                val inseamAtClothing = active
                    .filter { it.inseamIn != null && it.dateIso <= latestClothingEntry.dateIso }
                    .maxByOrNull { it.dateIso }
                    ?.inseamIn
                val inseamDelta = if (latestInseamEntry?.inseamIn != null && inseamAtClothing != null) {
                    latestInseamEntry.inseamIn - inseamAtClothing
                } else {
                    0.0
                }

                val staleThresholdMonths = when {
                    ageYears < 2.0 -> 3.0
                    ageYears < 5.0 -> 5.0
                    else -> 8.0
                }

                when {
                    heightDelta >= 1.75 -> {
                        alerts += OutgrownAlert(
                            category = AlertCategory.CLOTHING,
                            title = "Check clothing fit",
                            detail = "Grew +${"%.1f".format(heightDelta)} in since $loggedSize was logged"
                        )
                    }
                    inseamDelta >= 1.0 -> {
                        alerts += OutgrownAlert(
                            category = AlertCategory.CLOTHING,
                            title = "Check pants & inseam",
                            detail = "Inseam grew +${"%.1f".format(inseamDelta)} in since $loggedSize was logged"
                        )
                    }
                    recommendation != null &&
                        loggedOrder != null &&
                        recommendation.order == loggedOrder &&
                        recommendation.bandProgress >= 0.85f &&
                        recommendation.nextSize != null -> {
                        alerts += OutgrownAlert(
                            category = AlertCategory.CLOTHING,
                            title = "Nearing next clothing size",
                            detail = "Top of $loggedSize range — next up: ${recommendation.nextSize}"
                        )
                    }
                    monthsSinceLogged >= staleThresholdMonths -> {
                        val wholeMonths = monthsSinceLogged.toInt().coerceAtLeast(1)
                        alerts += OutgrownAlert(
                            category = AlertCategory.CLOTHING,
                            title = "Check clothing fit",
                            detail = "$loggedSize logged $wholeMonths mo ago"
                        )
                    }
                }
            }
        }

        // --- Shoe alert ---
        if (!shoeSnoozed && latestShoeEntry != null) {
            val shoeSize = latestShoeEntry.shoeSize!!.trim()
            val shoeDate = runCatching { LocalDate.parse(latestShoeEntry.dateIso) }.getOrNull() ?: today
            val monthsSinceShoe = ChronoUnit.DAYS.between(shoeDate, today) / 30.4375

            val heightAtShoe = active
                .filter { it.heightIn != null && it.dateIso <= latestShoeEntry.dateIso }
                .maxByOrNull { it.dateIso }
                ?.heightIn
            val heightDeltaSinceShoe = if (latestHeightEntry?.heightIn != null && heightAtShoe != null) {
                latestHeightEntry.heightIn - heightAtShoe
            } else {
                0.0
            }

            val shoeStaleMonths = when {
                ageYears < 2.0 -> 3.0
                ageYears < 4.0 -> 4.0
                ageYears < 8.0 -> 6.0
                else -> 8.0
            }

            when {
                heightDeltaSinceShoe >= 2.0 -> {
                    alerts += OutgrownAlert(
                        category = AlertCategory.SHOES,
                        title = "Check shoe fit",
                        detail = "Grew +${"%.1f".format(heightDeltaSinceShoe)} in since shoes $shoeSize were logged"
                    )
                }
                monthsSinceShoe >= shoeStaleMonths -> {
                    val wholeMonths = monthsSinceShoe.toInt().coerceAtLeast(1)
                    alerts += OutgrownAlert(
                        category = AlertCategory.SHOES,
                        title = "Check shoe fit",
                        detail = "Shoes $shoeSize logged $wholeMonths mo ago"
                    )
                }
            }
        }

        return alerts
    }
}
