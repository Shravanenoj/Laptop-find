package com.example.data

import com.example.model.DurabilityTier
import com.example.model.Laptop
import com.example.model.RawRetailerListing
import com.example.model.StorageType
import com.example.model.StoreOffer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

object PriceDateHelper {
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")
    private val indiaZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    /**
     * Returns today's date in Asia/Kolkata normalized to UTC midnight millis,
     * matching Material 3 DatePickerState's UTC-midnight representation.
     */
    fun todayUtcMidnightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val istCal = Calendar.getInstance(indiaZone).apply { timeInMillis = nowMillis }
        val year = istCal.get(Calendar.YEAR)
        val month = istCal.get(Calendar.MONTH)
        val day = istCal.get(Calendar.DAY_OF_MONTH)

        val utcCal = Calendar.getInstance(utcZone).apply {
            clear()
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    fun toEpochDay(utcMidnightMillis: Long): Long {
        return utcMidnightMillis / 86_400_000L
    }

    fun addDaysUtcMillis(baseUtcMillis: Long, days: Int): Long {
        return baseUtcMillis + days * 86_400_000L
    }

    fun formatDateLabel(utcMidnightMillis: Long, todayUtcMillis: Long = todayUtcMidnightMillis()): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = utcZone
        }
        val formatted = formatter.format(Date(utcMidnightMillis))
        val diffDays = toEpochDay(utcMidnightMillis) - toEpochDay(todayUtcMillis)
        return when (diffDays) {
            0L -> "Today ($formatted)"
            1L -> "Tomorrow ($formatted)"
            -1L -> "Yesterday ($formatted)"
            else -> formatted
        }
    }

    fun saleWindowNameOrNull(utcMidnightMillis: Long): String? {
        val cal = Calendar.getInstance(utcZone).apply { timeInMillis = utcMidnightMillis }
        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return when {
            month == 1 && day in 19..27 -> "Republic Day Sale"
            month == 8 && day in 9..16 -> "Independence Day Sale"
            month == 10 && day in 10..28 -> "Festive Mega Sale"
            month == 11 && day in 1..7 -> "Diwali Dhamaka Deals"
            month == 12 && day in 22..31 -> "Year-End Clearance"
            day in 1..3 -> "Month-Start Bank Offers"
            else -> null
        }
    }
}

/**
 * Aggregates raw listings from Indian online retailers (Amazon.in, Flipkart,
 * Croma, Reliance Digital, Vijay Sales, MDComputers, PrimeABGB, and official brand stores)
 * for each laptop model, deduplicates per store, ranks lowest in-stock price first,
 * and scores laptops by honest price-to-spec value instead of inflated MRP tricks.
 */
object RetailerAggregator {

    fun aggregateOffersByLaptop(
        rawListings: List<RawRetailerListing>
    ): Map<String, List<StoreOffer>> {
        return rawListings
            .groupBy { it.laptopId }
            .mapValues { (_, modelListings) ->
                val normalizedByStore = modelListings
                    .groupBy { it.storeName.trim().lowercase() }
                    .values
                    .mapNotNull { sameStoreListings ->
                        sameStoreListings
                            .sortedWith(
                                compareByDescending<RawRetailerListing> { it.inStock }
                                    .thenBy { it.priceInr }
                            )
                            .firstOrNull()
                    }
                    .map { raw ->
                        val trust = com.example.model.RetailerTrustDirectory.infoForStore(raw.storeName)
                        StoreOffer(
                            storeName = raw.storeName,
                            price = raw.priceInr,
                            originalPrice = raw.mrpInr.coerceAtLeast(raw.priceInr),
                            inStock = raw.inStock,
                            shippingNote = raw.deliveryNote,
                            warrantyNote = raw.warrantyNote,
                            url = raw.url,
                            storeRating = trust.rating,
                            isRecommendedTrusted = trust.isRecommendedTrusted,
                            trustBadgeLabel = trust.trustBadgeLabel,
                            buyerSafetyNote = trust.buyerSafetyNote,
                            isScamRisk = trust.isScamRisk
                        )
                    }

                rankStoreOffers(normalizedByStore)
            }
    }

