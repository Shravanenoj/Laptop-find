package com.example.data

import android.content.Context
import com.example.model.Accessory
import com.example.model.AccessoryCategory
import com.example.model.AccessorySortOption

object AccessoryCatalogRepository {

    const val ACCESSORY_MIN_PRICE = 149
    const val ACCESSORY_MAX_PRICE = 75000

    @Volatile
    private var cachedAccessories: List<Accessory>? = null

    fun init(context: Context) {
        if (cachedAccessories == null) {
            synchronized(this) {
                if (cachedAccessories == null) {
                    cachedAccessories = AccessoryJsonCatalogLoader.loadCatalog(context.applicationContext)
                }
            }
        }
    }

    val allAccessories: List<Accessory>
        get() = cachedAccessories ?: synchronized(this) {
            cachedAccessories ?: AccessoryJsonCatalogLoader.loadCatalog(null).also {
                cachedAccessories = it
            }
        }

    val categoryCounts: Map<AccessoryCategory, Int> by lazy {
        val counts = mutableMapOf<AccessoryCategory, Int>()
        counts[AccessoryCategory.ALL] = allAccessories.size
        AccessoryCategory.entries.filter { it != AccessoryCategory.ALL }.forEach { cat ->
            counts[cat] = allAccessories.count { it.category == cat }
        }
        counts
    }

    val availableBrands: List<String> by lazy {
        listOf("All Brands") + allAccessories.map { it.brand }.distinct().sorted()
    }

    fun filterAndSortAccessories(
        category: AccessoryCategory = AccessoryCategory.ALL,
        searchQuery: String = "",
        selectedBrand: String = "All Brands",
        maxPriceInr: Int = ACCESSORY_MAX_PRICE,
        sortOption: AccessorySortOption = AccessorySortOption.BEST_TRUSTED_VALUE,
        source: List<Accessory> = allAccessories
    ): List<Accessory> {
        val q = searchQuery.trim().lowercase()
        val filtered = source.filter { item ->
            val matchesCat = category == AccessoryCategory.ALL || item.category == category
            val matchesBrand = selectedBrand == "All Brands" || item.brand.equals(selectedBrand, ignoreCase = true)
            val matchesPrice = item.autoPickPrice <= maxPriceInr
            val matchesQuery = if (q.isEmpty()) true else {
                item.name.lowercase().contains(q) ||
                    item.brand.lowercase().contains(q) ||
                    item.companyName.lowercase().contains(q) ||
                    item.category.label.lowercase().contains(q) ||
                    item.tagline.lowercase().contains(q) ||
                    item.connectionOrSpec.lowercase().contains(q) ||
                    item.compatibility.lowercase().contains(q)
            }
            matchesCat && matchesBrand && matchesPrice && matchesQuery
        }

        return when (sortOption) {
            AccessorySortOption.BEST_TRUSTED_VALUE -> filtered.sortedWith(
                compareByDescending<Accessory> { it.autoSelectedOffer?.isRecommendedTrusted == true }
                    .thenByDescending { it.userRating * 12.0 + (it.reviewCount / 800.0).coerceAtMost(5.0) + if (it.savingsVsCostliestTrusted > 0) 2.0 else 0.0 }
                    .thenBy { it.autoPickPrice }
            )
            AccessorySortOption.PRICE_LOW_TO_HIGH -> filtered.sortedWith(
                compareByDescending<Accessory> { it.autoSelectedOffer != null }
                    .thenBy { it.autoPickPrice }
                    .thenByDescending { it.userRating }
            )
            AccessorySortOption.PRICE_HIGH_TO_LOW -> filtered.sortedWith(
                compareByDescending<Accessory> { it.autoSelectedOffer != null }
                    .thenByDescending { it.autoPickPrice }
            )
            AccessorySortOption.TOP_RATED -> filtered.sortedWith(
                compareByDescending<Accessory> { it.userRating }
                    .thenByDescending { it.reviewCount }
            )
            AccessorySortOption.MOST_POPULAR -> filtered.sortedWith(
                compareByDescending<Accessory> { it.reviewCount }
                    .thenByDescending { it.userRating }
            )
        }
    }
}
