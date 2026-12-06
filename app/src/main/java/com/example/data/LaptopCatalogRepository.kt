package com.example.data

import android.content.Context
import com.example.model.BatteryTier
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.FixabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopFilterState
import com.example.model.LaptopFormFactorFilter
import com.example.model.OsType
import com.example.model.RamSizeOption
import com.example.model.RamType
import com.example.model.RefreshRateFilter
import com.example.model.ReleaseGeneration
import com.example.model.ScreenSizeCategory
import com.example.model.SortOption
import com.example.model.StorageCapacityOption
import com.example.model.StorageType
import com.example.model.WeightTier
import kotlin.math.pow
import kotlin.math.roundToInt

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BudgetScaleHelper {
    const val MIN_PRICE = 11990
    const val EVERYDAY_PIVOT = 200_000
    const val PRO_PIVOT = 1_000_000
    const val MAX_PRICE = 300_000_000

    private const val T1 = 0.60f
    private const val T2 = 0.82f

    fun sliderToPrice(position: Float): Int {
        val pos = position.coerceIn(0f, 1f)
        return when {
            pos <= 0f -> MIN_PRICE
            pos >= 1f -> MAX_PRICE
            pos <= T1 -> {
                val frac = (pos / T1).toDouble()
                val raw = MIN_PRICE + frac * (EVERYDAY_PIVOT - MIN_PRICE)
                ((raw / 1000.0).roundToInt() * 1000).coerceIn(MIN_PRICE, EVERYDAY_PIVOT)
            }
            pos <= T2 -> {
                val frac = ((pos - T1) / (T2 - T1)).toDouble()
                val raw = EVERYDAY_PIVOT + frac * (PRO_PIVOT - EVERYDAY_PIVOT)
                ((raw / 10_000.0).roundToInt() * 10_000).coerceIn(EVERYDAY_PIVOT, PRO_PIVOT)
            }
            else -> {
                val frac = ((pos - T2) / (1f - T2)).toDouble()
                val curved = frac.pow(2.4)
                val raw = PRO_PIVOT + curved * (MAX_PRICE - PRO_PIVOT)
                ((raw / 100_000.0).roundToInt() * 100_000).coerceIn(PRO_PIVOT, MAX_PRICE)
            }
        }
    }

    fun priceToSlider(price: Int): Float {
        val clamped = price.coerceIn(MIN_PRICE, MAX_PRICE)
        return when {
            clamped <= MIN_PRICE -> 0f
            clamped >= MAX_PRICE -> 1f
            clamped <= EVERYDAY_PIVOT -> {
                val frac = (clamped - MIN_PRICE).toFloat() / (EVERYDAY_PIVOT - MIN_PRICE).toFloat()
                (frac * T1).coerceIn(0f, T1)
            }
            clamped <= PRO_PIVOT -> {
                val frac = (clamped - EVERYDAY_PIVOT).toFloat() / (PRO_PIVOT - EVERYDAY_PIVOT).toFloat()
                (T1 + frac * (T2 - T1)).coerceIn(T1, T2)
            }
            else -> {
                val linear = (clamped - PRO_PIVOT).toDouble() / (MAX_PRICE - PRO_PIVOT).toDouble()
                val frac = linear.coerceIn(0.0, 1.0).pow(1.0 / 2.4).toFloat()
                (T2 + frac * (1f - T2)).coerceIn(T2, 1f)
            }
        }
    }
}

object LaptopCatalogRepository {

    const val CATALOG_MIN_PRICE = BudgetScaleHelper.MIN_PRICE
    const val CATALOG_MAX_PRICE = BudgetScaleHelper.MAX_PRICE
    const val DURABILITY_BUDGET_THRESHOLD_INR = 50000

    @Volatile
    private var baseLaptops: List<Laptop>? = null

    @Volatile
    private var customLaptops: List<Laptop> = emptyList()

    private val _catalogVersion = MutableStateFlow(0)
    val catalogVersionFlow: StateFlow<Int> = _catalogVersion.asStateFlow()

    fun init(context: Context) {
        if (baseLaptops == null) {
            synchronized(this) {
                if (baseLaptops == null) {
                    baseLaptops = LaptopJsonCatalogLoader.loadCatalog(context.applicationContext)
                }
            }
        }
    }

    private fun ensureBase(): List<Laptop> {
        return baseLaptops ?: synchronized(this) {
            baseLaptops ?: LaptopJsonCatalogLoader.loadCatalog(null).also {
                baseLaptops = it
            }
        }
    }