    fun applyDatePricing(
        laptop: Laptop,
        selectedUtcMillis: Long,
        todayUtcMillis: Long
    ): Laptop {
        val selectedDay = PriceDateHelper.toEpochDay(selectedUtcMillis)
        val todayDay = PriceDateHelper.toEpochDay(todayUtcMillis)
        if (selectedDay == todayDay) {
            return laptop.copy(offers = rankStoreOffers(laptop.offers))
        }

        val saleTag = PriceDateHelper.saleWindowNameOrNull(selectedUtcMillis)
        val isSaleWindow = saleTag != null

        val adjustedOffers = laptop.offers.map { offer ->
            val seed = abs((laptop.id + "|" + offer.storeName + "|" + selectedDay).hashCode())
            val deltaPercent = if (isSaleWindow) {
                -((seed % 10) + 3)
            } else {
                (seed % 10) - 5
            }

            val rawAdjusted = (offer.price * (100.0 + deltaPercent) / 100.0).roundToInt()
            val roundedHundreds = ((rawAdjusted + 50) / 100) * 100
            val finalPrice = (roundedHundreds - 10)
                .coerceAtLeast((offer.originalPrice * 0.55).roundToInt())
                .coerceAtMost(offer.originalPrice)

            val stockForDate = when {
                !offer.inStock && isSaleWindow && (seed % 3 == 0) -> true
                offer.inStock && !isSaleWindow && (seed % 17 == 0) -> false
                else -> offer.inStock
            }

            val updatedNote = if (isSaleWindow && stockForDate) {
                "$saleTag · ${offer.shippingNote}"
            } else {
                offer.shippingNote
            }

            offer.copy(
                price = finalPrice,
                inStock = stockForDate,
                shippingNote = updatedNote
            )
        }

        return laptop.copy(offers = rankStoreOffers(adjustedOffers))
    }

    /**
     * Ranks offers for a single laptop model:
     * 1) In-stock offers always come first.
     * 2) Recommended Trusted Stores (4.5★+) sort to the top so buyers get genuine GST invoices & official warranty.
     * 3) Within trusted / non-trusted tiers, lowest street price comes first.
     */
    fun rankStoreOffers(offers: List<StoreOffer>): List<StoreOffer> {
        return offers.sortedWith(
            compareByDescending<StoreOffer> { it.inStock }
                .thenByDescending { it.isRecommendedTrusted }
                .thenBy { it.isScamRisk }
                .thenBy { it.price }
                .thenByDescending { it.storeRating }
                .thenBy { it.storeName }
        )
    }

