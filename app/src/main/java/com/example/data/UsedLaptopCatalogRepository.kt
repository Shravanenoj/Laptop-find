package com.example.data

import android.content.Context
import com.example.model.ChipBrand
import com.example.model.DurabilityTier
import com.example.model.GraphicsType
import com.example.model.LaptopCategory
import com.example.model.OsType
import com.example.model.RamType
import com.example.model.RawRetailerListing
import com.example.model.StorageType
import com.example.model.UsedConditionGrade
import com.example.model.UsedLaptop
import com.example.model.UsedLaptopFilterState
import com.example.model.UsedLaptopSortOption
import java.io.File

object UsedLaptopCatalogRepository {

    @Volatile
    private var cachedUsedLaptops: List<UsedLaptop>? = null

    fun init(context: Context) {
        if (cachedUsedLaptops != null) return
        synchronized(this) {
            if (cachedUsedLaptops != null) return
            val json = runCatching {
                context.applicationContext.assets.open("used_laptops.json")
                    .bufferedReader()
                    .use { it.readText() }
            }.getOrNull() ?: loadFallbackJsonText()
            cachedUsedLaptops = if (json.isNullOrBlank()) emptyList() else parseUsedLaptopsJson(json)
        }
    }

    val allUsedLaptops: List<UsedLaptop>
        get() {
            cachedUsedLaptops?.let { return it }
            synchronized(this) {
                cachedUsedLaptops?.let { return it }
                val json = loadFallbackJsonText()
                val loaded = if (json.isNullOrBlank()) emptyList() else parseUsedLaptopsJson(json)
                cachedUsedLaptops = loaded
                return loaded
            }
        }

    fun getById(id: String): UsedLaptop? = allUsedLaptops.firstOrNull { it.id == id }

    fun filterAndSort(filter: UsedLaptopFilterState): List<UsedLaptop> {
        val queryTokens = filter.searchQuery
            .trim()
            .lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        return allUsedLaptops
            .filter { item ->
                val matchesQuery = queryTokens.isEmpty() || queryTokens.all { token ->
                    val haystack = "${item.fullDisplayName} ${item.brand} ${item.chipModel} ${item.conditionGrade.label} ${item.tagline} ${item.offers.joinToString(" ") { it.storeName }}".lowercase()
                    token in haystack
                }
                val matchesCondition = filter.conditionGrade == UsedConditionGrade.ALL ||
                    item.conditionGrade == filter.conditionGrade
                val matchesPrice = filter.maxPriceInr == null || item.lowestUsedPrice <= filter.maxPriceInr
                val matchesTrusted = !filter.onlyTrustedSellers || item.offers.any { it.isRecommendedTrusted && it.inStock }
                val matchesFixability = !filter.onlyEasyToFix ||
                    BenchmarkEngine.evaluateFixability(item.toCatalogLaptop()).scoreOutOf10 >= 8

                matchesQuery && matchesCondition && matchesPrice && matchesTrusted && matchesFixability
            }
            .let { list ->
                when (filter.sortOption) {
                    UsedLaptopSortOption.BEST_VALUE -> list.sortedWith(
                        compareByDescending<UsedLaptop> { computeUsedValueScore(it) }
                            .thenBy { it.lowestUsedPrice }
                    )
                    UsedLaptopSortOption.LOWEST_PRICE -> list.sortedBy { it.lowestUsedPrice }
                    UsedLaptopSortOption.HIGHEST_SAVINGS -> list.sortedByDescending { it.savingsVsNewPercent }
                    UsedLaptopSortOption.BEST_BATTERY -> list.sortedByDescending { it.batteryHealthPercent }
                    UsedLaptopSortOption.MOST_FIXABLE -> list.sortedByDescending {
                        BenchmarkEngine.evaluateFixability(it.toCatalogLaptop()).scoreOutOf10
                    }
                }
            }
    }

    fun computeUsedValueScore(used: UsedLaptop): Double {
        val catalog = used.toCatalogLaptop()
        val benchmark = BenchmarkEngine.evaluateLaptop(catalog).overallScore
        val fixScore = BenchmarkEngine.evaluateFixability(catalog).scoreOutOf10
        val condBonus = when (used.conditionGrade) {
            UsedConditionGrade.MINT -> 14.0
            UsedConditionGrade.GOOD -> 8.0
            UsedConditionGrade.FAIR -> 2.0
            UsedConditionGrade.ALL -> 0.0
        }
        val batteryBonus = (used.batteryHealthPercent - 70).coerceAtLeast(0) * 0.4
        val warrantyBonus = used.warrantyMonths * 0.9
        val trustedBonus = if (used.bestTrustedOffer?.isRecommendedTrusted == true) 15.0 else -20.0
        val perfPerPrice = (benchmark.toDouble() / (used.lowestUsedPrice / 1000.0).coerceAtLeast(10.0)) * 0.45
        return perfPerPrice + fixScore * 1.8 + condBonus + batteryBonus + warrantyBonus + trustedBonus
    }