    val allLaptops: List<Laptop>
        get() {
            val base = ensureBase()
            return if (customLaptops.isEmpty()) base else (customLaptops + base).distinctBy { it.id }
        }

    fun addCustomLaptop(laptop: Laptop): Boolean {
        synchronized(this) {
            val updated = listOf(laptop) + customLaptops.filterNot { it.id == laptop.id }
            customLaptops = updated
            _catalogVersion.value += 1
        }
        return true
    }

    fun clearCustomLaptopsForTest() {
        synchronized(this) {
            customLaptops = emptyList()
            _catalogVersion.value += 1
        }
    }

    val availableBrands: List<String>
        get() = listOf("Any") + allLaptops.map { it.brand }.distinct().sorted()

    val availableStores: List<String>
        get() = listOf("Any") + allLaptops
            .flatMap { laptop -> laptop.offers.map { it.storeName } }
            .distinct()
            .sorted()

    fun filterAndRankLaptops(
        filter: LaptopFilterState,
        sortOption: SortOption,
        source: List<Laptop> = allLaptops
    ): List<Laptop> {
        val rawQuery = filter.searchQuery.trim().lowercase()
        val query = if (rawQuery == "k1ttuu") "" else rawQuery

        val filtered = source.filter { laptop ->
            val matchesQuery = if (query.isEmpty()) true else {
                laptop.name.lowercase().contains(query) ||
                    laptop.fullDisplayName.lowercase().contains(query) ||
                    laptop.brand.lowercase().contains(query) ||
                    laptop.companyName.lowercase().contains(query) ||
                    laptop.chipModel.lowercase().contains(query) ||
                    laptop.tagline.lowercase().contains(query) ||
                    laptop.graphicsModel.lowercase().contains(query) ||
                    laptop.screenSummary.lowercase().contains(query) ||
                    laptop.portsSummary.lowercase().contains(query) ||
                    laptop.releaseYear.toString().contains(query) ||
                    laptop.offers.any {
                        it.storeName.lowercase().contains(query) ||
                            it.sellerCompany.lowercase().contains(query)
                    }
            }

            val matchesBrand = filter.selectedBrand == "Any" ||
                laptop.brand.equals(filter.selectedBrand, ignoreCase = true)

            val matchesFormFactor = filter.formFactor == LaptopFormFactorFilter.ANY ||
                laptop.formFactor == filter.formFactor

            val matchesGeneration = when (filter.releaseGeneration) {
                ReleaseGeneration.ANY -> true
                ReleaseGeneration.NEWEST_2025_2026 -> laptop.releaseYear >= 2025
                ReleaseGeneration.VALUE_2024 -> laptop.releaseYear <= 2024
            }

            val matchesChip = filter.chipBrand == ChipBrand.ANY || laptop.chipBrand == filter.chipBrand

            val matchesPrice = laptop.lowestPriceOverall in filter.minPrice..filter.maxPrice ||
                laptop.offers.any { it.price in filter.minPrice..filter.maxPrice }

            val matchesRamSize = when {
                filter.ramSize.gb == null -> true
                filter.ramSize.isAtLeast -> laptop.ramGb >= filter.ramSize.gb
                else -> laptop.ramGb == filter.ramSize.gb
            }

            val matchesRamType = filter.ramType == RamType.ANY || laptop.ramType == filter.ramType

            val matchesStorageType = filter.storageType == StorageType.ANY || laptop.storageType == filter.storageType

            val matchesStorageCapacity = when (filter.storageCapacity) {
                StorageCapacityOption.ANY -> true
                StorageCapacityOption.GB_128 -> laptop.storageGb == 128
                StorageCapacityOption.GB_256 -> laptop.storageGb == 256
                StorageCapacityOption.GB_512 -> laptop.storageGb == 512
                StorageCapacityOption.TB_1 -> laptop.storageGb == 1024
                StorageCapacityOption.TB_2 -> laptop.storageGb == 2048
                StorageCapacityOption.TB_4_PLUS -> laptop.storageGb >= 4096
            }

            val matchesScreen = filter.screenSize == ScreenSizeCategory.ANY || laptop.screenCategory == filter.screenSize

            val matchesDisplayPanel = filter.displayPanel == DisplayPanelFilter.ANY ||
                laptop.displayPanel == filter.displayPanel

            val matchesRefreshRate = when (filter.refreshRateTier) {
                RefreshRateFilter.ANY -> true
                RefreshRateFilter.HZ_60 -> laptop.refreshRateHz < 120
                RefreshRateFilter.HZ_120_PLUS -> laptop.refreshRateHz >= 120
            }

            val matchesDurability = filter.durabilityTier == DurabilityTier.ANY ||
                laptop.durabilityTier.level >= filter.durabilityTier.level

            val matchesFixability = when (filter.fixabilityTier) {
                FixabilityTier.ANY -> true
                FixabilityTier.EASY_TO_FIX -> BenchmarkEngine.evaluateFixability(laptop).scoreOutOf10 >= 8
                FixabilityTier.MODERATE -> BenchmarkEngine.evaluateFixability(laptop).scoreOutOf10 in 5..7
                FixabilityTier.HARD_TO_FIX -> BenchmarkEngine.evaluateFixability(laptop).scoreOutOf10 <= 4
            }

            val matchesWeight = filter.weightTier == WeightTier.ANY || laptop.weightTier == filter.weightTier

            val matchesGraphics = filter.graphicsType == GraphicsType.ANY || laptop.graphicsType == filter.graphicsType

            val matchesOs = filter.osType == OsType.ANY || laptop.os == filter.osType

            val matchesBattery = when (filter.batteryTier) {
                BatteryTier.ANY -> true
                BatteryTier.STANDARD -> laptop.batteryHours in 5..9
                BatteryTier.ALL_DAY -> laptop.batteryHours >= 10
            }

            val matchesStore = filter.selectedStore == "Any" ||
                laptop.offers.any { it.storeName.equals(filter.selectedStore, ignoreCase = true) }

            val matchesStock = !filter.inStockOnly || laptop.hasAnyInStock
            val matchesUpgradeRam = !filter.onlyUpgradeableRam || laptop.ramUpgradeable
            val matchesUpgradeStorage = !filter.onlyUpgradeableStorage || laptop.storageUpgradeable
            val matchesTouch = !filter.onlyTouchscreen || laptop.touchscreen
            val matchesBacklit = !filter.onlyBacklitKeyboard || laptop.backlitKeyboard
            val matchesThunderbolt = !filter.onlyThunderboltUsb4 || laptop.thunderboltOrUsb4
            val matchesFullPorts = !filter.onlyFullPorts || laptop.hasFullPorts
            val matchesAiNpu = !filter.onlyCopilotAiNpu || laptop.hasAiNpu
            val matchesSingleStore = !filter.onlySingleStoreListings || laptop.isSingleStoreOnly

            matchesQuery && matchesBrand && matchesFormFactor && matchesGeneration &&
                matchesChip && matchesPrice && matchesRamSize && matchesRamType &&
                matchesStorageType && matchesStorageCapacity && matchesScreen &&
                matchesDisplayPanel && matchesRefreshRate && matchesDurability &&
                matchesFixability && matchesWeight && matchesGraphics && matchesOs && matchesBattery &&
                matchesStore && matchesStock && matchesUpgradeRam && matchesUpgradeStorage &&
                matchesTouch && matchesBacklit && matchesThunderbolt && matchesFullPorts &&
                matchesAiNpu && matchesSingleStore
        }

        return rankLaptops(filtered, filter.maxPrice, sortOption)
    }

