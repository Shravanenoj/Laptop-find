package com.example.data

import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.FixabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.RamType
import com.example.model.StorageType
import com.example.model.StoreOffer
import kotlin.math.roundToInt

data class FixabilityReport(
    val scoreOutOf10: Int,
    val tier: FixabilityTier,
    val tierLabel: String,
    val summary: String,
    val ramRepairNote: String,
    val storageRepairNote: String,
    val batteryRepairNote: String,
    val sparePartsIndiaNote: String
)

enum class BuyVerdictRating {
    GOOD_BUY,
    FAIR_BUY,
    BAD_BUY
}

data class LaptopBuyVerdict(
    val rating: BuyVerdictRating,
    val badgeText: String,
    val shortReason: String,
    val detailExplanation: String
)

enum class UpgradeUrgencyTier(val label: String) {
    UPGRADE_NOW_CRITICAL("Upgrade Needed Soon"),
    UPGRADE_1_TO_3_YEARS("Plan Upgrade (1–4 Yrs)"),
    HOLD_3_TO_5_YEARS("Keep Using (3–5 Yrs)"),
    FUTURE_PROOF_5_TO_7_YEARS("No Upgrade Needed (5–7+ Yrs)")
}

data class ComponentBenchmarkScore(
    val componentName: String,
    val specLabel: String,
    val score: Int,
    val maxReference: Int,
    val tierLabel: String,
    val beginnerSummary: String
) {
    val normalizedFraction: Float
        get() = if (score <= 0) {
            0f
        } else {
            (score.toFloat() / maxReference.coerceAtLeast(1).toFloat()).coerceIn(0.03f, 1f)
        }
}

data class UpgradeVerdict(
    val urgencyTier: UpgradeUrgencyTier,
    val badgeLabel: String,
    val headline: String,
    val upgradeWindowText: String,
    val explanation: String
)

data class LaptopBenchmarkReport(
    val computerName: String,
    val singleCoreScore: Int,
    val multiCoreScore: Int,
    val gpuScore: Int,
    val ramScore: Int,
    val storageScore: Int,
    val displayBatteryScore: Int,
    val overallScore: Int,
    val chipFloorLevel: Int,
    val chipFloorLabel: String,
    val componentScores: List<ComponentBenchmarkScore>,
    val upgradeVerdict: UpgradeVerdict
)

object BenchmarkEngine {

    const val CELERON_BASELINE_SINGLE_CORE = 690

    private fun isBelowCeleronChipText(chipLower: String): Boolean {
        return "386" in chipLower ||
            "486" in chipLower ||
            "316lt" in chipLower ||
            "turbo pc" in chipLower ||
            "pentium ii" in chipLower ||
            "pentium iii" in chipLower ||
            "pentium 4" in chipLower ||
            "core 2" in chipLower ||
            "sempron" in chipLower ||
            "e1-" in chipLower ||
            "e2-" in chipLower ||
            "atom" in chipLower ||
            "below celeron" in chipLower
    }

    private fun isCeleronFloorChipText(chipLower: String): Boolean {
        return "celeron" in chipLower ||
            "athlon" in chipLower ||
            "n4500" in chipLower ||
            "n4020" in chipLower ||
            "n4120" in chipLower
    }

    private fun computeChipFloorInfo(singleCore: Int, chipLower: String): Pair<Int, String> {
        return when {
            isBelowCeleronChipText(chipLower) || singleCore < CELERON_BASELINE_SINGLE_CORE ->
                0 to "0 · Below Celeron — YOU LOSE! (Upgrade Needed)"
            isCeleronFloorChipText(chipLower) || singleCore < 1000 ->
                1 to "1 · Celeron Baseline (Weakest Modern Chip Today)"
            else ->
                2 to "2+ · Faster Than Celeron Baseline"
        }
    }

