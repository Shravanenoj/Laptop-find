package com.example.data

import android.content.Context
import com.example.model.Accessory
import com.example.model.AccessoryCategory
import com.example.model.LaptopCompanyDirectory
import com.example.model.RawRetailerListing
import java.io.File

internal object AccessoryJsonCatalogLoader {

    private const val ASSET_FILE_NAME = "accessories.json"

    fun loadCatalog(context: Context? = null): List<Accessory> {
        val jsonText = readJsonText(context)
        return parseCatalogJson(jsonText)
    }

    private fun readJsonText(context: Context?): String {
        if (context != null) {
            return context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
        }
        val candidatePaths = listOf(
            "app/src/main/assets/$ASSET_FILE_NAME",
            "src/main/assets/$ASSET_FILE_NAME",
            "assets/$ASSET_FILE_NAME"
        )
        candidatePaths.forEach { path ->
            val file = File(path)
            if (file.exists() && file.isFile) {
                return file.readText()
            }
        }
        val stream = AccessoryJsonCatalogLoader::class.java.classLoader?.getResourceAsStream(ASSET_FILE_NAME)
        if (stream != null) {
            return stream.bufferedReader().use { it.readText() }
        }
        error("Could not locate $ASSET_FILE_NAME in assets or classpath")
    }

    @Suppress("UNCHECKED_CAST")
    fun parseCatalogJson(jsonText: String): List<Accessory> {
        val root = PureJsonParser(jsonText).parseValue() as? Map<String, Any?>
            ?: error("Invalid accessories.json root object")
        val array = root["accessories"] as? List<Map<String, Any?>>
            ?: error("Missing accessories array in accessories.json")

        val list = ArrayList<Accessory>(array.size)
        for (obj in array) {
            val id = obj.str("id")
            val brand = obj.str("brand")
            val offersList = obj["offers"] as? List<Map<String, Any?>> ?: emptyList()
            val rawListings = ArrayList<RawRetailerListing>(offersList.size)
            for (offerObj in offersList) {
                rawListings.add(
                    RawRetailerListing(
                        laptopId = id,
                        storeName = offerObj.str("storeName"),
                        priceInr = offerObj.intVal("priceInr"),
                        mrpInr = offerObj.intVal("mrpInr"),
                        inStock = offerObj.boolVal("inStock", true),
                        deliveryNote = offerObj.str("deliveryNote"),
                        warrantyNote = offerObj.str("warrantyNote"),
                        url = offerObj.str("url")
                    )
                )
            }
            val aggregatedOffers = RetailerAggregator.aggregateOffersByLaptop(rawListings)[id].orEmpty()

            list.add(
                Accessory(
                    id = id,
                    name = obj.str("name"),
                    brand = brand,
                    companyName = obj.optStr("companyName")?.takeIf { it.isNotBlank() }
                        ?: LaptopCompanyDirectory.companyForBrand(brand),
                    category = parseCategory(obj.optStr("category")),
                    tagline = obj.str("tagline"),
                    connectionOrSpec = obj.str("connectionOrSpec"),
                    compatibility = obj.str("compatibility"),
                    warrantyLabel = obj.str("warrantyLabel"),
                    userRating = obj.doubleVal("userRating", 4.4),
                    reviewCount = obj.intVal("reviewCount", 320),
                    mrp = obj.intVal("mrp"),
                    offers = aggregatedOffers
                )
            )
        }
        return list
    }

    private fun parseCategory(value: String?): AccessoryCategory {
        if (value.isNullOrBlank()) return AccessoryCategory.DESK_CLEANING
        return AccessoryCategory.entries.firstOrNull {
            it.name.equals(value.trim(), ignoreCase = true)
        } ?: AccessoryCategory.DESK_CLEANING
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
}