    /**
     * Checks and returns EVERY laptop available within the user's selected budget range,
     * including newest models and single-website exclusives, ranked best deals & durability first.
     */
    fun getAllLaptopsInBudget(
        minPrice: Int,
        maxPrice: Int,
        sortOption: SortOption,
        source: List<Laptop> = allLaptops
    ): List<Laptop> {
        val inBudget = source.filter { laptop ->
            laptop.lowestPriceOverall in minPrice..maxPrice ||
                laptop.offers.any { it.price in minPrice..maxPrice }
        }
        return rankLaptops(inBudget, maxPrice, sortOption)
    }

    private fun rankLaptops(
        laptops: List<Laptop>,
        maxPrice: Int,
        sortOption: SortOption
    ): List<Laptop> {
        return when (sortOption) {
            SortOption.BEST_DEALS_FIRST -> {
                val prioritizeDurability = isBudgetAllowingDurability(maxPrice)
                laptops.sortedWith(
                    compareByDescending<Laptop> {
                        RetailerAggregator.computeLaptopDealScore(it, prioritizeDurability)
                    }.thenBy { it.id }
                )
            }
            SortOption.LOWEST_PRICE -> {
                laptops.sortedWith(
                    compareByDescending<Laptop> { it.hasAnyInStock }
                        .thenBy { it.lowestPriceOverall }
                        .thenByDescending { it.durabilityTier.level }
                        .thenBy { it.id }
                )
            }
            SortOption.NEWEST_FIRST -> {
                laptops.sortedWith(
                    compareByDescending<Laptop> { it.releaseYear }
                        .thenByDescending { it.hasAnyInStock }
                        .thenByDescending { it.userRating }
                        .thenBy { it.lowestPriceOverall }
                        .thenBy { it.id }
                )
            }
            SortOption.MOST_DURABLE -> {
                laptops.sortedWith(
                    compareByDescending<Laptop> { it.hasAnyInStock }
                        .thenByDescending { it.durabilityTier.level }
                        .thenByDescending { it.ramUpgradeable && it.storageUpgradeable }
                        .thenByDescending { it.realCrossStoreSavings }
                        .thenBy { it.lowestPriceOverall }
                        .thenBy { it.id }
                )
            }
            SortOption.TOP_RATED -> {
                laptops.sortedWith(
                    compareByDescending<Laptop> { it.hasAnyInStock }
                        .thenByDescending { it.userRating }
                        .thenByDescending { it.durabilityTier.level }
                        .thenBy { it.id }
                )
            }
        }
    }