    fun evaluateLaptop(laptop: Laptop): LaptopBenchmarkReport {
        val chip = laptop.chipModel.lowercase()
        val gpu = laptop.graphicsModel.lowercase()

        val singleCore = when {
            isBelowCeleronChipText(chip) -> 0
            "m4 max" in chip || "m4 pro" in chip -> 3820
            "m4" in chip -> 3680
            "m3 max" in chip || "m3 pro" in chip -> 3180
            "m3" in chip -> 3040
            "ultra 9" in chip || "285h" in chip || "288v" in chip -> 2960
            "ryzen ai 9" in chip || "hx 370" in chip || "hx 375" in chip -> 2880
            "ultra 7" in chip || "258v" in chip || "255h" in chip -> 2740
            "m2" in chip -> 2620
            "x elite" in chip -> 2680
            "i9-14" in chip || "i9-13" in chip || "ryzen 9" in chip -> 2640
            "i7-14" in chip || "i7-13" in chip || "core 7" in chip || "ryzen 7 8" in chip || "ryzen 7 7" in chip -> 2440
            "ultra 5" in chip || "226v" in chip || "225h" in chip -> 2380
            "x plus" in chip -> 2360
            "m1" in chip -> 2320
            "i5-13" in chip || "i5-14" in chip || "core 5" in chip || "ryzen 5 7" in chip || "ryzen 5 8" in chip -> 2180
            "i7-12" in chip || "i5-12" in chip || "ryzen 7 5" in chip -> 1960
            "ryzen 5 5" in chip || "ryzen 5 7520" in chip -> 1640
            "core 3" in chip || "i3-13" in chip || "i3-12" in chip || "ryzen 3 7" in chip -> 1580
            "n100" in chip || "n200" in chip -> 1180
            "celeron" in chip || "athlon" in chip || "pentium" in chip || "n4500" in chip || "n4020" in chip -> 690
            "mediatek" in chip || "kompanio" in chip -> 740
            else -> 1820
        }

        val multiCore = when {
            isBelowCeleronChipText(chip) -> 0
            "m4 max" in chip -> 24600
            "m4 pro" in chip -> 21200
            "ultra 9" in chip || "i9-14" in chip || "ryzen 9 8" in chip || "ryzen 9 7" in chip -> 17800
            "ryzen ai 9" in chip || "m3 max" in chip -> 16400
            "m4" in chip -> 14600
            "ultra 7" in chip || "i7-13" in chip || "i7-14" in chip || "ryzen 7 8" in chip -> 12900
            "m3 pro" in chip || "x elite" in chip -> 13400
            "i5-13" in chip || "i5-14" in chip || "ultra 5" in chip || "ryzen 7 7" in chip -> 10400
            "m3" in chip -> 11800
            "m2" in chip -> 9800
            "ryzen 5 7" in chip || "ryzen 5 8" in chip || "core 5" in chip || "x plus" in chip -> 9200
            "i5-12" in chip || "ryzen 5 5" in chip || "m1" in chip -> 8300
            "i3-13" in chip || "i3-12" in chip || "core 3" in chip || "ryzen 3 7" in chip -> 5400
            "n100" in chip || "n200" in chip -> 3100
            "celeron" in chip || "athlon" in chip || "pentium" in chip -> 1650
            else -> 7200
        }

        val gpuScore = when {
            "rtx 5090" in gpu -> 14800
            "rtx 5080" in gpu || "rtx 4090" in gpu -> 13200
            "rtx 4080" in gpu || "rtx 5070" in gpu -> 11400
            "rtx 4070" in gpu || "rtx 3500" in gpu -> 9200
            "rtx 4060" in gpu || "rx 7700" in gpu || "rtx 3000" in gpu -> 7800
            "rtx 4050" in gpu || "rtx 3060" in gpu -> 6400
            "rtx 3050" in gpu -> 4900
            "rtx 2050" in gpu || "rx 6550" in gpu || "gtx 1650" in gpu -> 3700
            laptop.graphicsType == GraphicsType.DEDICATED -> 5200
            "m4 max" in chip || "m3 max" in chip -> 9600
            "m4 pro" in chip || "m3 pro" in chip -> 6800
            laptop.chipBrand == ChipBrand.APPLE -> 4400
            "arc" in gpu || "radeon 8" in gpu || "radeon 7" in gpu -> 3200
            "iris xe" in gpu || "radeon" in gpu -> 2100
            else -> 1150
        }

        val ramScore = if (singleCore == 0) 0 else computeRamScore(laptop.ramGb, laptop.ramType, laptop.ramUpgradeable)
        val storageScore = if (singleCore == 0) 0 else computeStorageScore(laptop.storageGb, laptop.storageType, laptop.storageUpgradeable)
        val displayBatteryScore = if (singleCore == 0) 0 else computeDisplayBatteryScore(laptop)

        val (floorLevel, floorLabel) = computeChipFloorInfo(singleCore, chip)
        val overall = if (singleCore == 0) {
            0
        } else {
            computeOverallScore(
                singleCore = singleCore,
                multiCore = multiCore,
                gpuScore = gpuScore,
                ramScore = ramScore,
                storageScore = storageScore,
                displayBatteryScore = displayBatteryScore
            )
        }

        val components = buildComponentList(
            singleCore = singleCore,
            multiCore = multiCore,
            gpuScore = gpuScore,
            ramScore = ramScore,
            storageScore = storageScore,
            displayBatteryScore = displayBatteryScore,
            cpuLabel = laptop.chipModel,
            gpuLabel = laptop.graphicsModel,
            ramLabel = "${laptop.ramGb} GB ${laptop.ramType.label}" + if (laptop.ramUpgradeable) " (Upgradeable)" else "",
            storageLabel = "${laptop.formattedStorage} ${laptop.storageType.label}" + if (laptop.storageUpgradeable) " (Upgradeable)" else "",
            displayLabel = "${laptop.screenInches}\" ${laptop.refreshRateHz}Hz · ${laptop.batteryHours}h battery"
        )

        val verdict = computeUpgradeVerdict(
            singleCore = singleCore,
            multiCore = multiCore,
            gpuScore = gpuScore,
            ramGb = laptop.ramGb,
            ramUpgradeable = laptop.ramUpgradeable,
            overallScore = overall,
            ageYears = (2026 - laptop.releaseYear).coerceAtLeast(0),
            chipFloorLevel = floorLevel
        )

        return LaptopBenchmarkReport(
            computerName = laptop.fullDisplayName,
            singleCoreScore = singleCore,
            multiCoreScore = multiCore,
            gpuScore = gpuScore,
            ramScore = ramScore,
            storageScore = storageScore,
            displayBatteryScore = displayBatteryScore,
            overallScore = overall,
            chipFloorLevel = floorLevel,
            chipFloorLabel = floorLabel,
            componentScores = components,
            upgradeVerdict = verdict
        )
    }

