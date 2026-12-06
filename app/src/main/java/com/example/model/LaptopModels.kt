package com.example.model

const val OUT_OF_STOCK_MESSAGE = "Not in stock, if want to buy later, please check again"

enum class ChipBrand(val label: String, val shortLabel: String) {
    ANY("Any Chip", "Any"),
    AMD("AMD Ryzen", "AMD"),
    INTEL("Intel Core", "Intel"),
    APPLE("Apple Silicon", "Apple"),
    QUALCOMM("Snapdragon X", "Snapdragon")
}

enum class RamSizeOption(val label: String, val gb: Int?, val isAtLeast: Boolean = false) {
    ANY("Any", null),
    GB_4("4 GB", 4),
    GB_8("8 GB", 8),
    GB_12("12 GB", 12),
    GB_16("16 GB", 16),
    GB_24("24 GB", 24),
    GB_32("32 GB", 32),
    GB_48("48 GB", 48),
    GB_64("64 GB+", 64, isAtLeast = true)
}

enum class RamType(val label: String, val plainHint: String) {
    ANY("Any", "All memory types"),
    DDR4("DDR4", "Reliable & budget-friendly"),
    DDR5("DDR5", "Fast & often upgradeable"),
    LPDDR5("LPDDR5", "Slim & power-efficient"),
    LPDDR5X("LPDDR5X", "Fastest slim memory"),
    UNIFIED("Unified", "Built onto Apple chip")
}

enum class StorageType(val label: String, val plainHint: String) {
    ANY("Any", "All storage drives"),
    NVME_GEN5("NVMe Gen5 SSD", "Ultra-fast next-gen SSD"),
    NVME_GEN4("NVMe Gen4 SSD", "Fastest modern SSD"),
    NVME_GEN3("NVMe Gen3 SSD", "Fast everyday SSD"),
    UFS_EMMC("UFS / eMMC", "Basic budget flash")
}

enum class StorageCapacityOption(val label: String, val minGb: Int?, val exactMatchGb: Int?) {
    ANY("Any", null, null),
    GB_128("128 GB", 128, 128),
    GB_256("256 GB", 256, 256),
    GB_512("512 GB", 512, 512),
    TB_1("1 TB", 1024, 1024),
    TB_2("2 TB", 2048, 2048),
    TB_4_PLUS("4 TB+", 4096, null)
}

enum class ScreenSizeCategory(val label: String, val rangeDesc: String) {
    ANY("Any Size", "All screens"),
    COMPACT("Compact", "11\" – 14\""),
    STANDARD("Standard", "15\" – 16\""),
    LARGE("Large", "17\" – 18\"")
}

enum class DurabilityTier(
    val label: String,
    val level: Int,
    val plainDesc: String
) {
    ANY("Any Build", 0, "All build materials"),
    EVERYDAY("Everyday Shell", 1, "Light polycarbonate or standard alloy"),
    ALUMINUM_UNIBODY("Solid Metal", 2, "Sturdy CNC aluminum frame"),
    MIL_STD_RUGGED("MIL-STD Rugged", 3, "Drop, spill & hinge tested")
}

enum class FixabilityTier(
    val label: String,
    val shortLabel: String,
    val minScore: Int
) {
    ANY("Any Fixability", "All", 0),
    EASY_TO_FIX("Easy to Fix (8–10/10)", "Easy (8+)", 8),
    MODERATE("Moderate (5–7/10)", "Moderate (5–7)", 5),
    HARD_TO_FIX("Hard / Sealed (1–4/10)", "Hard (≤4)", 1)
}

enum class GraphicsType(val label: String, val plainHint: String) {
    ANY("Any", "All graphics"),
    INTEGRATED("Integrated", "Work, study & streaming"),
    DEDICATED("Dedicated GPU", "Gaming & 3D creative")
}

enum class OsType(val label: String) {
    ANY("Any OS"),
    WINDOWS_11("Windows 11"),
    MACOS("macOS"),
    CHROME_OS("ChromeOS"),
    LINUX("Linux")
}

enum class BatteryTier(val label: String, val minHours: Int?) {
    ANY("Any Battery", null),
    STANDARD("5–9 hrs", 5),
    ALL_DAY("10+ hrs All-Day", 10)
}