    private fun loadFallbackJsonText(): String? {
        val candidates = listOf(
            "app/src/main/assets/used_laptops.json",
            "src/main/assets/used_laptops.json",
            "assets/used_laptops.json"
        )
        candidates.forEach { path ->
            val f = File(path)
            if (f.exists() && f.isFile) {
                return runCatching { f.readText() }.getOrNull()
            }
        }
        return UsedLaptopCatalogRepository::class.java.classLoader
            ?.getResourceAsStream("used_laptops.json")
            ?.bufferedReader()
            ?.use { it.readText() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseUsedLaptopsJson(json: String): List<UsedLaptop> {
        val root = PureJsonParser(json).parseValue() as? Map<String, Any?> ?: return emptyList()
        val arr = root["usedLaptops"] as? List<Map<String, Any?>> ?: return emptyList()
        val rawOffers = mutableListOf<RawRetailerListing>()
        val tempItems = mutableListOf<UsedLaptop>()

        for (obj in arr) {
            val id = obj.str("id")
            val offersList = obj["offers"] as? List<Map<String, Any?>> ?: emptyList()
            for (o in offersList) {
                rawOffers.add(
                    RawRetailerListing(
                        laptopId = id,
                        storeName = o.str("storeName"),
                        priceInr = o.intVal("priceInr"),
                        mrpInr = o.intVal("mrpInr"),
                        inStock = o.boolVal("inStock", true),
                        deliveryNote = o.str("deliveryNote").ifBlank { "Verified delivery" },
                        warrantyNote = o.str("warrantyNote").ifBlank { "Seller warranty" },
                        url = o.str("url")
                    )
                )
            }
            val checklist = (obj["inspectionChecklist"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()

            tempItems.add(
                UsedLaptop(
                    id = id,
                    name = obj.str("name"),
                    brand = obj.str("brand"),
                    tagline = obj.str("tagline"),
                    category = parseEnum(obj.optStr("category"), LaptopCategory.EVERYDAY_BUDGET),
                    chipBrand = parseEnum(obj.optStr("chipBrand"), ChipBrand.INTEL),
                    chipModel = obj.str("chipModel"),
                    ramGb = obj.intVal("ramGb", 8),
                    ramType = parseEnum(obj.optStr("ramType"), RamType.DDR4),
                    ramUpgradeable = obj.boolVal("ramUpgradeable", false),
                    storageGb = obj.intVal("storageGb", 256),
                    storageType = parseEnum(obj.optStr("storageType"), StorageType.NVME_GEN3),
                    storageUpgradeable = obj.boolVal("storageUpgradeable", true),
                    screenInches = obj.doubleVal("screenInches", 14.0),
                    screenSummary = obj.str("screenSummary"),
                    graphicsType = parseEnum(obj.optStr("graphicsType"), GraphicsType.INTEGRATED),
                    graphicsModel = obj.str("graphicsModel"),
                    batteryHours = obj.intVal("batteryHours", 7),
                    weightKg = obj.doubleVal("weightKg", 1.5),
                    os = parseEnum(obj.optStr("os"), OsType.WINDOWS_11),
                    durabilityTier = parseEnum(obj.optStr("durabilityTier"), DurabilityTier.EVERYDAY),
                    durabilityNotes = obj.str("durabilityNotes"),
                    portsSummary = obj.str("portsSummary"),
                    conditionGrade = parseEnum(obj.optStr("conditionGrade"), UsedConditionGrade.GOOD),
                    batteryHealthPercent = obj.intVal("batteryHealthPercent", 85),
                    warrantyMonths = obj.intVal("warrantyMonths", 6),
                    originalNewPriceInr = obj.intVal("originalNewPriceInr", 50000),
                    releaseYear = obj.intVal("releaseYear", 2021),
                    userRating = obj.doubleVal("userRating", 4.5),
                    reviewCount = obj.intVal("reviewCount", 500),
                    inspectionChecklist = checklist,
                    offers = emptyList()
                )
            )
        }

        val aggregated = RetailerAggregator.aggregateOffersByLaptop(rawOffers)
        return tempItems.map { item ->
            item.copy(offers = aggregated[item.id].orEmpty())
        }
    }

    private fun Map<String, Any?>.str(key: String): String =
        (this[key] as? String).orEmpty()

    private fun Map<String, Any?>.optStr(key: String): String? =
        this[key] as? String

    private fun Map<String, Any?>.intVal(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.doubleVal(key: String, default: Double = 0.0): Double =
        (this[key] as? Number)?.toDouble() ?: default

    private fun Map<String, Any?>.boolVal(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: fallback
    }
}