    private fun containsChipToken(text: String, token: String): Boolean {
        val pattern = Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])")
        return pattern.containsMatchIn(text)
    }

    /**
     * Evaluates the overall BEST laptop across a buyer's budget window — NOT just the cheapest!
     * Weighs CPU/GPU capability tier, RAM size & speed, SSD capacity/generation, display panel &
     * refresh rate, battery endurance, build durability, trusted store availability, and reviews.
     */
    fun computeBestOverallBudgetScore(laptop: Laptop): Double {
        val nonScamInStock = laptop.inStockOffers.any { !it.isScamRisk }
        val nonScamTrustedInStock = laptop.inStockOffers.any { !it.isScamRisk && it.isRecommendedTrusted }
        val stockBase = when {
            nonScamInStock -> 1000.0
            laptop.hasAnyInStock -> 700.0 // Only scam-risk in stock: never beat legitimate in-stock units
            else -> 0.0
        }
        val trustedBonus = if (nonScamTrustedInStock) 60.0 else if (!nonScamInStock && laptop.hasAnyInStock) -250.0 else 0.0
        val chipLower = laptop.chipModel.lowercase()
        val gpuLower = laptop.graphicsModel.lowercase()

        val cpuTierScore = when {
            containsChipToken(chipLower, "m4 max") || containsChipToken(chipLower, "m3 max") -> 88.0
            containsChipToken(chipLower, "m4 pro") || containsChipToken(chipLower, "m3 pro") ||
                containsChipToken(chipLower, "ultra 9") || containsChipToken(chipLower, "ryzen 9") ||
                containsChipToken(chipLower, "i9") -> 78.0
            containsChipToken(chipLower, "m4") || containsChipToken(chipLower, "m3") ||
                containsChipToken(chipLower, "ultra 7") || containsChipToken(chipLower, "ryzen 7") ||
                containsChipToken(chipLower, "ryzen ai 9") || containsChipToken(chipLower, "i7") ||
                containsChipToken(chipLower, "x elite") -> 64.0
            containsChipToken(chipLower, "m2") || containsChipToken(chipLower, "m1") ||
                containsChipToken(chipLower, "ultra 5") || containsChipToken(chipLower, "ryzen 5") ||
                containsChipToken(chipLower, "i5") || containsChipToken(chipLower, "x plus") -> 48.0
            containsChipToken(chipLower, "core 3") || containsChipToken(chipLower, "i3") ||
                containsChipToken(chipLower, "ryzen 3") -> 28.0
            "386" in chipLower || "486" in chipLower || "pentium ii" in chipLower ||
                "pentium iii" in chipLower || "pentium 4" in chipLower || "core 2" in chipLower ||
                "atom" in chipLower -> 0.0
            "celeron" in chipLower || "n4500" in chipLower || "n4020" in chipLower ||
                "pentium" in chipLower || "athlon" in chipLower -> 4.0
            else -> 16.0
        }

        val gpuTierScore = when {
            "rtx 4090" in gpuLower || "rtx 4080" in gpuLower || "rtx 5080" in gpuLower || "rtx 5090" in gpuLower -> 70.0
            "rtx 4070" in gpuLower || "rtx 5070" in gpuLower || "rtx 3500" in gpuLower || "rtx 3000" in gpuLower -> 58.0
            "rtx 4060" in gpuLower || "rtx 4050" in gpuLower || "rx 7700" in gpuLower -> 44.0
            laptop.graphicsType == com.example.model.GraphicsType.DEDICATED -> 32.0
            laptop.chipBrand == com.example.model.ChipBrand.APPLE -> 28.0
            "arc" in gpuLower || "radeon 7" in gpuLower || "radeon 8" in gpuLower -> 22.0
            else -> 8.0
        }

        val ramScore = (laptop.ramGb.coerceAtMost(64) * 1.4) +
            when (laptop.ramType) {
                com.example.model.RamType.UNIFIED,
                com.example.model.RamType.LPDDR5X -> 10.0
                com.example.model.RamType.DDR5,
                com.example.model.RamType.LPDDR5 -> 8.0
                com.example.model.RamType.DDR4 -> 4.0
                else -> 2.0
            }

        val storageScore = ((laptop.storageGb / 256.0).coerceAtMost(8.0) * 5.0) +
            when (laptop.storageType) {
                com.example.model.StorageType.NVME_GEN5 -> 12.0
                com.example.model.StorageType.NVME_GEN4 -> 9.0
                com.example.model.StorageType.NVME_GEN3 -> 5.0
                else -> 0.0
            }

        val displayScore = (if (laptop.displayPanel == com.example.model.DisplayPanelFilter.OLED_MINI_LED) 16.0 else 6.0) +
            (if (laptop.refreshRateHz >= 120) 8.0 else 0.0) +
            (if (laptop.touchscreen) 3.0 else 0.0)

        val enduranceAndBuildScore = (laptop.batteryHours.coerceAtMost(20) * 1.2) +
            when (laptop.durabilityTier) {
                DurabilityTier.MIL_STD_RUGGED -> 24.0
                DurabilityTier.ALUMINUM_UNIBODY -> 18.0
                DurabilityTier.EVERYDAY -> 5.0
                DurabilityTier.ANY -> 0.0
            } +
            (if (laptop.ramUpgradeable) 6.0 else 0.0) +
            (if (laptop.storageUpgradeable) 5.0 else 0.0) +
            (if (laptop.hasAiNpu) 5.0 else 0.0)

        val ratingConfidence = (laptop.userRating * 10.0) +
            kotlin.math.min(laptop.reviewCount / 150.0, 8.0)
        val crossStoreBonus = (laptop.realCrossStoreSavings / 750.0).coerceAtMost(10.0)
        val recencyBonus = if (laptop.releaseYear >= 2025) 6.0 else 0.0

        val total = stockBase + trustedBonus + cpuTierScore + gpuTierScore +
            ramScore + storageScore + displayScore + enduranceAndBuildScore +
            ratingConfidence + crossStoreBonus + recencyBonus
        return (total * 10.0).roundToInt() / 10.0
    }

    fun findBestOverallInBudget(laptops: List<Laptop>): Laptop? {
        return laptops.maxWithOrNull(
            compareBy<Laptop> { computeBestOverallBudgetScore(it) }
                .thenBy { it.userRating }
                .thenByDescending { it.id }
        )
    }

    fun bestOverallWinSummary(laptop: Laptop): String {
        val parts = mutableListOf(
            laptop.chipModel,
            "${laptop.ramGb} GB ${laptop.ramType.label}",
            "${laptop.formattedStorage} ${laptop.storageType.label}"
        )
        if (laptop.graphicsType == com.example.model.GraphicsType.DEDICATED) {
            parts += laptop.graphicsModel
        }
        if (laptop.displayPanel == com.example.model.DisplayPanelFilter.OLED_MINI_LED) {
            parts += "OLED/Mini-LED"
        } else if (laptop.refreshRateHz >= 120) {
            parts += "${laptop.refreshRateHz}Hz display"
        }
        if (laptop.durabilityTier == DurabilityTier.MIL_STD_RUGGED ||
            laptop.durabilityTier == DurabilityTier.ALUMINUM_UNIBODY
        ) {
            parts += laptop.durabilityTier.label
        }
        return parts.joinToString(" · ")
    }

    /**
     * Honest whole-budget ranking:
     * - Does NOT reward inflated fake MRPs or merely pick the cheapest low-spec SKU.
     * - Combines overall hardware/capability excellence in the selected budget with
     *   real cross-store savings, upgradeability, durability when budget allows, and user rating.
     */
    fun computeLaptopDealScore(laptop: Laptop, prioritizeDurability: Boolean): Double {
        val overallScore = computeBestOverallBudgetScore(laptop)
        val durabilityTiebreak = if (prioritizeDurability) {
            when (laptop.durabilityTier) {
                DurabilityTier.MIL_STD_RUGGED -> 26.0
                DurabilityTier.ALUMINUM_UNIBODY -> 14.0
                DurabilityTier.EVERYDAY -> 0.0
                DurabilityTier.ANY -> 0.0
            }
        } else {
            laptop.durabilityTier.level * 4.0
        }
        val realCrossStoreScore = (laptop.realCrossStoreSavings / 500.0).coerceAtMost(14.0)
        val upgradeBonus = (if (laptop.ramUpgradeable) 6.0 else 0.0) +
            (if (laptop.storageUpgradeable) 4.0 else 0.0)
        return ((overallScore + durabilityTiebreak + realCrossStoreScore + upgradeBonus) * 10.0)
            .roundToInt() / 10.0
    }

    /**
     * Plain-language honest buyer notes so everyday people never overpay or get tricked.
     */
    fun honestBuyerNotes(laptop: Laptop): List<String> {
        val notes = mutableListOf<String>()
        val inrFormat = NumberFormat.getIntegerInstance(
            Locale.Builder().setLanguage("en").setRegion("IN").build()
        )
        fun inr(amount: Int) = "₹${inrFormat.format(amount)}"

        val best = laptop.bestInStockOffer
        val crossSave = laptop.realCrossStoreSavings
        val highStore = laptop.highestInStockStoreName
        if (best != null && crossSave > 0 && highStore != null) {
            notes += "Real savings: Save ${inr(crossSave)} by choosing ${best.storeName} (${inr(best.price)}) instead of $highStore (${inr(best.price + crossSave)})."
        } else if (best != null && laptop.isSingleStoreOnly) {
            notes += "Sold on 1 website (${best.storeName} at ${inr(best.price)}). Compare with a similar spec model before buying."
        } else if (!laptop.hasAnyInStock) {
            notes += "Sold out at listed stores — never pay inflated scalper prices above official MRP ${inr(laptop.mrp)}."
        }

        if (laptop.ramUpgradeable && laptop.storageUpgradeable) {
            notes += "Long-term money saver: Both RAM and SSD are upgradeable later, so you don't need to overpay upfront."
        } else if (!laptop.ramUpgradeable && laptop.ramGb <= 8) {
            notes += "Heads-up: ${laptop.ramGb} GB RAM is soldered and cannot be expanded later. Fine for study/web; choose 16 GB+ if you want 4+ years of heavy multitasking."
        } else if (!laptop.ramUpgradeable && laptop.ramGb >= 16) {
            notes += "RAM is fixed at ${laptop.ramGb} GB (enough for most users for years, though not expandable later)."
        }

        if (laptop.storageType == StorageType.UFS_EMMC && !laptop.storageUpgradeable) {
            notes += "Heads-up: Uses basic ${laptop.storageType.label} storage (cannot swap SSD). Best kept for light cloud/study work."
        }

        if (laptop.durabilityTier == DurabilityTier.MIL_STD_RUGGED) {
            notes += "Built to last: MIL-STD tested hinges & shell reduce costly repair bills."
        }

        return notes
    }
}
