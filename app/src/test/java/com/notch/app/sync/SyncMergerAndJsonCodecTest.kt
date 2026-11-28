package com.notch.app.sync

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SyncMergerAndJsonCodecTest {

    @Test
    fun mergesConcurrentOfflineEditsFromTwoParentsWithoutDataLoss() {
        val child = ChildEntity(
            id = "c1",
            name = "Child A",
            birthDateIso = "2022-03-15",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L
        )
        val parentAEntry = EntryEntity(
            id = "e-parent-a",
            childId = "c1",
            dateIso = "2026-11-20",
            heightIn = 42.0,
            clothingSize = "5T",
            clothingSizeAuto = true,
            createdAtEpochMs = 2000L,
            updatedAtEpochMs = 2000L
        )
        val parentBEntry = EntryEntity(
            id = "e-parent-b",
            childId = "c1",
            dateIso = "2026-11-21",
            shoeSize = "11C",
            nextPurchaseSpec = "Rain boots size 12C, max $35",
            createdAtEpochMs = 3000L,
            updatedAtEpochMs = 3000L
        )

        val result = SyncMerger.merge(
            localChildren = listOf(child),
            localEntries = listOf(parentAEntry),
            remoteChildren = listOf(child),
            remoteEntries = listOf(parentBEntry)
        )

        assertTrue(result.localChanged)
        assertTrue(result.remoteNeedsUpload)
        assertEquals(2, result.mergedEntries.size)
        assertEquals(1, result.entriesPulled)
    }

    @Test
    fun newerTimestampWinsOnSameEntryAndPropagatesTombstone() {
        val child = ChildEntity(
            id = "c1",
            name = "Child A",
            birthDateIso = "2022-03-15",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L
        )
        val olderLocal = EntryEntity(
            id = "e1",
            childId = "c1",
            dateIso = "2026-11-20",
            shoeSize = "10C",
            createdAtEpochMs = 2000L,
            updatedAtEpochMs = 2000L
        )
        val newerRemoteDeleted = olderLocal.copy(
            updatedAtEpochMs = 5000L,
            deletedAtEpochMs = 5000L
        )

        val result = SyncMerger.merge(
            localChildren = listOf(child),
            localEntries = listOf(olderLocal),
            remoteChildren = listOf(child),
            remoteEntries = listOf(newerRemoteDeleted)
        )

        assertTrue(result.localChanged)
        assertNotNull(result.mergedEntries.single().deletedAtEpochMs)
    }

    @Test
    fun jsonCodecRoundTripsAndIncludesHumanReadableSummary() {
        val child = ChildEntity(
            id = "c1",
            name = "Child A",
            birthDateIso = "2022-03-15",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L
        )
        val entry = EntryEntity(
            id = "e1",
            childId = "c1",
            dateIso = "2026-11-20",
            heightIn = 42.5,
            weightLb = 39.0,
            clothingSize = "5T",
            clothingSizeAuto = true,
            shoeSize = "11C",
            nextPurchaseSpec = "Snow pants size 5T, max $40",
            createdAtEpochMs = 2000L,
            updatedAtEpochMs = 2000L
        )

        val encoded = NotchJsonCodec.encode(
            children = listOf(child),
            entries = listOf(entry),
            deviceId = "test-device",
            nowEpochMs = 1795000000000L,
            today = LocalDate.of(2026, 11, 27)
        )

        // Ensure human-readable fields are visible in pretty JSON
        assertTrue(encoded.contains("\"latestSummary\""))
        assertTrue(encoded.contains("\"approxHeightPercentile\""))
        assertTrue(encoded.contains("\"recommendedClothingSize\""))

        val decoded = NotchJsonCodec.decode(encoded)
        assertEquals(1, decoded.schemaVersion)
        assertEquals(1, decoded.children.size)
        assertEquals(1, decoded.entries.size)
        assertEquals(42.5, decoded.entries.single().heightIn!!, 0.001)
        assertEquals("5T", decoded.latestSummary.single().recommendedClothingSize)
    }
}