enum class LaptopFormFactorFilter(val label: String, val plainDesc: String) {
    ANY("Any Type", "All laptop styles & models"),
    EVERYDAY_BUDGET("Budget & Everyday", "Affordable laptops for study, web & office"),
    ULTRABOOK("Thin & Light", "Sleek everyday carry with long battery"),
    TWO_IN_ONE("2-in-1 Convertible", "360° hinge touchscreen & tablet mode"),
    GAMING_CREATOR("Gaming & Creator", "High-power GPUs & fast displays"),
    WORKSTATION("Workstation & Pro", "Heavy-duty coding, 3D & AI compute")
}

enum class ReleaseGeneration(val label: String) {
    ANY("All Years"),
    NEWEST_2025_2026("Newest (2025–2026)"),
    VALUE_2024("Proven Value (2024)")
}

enum class DisplayPanelFilter(val label: String, val plainHint: String) {
    ANY("Any Panel", "All screen panels"),
    IPS_ANTI_GLARE("IPS / Anti-Glare", "Easy on eyes indoors & outdoors"),
    OLED_MINI_LED("OLED / Mini-LED", "Deep blacks & vivid HDR colors")
}

enum class RefreshRateFilter(val label: String) {
    ANY("Any Hz"),
    HZ_60("Standard 60Hz"),
    HZ_120_PLUS("Smooth 120Hz–240Hz+")
}

enum class WeightTier(val label: String) {
    ANY("Any Weight"),
    ULTRA_LIGHT("Ultra-Light (< 1.3 kg)"),
    BALANCED("Balanced (1.3–1.8 kg)"),
    PERFORMANCE("Pro / Gaming (1.8+ kg)")
}

enum class SortOption(val label: String) {
    BEST_DEALS_FIRST("Best Overall in Budget"),
    LOWEST_PRICE("Lowest Price"),
    NEWEST_FIRST("Newest Models First"),
    MOST_DURABLE("Most Durable"),
    TOP_RATED("Top Rated")
}

enum class LaptopCategory {
    ULTRABOOK,
    WORKSTATION,
    GAMING_CREATOR,
    EVERYDAY_BUDGET,
    TWO_IN_ONE
}

/**
 * Raw retailer feed record before aggregation & ranking.
 */
data class RawRetailerListing(
    val laptopId: String,
    val storeName: String,
    val priceInr: Int,
    val mrpInr: Int,
    val inStock: Boolean,
    val deliveryNote: String,
    val warrantyNote: String,
    val url: String
)

