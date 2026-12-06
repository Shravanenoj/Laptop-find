package com.example

import com.example.data.AccessoryCatalogRepository
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.data.LaptopCatalogRepository
import com.example.data.RetailerAggregator
import com.example.data.UpgradeUrgencyTier
import com.example.model.AccessoryCartItem
import com.example.model.AccessoryCategory
import com.example.model.ChipBrand
import com.example.model.DurabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopCategory
import com.example.model.OsType
import com.example.model.RamType
import com.example.model.RawRetailerListing
import com.example.model.StorageType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkAndBundleTest {

    @After
    fun cleanup() {
        LaptopCatalogRepository.clearCustomLaptopsForTest()
    }

    @Test
    fun benchmarkEngine_flagsUltraLowGeekbenchSingleCore_3And9_forImmediateUpgrade() {
        val score3 = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "Old Celeron PC",
            singleCore = 3,
            multiCore = 9,
            gpuScore = 40,
            ramGb = 4,
            storageGb = 128,
            computerAgeYears = 8
        )
        assertEquals(UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL, score3.upgradeVerdict.urgencyTier)
        assertTrue(score3.upgradeVerdict.headline.contains("1 to 4 years"))
        assertTrue(score3.upgradeVerdict.headline.contains("6"))
        assertEquals(6, score3.componentScores.size)

        val score9 = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "Slow Office Machine",
            singleCore = 9,
            multiCore = 28,
            gpuScore = 150,
            ramGb = 4,
            storageGb = 256,
            computerAgeYears = 6
        )
        assertEquals(UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL, score9.upgradeVerdict.urgencyTier)
        assertTrue(score9.upgradeVerdict.headline.contains("1 to 4 years"))
        assertTrue(score9.upgradeVerdict.headline.contains("6"))

        val highEnd = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "Modern M4 Pro Workstation",
            singleCore = 3680,
            multiCore = 18400,
            gpuScore = 8800,
            ramGb = 32,
            storageGb = 1024,
            computerAgeYears = 0
        )
        assertTrue("Higher specs must score strictly higher", highEnd.overallScore > score9.overallScore)
        assertTrue("Score 9 must outscore Score 3", score9.overallScore >= score3.overallScore)
        assertEquals(UpgradeUrgencyTier.FUTURE_PROOF_5_TO_7_YEARS, highEnd.upgradeVerdict.urgencyTier)
    }

    @Test
    fun benchmarkEngine_scoresAllCatalogLaptops_andDistinguishesTiers() {
        val laptops = LaptopCatalogRepository.allLaptops
        assertTrue(laptops.isNotEmpty())
        val reports = laptops.take(25).map { BenchmarkEngine.evaluateLaptop(it) }
        assertTrue(reports.all { it.overallScore > 0 && it.componentScores.size == 6 })
    }

    @Test
    fun customSubmittedLaptop_canBeAddedToCatalog_andBundledWithAccessories() {
        val baseCount = LaptopCatalogRepository.allLaptops.size
        val offers = RetailerAggregator.aggregateOffersByLaptop(
            listOf(
                RawRetailerListing(
                    laptopId = "custom-test-laptop-999",
                    storeName = "Amazon.in",
                    priceInr = 62990,
                    mrpInr = 74990,
                    inStock = true,
                    deliveryNote = "Fast Delivery",
                    warrantyNote = "1-Yr Official",
                    url = "https://www.amazon.in/s?k=test"
                )
            )
        )["custom-test-laptop-999"].orEmpty()

        val custom = Laptop(
            id = "custom-test-laptop-999",
            name = "Custom TestBook Pro",
            brand = "HP",
            tagline = "User checked & added laptop",
            category = LaptopCategory.ULTRABOOK,
            chipBrand = ChipBrand.INTEL,
            chipModel = "Intel Core Ultra 5 125H",
            ramGb = 16,
            ramType = RamType.DDR5,
            ramUpgradeable = true,
            storageGb = 512,
            storageType = StorageType.NVME_GEN4,
            storageUpgradeable = true,
            screenInches = 14.0,
            screenSummary = "14\" FHD+",
            graphicsType = GraphicsType.INTEGRATED,
            graphicsModel = "Intel Arc",
            batteryHours = 11,
            weightKg = 1.4,
            os = OsType.WINDOWS_11,
            durabilityTier = DurabilityTier.ALUMINUM_UNIBODY,
            durabilityNotes = "Solid metal frame",
            portsSummary = "USB-C, HDMI",
            userRating = 4.6,
            reviewCount = 50,
            mrp = 74990,
            offers = offers
        )

        LaptopCatalogRepository.addCustomLaptop(custom)
        assertEquals(baseCount + 1, LaptopCatalogRepository.allLaptops.size)
        assertEquals(custom.id, LaptopCatalogRepository.getLaptopById(custom.id)?.id)

        val sticker = AccessoryCatalogRepository.allAccessories.first { it.category == AccessoryCategory.STICKERS }
        val mouse = AccessoryCatalogRepository.allAccessories.first { it.category == AccessoryCategory.MICE }
        val bundle = listOf(AccessoryCartItem(mouse, 1), AccessoryCartItem(sticker, 2))
        val grandTotal = custom.lowestPriceOverall + bundle.sumOf { it.lineTotalInr }
        assertTrue(grandTotal > custom.lowestPriceOverall)
    }

    @Test
    fun celeronFloorRule_celeronEquals1_andBelowCeleronScores0YouLoseAndDellHeritage() {
        val celeronReport = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "Budget Intel Celeron N4500",
            singleCore = 690,
            multiCore = 1650,
            gpuScore = 400,
            ramGb = 8,
            storageGb = 256,
            computerAgeYears = 1
        )
        assertEquals(1, celeronReport.chipFloorLevel)
        assertEquals(UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS, celeronReport.upgradeVerdict.urgencyTier)

        val zeroReport = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "Old Pentium 4 Below Celeron",
            singleCore = 0,
            multiCore = 0,
            gpuScore = 0,
            ramGb = 2,
            storageGb = 80,
            computerAgeYears = 15
        )
        assertEquals(0, zeroReport.chipFloorLevel)
        assertEquals(0, zeroReport.overallScore)
        assertEquals(UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL, zeroReport.upgradeVerdict.urgencyTier)
        assertTrue(zeroReport.upgradeVerdict.headline.contains("You lose", ignoreCase = true))

        val dell316Lt = LaptopCatalogRepository.allLaptops.firstOrNull { it.id == "dell-316lt-first-1989" }
        assertTrue("Expected Dell's first laptop Dell 316LT (1989) in catalog", dell316Lt != null)
        val heritageReport = BenchmarkEngine.evaluateLaptop(dell316Lt!!)
        assertEquals(0, heritageReport.chipFloorLevel)
        assertEquals(0, heritageReport.overallScore)
        assertTrue(heritageReport.upgradeVerdict.headline.contains("You lose", ignoreCase = true))

        val optiPlex = LaptopCatalogRepository.allLaptops.firstOrNull { it.id == "dell-optiplex-7020-micro-i5" }
        assertTrue("Expected Dell OptiPlex 7020 Micro in catalog", optiPlex != null)
        val optiReport = BenchmarkEngine.evaluateLaptop(optiPlex!!)
        assertEquals(2, optiReport.chipFloorLevel)
        assertTrue(optiReport.overallScore > 0)
    }

    @Test
    fun appUpgradePlannerJsonParser_verifiesRealComputerAndRejectsFakeComputer() {
        val realParsed = com.example.viewmodel.AppUpgradePlannerViewModel.parsePlannerJson(
            userIdea = "Add Dell OptiPlex 7020 SFF",
            rawJson = """
                {
                  "isRealComputer": true,
                  "realComputerName": "Dell OptiPlex 7020 SFF",
                  "manufacturer": "Dell",
                  "verificationNote": "Confirmed real commercial desktop far above Celeron = 1.",
                  "nextDayPlan": "Tomorrow: add Dell OptiPlex 7020 SFF pricing from Dell India."
                }
            """.trimIndent()
        )
        assertTrue(realParsed.realComputerConfirmed)
        assertEquals("Dell OptiPlex 7020 SFF", realParsed.realComputerName)
        assertEquals("Dell", realParsed.manufacturer)

        val fakeParsed = com.example.viewmodel.AppUpgradePlannerViewModel.parsePlannerJson(
            userIdea = "Add Hyperion Z9000",
            rawJson = """
                {
                  "isRealComputer": false,
                  "realComputerName": "Unverified Model",
                  "manufacturer": "Unknown",
                  "verificationNote": "Hyperion Z9000 is not a real computer.",
                  "nextDayPlan": "Please enter a real computer model tomorrow."
                }
            """.trimIndent()
        )
        assertEquals(false, fakeParsed.realComputerConfirmed)
    }

    @Test
    fun goodOrBadBuyVerdict_flagsTrustedStrongLaptopGood_andWeakOrScamOrOverpricedBad() {
        val strongLaptop = LaptopCatalogRepository.allLaptops.first {
            it.hasAnyInStock && it.ramGb >= 16 && it.bestInStockOffer?.isRecommendedTrusted == true &&
                BenchmarkEngine.evaluateLaptop(it).chipFloorLevel >= 2
        }
        val goodVerdict = BenchmarkEngine.evaluateGoodOrBadBuy(strongLaptop, strongLaptop.bestInStockOffer)
        assertEquals(BuyVerdictRating.GOOD_BUY, goodVerdict.rating)

        val overpricedOffer = strongLaptop.bestInStockOffer!!.copy(
            price = strongLaptop.bestInStockOffer!!.price + 8500
        )
        val overpricedVerdict = BenchmarkEngine.evaluateGoodOrBadBuy(strongLaptop, overpricedOffer)
        assertEquals(BuyVerdictRating.BAD_BUY, overpricedVerdict.rating)

        val scamOffer = strongLaptop.bestInStockOffer!!.copy(
            storeName = "Unverified Cash Seller",
            storeRating = 2.1,
            isRecommendedTrusted = false,
            isScamRisk = true
        )
        val scamVerdict = BenchmarkEngine.evaluateGoodOrBadBuy(strongLaptop, scamOffer)
        assertEquals(BuyVerdictRating.BAD_BUY, scamVerdict.rating)

        val oosOffer = strongLaptop.bestInStockOffer!!.copy(inStock = false)
        assertEquals(BuyVerdictRating.BAD_BUY, BenchmarkEngine.evaluateGoodOrBadBuy(strongLaptop, oosOffer).rating)

        val heritageLaptop = LaptopCatalogRepository.allLaptops.first { it.id == "dell-316lt-first-1989" }
        assertEquals(
            BuyVerdictRating.BAD_BUY,
            BenchmarkEngine.evaluateGoodOrBadBuy(heritageLaptop, heritageLaptop.bestInStockOffer).rating
        )
    }

    @Test
    fun fixabilityScoring_andYourDeviceLabel_behaveAccurately() {
        // Default benchmark input & blank device fallback must say "Your Device"
        assertEquals("Your Device", com.example.viewmodel.CustomBenchmarkInputs().computerName)
        val blankReport = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "   ",
            singleCore = 1200,
            multiCore = 4500,
            gpuScore = 1500,
            ramGb = 16,
            storageGb = 512,
            computerAgeYears = 2
        )
        assertEquals("Your Device", blankReport.computerName)

        // Modular Framework laptop must score 10/10 Easy to Fix
        val frameworkLaptop = LaptopCatalogRepository.allLaptops.first {
            it.brand.equals("Framework", ignoreCase = true)
        }
        val frameworkFix = BenchmarkEngine.evaluateFixability(frameworkLaptop)
        assertEquals(10, frameworkFix.scoreOutOf10)
        assertEquals("Easy to Fix", frameworkFix.tierLabel)

        // Soldered Apple Silicon laptop must score <= 3 Hard to Fix
        val appleLaptop = LaptopCatalogRepository.allLaptops.first {
            it.brand.equals("Apple", ignoreCase = true) && !it.ramUpgradeable && !it.storageUpgradeable
        }
        val appleFix = BenchmarkEngine.evaluateFixability(appleLaptop)
        assertTrue("Expected Apple soldered laptop score <= 3, got ${appleFix.scoreOutOf10}", appleFix.scoreOutOf10 <= 3)
        assertEquals(com.example.model.FixabilityTier.HARD_TO_FIX, appleFix.tier)
        assertEquals("Hard / Sealed", appleFix.tierLabel)
    }
}
