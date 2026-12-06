package com.example.model

enum class AccessoryCategory(
    val label: String,
    val shortLabel: String,
    val helperSubtitle: String
) {
    ALL("All Accessories", "All", "Browse 550+ trusted laptop upgrades, mice, stickers, lights & extras"),
    MICE("Mice & Trackpads", "Mice", "Ergonomic, silent, gaming & travel mice"),
    KEYBOARDS("Keyboards & Combos", "Keyboards", "Mechanical, compact, switches, keycaps & combos"),
    STICKERS("Micro Stickers & Laptop Stickers", "Stickers", "Tiny keycap micro decals, corner badges, lid vinyls & keyboard letter stickers"),
    MOUSEPADS_MATS("Mouse Pads & Desk Mats", "Mouse Pads", "Speed/control pads, RGB mats, glass & gel wrist pads"),
    STANDS_COOLING("Stands, Arms & Coolers", "Stands", "Laptop risers, monitor arms, lap desks & turbo coolers"),
    LIGHTS_AMBIENT("Lights, Light Bars & RGB", "Lights", "Monitor light bars, webcam key lights, RGBIC & USB lamps"),
    EXTENDED_WARRANTY("Longer Warranty & Care", "Warranty", "Official 2-Yr/3-Yr Onsite & ADP plans"),
    DOCKS_CABLES("USB-C Hubs & Cables", "Hubs", "Thunderbolt docks, eGPUs, 240W PD & HDMI 2.1"),
    CHARGERS_POWER("Chargers & Power Banks", "Chargers", "GaN fast adapters & 100W laptop banks"),
    BAGS_SLEEVES("Bags, Sleeves & Cases", "Bags", "Waterproof backpacks, hard shells & 360° sleeves"),
    AUDIO_WEBCAMS("Audio, Webcams & Mics", "Audio", "ANC headphones, 4K cams, mixers & studio mics"),
    STORAGE_UPGRADES("SSDs, RAM, Thermal & Cards", "Upgrades", "Gen4/5 SSDs, DDR5 RAM, PTM7950 pads, Wi-Fi 7 & iFixit"),
    DESK_CLEANING("Monitors, Privacy & Care", "Care & Gear", "Eye-care monitors, privacy filters, dusters & stands"),
    NOVELTY_QUIRKY("Fun, Quirky & Useless", "Fun & Extra", "USB mug warmers, mouse jigglers, mini fridges & weird desk toys")
}

enum class AccessorySortOption(val label: String) {
    BEST_TRUSTED_VALUE("Auto-Picked Trusted & Value"),
    PRICE_LOW_TO_HIGH("Lowest Trusted Price"),
    PRICE_HIGH_TO_LOW("Highest Price"),
    TOP_RATED("Top Rated"),
    MOST_POPULAR("Most Reviewed")
}

data class Accessory(
    val id: String,
    val name: String,
    val brand: String,
    val companyName: String,
    val category: AccessoryCategory,
    val tagline: String,
    val connectionOrSpec: String,
    val compatibility: String,
    val warrantyLabel: String,
    val userRating: Double,
    val reviewCount: Int,
    val mrp: Int,
    val offers: List<StoreOffer>
) {
    val autoSelectedOffer: StoreOffer?
        get() = pickBestTrustedOffer(offers)

    val autoPickPrice: Int
        get() = autoSelectedOffer?.price ?: mrp

    val sortedOffers: List<StoreOffer>
        get() = offers.sortedWith(
            compareByDescending<StoreOffer> { it.inStock }
                .thenByDescending { it.isRecommendedTrusted }
                .thenBy { it.isScamRisk }
                .thenBy { it.price }
                .thenByDescending { it.storeRating }
        )

    val skippedRiskyOfferCount: Int
        get() = offers.count { it.inStock && (it.isScamRisk || !it.isRecommendedTrusted) }

    val savingsVsCostliestTrusted: Int
        get() {
            val picked = autoSelectedOffer ?: return 0
            val highestInStock = offers.filter { it.inStock && !it.isScamRisk }.maxOfOrNull { it.price } ?: return 0
            return (highestInStock - picked.price).coerceAtLeast(0)
        }

    val autoSelectionReason: String
        get() {
            val best = autoSelectedOffer ?: return "Currently out of stock across listed stores"
            val parts = mutableListOf<String>()
            if (best.isRecommendedTrusted) {
                parts += "Auto-picked ${best.storeName} (${best.storeRating}★ Recommended Trusted · Lowest trusted price)"
            } else {
                parts += "Picked ${best.storeName} (${best.storeRating}★ Verified)"
            }
            if (savingsVsCostliestTrusted > 0) {
                parts += "Saves ₹$savingsVsCostliestTrusted vs costliest store"
            }
            if (skippedRiskyOfferCount > 0) {
                parts += "Skipped $skippedRiskyOfferCount unverified/risky seller${if (skippedRiskyOfferCount > 1) "s" else ""}"
            }
            return parts.joinToString(" · ")
        }

    companion object {
        /**
         * Automatically selects the single BEST offer:
         * 1. Must be in stock.
         * 2. Strongly prioritizes Recommended Trusted Stores (4.5★+ — Amazon.in, Flipkart,
         *    Croma, Tata CLiQ, Reliance Digital, Vijay Sales, MDComputers, Vedant, Official Brand Stores).
         * 3. Picks the LOWEST price among those trusted in-stock stores, breaking ties by higher store rating.
         * 4. Never auto-selects a flagged scam-risk seller if any genuine seller is available.
         */
        fun pickBestTrustedOffer(offers: List<StoreOffer>): StoreOffer? {
            val inStock = offers.filter { it.inStock }
            if (inStock.isEmpty()) return null
            val trusted = inStock.filter { it.isRecommendedTrusted && !it.isScamRisk }
            val safePool = trusted.ifEmpty { inStock.filterNot { it.isScamRisk } }.ifEmpty { inStock }
            return safePool.sortedWith(
                compareBy<StoreOffer> { it.price }
                    .thenByDescending { it.storeRating }
                    .thenByDescending { it.savingsAmount }
            ).firstOrNull()
        }
    }
}

data class AccessoryCartItem(
    val accessory: Accessory,
    val quantity: Int = 1
) {
    val unitPriceInr: Int
        get() = accessory.autoPickPrice

    val lineTotalInr: Int
        get() = unitPriceInr * quantity

    val chosenStoreName: String
        get() = accessory.autoSelectedOffer?.storeName ?: "Authorized Store"

    val chosenStoreRating: Double
        get() = accessory.autoSelectedOffer?.storeRating ?: 4.7
}
