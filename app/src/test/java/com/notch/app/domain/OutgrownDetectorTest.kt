package com.notch.app.domain

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OutgrownDetectorTest {

    private fun sampleChild(
        birthDateIso: String = "2022-05-01",
        snoozedClothingUntilIso: String? = null,
        snoozedShoeUntilIso: String? = null
    ) = ChildEntity(
        id = "child-1",
        name = "Sample",
        birthDateIso = birthDateIso,
        snoozedClothingUntilIso = snoozedClothingUntilIso,
        snoozedShoeUntilIso = snoozedShoeUntilIso,
        createdAtEpochMs = 1000L,
        updatedAtEpochMs = 1000L
    )

    @Test
    fun flagsClothingWhenHeightRecommendsLargerSizeThanLogged() {
        val today = LocalDate.of(2026, 11, 1)
        val entries = listOf(
            EntryEntity(
                id = "e1",
                childId = "child-1",
                dateIso = "2026-10-15",
                heightIn = 43.2, // recommends 5T
                weightLb = 41.0,
                clothingSize = "4T",
                createdAtEpochMs = 2000L,
                updatedAtEpochMs = 2000L
            )
        )

        val alerts = OutgrownDetector.detectAlerts(sampleChild(), entries, today)
        assertTrue(alerts.any { it.category == AlertCategory.CLOTHING && it.detail.contains("5T") })
    }

    @Test
    fun flagsStaleShoesForToddler() {
        val today = LocalDate.of(2026, 11, 1)
        val entries = listOf(
            EntryEntity(
                id = "e1",
                childId = "child-1",
                dateIso = "2026-05-01", // 6 months ago for a 3-year-old
                shoeSize = "9C",
                createdAtEpochMs = 2000L,
                updatedAtEpochMs = 2000L
            )
        )

        val alerts = OutgrownDetector.detectAlerts(
            sampleChild(birthDateIso = "2023-06-01"),
            entries,
            today
        )
        assertTrue(alerts.any { it.category == AlertCategory.SHOES })
    }

    @Test
    fun respectsSnoozeDate() {
        val today = LocalDate.of(2026, 11, 1)
        val entries = listOf(
            EntryEntity(
                id = "e1",
                childId = "child-1",
                dateIso = "2026-10-15",
                heightIn = 43.5,
                clothingSize = "4T",
                createdAtEpochMs = 2000L,
                updatedAtEpochMs = 2000L
            )
        )

        val alerts = OutgrownDetector.detectAlerts(
            sampleChild(snoozedClothingUntilIso = "2026-12-01"),
            entries,
            today
        )
        assertTrue(alerts.none { it.category == AlertCategory.CLOTHING })
    }
}