object LaptopCompanyDirectory {
    fun companyForBrand(brand: String): String = when (brand.trim().lowercase()) {
        "acer" -> "Acer Inc."
        "asus" -> "ASUSTeK Computer Inc."
        "hp" -> "HP Inc."
        "lenovo" -> "Lenovo Group Ltd."
        "dell" -> "Dell Technologies Inc."
        "apple" -> "Apple Inc."
        "msi" -> "Micro-Star International (MSI)"
        "samsung" -> "Samsung Electronics Co."
        "lg" -> "LG Electronics Inc."
        "microsoft" -> "Microsoft Corporation"
        "sony" -> "Sony Corporation (VAIO)"
        "vaio" -> "VAIO Corporation (Sony Heritage)"
        "mj luxury" -> "MJ Luxury Atelier (Ukraine / Bespoke)"
        "luvaglio" -> "Luvaglio London Luxury Bespoke"
        "caviar" -> "Caviar Royal Luxury Customizers"
        "redmi" -> "Xiaomi Corporation (Redmi)"
        "jio" -> "Reliance Retail Ltd. (Jio)"
        "primebook" -> "Primebook India Pvt. Ltd."
        "infinix" -> "Infinix Mobility (Transsion)"
        "tecno" -> "TECNO Mobile (Transsion)"
        "honor" -> "HONOR Device Co., Ltd."
        "realme" -> "realme Mobile"
        "xiaomi" -> "Xiaomi Corporation"
        "motorola" -> "Motorola Mobility"
        "google" -> "Google LLC"
        "huawei" -> "Huawei Technologies Co., Ltd."
        "framework" -> "Framework Computer Inc."
        "dynabook" -> "Dynabook Inc. (Toshiba / Sharp)"
        "panasonic" -> "Panasonic Connect Co., Ltd."
        "chuwi" -> "CHUWI Innovation Technology"
        "avita" -> "AVITA (Nexstgo Co.)"
        "gigabyte" -> "GIGABYTE Technology"
        "razer" -> "Razer Inc."
        "zebronics" -> "Zebronics India Pvt. Ltd."
        "wings" -> "Wings Lifestyle India"
        "ultimus" -> "Ultimus Computing India"
        "thomson" -> "Thomson Computing (SPPL India)"
        "walker" -> "Walker Digital India"
        "axl" -> "AXL World India"
        "fujitsu" -> "Fujitsu Client Computing"
        "iball" -> "iBall (Best IT World India)"
        "logitech" -> "Logitech International S.A."
        "keychron" -> "Keychron Technology"
        "anker" -> "Anker Innovations Ltd."
        "ugreen" -> "UGREEN Group Ltd."
        "belkin" -> "Belkin International Inc."
        "portronics" -> "Portronics Digital Pvt. Ltd."
        "cooler master" -> "Cooler Master Co., Ltd."
        "corsair" -> "Corsair Gaming Inc."
        "hyperx" -> "HP Inc. (HyperX)"
        "steelseries" -> "SteelSeries ApS (GN Group)"
        "royal kludge" -> "Royal Kludge (RK Gaming)"
        "aula" -> "AULA Gaming Peripherals"
        "cosmic byte" -> "Cosmic Byte India"
        "redragon" -> "Redragon (Eastern Times)"
        "kreo" -> "Kreo Tech India"
        "rapoo" -> "Rapoo Technology Co."
        "oneassist" -> "OneAssist Consumer Solutions"
        "onsitego" -> "Onsitego India Pvt. Ltd."
        "servify" -> "Servify (Service Lee Tech)"
        "tomtoc" -> "tomtoc Technology"
        "mokobara" -> "Mokobara Lifestyle Pvt. Ltd."
        "samsonite" -> "Samsonite South Asia Pvt. Ltd."
        "american tourister" -> "Samsonite (American Tourister)"
        "targus" -> "Targus International LLC"
        "spigen" -> "Spigen Inc."
        "dailyobjects" -> "DailyObjects Lifestyle India"
        "stuffcool" -> "Stuffcool Accessories India"
        "ambrane" -> "Ambrane India Pvt. Ltd."
        "dyazo" -> "Dyazo India"
        "rain design" -> "Rain Design Inc."
        "twelve south" -> "Twelve South LLC"
        "boat" -> "Imagine Marketing Ltd. (boAt)"
        "jbl" -> "Harman International (JBL)"
        "bose" -> "Bose Corporation"
        "sennheiser" -> "Sonova Consumer Hearing (Sennheiser)"
        "creative" -> "Creative Technology Ltd."
        "fifine" -> "Fifine Technology"
        "crucial" -> "Micron Technology (Crucial)"
        "sandisk" -> "Western Digital (SanDisk)"
        "wd" -> "Western Digital Corporation"
        "kingston" -> "Kingston Technology"
        "seagate" -> "Seagate Technology"
        "sabrent" -> "Sabrent Inc."
        "benq" -> "BenQ Corporation"
        "viewsonic" -> "ViewSonic Corporation"
        "tp-link" -> "TP-Link Technologies"
        "honeywell" -> "Honeywell Connection India"
        "kensington" -> "Kensington Computer Products"
        "3m" -> "3M India Ltd."
        else -> brand
    }
}