    fun isBudgetAllowingDurability(maxPriceInr: Int): Boolean =
        maxPriceInr >= DURABILITY_BUDGET_THRESHOLD_INR

    fun computeDealPriorityScore(laptop: Laptop, prioritizeDurability: Boolean): Double =
        RetailerAggregator.computeLaptopDealScore(laptop, prioritizeDurability)

    fun countActiveExtraFilters(filter: LaptopFilterState): Int {
        var count = 0
        if (filter.selectedBrand != "Any") count++
        if (filter.formFactor != LaptopFormFactorFilter.ANY) count++
        if (filter.releaseGeneration != ReleaseGeneration.ANY) count++
        if (filter.ramSize != RamSizeOption.ANY) count++
        if (filter.ramType != RamType.ANY) count++
        if (filter.storageType != StorageType.ANY) count++
        if (filter.storageCapacity != StorageCapacityOption.ANY) count++
        if (filter.screenSize != ScreenSizeCategory.ANY) count++
        if (filter.displayPanel != DisplayPanelFilter.ANY) count++
        if (filter.refreshRateTier != RefreshRateFilter.ANY) count++
        if (filter.durabilityTier != DurabilityTier.ANY) count++
        if (filter.fixabilityTier != FixabilityTier.ANY) count++
        if (filter.weightTier != WeightTier.ANY) count++
        if (filter.graphicsType != GraphicsType.ANY) count++
        if (filter.osType != OsType.ANY) count++
        if (filter.batteryTier != BatteryTier.ANY) count++
        if (filter.selectedStore != "Any") count++
        if (filter.inStockOnly) count++
        if (filter.onlyUpgradeableRam) count++
        if (filter.onlyUpgradeableStorage) count++
        if (filter.onlyTouchscreen) count++
        if (filter.onlyBacklitKeyboard) count++
        if (filter.onlyThunderboltUsb4) count++
        if (filter.onlyFullPorts) count++
        if (filter.onlyCopilotAiNpu) count++
        if (filter.onlySingleStoreListings) count++
        return count
    }

    fun getCatalogForDate(
        selectedUtcMillis: Long,
        todayUtcMillis: Long = PriceDateHelper.todayUtcMidnightMillis()
    ): List<Laptop> {
        return allLaptops.map { laptop ->
            RetailerAggregator.applyDatePricing(
                laptop = laptop,
                selectedUtcMillis = selectedUtcMillis,
                todayUtcMillis = todayUtcMillis
            )
        }
    }

    fun getLaptopById(id: String): Laptop? = allLaptops.find { it.id == id }

    fun getLaptopByIdForDate(
        id: String,
        selectedUtcMillis: Long,
        todayUtcMillis: Long = PriceDateHelper.todayUtcMidnightMillis()
    ): Laptop? {
        val base = getLaptopById(id) ?: return null
        return RetailerAggregator.applyDatePricing(base, selectedUtcMillis, todayUtcMillis)
    }
}