    /**
     * Evaluates user-typed Geekbench-style scores (for example 0 for below-Celeron vintage PCs,
     * 3 or 9, 690 for Intel Celeron baseline = 1, 2180 for i5, 3680 for M4).
     * Celeron (690) is Level 1 (weakest modern baseline); anything lower than Celeron scores Level 0 ("You Lose -> Upgrade").
     */
    fun evaluateCustomBenchmark(
        computerName: String,
        singleCore: Int,
        multiCore: Int,
        gpuScore: Int,
        ramGb: Int,
        storageGb: Int,
        computerAgeYears: Int = 0
    ): LaptopBenchmarkReport {
        val safeSingle = singleCore.coerceAtLeast(0)
        val safeMulti = multiCore.coerceAtLeast(safeSingle)
        val safeGpu = gpuScore.coerceAtLeast(0)
        val safeRam = ramGb.coerceAtLeast(1)
        val safeStorage = storageGb.coerceAtLeast(1)

        val nameLower = computerName.lowercase()
        val isZeroLoseFloor = safeSingle == 0 || isBelowCeleronChipText(nameLower)

        val ramScore = if (isZeroLoseFloor) 0 else computeRamScore(
            ramGb = safeRam,
            ramType = if (safeRam >= 16) RamType.DDR5 else RamType.DDR4,
            upgradeable = true
        )
        val storageScore = if (isZeroLoseFloor) 0 else computeStorageScore(
            storageGb = safeStorage,
            storageType = if (safeStorage >= 512) StorageType.NVME_GEN4 else StorageType.NVME_GEN3,
            upgradeable = true
        )
        val displayBatteryScore = when {
            isZeroLoseFloor -> 0
            safeSingle < 300 -> 450
            safeSingle < 1000 -> 1100
            else -> 1850
        }

        val (floorLevel, floorLabel) = computeChipFloorInfo(safeSingle, nameLower)
        val overall = if (isZeroLoseFloor) {
            0
        } else {
            computeOverallScore(
                singleCore = safeSingle,
                multiCore = safeMulti,
                gpuScore = safeGpu,
                ramScore = ramScore,
                storageScore = storageScore,
                displayBatteryScore = displayBatteryScore
            )
        }

        val components = buildComponentList(
            singleCore = safeSingle,
            multiCore = safeMulti,
            gpuScore = safeGpu,
            ramScore = ramScore,
            storageScore = storageScore,
            displayBatteryScore = displayBatteryScore,
            cpuLabel = if (floorLevel == 0) {
                "Geekbench Single-Core: $safeSingle (Below Celeron = 0)"
            } else {
                "Geekbench Single-Core: $safeSingle"
            },
            gpuLabel = "Graphics Score: $safeGpu",
            ramLabel = "$safeRam GB System Memory",
            storageLabel = if (safeStorage >= 1024) "${safeStorage / 1024} TB Storage" else "$safeStorage GB Storage",
            displayLabel = "System Age: $computerAgeYears yrs"
        )

        val verdict = computeUpgradeVerdict(
            singleCore = safeSingle,
            multiCore = safeMulti,
            gpuScore = safeGpu,
            ramGb = safeRam,
            ramUpgradeable = true,
            overallScore = overall,
            ageYears = computerAgeYears,
            chipFloorLevel = floorLevel
        )

        return LaptopBenchmarkReport(
            computerName = computerName.ifBlank { "Your Device" },
            singleCoreScore = safeSingle,
            multiCoreScore = safeMulti,
            gpuScore = safeGpu,
            ramScore = ramScore,
            storageScore = storageScore,
            displayBatteryScore = displayBatteryScore,
            overallScore = overall,
            chipFloorLevel = floorLevel,
            chipFloorLabel = floorLabel,
            componentScores = components,
            upgradeVerdict = verdict
        )
    }