object RetailerCompanyDirectory {
    fun companyForStore(storeName: String): String = when (storeName.trim().lowercase()) {
        "amazon.in" -> "Amazon Seller Services (Clicktech / Appario)"
        "flipkart" -> "Flipkart Internet (RetailNet / SuperComNet)"
        "croma" -> "Infiniti Retail Ltd. (Tata Group)"
        "tata cliq" -> "Tata UniStore Ltd. (Tata Group)"
        "reliance digital" -> "Reliance Retail Ltd."
        "vijay sales" -> "Vijay Sales India"
        "jiomart" -> "Reliance Retail Ltd. (JioMart)"
        "mdcomputers" -> "MDComputers Pvt. Ltd."
        "primeabgb" -> "PrimeABGB Pvt. Ltd."
        "vedant computers" -> "Vedant Computers Pvt. Ltd."
        "lenovo india" -> "Lenovo India Pvt. Ltd."
        "hp india store" -> "HP India Sales Pvt. Ltd."
        "dell india" -> "Dell International Services India"
        "acer india store" -> "Acer India Pvt. Ltd."
        "asus eshop india" -> "ASUS Technology Pvt. Ltd."
        "apple store india" -> "Apple India Pvt. Ltd."
        "samsung india" -> "Samsung India Electronics Pvt. Ltd."
        "msi india" -> "MSI India Pvt. Ltd."
        "mi store india" -> "Xiaomi Technology India Pvt. Ltd."
        "sony center india" -> "Sony India Pvt. Ltd. (ShopAtSC)"
        "microsoft store india" -> "Microsoft India Pvt. Ltd."
        "mj atelier bespoke" -> "MJ Atelier Private Concierge (Certified Luxury)"
        "luvaglio bespoke london" -> "Luvaglio Private Concierge London"
        "caviar luxury concierge" -> "Caviar Global Luxury Concierge"
        "cashify supersale" -> "Cashify Supersale (Manak Waste Mgmt Pvt. Ltd.)"
        "amazon renewed" -> "Amazon Renewed India (Certified Refurbished)"
        "flipkart refurbished" -> "Flipkart Refurbished (F-Assured QC)"
        "saudewala" -> "Saudewala Certified Used Tech India"
        "controlz" -> "ControlZ Certified Renewed Electronics"
        "lenovo outlet india" -> "Lenovo Outlet India (Official Refurbished)"
        "apple certified refurbished" -> "Apple Certified Refurbished India"
        "olx cash-only local seller" -> "Unverified OLX Cash-Only Classified Listing"
        "unverified whatsapp dealer" -> "Unverified WhatsApp Prepaid Dealer"
        "unverified flash-deal seller" -> "Unverified Flash-Deal Website (No Verified Entity)"
        "gray-market cash import site" -> "Unverified Gray-Market Importer"
        else -> storeName
    }
}

data class StoreTrustInfo(
    val storeName: String,
    val rating: Double,
    val isRecommendedTrusted: Boolean,
    val trustBadgeLabel: String,
    val buyerSafetyNote: String,
    val isScamRisk: Boolean = rating < 3.0
)

object RetailerTrustDirectory {
    private val trustedOfficialStores = setOf(
        "apple store india",
        "lenovo india",
        "hp india store",
        "dell india",
        "asus eshop india",
        "acer india store",
        "samsung india",
        "msi india",
        "mi store india",
        "sony center india",
        "microsoft store india",
        "mj atelier bespoke",
        "luvaglio bespoke london",
        "caviar luxury concierge",
        "lenovo outlet india",
        "apple certified refurbished"
    )

    private val trustedNationalChains = setOf(
        "croma",
        "tata cliq",
        "reliance digital",
        "vijay sales"
    )

    private val trustedMarketplaces = mapOf(
        "amazon.in" to 4.7,
        "flipkart" to 4.6,
        "mdcomputers" to 4.6,
        "primeabgb" to 4.6,
        "vedant computers" to 4.6,
        "cashify supersale" to 4.7,
        "amazon renewed" to 4.7,
        "flipkart refurbished" to 4.6,
        "saudewala" to 4.6,
        "controlz" to 4.6
    )

