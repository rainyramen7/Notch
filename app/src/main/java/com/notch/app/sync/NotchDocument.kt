package com.notch.app.sync

import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.domain.SnapshotBuilder
import com.notch.app.domain.UnitFormatter
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

/**
 * Self-documenting, human-readable JSON schema for notch.json.
 * Stored directly in Google Drive and used for manual exports/imports
 * as well as future macOS companion compatibility.
 */
@Serializable
data class NotchDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val app: String = "Notch",
    val canonicalUnits: String = "imperial",
    val updatedAtIso: String,
    val updatedAtEpochMs: Long,
    val exportedByDeviceId: String = "",
    // Read-only convenience overview regenerated on every save so opening notch.json
    // directly in Google Drive or TextEdit shows current sizes at a glance.
    val latestSummary: List<ChildSummaryDto> = emptyList(),
    val children: List<ChildDto> = emptyList(),
    val entries: List<EntryDto> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class ChildSummaryDto(
    val name: String,
    val birthDate: String,
    val age: String,
    val height: String? = null,
    val approxHeightPercentile: String? = null,
    val weight: String? = null,
    val approxWeightPercentile: String? = null,
    val inseam: String? = null,
    val clothingSize: String? = null,
    val recommendedClothingSize: String? = null,
    val shoeSize: String? = null,
    val nextPurchase: String? = null,
    val alerts: List<String> = emptyList()
)

@Serializable
data class ChildDto(
    val id: String,
    val name: String,
    val birthDateIso: String,
    val sex: String = "UNSPECIFIED",
    val snoozedClothingUntilIso: String? = null,
    val snoozedShoeUntilIso: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val updatedAtIso: String = Instant.ofEpochMilli(updatedAtEpochMs).toString(),
    val deletedAtEpochMs: Long? = null
)

@Serializable
data class EntryDto(
    val id: String,
    val childId: String,
    val dateIso: String,
    val heightIn: Double? = null,
    val weightLb: Double? = null,
    val inseamIn: Double? = null,
    val clothingSize: String? = null,
    val clothingSizeAuto: Boolean = false,
    val shoeSize: String? = null,
    val note: String? = null,
    val nextPurchaseSpec: String? = null,
    val nextPurchaseCompleted: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val updatedAtIso: String = Instant.ofEpochMilli(updatedAtEpochMs).toString(),
    val deletedAtEpochMs: Long? = null
)

@OptIn(ExperimentalSerializationApi::class)
object NotchJsonCodec {

    val json: Json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun encode(
        children: List<ChildEntity>,
        entries: List<EntryEntity>,
        deviceId: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now()
    ): String {
        val activeChildren = children
            .filter { it.deletedAtEpochMs == null }
            .sortedBy { it.name.lowercase() }
        val entriesByChild = entries.groupBy { it.childId }

        val summaries = activeChildren.map { child ->
            val snap = SnapshotBuilder.build(child, entriesByChild[child.id].orEmpty(), today)
            ChildSummaryDto(
                name = child.name,
                birthDate = child.birthDateIso,
                age = snap.ageDisplay,
                height = snap.latestHeight?.let { UnitFormatter.formatHeight(it.value, UnitSystem.IMPERIAL) },
                approxHeightPercentile = snap.latestHeight?.percentile?.formatted(),
                weight = snap.latestWeight?.let { UnitFormatter.formatWeight(it.value, UnitSystem.IMPERIAL) },
                approxWeightPercentile = snap.latestWeight?.percentile?.formatted(),
                inseam = snap.latestInseam?.let { UnitFormatter.formatInseam(it.value, UnitSystem.IMPERIAL) },
                clothingSize = snap.latestClothing?.value,
                recommendedClothingSize = snap.recommendedClothing?.recommendedSize,
                shoeSize = snap.latestShoe?.value,
                nextPurchase = snap.activeNextPurchase?.spec,
                alerts = snap.alerts.map { "${it.title}: ${it.detail}" }
            )
        }

        val doc = NotchDocument(
            schemaVersion = NotchDocument.CURRENT_SCHEMA_VERSION,
            updatedAtIso = Instant.ofEpochMilli(nowEpochMs).toString(),
            updatedAtEpochMs = nowEpochMs,
            exportedByDeviceId = deviceId,
            latestSummary = summaries,
            children = children.sortedBy { it.id }.map { it.toDto() },
            entries = entries.sortedWith(compareByDescending<EntryEntity> { it.dateIso }.thenBy { it.id }).map { it.toDto() }
        )
        return json.encodeToString(doc)
    }

    fun decode(rawJson: String): NotchDocument {
        return json.decodeFromString(NotchDocument.serializer(), rawJson)
    }
}

fun ChildEntity.toDto(): ChildDto = ChildDto(
    id = id,
    name = name,
    birthDateIso = birthDateIso,
    sex = sex,
    snoozedClothingUntilIso = snoozedClothingUntilIso,
    snoozedShoeUntilIso = snoozedShoeUntilIso,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    updatedAtIso = Instant.ofEpochMilli(updatedAtEpochMs).toString(),
    deletedAtEpochMs = deletedAtEpochMs
)

fun ChildDto.toEntity(): ChildEntity = ChildEntity(
    id = id,
    name = name,
    birthDateIso = birthDateIso,
    sex = sex,
    snoozedClothingUntilIso = snoozedClothingUntilIso,
    snoozedShoeUntilIso = snoozedShoeUntilIso,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    deletedAtEpochMs = deletedAtEpochMs
)

fun EntryEntity.toDto(): EntryDto = EntryDto(
    id = id,
    childId = childId,
    dateIso = dateIso,
    heightIn = heightIn,
    weightLb = weightLb,
    inseamIn = inseamIn,
    clothingSize = clothingSize,
    clothingSizeAuto = clothingSizeAuto,
    shoeSize = shoeSize,
    note = note,
    nextPurchaseSpec = nextPurchaseSpec,
    nextPurchaseCompleted = nextPurchaseCompleted,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    updatedAtIso = Instant.ofEpochMilli(updatedAtEpochMs).toString(),
    deletedAtEpochMs = deletedAtEpochMs
)

fun EntryDto.toEntity(): EntryEntity = EntryEntity(
    id = id,
    childId = childId,
    dateIso = dateIso,
    heightIn = heightIn,
    weightLb = weightLb,
    inseamIn = inseamIn,
    clothingSize = clothingSize,
    clothingSizeAuto = clothingSizeAuto,
    shoeSize = shoeSize,
    note = note,
    nextPurchaseSpec = nextPurchaseSpec,
    nextPurchaseCompleted = nextPurchaseCompleted,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    deletedAtEpochMs = deletedAtEpochMs
)
