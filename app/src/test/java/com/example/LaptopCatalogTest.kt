package com.example

import com.example.data.LaptopCatalogRepository
import com.example.data.RetailerAggregator
import com.example.model.ChipBrand
import com.example.model.DurabilityTier
import com.example.model.LaptopFilterState
import com.example.model.OUT_OF_STOCK_MESSAGE
import com.example.model.RamSizeOption
import com.example.model.RamType
import com.example.model.RawRetailerListing
import com.example.model.SortOption
import com.example.model.StorageCapacityOption
import com.example.model.StorageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaptopCatalogTest {

    @Test
    fun retailerAggregator_deduplicatesStoresAndRanksLowestInStockFirst() {
        val raw = listOf(
            RawRetailerListing("demo", "Amazon.in", 64990, 79990, true, "Prime", "1-yr", "https://amazon.in"),
            RawRetailerListing("demo", "Amazon.in", 62990, 79990, true, "Prime", "1-yr", "https://amazon.in"),
            RawRetailerListing("demo", "Flipkart", 58990, 79990, true, "Open-Box", "1-yr", "https://flipkart.com"),
            RawRetailerListing("demo", "Croma", 55990, 79990, false, "Out of stock", "1-yr", "https://croma.com")
        )
        val aggregated = RetailerAggregator.aggregateOffersByLaptop(raw)["demo"].orEmpty()
        assertEquals(3, aggregated.size)
        // Best in-stock offer (Flipkart ₹58,990) must be on top even though Croma has lower unavailable price
        assertEquals("Flipkart", aggregated[0].storeName)
        assertEquals(58990, aggregated[0].price)
        assertTrue(aggregated[0].inStock)
        // Deduplicated Amazon.in picks lower ₹62,990
        assertEquals("Amazon.in", aggregated[1].storeName)
        assertEquals(62990, aggregated[1].price)
        // Out of stock Croma goes last with exact required status
        assertEquals("Croma", aggregated[2].storeName)
        assertFalse(aggregated[2].inStock)
        assertEquals(OUT_OF_STOCK_MESSAGE, aggregated[2].stockStatusText)
    }

    @Test
    fun filterByChipAndInrPriceRange_returnsMatchingLaptops() {
        val amdMidRange = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(
                chipBrand = ChipBrand.AMD,
                minPrice = 50000,
                maxPrice = 100000
            ),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(amdMidRange.isNotEmpty())
        assertTrue(amdMidRange.all { it.chipBrand == ChipBrand.AMD })
        assertTrue(amdMidRange.all { laptop ->
            laptop.lowestPriceOverall in 50000..100000 ||
                laptop.offers.any { it.price in 50000..100000 }
        })
    }

    @Test
    fun filterByRamSizeTypeAndStorageSizeType_returnsExactMatches() {
        val results = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(
                ramSize = RamSizeOption.GB_32,
                ramType = RamType.DDR5,
                storageType = StorageType.NVME_GEN4,
                storageCapacity = StorageCapacityOption.TB_1
            ),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(results.isNotEmpty())
        assertTrue(results.all {
            it.ramGb == 32 &&
                it.ramType == RamType.DDR5 &&
                it.storageType == StorageType.NVME_GEN4 &&
                it.storageGb == 1024
        })
    }

    @Test
    fun inStockBestDealsRankFirst_andOutOfStockUsesExactRequiredMessage() {
        val allSorted = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        val firstOutOfStockIndex = allSorted.indexOfFirst { !it.hasAnyInStock }
        assertTrue(firstOutOfStockIndex > 0)
        val afterOutOfStock = allSorted.drop(firstOutOfStockIndex)
        assertTrue(afterOutOfStock.none { it.hasAnyInStock })

        val outOfStockLaptop = allSorted[firstOutOfStockIndex]
        assertFalse(outOfStockLaptop.hasAnyInStock)
        assertEquals(
            "Not in stock, if want to buy later, please check again",
            OUT_OF_STOCK_MESSAGE
        )
        assertTrue(outOfStockLaptop.offers.all { it.stockStatusText == OUT_OF_STOCK_MESSAGE })
    }

    @Test
    fun durabilityIsPrioritizedWhenIndianBudgetAllows() {
        assertTrue(LaptopCatalogRepository.isBudgetAllowingDurability(80000))
        assertFalse(LaptopCatalogRepository.isBudgetAllowingDurability(35000))

        val milStdLaptop = LaptopCatalogRepository.allLaptops.first {
            it.durabilityTier == DurabilityTier.MIL_STD_RUGGED && it.hasAnyInStock
        }
        val highBudgetScore = LaptopCatalogRepository.computeDealPriorityScore(milStdLaptop, prioritizeDurability = true)
        val lowBudgetScore = LaptopCatalogRepository.computeDealPriorityScore(milStdLaptop, prioritizeDurability = false)
        assertTrue(highBudgetScore > lowBudgetScore)
    }

    @Test
    fun datePricing_preservesTodayCurrentPrices_andAdjustsOtherDatesDeterministically() {
        val todayMillis = com.example.data.PriceDateHelper.todayUtcMidnightMillis()
        val futureMillis = com.example.data.PriceDateHelper.addDaysUtcMillis(todayMillis, 24) // Dec 25 Year-End Sale

        val todayCatalog = LaptopCatalogRepository.getCatalogForDate(todayMillis, todayMillis)
        val baseFirst = LaptopCatalogRepository.allLaptops.first()
        val todayFirst = todayCatalog.first { it.id == baseFirst.id }
        assertEquals(baseFirst.lowestPriceOverall, todayFirst.lowestPriceOverall)

        val futureCatalogA = LaptopCatalogRepository.getCatalogForDate(futureMillis, todayMillis)
        val futureCatalogB = LaptopCatalogRepository.getCatalogForDate(futureMillis, todayMillis)
        val futureFirstA = futureCatalogA.first { it.id == baseFirst.id }
        val futureFirstB = futureCatalogB.first { it.id == baseFirst.id }
        assertEquals(futureFirstA.lowestPriceOverall, futureFirstB.lowestPriceOverall)
        assertTrue(futureFirstA.sortedOffers.first().inStock)
    }

    @Test
    fun everyBudgetTierHasOptions_andGetAllLaptopsInBudgetChecksAllInRange() {
        assertTrue(
            "Expected large comprehensive catalog (>= 160 laptops)",
            LaptopCatalogRepository.allLaptops.size >= 160
        )
        assertTrue(
            "Every laptop must have at least 1 store offer",
            LaptopCatalogRepository.allLaptops.all { it.offers.isNotEmpty() }
        )

        val budgetBands = listOf(
            11990 to 45000,
            45000 to 75000,
            75000 to 120000,
            120000 to 220000,
            220000 to 499990
        )
        budgetBands.forEach { (min, max) ->
            val allInBand = LaptopCatalogRepository.getAllLaptopsInBudget(min, max, SortOption.BEST_DEALS_FIRST)
            assertTrue("Expected laptops in ₹$min..₹$max", allInBand.isNotEmpty())
            val amdInBand = LaptopCatalogRepository.filterAndRankLaptops(
                LaptopFilterState(chipBrand = ChipBrand.AMD, minPrice = min, maxPrice = max),
                SortOption.BEST_DEALS_FIRST
            )
            val intelInBand = LaptopCatalogRepository.filterAndRankLaptops(
                LaptopFilterState(chipBrand = ChipBrand.INTEL, minPrice = min, maxPrice = max),
                SortOption.BEST_DEALS_FIRST
            )
            assertTrue("Expected AMD options in ₹$min..₹$max", amdInBand.isNotEmpty())
            assertTrue("Expected Intel options in ₹$min..₹$max", intelInBand.isNotEmpty())
        }
    }

    @Test
    fun singleWebsiteListingsAndNewestModels_areKeptAndFilterable() {
        val singleStoreLaptops = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(onlySingleStoreListings = true),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(singleStoreLaptops.isNotEmpty())
        assertTrue(singleStoreLaptops.all { it.offers.size == 1 })

        // Default filters include both single-website and multi-website models
        val defaultAll = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(),
            sortOption = SortOption.NEWEST_FIRST
        )
        assertEquals(LaptopCatalogRepository.allLaptops.size, defaultAll.size)
        assertTrue(defaultAll.first().releaseYear >= 2026)

        val newestOnly = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(
                releaseGeneration = com.example.model.ReleaseGeneration.NEWEST_2025_2026
            ),
            sortOption = SortOption.NEWEST_FIRST
        )
        assertTrue(newestOnly.isNotEmpty())
        assertTrue(newestOnly.all { it.releaseYear >= 2025 })
    }

    @Test
    fun everyAspectFilter_brandFormFactorPanelRefreshWeightStorePorts_worksCleanly() {
        val twoInOneOledTouch = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(
                formFactor = com.example.model.LaptopFormFactorFilter.TWO_IN_ONE,
                displayPanel = com.example.model.DisplayPanelFilter.OLED_MINI_LED,
                refreshRateTier = com.example.model.RefreshRateFilter.HZ_120_PLUS,
                onlyTouchscreen = true,
                onlyCopilotAiNpu = true
            ),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(twoInOneOledTouch.isNotEmpty())
        assertTrue(twoInOneOledTouch.all {
            it.formFactor == com.example.model.LaptopFormFactorFilter.TWO_IN_ONE &&
                it.displayPanel == com.example.model.DisplayPanelFilter.OLED_MINI_LED &&
                it.refreshRateHz >= 120 &&
                it.touchscreen &&
                it.hasAiNpu
        })

        val gen5UltraLight = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(
                storageType = StorageType.NVME_GEN5,
                weightTier = com.example.model.WeightTier.ULTRA_LIGHT,
                selectedBrand = "Lenovo"
            ),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(gen5UltraLight.isNotEmpty())
        assertTrue(gen5UltraLight.all {
            it.brand == "Lenovo" &&
                it.storageType == StorageType.NVME_GEN5 &&
                it.weightKg < 1.3
        })

        val mdComputersOnly = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(selectedStore = "MDComputers"),
            sortOption = SortOption.LOWEST_PRICE
        )
        assertTrue(mdComputersOnly.isNotEmpty())
        assertTrue(mdComputersOnly.all { laptop ->
            laptop.offers.any { it.storeName == "MDComputers" }
        })
    }

    @Test
    fun honestRanking_ignoresInflatedMrpTricks_andGeneratesBuyerNotes() {
        val sample = LaptopCatalogRepository.allLaptops.first { it.hasAnyInStock && it.offers.size >= 2 }
        val streetOffer = sample.bestInStockOffer!!

        val honestMrpVersion = sample.copy(
            mrp = streetOffer.price + 2000,
            offers = listOf(streetOffer.copy(originalPrice = streetOffer.price + 2000))
        )
        val fakeInflatedMrpVersion = sample.copy(
            mrp = streetOffer.price * 2,
            offers = listOf(streetOffer.copy(originalPrice = streetOffer.price * 2))
        )

        val honestScore = RetailerAggregator.computeLaptopDealScore(honestMrpVersion, prioritizeDurability = true)
        val inflatedScore = RetailerAggregator.computeLaptopDealScore(fakeInflatedMrpVersion, prioritizeDurability = true)
        assertEquals(honestScore, inflatedScore, 0.001)

        val soldered8Gb = LaptopCatalogRepository.allLaptops.first { !it.ramUpgradeable && it.ramGb <= 8 }
        val solderedNotes = RetailerAggregator.honestBuyerNotes(soldered8Gb)
        assertTrue(solderedNotes.any { it.contains("soldered", ignoreCase = true) })

        val crossStoreLaptop = LaptopCatalogRepository.allLaptops.first { it.realCrossStoreSavings > 0 }
        val crossStoreNotes = RetailerAggregator.honestBuyerNotes(crossStoreLaptop)
        assertTrue(crossStoreNotes.any { it.contains("Real savings", ignoreCase = true) })
    }

    @Test
    fun everyLaptopAndListingHasActualCompany_andAcerAspire3CoversAllBudgets() {
        assertTrue(
            "Every laptop must carry its actual company name",
            LaptopCatalogRepository.allLaptops.all { it.companyName.isNotBlank() && it.fullDisplayName.isNotBlank() }
        )
        assertTrue(
            "Every store offer must carry its listing seller company",
            LaptopCatalogRepository.allLaptops.all { laptop ->
                laptop.offers.all { it.sellerCompany.isNotBlank() }
            }
        )

        val aspire3Models = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(searchQuery = "Acer Aspire 3"),
            sortOption = SortOption.LOWEST_PRICE
        )
        assertTrue("Expected multiple Acer Aspire 3 variants", aspire3Models.size >= 8)
        assertTrue(aspire3Models.any { it.lowestPriceOverall <= 22000 })
        assertTrue(aspire3Models.any { it.lowestPriceOverall in 25000..35000 })
        assertTrue(aspire3Models.any { it.lowestPriceOverall >= 37000 })

        val asustekSearch = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(searchQuery = "ASUSTeK"),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(asustekSearch.isNotEmpty())
        assertTrue(asustekSearch.all { it.brand == "ASUS" })
    }

    @Test
    fun storeThumbnailExtraction_targetsBestValueStore_andFiltersOutLogos() {
        val aspire = LaptopCatalogRepository.allLaptops.first { it.id == "acer-aspire-3-budget" }
        val bestStore = com.example.data.StoreThumbnailRepository.bestValueOfferFor(aspire)
        assertEquals(aspire.bestInStockOffer, bestStore)

        val htmlWithLogoFirst = """
            <html>
              <head>
                <meta property="og:image" content="https://example-store.in/assets/site-logo.png" />
                <meta name="twitter:image" content="https://cdn.example-store.in/products/acer-aspire-3.jpg" />
              </head>
            </html>
        """.trimIndent()
        val extracted = com.example.data.StoreThumbnailRepository.extractProductThumbnailUrl(
            htmlWithLogoFirst,
            "https://example-store.in/dp/123"
        )
        assertEquals("https://cdn.example-store.in/products/acer-aspire-3.jpg", extracted)

        val svgLogoOnly = """<meta property="og:image" content="/static/favicon.svg" />"""
        assertEquals(
            null,
            com.example.data.StoreThumbnailRepository.extractProductThumbnailUrl(
                svgLogoOnly,
                "https://example-store.in"
            )
        )
    }

    @Test
    fun storeThumbnailFallback_ordersAllOffersAndExtractsGoogleAndBingUrls() {
        val aspire = LaptopCatalogRepository.allLaptops.first { it.id == "acer-aspire-3-budget" }
        val ordered = com.example.data.StoreThumbnailRepository.orderedOffersForLookup(aspire)
        assertTrue(ordered.size >= 2)
        assertEquals(aspire.bestInStockOffer, ordered.first())

        val googleHtml = """
            <div>
              <img src="https://www.google.com/images/branding/googlelogo/2x/googlelogo.png" />
              <img src="https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRealLaptopThumb" />
            </div>
        """.trimIndent()
        val extractedGoogle = com.example.data.StoreThumbnailRepository.extractProductThumbnailUrl(
            googleHtml,
            "https://www.google.com/search?tbm=isch"
        )
        assertEquals(
            "https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcRealLaptopThumb",
            extractedGoogle
        )

        assertEquals(
            com.example.model.PreOrderStatus.RESERVED,
            com.example.model.PreOrderStatus.fromRaw("UNKNOWN_FUTURE_STATUS")
        )
        assertEquals(
            com.example.model.PreOrderStatus.CANCELLED,
            com.example.model.PreOrderStatus.fromRaw("CANCELLED")
        )

        val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        val avifHeader = byteArrayOf(0, 0, 0, 0x1C, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'a'.code.toByte(), 'v'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte())
        assertEquals("jpg", com.example.data.StoreThumbnailRepository.detectSupportedImageExtension(jpegHeader))
        assertEquals(null, com.example.data.StoreThumbnailRepository.detectSupportedImageExtension(avifHeader))
        assertFalse(com.example.data.StoreThumbnailRepository.isValidProductImageCandidate("https://cdn.example.com/laptop.avif"))
    }

    @Test
    fun externalJsonCatalog_breaksPast165WithHpLenovoDell_andReviewCountsPopulated() {
        val all = LaptopCatalogRepository.allLaptops
        assertTrue("Expected > 200 laptops from laptops.json, got ${all.size}", all.size > 200)
        val hpCount = all.count { it.brand == "HP" }
        val lenovoCount = all.count { it.brand == "Lenovo" }
        val dellCount = all.count { it.brand == "Dell" }
        assertTrue("Expected >= 45 HP Indian models, got $hpCount", hpCount >= 45)
        assertTrue("Expected >= 45 Lenovo Indian models, got $lenovoCount", lenovoCount >= 45)
        assertTrue("Expected >= 30 Dell Indian models, got $dellCount", dellCount >= 30)
        assertTrue("Every laptop must carry positive reviewCount", all.all { it.reviewCount > 0 })
    }

    @Test
    fun storeTrustDirectory_ranksRecommendedTrustedStoresAboveUnverifiedSellers() {
        val raw = listOf(
            RawRetailerListing("trust-demo", "Third-Party Marketplace Seller", 45990, 59990, true, "Unverified", "Seller warranty", "https://example.com"),
            RawRetailerListing("trust-demo", "Amazon.in", 48990, 59990, true, "Prime", "1-yr Official", "https://amazon.in"),
            RawRetailerListing("trust-demo", "HP India Store", 50990, 59990, true, "Official", "1-yr Official", "https://hp.com"),
            RawRetailerListing("trust-demo", "Croma", 47990, 59990, true, "Pickup", "1-yr Official", "https://croma.com")
        )
        val ranked = RetailerAggregator.aggregateOffersByLaptop(raw)["trust-demo"].orEmpty()
        assertEquals(4, ranked.size)
        // Croma (4.8★, trusted, ₹47,990) and Amazon.in (4.7★, trusted, ₹48,990) and HP India Store (4.9★, trusted)
        // must ALL sort ahead of unverified Third-Party Marketplace Seller (3.7★) despite its ₹45,990 bait price.
        assertEquals("Croma", ranked[0].storeName)
        assertTrue(ranked[0].isRecommendedTrusted)
        assertTrue(ranked[0].storeRating >= 4.5)
        assertEquals("Amazon.in", ranked[1].storeName)
        assertEquals("HP India Store", ranked[2].storeName)
        assertEquals("Third-Party Marketplace Seller", ranked[3].storeName)
        assertFalse(ranked[3].isRecommendedTrusted)
        assertTrue(ranked[3].storeRating < 4.5)
        assertTrue(ranked[3].buyerSafetyNote.contains("Caution", ignoreCase = true))
    }

    @Test
    fun priceHistoryHelper_builds30d3m6mSeriesAndDealVerdict() {
        val sample = LaptopCatalogRepository.allLaptops.first { it.hasAnyInStock }
        com.example.data.PriceTimeframe.entries.forEach { tf ->
            val summary = com.example.data.PriceHistoryHelper.buildPriceHistory(sample, tf)
            assertTrue(summary.points.size >= 8)
            assertEquals(sample.lowestPriceOverall, summary.currentPriceInr)
            assertTrue(summary.lowestPriceInr <= summary.averagePriceInr)
            assertTrue(summary.averagePriceInr <= summary.highestPriceInr)
            assertTrue(summary.verdict in com.example.data.DealVerdict.entries)
        }
    }

    @Test
    fun insideStoreVerification_skipsAccessoriesAndSearchBanners_andParsesGeminiOutcomes() {
        val aspire = LaptopCatalogRepository.allLaptops.first { it.id == "acer-aspire-3-budget" }

        // 1. Inside-store search HTML: first link is a laptop backpack/bag accessory, second link is the actual Acer Aspire 3 laptop.
        val searchHtml = """
            <html>
              <head>
                <meta property="og:image" content="https://cdn.example-store.in/banners/diwali-sale-hero.jpg" />
              </head>
              <body>
                <a href="/dp/B0BAG12345">Laptop Backpack Bag for Acer Aspire 3 15.6 inch</a>
                <a href="/dp/B0LAP12345">Acer Aspire 3 15.6 inch Student Laptop</a>
                <img class="s-image" src="https://m.media-amazon.com/images/I/61RealLaptopCard.jpg" />
              </body>
            </html>
        """.trimIndent()

        // Search page must skip og:image sale banner and extract actual product card image instead.
        val searchExtracted = com.example.data.StoreThumbnailRepository.extractProductThumbnailUrls(
            html = searchHtml,
            baseUrl = "https://www.amazon.in/s?k=Acer+Aspire+3",
            isSearchPage = true
        )
        assertFalse(searchExtracted.any { "diwali-sale-hero" in it })
        assertEquals(listOf("https://m.media-amazon.com/images/I/61RealLaptopCard.jpg"), searchExtracted)

        // Matching inside-store detail link must skip the backpack accessory and pick the laptop listing.
        val matchedLinks = com.example.data.StoreThumbnailRepository.extractMatchingProductDetailUrls(
            html = searchHtml,
            baseUrl = "https://www.amazon.in/s?k=Acer+Aspire+3",
            laptop = aspire
        )
        assertEquals(listOf("https://www.amazon.in/dp/B0LAP12345"), matchedLinks)

        // 2. Inside-store detail page check rejects accessory pages and approves matching laptop pages.
        val accessoryDetailHtml = "<html><head><title>Waterproof Laptop Sleeve Bag Case for Acer</title></head><body></body></html>"
        assertFalse(
            com.example.data.StoreThumbnailRepository.isInsideProductDetailMatch(
                accessoryDetailHtml,
                "https://www.amazon.in/dp/B0BAG12345",
                aspire
            )
        )
        val laptopDetailHtml = "<html><head><title>Acer Aspire 3 (Intel N100 / 8GB / 512GB) Laptop - Amazon.in</title></head><body></body></html>"
        assertTrue(
            com.example.data.StoreThumbnailRepository.isInsideProductDetailMatch(
                laptopDetailHtml,
                "https://www.amazon.in/dp/B0LAP12345",
                aspire
            )
        )

        // 3. Gemini JSON verdict parsing rejects accessories/banners/low-confidence and approves clean laptop photos.
        val bagVerdict = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            """{"isLaptop":false,"matchesProductIdentity":false,"isCleanProductPhoto":true,"confidenceScore":92,"reason":"Image shows a black laptop backpack instead of a laptop."}"""
        )
        assertTrue(bagVerdict is com.example.data.ThumbnailVerificationOutcome.Rejected)

        val lowConfidenceVerdict = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            """{"isLaptop":true,"matchesProductIdentity":true,"isCleanProductPhoto":true,"confidenceScore":40,"reason":"Blurry cropped corner."}"""
        )
        assertTrue(lowConfidenceVerdict is com.example.data.ThumbnailVerificationOutcome.Rejected)

        val validLaptopVerdict = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            """{"isLaptop":true,"matchesProductIdentity":true,"isCleanProductPhoto":true,"confidenceScore":95,"reason":"Open silver Acer laptop shown on clean studio white background."}"""
        )
        assertTrue(validLaptopVerdict is com.example.data.ThumbnailVerificationOutcome.Approved)
    }

    @Test
    fun allRequestedBrandsAndUniqueIds_existWithOfficialCompanies() {
        val all = LaptopCatalogRepository.allLaptops
        val ids = all.map { it.id }
        assertEquals("Duplicate laptop IDs detected in laptops.json", ids.distinct().size, ids.size)

        val requiredBrands = listOf(
            "HP", "Samsung", "Apple", "MSI", "Xiaomi",
            "Redmi", "Microsoft", "LG", "Sony",
            "Google", "Huawei", "Framework", "Dynabook", "Panasonic"
        )
        requiredBrands.forEach { brand ->
            val matches = all.filter { it.brand.equals(brand, ignoreCase = true) }
            assertTrue("Expected laptops for brand $brand", matches.isNotEmpty())
            assertTrue(
                "Expected non-blank companyName for $brand",
                matches.all { it.companyName.isNotBlank() }
            )
        }
        assertTrue(
            "Sony should resolve to Sony Corporation (VAIO)",
            all.first { it.brand.equals("Sony", ignoreCase = true) }
                .companyName.contains("Sony", ignoreCase = true)
        )
    }

    @Test
    fun bestOverallInBudget_picksStrongestOverallLaptopNotCheapestEntryModel() {
        val in150kBudget = LaptopCatalogRepository.getAllLaptopsInBudget(
            minPrice = 11990,
            maxPrice = 150000,
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(in150kBudget.isNotEmpty())
        val winner = RetailerAggregator.findBestOverallInBudget(in150kBudget)!!
        assertTrue("Winner must be in stock", winner.hasAnyInStock)
        assertTrue(
            "Winner inside ₹1.5L budget should not be an entry < ₹45K low-spec model (was ${winner.name} @ ₹${winner.lowestPriceOverall})",
            winner.lowestPriceOverall >= 45000 && winner.ramGb >= 16
        )
        val summary = RetailerAggregator.bestOverallWinSummary(winner)
        assertTrue(summary.contains(winner.chipModel))
    }

    @Test
    fun scamRiskAndNewTrustworthyStores_flagDangerAndSortSafely() {
        val raw = listOf(
            RawRetailerListing("scam-demo", "Unverified Flash-Deal Seller", 32990, 65999, true, "UPI prepaid only", "No GST bill", "https://example.com"),
            RawRetailerListing("scam-demo", "Gray-Market Cash Import Site", 34990, 65999, true, "Cash only", "No India warranty", "https://example.org"),
            RawRetailerListing("scam-demo", "JioMart", 47990, 65999, true, "Standard", "Seller bill", "https://jiomart.com"),
            RawRetailerListing("scam-demo", "Tata CLiQ", 46990, 65999, true, "Tata UniStore", "1-yr Official", "https://tatacliq.com"),
            RawRetailerListing("scam-demo", "Mi Store India", 45990, 65999, true, "Official", "1-yr Xiaomi India", "https://mi.com/in")
        )
        val ranked = RetailerAggregator.aggregateOffersByLaptop(raw)["scam-demo"].orEmpty()
        assertEquals(5, ranked.size)

        // Trustworthy sites rank on top
        assertEquals("Mi Store India", ranked[0].storeName)
        assertTrue(ranked[0].isRecommendedTrusted)
        assertFalse(ranked[0].isScamRisk)
        assertEquals("Tata CLiQ", ranked[1].storeName)
        assertTrue(ranked[1].isRecommendedTrusted)

        // Neutral unverified check-seller ranks ahead of scam-risk bait sites
        assertEquals("JioMart", ranked[2].storeName)
        assertFalse(ranked[2].isScamRisk)

        // Scam-risk listings sort to bottom and carry explicit warning flags
        assertTrue(ranked[3].isScamRisk)
        assertTrue(ranked[4].isScamRisk)
        assertTrue(ranked[3].storeRating < 3.0)
        assertTrue(ranked[3].buyerSafetyNote.contains("SCAM RISK", ignoreCase = true))
    }

    @Test
    fun secretCatCodeK1TTUU_unlocksCatWithoutFilteringCatalogOut_andWordBoundaryChipChecks() {
        assertTrue(com.example.viewmodel.LaptopFinderViewModel.isCatSecretCode("k1ttuu"))
        assertTrue(com.example.viewmodel.LaptopFinderViewModel.isCatSecretCode(" K1TTUU "))
        assertFalse(com.example.viewmodel.LaptopFinderViewModel.isCatSecretCode("lenovo"))

        val fullCount = LaptopCatalogRepository.allLaptops.size
        val resultsWithCodeInSearch = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(searchQuery = "K1TTUU"),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertEquals(fullCount, resultsWithCodeInSearch.size)

        // Core i5 vs i3 / Celeron token checks must not misclassify overlapping numbers
        val optiPlex = LaptopCatalogRepository.allLaptops.first { it.id == "dell-optiplex-7020-micro-i5" }
        assertTrue(optiPlex.name.contains("OptiPlex", ignoreCase = true))
        val budgetList = LaptopCatalogRepository.getAllLaptopsInBudget(10000, 120000, SortOption.BEST_DEALS_FIRST)
        val bestOverall = RetailerAggregator.findBestOverallInBudget(budgetList)!!
        assertFalse(bestOverall.chipModel.contains("Celeron", ignoreCase = true))
    }

    @Test
    fun worldMostExpensiveLaptop_budgetScaleHelper_andFixabilityFilter_workWithoutOverflow() {
        assertEquals(300_000_000, LaptopCatalogRepository.CATALOG_MAX_PRICE)
        val all = LaptopCatalogRepository.allLaptops
        val worldsCostliest = all.firstOrNull { it.id == "mj-swarovski-diamond-notebook" }
        assertTrue("Expected world's most expensive MJ Swarovski laptop in catalog", worldsCostliest != null)
        assertEquals(295_000_000, worldsCostliest!!.lowestPriceOverall)

        // PriceHistoryHelper must not overflow Int at ₹29.5 Crore
        val history = com.example.data.PriceHistoryHelper.buildPriceHistory(
            worldsCostliest,
            com.example.data.PriceTimeframe.SIX_MONTHS
        )
        assertEquals(295_000_000, history.currentPriceInr)
        assertTrue(history.lowestPriceInr > 200_000_000)
        assertTrue(history.highestPriceInr in 295_000_000..350_000_000)

        // BudgetScaleHelper must remain monotonic from ₹11,990 to ₹30 Crore
        val p0 = com.example.data.BudgetScaleHelper.sliderToPrice(0f)
        val pEveryday = com.example.data.BudgetScaleHelper.sliderToPrice(0.45f)
        val pPro = com.example.data.BudgetScaleHelper.sliderToPrice(0.75f)
        val pLuxury = com.example.data.BudgetScaleHelper.sliderToPrice(0.95f)
        val pMax = com.example.data.BudgetScaleHelper.sliderToPrice(1f)
        assertEquals(11990, p0)
        assertEquals(300_000_000, pMax)
        assertTrue(p0 < pEveryday && pEveryday < pPro && pPro < pLuxury && pLuxury < pMax)
        assertTrue(com.example.data.BudgetScaleHelper.priceToSlider(50000) < 0.25f)

        // Fixability filter returns only high-fixability laptops for EASY_TO_FIX and low-fixability for HARD_TO_FIX
        val easyFix = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(fixabilityTier = com.example.model.FixabilityTier.EASY_TO_FIX),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(easyFix.isNotEmpty())
        assertTrue(easyFix.all { com.example.data.BenchmarkEngine.evaluateFixability(it).scoreOutOf10 >= 8 })

        val hardFix = LaptopCatalogRepository.filterAndRankLaptops(
            filter = LaptopFilterState(fixabilityTier = com.example.model.FixabilityTier.HARD_TO_FIX),
            sortOption = SortOption.BEST_DEALS_FIRST
        )
        assertTrue(hardFix.isNotEmpty())
        assertTrue(hardFix.all { com.example.data.BenchmarkEngine.evaluateFixability(it).scoreOutOf10 <= 4 })
    }

    @Test
    fun cheapestLaptopThumbnailAudit_blocksMacBookNeoAndApplePhotos() {
        val cheapest = LaptopCatalogRepository.allLaptops.minBy { it.lowestPriceOverall }
        assertTrue(
            "Expected non-Apple cheapest laptop, got ${cheapest.fullDisplayName}",
            !cheapest.brand.equals("Apple", ignoreCase = true) && cheapest.lowestPriceOverall < 20000
        )

        // 1. Strict search query must explicitly exclude MacBook / Apple / Neo for non-Apple targets
        val strictQuery = com.example.data.StoreThumbnailRepository.buildStrictLaptopSearchQuery(cheapest)
        assertTrue(strictQuery.contains("-macbook"))
        assertTrue(strictQuery.contains("-neo"))
        assertTrue(strictQuery.contains("-apple"))

        // 2. Store search HTML containing a sponsored MacBook Neo card + real Ultimus laptop card must reject MacBook Neo
        val flipkartSearchHtml = """
            <html>
              <body>
                <div class="card">
                  <a href="/apple-macbook-neo/p/itm123">
                    <img src="https://rukminim2.flixcart.com/image/312/312/xif0q/computer/macbook-neo-sponsored.jpg" alt="Apple MacBook Neo M-chip ₹70,000" />
                  </a>
                </div>
                <div class="card">
                  <a href="/ultimus-lite-celeron/p/itm456">
                    <img src="https://rukminim2.flixcart.com/image/312/312/xif0q/computer/ultimus-lite-14.jpg" alt="${cheapest.fullDisplayName} Laptop" />
                  </a>
                </div>
              </body>
            </html>
        """.trimIndent()
        val extracted = com.example.data.StoreThumbnailRepository.extractProductThumbnailUrlsForLaptop(
            html = flipkartSearchHtml,
            baseUrl = "https://www.flipkart.com/search?q=Ultimus+Lite",
            laptop = cheapest,
            isSearchPage = true,
            requirePositiveMatchOnSearchPage = true
        )
        assertFalse(extracted.any { "macbook" in it.lowercase() })
        assertTrue(extracted.any { "ultimus-lite-14.jpg" in it })

        // 3. Gemini verifier rejects MacBook Neo even if isLaptop=true and high score is reported
        val macBookNeoVerdictA = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            rawJson = """{"isLaptop":true,"detectedBrand":"Apple MacBook Neo","isMacBookOrWrongBrandMismatch":true,"matchesProductIdentity":false,"isCleanProductPhoto":true,"confidenceScore":94,"reason":"Shows pastel Apple MacBook Neo laptop."}""",
            targetBrand = cheapest.brand
        )
        assertTrue(macBookNeoVerdictA is com.example.data.ThumbnailVerificationOutcome.Rejected)

        // Even if model didn't set isMacBookOrWrongBrandMismatch, detectedBrand containing MacBook Neo is rejected for non-Apple target
        val macBookNeoVerdictB = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            rawJson = """{"isLaptop":true,"detectedBrand":"Apple MacBook Neo","isMacBookOrWrongBrandMismatch":false,"matchesProductIdentity":true,"isCleanProductPhoto":true,"confidenceScore":92,"reason":"Studio laptop resembling MacBook Neo."}""",
            targetBrand = cheapest.brand
        )
        assertTrue(macBookNeoVerdictB is com.example.data.ThumbnailVerificationOutcome.Rejected)

        // Real Apple target with MacBook Neo photo is allowed cleanly
        val appleVerdict = com.example.data.ThumbnailGeminiVerifier.parseVerificationJson(
            rawJson = """{"isLaptop":true,"detectedBrand":"Apple MacBook Neo","isMacBookOrWrongBrandMismatch":false,"matchesProductIdentity":true,"isCleanProductPhoto":true,"confidenceScore":95,"reason":"Apple MacBook laptop on clean white background."}""",
            targetBrand = "Apple"
        )
        assertTrue(appleVerdict is com.example.data.ThumbnailVerificationOutcome.Approved)
    }

    @Test
    fun usedLaptopCatalog_loadsAllConditions_ranksTrustedAboveScam_andFiltersCleanly() {
        val allUsed = com.example.data.UsedLaptopCatalogRepository.allUsedLaptops
        assertTrue("Expected at least 20 used laptops, got ${allUsed.size}", allUsed.size >= 20)
        assertTrue(allUsed.minOf { it.lowestUsedPrice } <= 12000)

        // Every used laptop has unique ID, checklist items, battery health, and offers
        assertEquals(allUsed.size, allUsed.map { it.id }.distinct().size)
        assertTrue(allUsed.all { it.inspectionChecklist.isNotEmpty() && it.batteryHealthPercent in 65..100 && it.offers.isNotEmpty() })

        // Verify scam-risk OLX/WhatsApp listings sort to the bottom below Cashify / Amazon Renewed
        val t480 = com.example.data.UsedLaptopCatalogRepository.getById("used-lenovo-thinkpad-t480-i5")!!
        val sortedOffers = t480.sortedOffers
        assertTrue(sortedOffers.first().isRecommendedTrusted)
        assertFalse(sortedOffers.first().isScamRisk)
        assertTrue(sortedOffers.last().isScamRisk)
        assertTrue(sortedOffers.last().buyerSafetyNote.contains("SCAM RISK", ignoreCase = true))

        // Filter by MINT, budget cap, and easy-to-fix
        val mintUnder40k = com.example.data.UsedLaptopCatalogRepository.filterAndSort(
            com.example.model.UsedLaptopFilterState(
                conditionGrade = com.example.model.UsedConditionGrade.MINT,
                maxPriceInr = 40000,
                onlyTrustedSellers = true,
                onlyEasyToFix = true,
                sortOption = com.example.model.UsedLaptopSortOption.MOST_FIXABLE
            )
        )
        assertTrue(mintUnder40k.isNotEmpty())
        assertTrue(mintUnder40k.all {
            it.conditionGrade == com.example.model.UsedConditionGrade.MINT &&
                it.lowestUsedPrice <= 40000 &&
                com.example.data.BenchmarkEngine.evaluateFixability(it.toCatalogLaptop()).scoreOutOf10 >= 8
        })
    }
}