    fun infoForStore(storeName: String): StoreTrustInfo {
        val key = storeName.trim().lowercase()
        return when {
            key in trustedOfficialStores -> StoreTrustInfo(
                storeName = storeName,
                rating = 4.9,
                isRecommendedTrusted = true,
                trustBadgeLabel = "Recommended Trusted Store",
                buyerSafetyNote = "Official Brand Store · 100% genuine GST invoice, sealed Indian unit & full brand warranty",
                isScamRisk = false
            )
            key in trustedNationalChains -> StoreTrustInfo(
                storeName = storeName,
                rating = 4.8,
                isRecommendedTrusted = true,
                trustBadgeLabel = "Recommended Trusted Store",
                buyerSafetyNote = "Authorized National Chain · Genuine GST invoice, offline pickup & safe returns",
                isScamRisk = false
            )
            key in trustedMarketplaces -> StoreTrustInfo(
                storeName = storeName,
                rating = trustedMarketplaces[key] ?: 4.6,
                isRecommendedTrusted = true,
                trustBadgeLabel = "Recommended Trusted Store",
                buyerSafetyNote = "Verified Authorized Seller · Genuine GST bill, safe returns & official warranty",
                isScamRisk = false
            )
            key == "jiomart" -> StoreTrustInfo(
                storeName = storeName,
                rating = 4.3,
                isRecommendedTrusted = false,
                trustBadgeLabel = "Check Seller Details",
                buyerSafetyNote = "Marketplace seller: verify official Reliance/brand invoice & unopened seal before accepting.",
                isScamRisk = false
            )
            "flash-deal" in key || "gray-market" in key || "scam" in key || "olx cash" in key || "whatsapp" in key -> StoreTrustInfo(
                storeName = storeName,
                rating = if ("flash-deal" in key || "whatsapp" in key) 2.2 else 2.4,
                isRecommendedTrusted = false,
                trustBadgeLabel = "Scam Risk · Avoid Unverified Seller",
                buyerSafetyNote = "HIGH SCAM RISK: Bait low price with no verified GST invoice, warranty, or buyer refund protection. Stick to 4.5★+ Recommended Trusted Stores!",
                isScamRisk = true
            )
            else -> StoreTrustInfo(
                storeName = storeName,
                rating = 3.7,
                isRecommendedTrusted = false,
                trustBadgeLabel = "Unverified Seller · Use Caution",
                buyerSafetyNote = "Caution: Lower store rating (< 4.5★). Stick to 4.5★+ Trusted Stores for genuine GST invoices & official Indian warranty.",
                isScamRisk = false
            )
        }
    }
}

data class StoreOffer(
    val storeName: String,
    val price: Int,
    val originalPrice: Int,
    val inStock: Boolean,
    val shippingNote: String,
    val warrantyNote: String,
    val url: String,
    val storeRating: Double = RetailerTrustDirectory.infoForStore(storeName).rating,
    val isRecommendedTrusted: Boolean = RetailerTrustDirectory.infoForStore(storeName).isRecommendedTrusted,
    val trustBadgeLabel: String = RetailerTrustDirectory.infoForStore(storeName).trustBadgeLabel,
    val buyerSafetyNote: String = RetailerTrustDirectory.infoForStore(storeName).buyerSafetyNote,
    val isScamRisk: Boolean = RetailerTrustDirectory.infoForStore(storeName).isScamRisk
) {
    val sellerCompany: String
        get() = RetailerCompanyDirectory.companyForStore(storeName)

    val savingsAmount: Int
        get() = (originalPrice - price).coerceAtLeast(0)

    val savingsPercent: Int
        get() = if (originalPrice > 0 && originalPrice > price) {
            (((originalPrice - price).toDouble() / originalPrice.toDouble()) * 100.0).toInt()
        } else 0

    val stockStatusText: String
        get() = if (inStock) "In Stock" else OUT_OF_STOCK_MESSAGE
}