    private fun computeRamScore(ramGb: Int, ramType: RamType, upgradeable: Boolean): Int {
        val capacityBase = (ramGb.coerceIn(2, 64) * 58)
        val speedBonus = when (ramType) {
            RamType.UNIFIED, RamType.LPDDR5X -> 520
            RamType.DDR5, RamType.LPDDR5 -> 400
            RamType.DDR4 -> 220
            RamType.ANY -> 180
        }
        val upgradeBonus = if (upgradeable) 160 else 0
        return capacityBase + speedBonus + upgradeBonus
    }

    private fun computeStorageScore(storageGb: Int, storageType: StorageType, upgradeable: Boolean): Int {
        val capacityBase = ((storageGb / 128.0).coerceIn(0.5, 16.0) * 190.0).roundToInt()
        val typeBonus = when (storageType) {
            StorageType.NVME_GEN5 -> 820
            StorageType.NVME_GEN4 -> 580
            StorageType.NVME_GEN3 -> 360
            StorageType.UFS_EMMC -> 90
            StorageType.ANY -> 250
        }
        val upgradeBonus = if (upgradeable) 150 else 0
        return capacityBase + typeBonus + upgradeBonus
    }

    private fun computeDisplayBatteryScore(laptop: Laptop): Int {
        val panelScore = if (laptop.displayPanel == DisplayPanelFilter.OLED_MINI_LED) 950 else 560
        val refreshScore = when {
            laptop.refreshRateHz >= 165 -> 580
            laptop.refreshRateHz >= 120 -> 440
            else -> 210
        }
        val batteryScore = (laptop.batteryHours.coerceIn(3, 22) * 58)
        val touchBonus = if (laptop.touchscreen) 160 else 0
        return panelScore + refreshScore + batteryScore + touchBonus
    }

    private fun computeOverallScore(
        singleCore: Int,
        multiCore: Int,
        gpuScore: Int,
        ramScore: Int,
        storageScore: Int,
        displayBatteryScore: Int
    ): Int {
        // Weighted composite where strictly higher scores across any component produce a higher overall computer score.
        val weighted = (singleCore * 1.15) +
            (multiCore * 0.24) +
            (gpuScore * 0.28) +
            (ramScore * 0.65) +
            (storageScore * 0.45) +
            (displayBatteryScore * 0.42)
        return weighted.roundToInt().coerceAtLeast(0)
    }

