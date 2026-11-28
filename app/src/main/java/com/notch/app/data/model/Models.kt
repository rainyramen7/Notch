package com.notch.app.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class BiologicalSex(val storageValue: String, val displayLabel: String) {
    UNSPECIFIED("UNSPECIFIED", "Not specified (combined)"),
    FEMALE("FEMALE", "Girl"),
    MALE("MALE", "Boy");

    companion object {
        fun fromStorage(raw: String?): BiologicalSex =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: UNSPECIFIED
    }
}

enum class UnitSystem(val storageValue: String, val displayLabel: String) {
    IMPERIAL("imperial", "Imperial (in, lb)"),
    METRIC("metric", "Metric (cm, kg)");

    companion object {
        fun fromStorage(raw: String?): UnitSystem =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: IMPERIAL
    }
}

@Entity(tableName = "children")
data class ChildEntity(
    @PrimaryKey val id: String,
    val name: String,
    val birthDateIso: String,
    val sex: String = BiologicalSex.UNSPECIFIED.storageValue,
    val snoozedClothingUntilIso: String? = null,
    val snoozedShoeUntilIso: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val deletedAtEpochMs: Long? = null
) {
    val biologicalSex: BiologicalSex
        get() = BiologicalSex.fromStorage(sex)
}

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = ChildEntity::class,
            parentColumns = ["id"],
            childColumns = ["childId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["childId"]),
        Index(value = ["dateIso"])
    ]
)
data class EntryEntity(
    @PrimaryKey val id: String,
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
    val deletedAtEpochMs: Long? = null
)