data class Laptop(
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
    val userRating: Double,
    val mrp: Int,
    val offers: List<StoreOffer>,
    val reviewCount: Int = 240,
    val releaseYear: Int = 2025,
    val displayPanel: DisplayPanelFilter = DisplayPanelFilter.IPS_ANTI_GLARE,
    val refreshRateHz: Int = 60,
    val touchscreen: Boolean = false,
    val backlitKeyboard: Boolean = true,
    val thunderboltOrUsb4: Boolean = false,
    val hasFullPorts: Boolean = true,
    val hasAiNpu: Boolean = false,
    val companyName: String = LaptopCompanyDirectory.companyForBrand(brand)
) {
    val fullDisplayName: String
        get() = if (name.startsWith(brand, ignoreCase = true)) name else "$brand $name"

    val inStockOffers: List<StoreOffer>
        get() = offers
            .filter { it.inStock }
            .sortedWith(
                compareByDescending<StoreOffer> { it.isRecommendedTrusted }
                    .thenBy { it.isScamRisk }
                    .thenBy { it.price }
                    .thenByDescending { it.storeRating }
                    .thenByDescending { it.savingsAmount }
            )

    val outOfStockOffers: List<StoreOffer>
        get() = offers
            .filterNot { it.inStock }
            .sortedWith(
                compareByDescending<StoreOffer> { it.isRecommendedTrusted }
                    .thenBy { it.isScamRisk }
                    .thenBy { it.price }
            )

    val sortedOffers: List<StoreOffer>
        get() = inStockOffers + outOfStockOffers

    val bestInStockOffer: StoreOffer?
        get() = inStockOffers.firstOrNull()

    val hasRecommendedTrustedInStock: Boolean
        get() = inStockOffers.any { it.isRecommendedTrusted }

    val hasAnyInStock: Boolean
        get() = inStockOffers.isNotEmpty()

    val isSingleStoreOnly: Boolean
        get() = offers.size == 1

    val isNewestRelease: Boolean
        get() = releaseYear >= 2025

    val lowestPriceOverall: Int
        get() = bestInStockOffer?.price ?: offers.minOfOrNull { it.price } ?: mrp

    /**
     * Real money saved by choosing the lowest in-stock store instead of the costliest in-stock store.
     */
    val realCrossStoreSavings: Int
        get() {
            val best = bestInStockOffer?.price ?: return 0
            val highestInStock = inStockOffers.maxOfOrNull { it.price } ?: return 0
            return (highestInStock - best).coerceAtLeast(0)
        }

    val highestInStockStoreName: String?
        get() {
            if (inStockOffers.size < 2) return null
            return inStockOffers.maxByOrNull { it.price }?.storeName
        }

    val maxSavingsAmount: Int
        get() = bestInStockOffer?.savingsAmount ?: 0

    val maxSavingsPercent: Int
        get() = bestInStockOffer?.savingsPercent ?: 0

    val formattedStorage: String
        get() = if (storageGb >= 1024) "${storageGb / 1024} TB" else "$storageGb GB"

    val screenCategory: ScreenSizeCategory
        get() = when {
            screenInches < 14.6 -> ScreenSizeCategory.COMPACT
            screenInches < 16.6 -> ScreenSizeCategory.STANDARD
            else -> ScreenSizeCategory.LARGE
        }

    val formFactor: LaptopFormFactorFilter
        get() = when (category) {
            LaptopCategory.EVERYDAY_BUDGET -> LaptopFormFactorFilter.EVERYDAY_BUDGET
            LaptopCategory.ULTRABOOK -> LaptopFormFactorFilter.ULTRABOOK
            LaptopCategory.TWO_IN_ONE -> LaptopFormFactorFilter.TWO_IN_ONE
            LaptopCategory.GAMING_CREATOR -> LaptopFormFactorFilter.GAMING_CREATOR
            LaptopCategory.WORKSTATION -> LaptopFormFactorFilter.WORKSTATION
        }

    val weightTier: WeightTier
        get() = when {
            weightKg < 1.3 -> WeightTier.ULTRA_LIGHT
            weightKg <= 1.8 -> WeightTier.BALANCED
            else -> WeightTier.PERFORMANCE
        }
}

data class LaptopFilterState(
    val searchQuery: String = "",
    val selectedBrand: String = "Any",
    val formFactor: LaptopFormFactorFilter = LaptopFormFactorFilter.ANY,
    val releaseGeneration: ReleaseGeneration = ReleaseGeneration.ANY,
    val chipBrand: ChipBrand = ChipBrand.ANY,
    val minPrice: Int = 11990,
    val maxPrice: Int = 300_000_000,
    val ramSize: RamSizeOption = RamSizeOption.ANY,
    val ramType: RamType = RamType.ANY,
    val storageType: StorageType = StorageType.ANY,
    val storageCapacity: StorageCapacityOption = StorageCapacityOption.ANY,
    val screenSize: ScreenSizeCategory = ScreenSizeCategory.ANY,
    val displayPanel: DisplayPanelFilter = DisplayPanelFilter.ANY,
    val refreshRateTier: RefreshRateFilter = RefreshRateFilter.ANY,
    val durabilityTier: DurabilityTier = DurabilityTier.ANY,
    val fixabilityTier: FixabilityTier = FixabilityTier.ANY,
    val weightTier: WeightTier = WeightTier.ANY,
    val graphicsType: GraphicsType = GraphicsType.ANY,
    val osType: OsType = OsType.ANY,
    val batteryTier: BatteryTier = BatteryTier.ANY,
    val selectedStore: String = "Any",
    val inStockOnly: Boolean = false,
    val onlyUpgradeableRam: Boolean = false,
    val onlyUpgradeableStorage: Boolean = false,
    val onlyTouchscreen: Boolean = false,
    val onlyBacklitKeyboard: Boolean = false,
    val onlyThunderboltUsb4: Boolean = false,
    val onlyFullPorts: Boolean = false,
    val onlyCopilotAiNpu: Boolean = false,
    val onlySingleStoreListings: Boolean = false
)