    private fun buildComponentList(
        singleCore: Int,
        multiCore: Int,
        gpuScore: Int,
        ramScore: Int,
        storageScore: Int,
        displayBatteryScore: Int,
        cpuLabel: String,
        gpuLabel: String,
        ramLabel: String,
        storageLabel: String,
        displayLabel: String
    ): List<ComponentBenchmarkScore> {
        return listOf(
            ComponentBenchmarkScore(
                componentName = "CPU Single-Core (Geekbench-Style)",
                specLabel = cpuLabel,
                score = singleCore,
                maxReference = 3900,
                tierLabel = scoreTierLabel(singleCore, 600, 1500, 2400),
                beginnerSummary = when {
                    singleCore < 500 -> "Super slow single-core speed — opening apps & clicking links will lag noticeably."
                    singleCore < 1500 -> "Basic everyday speed for docs, YouTube & simple web browsing."
                    singleCore < 2400 -> "Fast everyday snap — smooth coding, Chrome tabs & Office."
                    else -> "Flagship instant speed — flies through heavy apps for years."
                }
            ),
            ComponentBenchmarkScore(
                componentName = "CPU Multi-Core (Multitasking)",
                specLabel = "Parallel & Background Tasks",
                score = multiCore,
                maxReference = 22000,
                tierLabel = scoreTierLabel(multiCore, 2500, 7500, 12500),
                beginnerSummary = when {
                    multiCore < 2500 -> "Struggles when Zoom + multiple browser tabs run together."
                    multiCore < 7500 -> "Handles normal study, spreadsheets & 10 tabs fine."
                    multiCore < 12500 -> "Great for compiling code, Zoom + heavy multitasking."
                    else -> "Workstation muscle for 4K renders, VMs & large codebases."
                }
            ),
            ComponentBenchmarkScore(
                componentName = "Graphics / GPU",
                specLabel = gpuLabel,
                score = gpuScore,
                maxReference = 13500,
                tierLabel = scoreTierLabel(gpuScore, 1500, 4000, 7500),
                beginnerSummary = when {
                    gpuScore < 1500 -> "Display & video playback only — not meant for 3D gaming."
                    gpuScore < 4000 -> "Good for 1080p editing & casual/esports titles."
                    gpuScore < 7500 -> "Solid 1080p/1440p gaming, Blender & Premiere exports."
                    else -> "Pro-grade RTX/Pro graphics for AAA gaming & 3D AI."
                }
            ),
            ComponentBenchmarkScore(
                componentName = "Memory (RAM)",
                specLabel = ramLabel,
                score = ramScore,
                maxReference = 4200,
                tierLabel = scoreTierLabel(ramScore, 750, 1300, 2100),
                beginnerSummary = when {
                    ramScore < 750 -> "Very tight memory — browsers will reload tabs frequently."
                    ramScore < 1300 -> "8 GB tier: fine for light work; 16 GB feels smoother long-term."
                    ramScore < 2100 -> "Sweet spot (16–24 GB) for smooth multi-year performance."
                    else -> "Massive memory headroom for creative suites & future AI."
                }
            ),
            ComponentBenchmarkScore(
                componentName = "Storage (SSD Drive)",
                specLabel = storageLabel,
                score = storageScore,
                maxReference = 3600,
                tierLabel = scoreTierLabel(storageScore, 450, 1100, 1900),
                beginnerSummary = when {
                    storageScore < 450 -> "Slow flash drive — large OS updates & apps load slowly."
                    storageScore < 1100 -> "Quick SSD boot times for daily files & schoolwork."
                    storageScore < 1900 -> "Fast PCIe Gen4/Gen3 NVMe — plenty of room & quick copies."
                    else -> "Ultra-fast massive SSD for giant video projects & game libraries."
                }
            ),
            ComponentBenchmarkScore(
                componentName = "Display, Hz & Battery",
                specLabel = displayLabel,
                score = displayBatteryScore,
                maxReference = 3100,
                tierLabel = scoreTierLabel(displayBatteryScore, 950, 1550, 2150),
                beginnerSummary = "Combines panel clarity, refresh smoothness & unplugged battery endurance."
            )
        )
    }

    private fun scoreTierLabel(score: Int, lowCutoff: Int, midCutoff: Int, highCutoff: Int): String = when {
        score < lowCutoff -> "Very Low"
        score < midCutoff -> "Basic"
        score < highCutoff -> "Strong"
        else -> "Elite"
    }

