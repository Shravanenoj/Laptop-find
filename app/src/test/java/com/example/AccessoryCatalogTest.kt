package com.example

import com.example.data.AccessoryCatalogRepository
import com.example.data.RetailerAggregator
import com.example.model.Accessory
import com.example.model.AccessoryCartItem
import com.example.model.AccessoryCategory
import com.example.model.AccessoryOrderStatus
import com.example.model.AccessorySortOption
import com.example.model.RawRetailerListing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessoryCatalogTest {

    @Test
    fun accessoriesCatalog_loadsOver500UniqueItemsAcrossEveryCategory() {
        val all = AccessoryCatalogRepository.allAccessories
        assertTrue("Expected >= 500 accessories, got ${all.size}", all.size >= 500)

        val ids = all.map { it.id }
        assertEquals("Duplicate accessory IDs detected", ids.distinct().size, ids.size)

        val realCategories = AccessoryCategory.entries.filter { it != AccessoryCategory.ALL }
        assertEquals(14, realCategories.size)
        realCategories.forEach { category ->
            val count = AccessoryCatalogRepository.categoryCounts[category] ?: 0
            assertTrue("Expected >= 20 items for $category, got $count", count >= 20)
        }
        assertEquals(all.size, AccessoryCatalogRepository.categoryCounts[AccessoryCategory.ALL])

        // Explicitly requested core, upgrade, mouse pad, light, stand, stickers & quirky categories
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.MICE] ?: 0) >= 40)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.MOUSEPADS_MATS] ?: 0) >= 30)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.KEYBOARDS] ?: 0) >= 40)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.EXTENDED_WARRANTY] ?: 0) >= 40)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.STANDS_COOLING] ?: 0) >= 50)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.LIGHTS_AMBIENT] ?: 0) >= 30)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.STORAGE_UPGRADES] ?: 0) >= 40)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.STICKERS] ?: 0) >= 25)
        assertTrue((AccessoryCatalogRepository.categoryCounts[AccessoryCategory.NOVELTY_QUIRKY] ?: 0) >= 40)
        assertTrue(all.any { it.id.startsWith("micro-sticker-") })

        assertTrue(
            "Every accessory must have at least one store offer",
            all.all { it.offers.isNotEmpty() && it.name.isNotBlank() && it.brand.isNotBlank() }
        )
    }

    @Test
    fun pickBestTrustedOffer_picksLowestInStockTrustedStore_andSkipsScamBaitOffers() {
        val raw = listOf(
            RawRetailerListing("acc-demo", "Unverified Flash-Deal Seller", 999, 3999, true, "Prepaid only", "No warranty", "https://example.com"),
            RawRetailerListing("acc-demo", "Gray-Market Cash Import Site", 1199, 3999, true, "Cash only", "None", "https://example.org"),
            RawRetailerListing("acc-demo", "Third-Party Marketplace Seller", 1499, 3999, true, "5-day", "Seller warranty", "https://example.net"),
            RawRetailerListing("acc-demo", "Flipkart", 1699, 3999, false, "Out of stock", "1-Yr Official", "https://flipkart.com"),
            RawRetailerListing("acc-demo", "Croma", 2299, 3999, true, "Store pickup", "1-Yr Official", "https://croma.com"),
            RawRetailerListing("acc-demo", "Amazon.in", 1899, 3999, true, "Prime 1-day", "1-Yr Official", "https://amazon.in"),
            RawRetailerListing("acc-demo", "Reliance Digital", 2499, 3999, true, "Express", "1-Yr Official", "https://reliancedigital.in")
        )
        val offers = RetailerAggregator.aggregateOffersByLaptop(raw)["acc-demo"].orEmpty()
        val accessory = Accessory(
            id = "acc-demo",
            name = "Demo Wireless Mouse",
            brand = "Logitech",
            companyName = "Logitech India",
            category = AccessoryCategory.MICE,
            tagline = "Silent ergonomic mouse",
            connectionOrSpec = "Bluetooth + Logi Bolt",
            compatibility = "Windows & macOS",
            warrantyLabel = "1-Yr Official",
            userRating = 4.6,
            reviewCount = 1200,
            mrp = 3999,
            offers = offers
        )

        val picked = accessory.autoSelectedOffer
        assertNotNull(picked)
        // Must skip Flipkart (out of stock), Unverified Flash-Deal Seller (scam risk ₹999),
        // Gray-Market (scam risk ₹1,199), and Third-Party Marketplace Seller (non-recommended ₹1,499),
        // picking Amazon.in (4.5★+ Recommended Trusted & lowest in-stock price ₹1,899).
        assertEquals("Amazon.in", picked!!.storeName)
        assertEquals(1899, picked.price)
        assertTrue(picked.isRecommendedTrusted)
        assertFalse(picked.isScamRisk)

        // Highest non-scam in-stock is Reliance Digital ₹2,499 -> saves ₹600
        assertEquals(600, accessory.savingsVsCostliestTrusted)
        // 3 non-trusted / scam-risk in-stock offers skipped
        assertEquals(3, accessory.skippedRiskyOfferCount)
        assertTrue(accessory.autoSelectionReason.contains("Amazon.in"))
        assertTrue(accessory.autoSelectionReason.contains("Saves ₹600"))
    }

    @Test
    fun pickBestTrustedOffer_handlesFallbackAndOutOfStockGracefully() {
        val unverifiedOnly = RetailerAggregator.aggregateOffersByLaptop(
            listOf(
                RawRetailerListing("fb-1", "Unverified Flash-Deal Seller", 500, 1999, true, "UPI", "None", "https://example.com"),
                RawRetailerListing("fb-1", "Local Seller Mart", 750, 1999, true, "3-day", "Seller bill", "https://example.org")
            )
        )["fb-1"].orEmpty()
        val pickedFallback = Accessory.pickBestTrustedOffer(unverifiedOnly)
        assertNotNull(pickedFallback)
        assertFalse(pickedFallback!!.isScamRisk)
        assertEquals("Local Seller Mart", pickedFallback.storeName)

        val outOfStockOnly = RetailerAggregator.aggregateOffersByLaptop(
            listOf(
                RawRetailerListing("oos-1", "Amazon.in", 1200, 1999, false, "Out of stock", "1-Yr", "https://amazon.in")
            )
        )["oos-1"].orEmpty()
        assertNull(Accessory.pickBestTrustedOffer(outOfStockOnly))
    }

    @Test
    fun filterAndSortAccessories_filtersByCategoryBrandQueryBudgetAndSorts() {
        val warranties = AccessoryCatalogRepository.filterAndSortAccessories(
            category = AccessoryCategory.EXTENDED_WARRANTY,
            sortOption = AccessorySortOption.PRICE_LOW_TO_HIGH
        )
        assertTrue(warranties.isNotEmpty())
        assertTrue(warranties.all { it.category == AccessoryCategory.EXTENDED_WARRANTY })
        assertTrue(warranties.zipWithNext().all { (a, b) -> a.autoPickPrice <= b.autoPickPrice })

        val logitechMiceUnder4k = AccessoryCatalogRepository.filterAndSortAccessories(
            category = AccessoryCategory.MICE,
            selectedBrand = "Logitech",
            maxPriceInr = 4000,
            sortOption = AccessorySortOption.TOP_RATED
        )
        assertTrue(logitechMiceUnder4k.isNotEmpty())
        assertTrue(
            logitechMiceUnder4k.all {
                it.category == AccessoryCategory.MICE &&
                    it.brand.equals("Logitech", ignoreCase = true) &&
                    it.autoPickPrice <= 4000
            }
        )

        val searchStands = AccessoryCatalogRepository.filterAndSortAccessories(
            searchQuery = "aluminum",
            sortOption = AccessorySortOption.MOST_POPULAR
        )
        assertTrue(searchStands.isNotEmpty())
    }

    @Test
    fun accessoryOrderStatusAndCartMath_behaveCorrectly() {
        assertEquals(AccessoryOrderStatus.PLACED, AccessoryOrderStatus.fromRaw("PLACED"))
        assertEquals(AccessoryOrderStatus.CANCELLED, AccessoryOrderStatus.fromRaw("CANCELLED"))
        assertEquals(AccessoryOrderStatus.PLACED, AccessoryOrderStatus.fromRaw("SOME_FUTURE_STATUS"))

        val sample = AccessoryCatalogRepository.allAccessories.first { it.autoSelectedOffer != null }
        val cartItem = AccessoryCartItem(accessory = sample, quantity = 3)
        assertEquals(sample.autoPickPrice, cartItem.unitPriceInr)
        assertEquals(sample.autoPickPrice * 3, cartItem.lineTotalInr)
        assertEquals(sample.autoSelectedOffer!!.storeName, cartItem.chosenStoreName)
    }
}
