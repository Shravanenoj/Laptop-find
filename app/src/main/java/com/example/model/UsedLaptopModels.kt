package com.example.model

enum class UsedConditionGrade(
    val label: String,
    val shortLabel: String,
    val badgeHint: String
) {
    ALL("All Conditions", "All", "Every used & refurbished grade"),
    MINT("Mint / Like-New", "Mint (95%+)", "Almost spotless body · 88%+ battery health"),
    GOOD("Good Used", "Good (85%+)", "Minor desk marks · 80%+ battery health"),
    FAIR("Budget Fair", "Fair (75%+)", "Light outer scuffs · Lowest used price")
}

enum class UsedLaptopSortOption(val label: String) {
    BEST_VALUE("Best Used Value"),
    LOWEST_PRICE("Lowest Price First"),
    HIGHEST_SAVINGS("Biggest % Savings vs New"),
    BEST_BATTERY("Best Battery Health"),
    MOST_FIXABLE("Highest Fixability (1–10)")
}

data class UsedLaptop(
    val id: String,
    val name: String,
    val brand: String,
    val tagline: String,
    val category: LaptopCategory,
    val chipBrand: ChipBrand,
    val chipModel: String,
    val ramGb: Int,
    val ramType: RamType,
    val ramUpgradeable: Boolean,
    val storageGb: Int,
    val storageType: StorageType,
    val storageUpgradeable: Boolean,
    val screenInches: Double,
    val screenSummary: String,
    val graphicsType: GraphicsType,
    val graphicsModel: String,
    val batteryHours: Int,
    val weightKg: Double,
    val os: OsType,
    val durabilityTier: DurabilityTier,
    val durabilityNotes: String,
    val portsSummary: String,
    val conditionGrade: UsedConditionGrade,
    val batteryHealthPercent: Int,
    val warrantyMonths: Int,
    val originalNewPriceInr: Int,
    val releaseYear: Int,
    val userRating: Double,
    val reviewCount: Int,
    val inspectionChecklist: List<String>,
    val offers: List<StoreOffer>
) {
    val fullDisplayName: String
        get() = if (name.startsWith(brand, ignoreCase = true)) name else "$brand $name"

    val formattedStorage: String
        get() = if (storageGb >= 1024) "${storageGb / 1024} TB" else "$storageGb GB"

    val sortedOffers: List<StoreOffer>
        get() = offers.sortedWith(
            compareByDescending<StoreOffer> { it.inStock && it.isRecommendedTrusted }
                .thenBy { it.isScamRisk }
                .thenByDescending { it.inStock }
                .thenBy { it.price }
        )

    val bestTrustedOffer: StoreOffer?
        get() = sortedOffers.firstOrNull { it.inStock } ?: sortedOffers.firstOrNull()

    val lowestUsedPrice: Int
        get() = bestTrustedOffer?.price ?: originalNewPriceInr

    val savingsVsNewAmount: Int
        get() = (originalNewPriceInr - lowestUsedPrice).coerceAtLeast(0)

    val savingsVsNewPercent: Int
        get() = if (originalNewPriceInr > 0 && originalNewPriceInr > lowestUsedPrice) {
            (((originalNewPriceInr - lowestUsedPrice).toDouble() / originalNewPriceInr.toDouble()) * 100.0).toInt()
        } else 0

    fun toCatalogLaptop(): Laptop = Laptop(
        id = id,
        name = name,
        brand = brand,
        tagline = tagline,
        category = category,
        chipBrand = chipBrand,
        chipModel = chipModel,
        ramGb = ramGb,
        ramType = ramType,
        ramUpgradeable = ramUpgradeable,
        storageGb = storageGb,
        storageType = storageType,
        storageUpgradeable = storageUpgradeable,
        screenInches = screenInches,
        screenSummary = screenSummary,
        graphicsType = graphicsType,
        graphicsModel = graphicsModel,
        batteryHours = batteryHours,
        weightKg = weightKg,
        os = os,
        durabilityTier = durabilityTier,
        durabilityNotes = durabilityNotes,
        portsSummary = portsSummary,
        userRating = userRating,
        mrp = originalNewPriceInr,
        offers = sortedOffers,
        reviewCount = reviewCount,
        releaseYear = releaseYear
    )
}

data class UsedLaptopFilterState(
    val searchQuery: String = "",
    val conditionGrade: UsedConditionGrade = UsedConditionGrade.ALL,
    val maxPriceInr: Int? = null,
    val onlyTrustedSellers: Boolean = true,
    val onlyEasyToFix: Boolean = false,
    val sortOption: UsedLaptopSortOption = UsedLaptopSortOption.BEST_VALUE
)