    private fun computeUpgradeVerdict(
        singleCore: Int,
        multiCore: Int,
        gpuScore: Int,
        ramGb: Int,
        ramUpgradeable: Boolean,
        overallScore: Int,
        ageYears: Int,
        chipFloorLevel: Int
    ): UpgradeVerdict {
        return when {
            chipFloorLevel == 0 || singleCore < CELERON_BASELINE_SINGLE_CORE || overallScore < 1400 -> {
                UpgradeVerdict(
                    urgencyTier = UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL,
                    badgeLabel = "SCORE 0 · YOU LOSE · UPGRADE",
                    headline = "Score 0 (Lower than Celeron = 1): You lose — please get a new computer in 1 to 4 years, or 6 if you want",
                    upgradeWindowText = "YOU LOSE (0 vs Celeron = 1) · Upgrade now / 1 to 4 years (6 max)",
                    explanation = "Celeron is level 1 (weakest chip sold today at 690 single-core). Anything lower scores 0: Single-Core $singleCore / Total $overallScore means you lose on speed and modern app support — upgrade right away!"
                )
            }
            chipFloorLevel == 1 || singleCore < 1200 || ramGb <= 4 || ageYears >= 6 || overallScore < 4000 -> {
                UpgradeVerdict(
                    urgencyTier = UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS,
                    badgeLabel = "LEVEL 1 · CELERON FLOOR",
                    headline = "Celeron = 1 (Weakest modern chip today): plan to get a new computer in 1 to 4 years (or 6 if you want)",
                    upgradeWindowText = "Baseline Level 1 · Upgrade in 1 to 4 years (6 yrs if light use)",
                    explanation = "Single-core ($singleCore) & overall score ($overallScore) sit at today's entry Celeron floor (1). Works for basic docs & browsing, but upgrade in 1–4 years for comfortable speed."
                )
            }
            singleCore < 2200 || overallScore < 7200 -> {
                val ramNote = if (!ramUpgradeable && ramGb <= 8) {
                    " Note: 8 GB soldered RAM is the main bottleneck."
                } else ""
                UpgradeVerdict(
                    urgencyTier = UpgradeUrgencyTier.HOLD_3_TO_5_YEARS,
                    badgeLabel = "KEEP 3–5 YEARS",
                    headline = "Good computer — upgrade in 3 to 5 years (or 6 years if light use)",
                    upgradeWindowText = "No rush · Hold for 3–5 years",
                    explanation = "Strong overall score ($overallScore, Single-Core $singleCore, GPU $gpuScore). Handles coding, college & daily multitasking comfortably without needing an immediate replacement.$ramNote"
                )
            }
            else -> {
                UpgradeVerdict(
                    urgencyTier = UpgradeUrgencyTier.FUTURE_PROOF_5_TO_7_YEARS,
                    badgeLabel = "DO NOT UPGRADE",
                    headline = "No upgrade needed! High-score machine ready for 5 to 7+ years",
                    upgradeWindowText = "Future-proof · Keep for 5–7+ years",
                    explanation = "Excellent overall score ($overallScore · Single-Core $singleCore · Multi-Core $multiCore). Higher scores mean much better longevity — you're set for years!"
                )
            }
        }
    }

