package com.notch.app.domain

data class ClothingSizeBand(
    val order: Int,
    val label: String,
    val minHeightIn: Double,
    val maxHeightIn: Double,
    val minWeightLb: Double,
    val maxWeightLb: Double,
    val aliases: Set<String> = emptySet()
)

data class SizeRecommendation(
    val recommendedSize: String,
    val order: Int,
    val basis: String,
    val bandProgress: Float, // 0f..1f through the band (high = nearing next size)
    val nextSize: String?
)

/**
 * Approximates US children's clothing sizes from height (inches) and/or weight (pounds),
 * aligned with standard US pediatric/apparel sizing charts (NB through Youth XL).
 */
object ClothingSizeEstimator {

    val bands: List<ClothingSizeBand> = listOf(
        ClothingSizeBand(0, "NB", 0.0, 21.5, 0.0, 9.0, setOf("newborn", "nb")),
        ClothingSizeBand(1, "0-3M", 21.5, 24.0, 9.0, 12.5, setOf("0-3m", "3m", "0-3")),
        ClothingSizeBand(2, "3-6M", 24.0, 26.5, 12.5, 16.5, setOf("3-6m", "6m", "3-6")),
        ClothingSizeBand(3, "6-9M", 26.5, 28.5, 16.5, 20.5, setOf("6-9m", "9m", "6-9")),
        ClothingSizeBand(4, "9-12M", 28.5, 30.5, 20.5, 24.5, setOf("9-12m", "12m", "9-12")),
        ClothingSizeBand(5, "12-18M", 30.5, 32.5, 24.5, 27.5, setOf("12-18m", "18m", "12-18")),
        ClothingSizeBand(6, "18-24M", 32.5, 34.0, 27.5, 30.0, setOf("18-24m", "24m", "18-24")),
        ClothingSizeBand(7, "2T", 33.5, 36.5, 27.0, 32.0, setOf("2t", "2")),
        ClothingSizeBand(8, "3T", 36.5, 39.0, 32.0, 35.5, setOf("3t", "3")),
        ClothingSizeBand(9, "4T", 39.0, 42.0, 35.5, 40.0, setOf("4t")),
        ClothingSizeBand(10, "5T", 42.0, 45.0, 40.0, 45.0, setOf("5t", "xs", "xs (4-5)", "4-5", "5")),
        ClothingSizeBand(11, "S (6-7)", 45.0, 50.0, 45.0, 58.0, setOf("s", "s (6-7)", "6", "6x", "7", "6-7", "6x/7")),
        ClothingSizeBand(12, "M (8-10)", 50.0, 55.5, 58.0, 76.0, setOf("m", "m (8-10)", "8", "10", "8-10")),
        ClothingSizeBand(13, "L (10-12)", 55.5, 60.5, 76.0, 96.0, setOf("l", "l (10-12)", "12", "10-12", "12-14")),
        ClothingSizeBand(14, "XL (14-16)", 60.5, 66.0, 96.0, 125.0, setOf("xl", "xl (14-16)", "14", "16", "14-16"))
    )

    val quickClothingChips: List<String> = listOf(
        "0-3M", "6-9M", "12-18M", "18-24M", "2T", "3T", "4T", "5T", "S (6-7)", "M (8-10)", "L (10-12)"
    )

    val quickShoeChips: List<String> = listOf(
        "4C", "5C", "6C", "7C", "8C", "9C", "10C", "11C", "12C", "13C", "1Y", "2Y", "3Y", "4Y"
    )

    fun estimate(heightIn: Double?, weightLb: Double?): SizeRecommendation? {
        val validHeight = heightIn?.takeIf { it > 0.0 }
        val validWeight = weightLb?.takeIf { it > 0.0 }
        if (validHeight == null && validWeight == null) return null

        val heightBand = validHeight?.let { matchByHeight(it) }
        val weightBand = validWeight?.let { matchByWeight(it) }

        val chosen: ClothingSizeBand
        val basis: String

        when {
            heightBand != null && weightBand != null -> {
                if (heightBand.order > weightBand.order) {
                    chosen = heightBand
                    basis = "By height (${heightBand.label}; weight fits ${weightBand.label})"
                } else if (weightBand.order > heightBand.order) {
                    chosen = weightBand
                    basis = "By weight (${weightBand.label}; height fits ${heightBand.label})"
                } else {
                    chosen = heightBand
                    basis = "Height & weight"
                }
            }
            heightBand != null -> {
                chosen = heightBand
                basis = "From height"
            }
            else -> {
                chosen = weightBand!!
                basis = "From weight"
            }
        }

        val heightProgress = validHeight?.let { progressInBand(it, chosen.minHeightIn, chosen.maxHeightIn) }
        val weightProgress = validWeight?.let { progressInBand(it, chosen.minWeightLb, chosen.maxWeightLb) }
        val progress = listOfNotNull(heightProgress, weightProgress).maxOrNull() ?: 0.5f
        val nextSize = bands.firstOrNull { it.order == chosen.order + 1 }?.label

        return SizeRecommendation(
            recommendedSize = chosen.label,
            order = chosen.order,
            basis = basis,
            bandProgress = progress.coerceIn(0f, 1f),
            nextSize = nextSize
        )
    }

    /**
     * Resolves a user-entered US clothing size string to an ordinal index so we can
     * compare logged size vs. recommended size. Returns null for unrecognized custom labels.
     */
    fun parseSizeOrder(rawSize: String?): Int? {
        val normalized = rawSize?.trim()?.lowercase()?.replace(Regex("\\s+"), " ") ?: return null
        if (normalized.isEmpty()) return null

        bands.firstOrNull { band ->
            band.label.lowercase() == normalized || band.aliases.contains(normalized)
        }?.let { return it.order }

        // Handle plain numeric kids sizes like "4", "6", "7", "8", "10", "12", "14"
        val digits = normalized.removeSuffix("t").toIntOrNull()
        if (digits != null) {
            return when {
                normalized.endsWith("t") && digits in 2..5 -> 5 + digits // 2T->7, 3T->8, 4T->9, 5T->10
                digits == 2 -> 7
                digits == 3 -> 8
                digits == 4 -> 9
                digits == 5 -> 10
                digits in 6..7 -> 11
                digits in 8..10 -> 12
                digits in 11..12 -> 13
                digits in 13..16 -> 14
                else -> null
            }
        }
        return null
    }

    private fun matchByHeight(heightIn: Double): ClothingSizeBand {
        // For toddler overlap (18-24M vs 2T), prefer 2T once >= 34 in
        for (band in bands) {
            if (heightIn < band.maxHeightIn) {
                return band
            }
        }
        return bands.last()
    }

    private fun matchByWeight(weightLb: Double): ClothingSizeBand {
        for (band in bands) {
            if (weightLb < band.maxWeightLb) {
                return band
            }
        }
        return bands.last()
    }

    private fun progressInBand(value: Double, min: Double, max: Double): Float {
        val span = max - min
        if (span <= 0.0) return 0.5f
        return ((value - min) / span).toFloat().coerceIn(0f, 1f)
    }
}