    /**
     * Beginner-friendly "Good or Bad Buy?" verdict for browsing, details, and store/price selection.
     */
    fun evaluateGoodOrBadBuy(
        laptop: Laptop,
        selectedOffer: StoreOffer? = laptop.bestInStockOffer
    ): LaptopBuyVerdict {
        val report = evaluateLaptop(laptop)
        val lowestPrice = laptop.bestInStockOffer?.price ?: laptop.lowestPriceOverall
        val offerPriceDelta = if (selectedOffer != null && selectedOffer.inStock && lowestPrice > 0) {
            selectedOffer.price - lowestPrice
        } else {
            0
        }

        if (selectedOffer?.isScamRisk == true) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD BUY · SCAM RISK",
                shortReason = "Avoid ${selectedOffer.storeName} (${selectedOffer.storeRating}★) — pick a 4.5★+ trusted store",
                detailExplanation = "${selectedOffer.storeName} is flagged as a risky seller (${selectedOffer.storeRating}★) with unverified invoice or cash-only risk. Switch to a 4.5★+ Recommended Trusted Store before buying."
            )
        }

        if (selectedOffer != null && !selectedOffer.inStock) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD BUY · OUT OF STOCK",
                shortReason = "${selectedOffer.storeName} is currently out of stock",
                detailExplanation = "This store listing is out of stock right now. Pick another in-stock trusted store or check a different model."
            )
        }

        if (!laptop.hasAnyInStock) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD · NOT IN STOCK",
                shortReason = "Currently unavailable across listed Indian stores",
                detailExplanation = "No Indian store currently has stock at a verified price. Check back later or pick an in-stock alternative."
            )
        }

        if (report.chipFloorLevel == 0) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD BUY · OBSOLETE (0)",
                shortReason = "Slower than Celeron (1) — vintage / collector machine only",
                detailExplanation = "Score 0 (below Celeron = 1). Too slow for modern web browsing, video calls, and apps — pick a modern Core i3 / i5 / Ryzen 5+ laptop instead."
            )
        }

        if (report.chipFloorLevel == 1 || laptop.ramGb <= 4) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD BUY · TOO WEAK",
                shortReason = "${laptop.chipModel} (${laptop.ramGb} GB) hits the weakest Celeron floor",
                detailExplanation = "With ${laptop.chipModel} & ${laptop.ramGb} GB RAM (Total Score ${report.overallScore}), this sits on today's weakest Celeron tier. Spend slightly more for Core i3/i5 or Ryzen 5 with 16 GB RAM."
            )
        }

        if (offerPriceDelta > 5000 && selectedOffer != null) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.BAD_BUY,
                badgeText = "BAD PRICE (+₹${offerPriceDelta / 1000}k)",
                shortReason = "${selectedOffer.storeName} charges ₹$offerPriceDelta extra vs lowest store",
                detailExplanation = "${laptop.fullDisplayName} itself is capable (Score ${report.overallScore}), but ${selectedOffer.storeName} is ₹$offerPriceDelta costlier than the cheapest trusted store. Switch to a lower price card!"
            )
        }

        if (selectedOffer != null && !selectedOffer.isRecommendedTrusted) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.FAIR_BUY,
                badgeText = "CAUTION · UNVERIFIED STORE",
                shortReason = "Specs score ${report.overallScore}, but ${selectedOffer.storeName} (${selectedOffer.storeRating}★) isn't verified",
                detailExplanation = "Hardware is solid (Total Score ${report.overallScore}), yet ${selectedOffer.storeName} has a lower ${selectedOffer.storeRating}★ rating. Consider choosing a 4.5★+ Recommended Trusted Store."
            )
        }

        if (!laptop.ramUpgradeable && laptop.ramGb <= 8 && report.overallScore < 7200) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.FAIR_BUY,
                badgeText = "FAIR BUY · 8 GB FIXED",
                shortReason = "Good for light daily tasks, but 8 GB RAM cannot be upgraded later",
                detailExplanation = "Solid score (${report.overallScore}) and fair store price, though 8 GB soldered RAM limits heavy multitasking after 2–3 years."
            )
        }

        if (offerPriceDelta in 1501..5000 && selectedOffer != null) {
            return LaptopBuyVerdict(
                rating = BuyVerdictRating.FAIR_BUY,
                badgeText = "FAIR · +₹$offerPriceDelta VS BEST",
                shortReason = "Good laptop (Score ${report.overallScore}), slightly cheaper elsewhere",
                detailExplanation = "Strong overall machine (Score ${report.overallScore}) at a trusted store, though you can save ₹$offerPriceDelta at the top lowest offer."
            )
        }

        val priceLabel = selectedOffer?.let { " · ${it.storeName} (${it.storeRating}★)" }.orEmpty()
        return LaptopBuyVerdict(
            rating = BuyVerdictRating.GOOD_BUY,
            badgeText = "GOOD BUY · SCORE ${report.overallScore}",
            shortReason = "${laptop.ramGb} GB · ${laptop.chipModel}$priceLabel",
            detailExplanation = "Recommended buy! Total Benchmark Score ${report.overallScore} (${laptop.chipModel}, ${laptop.ramGb} GB RAM, ${laptop.formattedStorage}) with trusted seller warranty & fair pricing."
        )
    }

    fun evaluateFixability(laptop: Laptop): FixabilityReport {
        val brandLower = laptop.brand.trim().lowercase()
        val nameLower = laptop.name.lowercase()

        var score = 4
        if (laptop.ramUpgradeable && laptop.ramType != RamType.UNIFIED) {
            score += 2
        } else if (laptop.ramType == RamType.UNIFIED ||
            laptop.ramType == RamType.LPDDR5 ||
            laptop.ramType == RamType.LPDDR5X
        ) {
            score -= 1
        }

        if (laptop.storageUpgradeable && laptop.storageType != StorageType.UFS_EMMC) {
            score += 2
        } else if (laptop.storageType == StorageType.UFS_EMMC) {
            score -= 1
        }

        score += when (laptop.durabilityTier) {
            DurabilityTier.MIL_STD_RUGGED -> 2
            DurabilityTier.ALUMINUM_UNIBODY -> 1
            else -> 0
        }

        val finalScore = when {
            brandLower == "framework" || "framework" in nameLower -> 10
            brandLower == "apple" || "macbook" in nameLower -> score.coerceIn(2, 3)
            brandLower == "caviar" -> 2
            brandLower == "mj luxury" || brandLower == "luvaglio" -> 4
            laptop.releaseYear < 2000 -> 2
            "thinkpad" in nameLower || "latitude" in nameLower || "elitebook" in nameLower ||
                "probook" in nameLower || "toughbook" in nameLower || "optiplex" in nameLower ->
                (score + 1).coerceIn(5, 10)
            "legion" in nameLower || "nitro" in nameLower || "tuf" in nameLower ||
                "loq" in nameLower || "victus" in nameLower || "omen" in nameLower ||
                "titan" in nameLower ->
                (score + 1).coerceIn(5, 9)
            else -> score.coerceIn(2, 9)
        }

        val tier = when {
            finalScore >= 8 -> FixabilityTier.EASY_TO_FIX
            finalScore >= 5 -> FixabilityTier.MODERATE
            else -> FixabilityTier.HARD_TO_FIX
        }

        val tierLabel = when (tier) {
            FixabilityTier.EASY_TO_FIX -> "Easy to Fix"
            FixabilityTier.MODERATE -> "Moderate Repair"
            FixabilityTier.HARD_TO_FIX -> "Hard / Sealed"
            FixabilityTier.ANY -> "Moderate Repair"
        }

        val summary = when {
            finalScore == 10 ->
                "10/10 Modular DIY design — single screwdriver opens RAM, SSD, Wi-Fi card, ports & battery in minutes."
            finalScore >= 8 ->
                "$finalScore/10 Easy home & local shop repair — standard Phillips screws, swappable M.2 SSD & accessible battery."
            finalScore >= 5 ->
                "$finalScore/10 Standard repairability — SSD or battery can be serviced cleanly, though some parts are fixed."
            brandLower == "apple" || brandLower == "caviar" ->
                "$finalScore/10 Sealed factory build — RAM and SSD are permanently soldered; repairs require authorized service."
            brandLower == "mj luxury" || brandLower == "luvaglio" ->
                "$finalScore/10 Bespoke jewelry enclosure — servicing requires specialist luxury concierge handling."
            laptop.releaseYear < 2000 ->
                "$finalScore/10 Vintage 1989 collector unit — spare parts are discontinued and require museum sourcing."
            else ->
                "$finalScore/10 Compact sealed design — soldered memory & glued battery make DIY upgrades difficult."
        }

        val ramNote = when {
            laptop.ramUpgradeable && laptop.ramType != RamType.UNIFIED ->
                "Upgradeable SO-DIMM slot (${laptop.ramGb} GB ${laptop.ramType.label} installed) — cheap & easy future boost."
            else ->
                "Soldered onto motherboard (${laptop.ramGb} GB ${laptop.ramType.label}) — cannot be upgraded after buying."
        }

        val storageNote = when {
            laptop.storageUpgradeable && laptop.storageType != StorageType.UFS_EMMC ->
                "Standard M.2 NVMe slot (${laptop.formattedStorage}) — swaps in 10 mins with basic screwdriver."
            laptop.storageType == StorageType.UFS_EMMC ->
                "Soldered flash storage (${laptop.formattedStorage}) — not user-replaceable."
            else ->
                "Proprietary/sealed storage (${laptop.formattedStorage}) — difficult to upgrade later."
        }

        val batteryNote = when {
            finalScore >= 8 ->
                "Screwed-in battery pack (no heavy glue) — simple replacement after 3–4 years."
            finalScore >= 5 ->
                "Internal battery with light clips/tabs — replaceable at most service centers."
            else ->
                "Adhesive-sealed battery — requires heat/solvent removal by a trained technician."
        }

        val sparePartsNote = when {
            brandLower in setOf("lenovo", "hp", "dell", "acer", "asus", "msi") ->
                "Widely stocked keyboards, fans & batteries across Indian service centers and local Nehru Place / Lamington Rd shops."
            brandLower == "apple" ->
                "Authorized Apple India parts & certified independent shops in major metros; higher out-of-warranty repair cost."
            brandLower == "framework" ->
                "Official modular spare parts & step-by-step QR repair guides; international shipping for modules."
            brandLower in setOf("mj luxury", "luvaglio", "caviar") ->
                "White-glove bespoke manufacturer concierge required for chassis, hinge & electronics servicing."
            else ->
                "Brand service centers in metro cities; third-party replacement parts may take 5–10 days to source."
        }

        return FixabilityReport(
            scoreOutOf10 = finalScore,
            tier = tier,
            tierLabel = tierLabel,
            summary = summary,
            ramRepairNote = ramNote,
            storageRepairNote = storageNote,
            batteryRepairNote = batteryNote,
            sparePartsIndiaNote = sparePartsNote
        )
    }
}
