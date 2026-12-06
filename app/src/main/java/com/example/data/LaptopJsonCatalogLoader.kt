package com.example.data

import android.content.Context
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopCategory
import com.example.model.LaptopCompanyDirectory
import com.example.model.OsType
import com.example.model.RamType
import com.example.model.RawRetailerListing
import com.example.model.StorageType
import java.io.File

internal object LaptopJsonCatalogLoader {

    private const val ASSET_FILE_NAME = "laptops.json"

    fun loadCatalog(context: Context? = null): List<Laptop> {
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
        val stream = LaptopJsonCatalogLoader::class.java.classLoader?.getResourceAsStream(ASSET_FILE_NAME)
        if (stream != null) {
            return stream.bufferedReader().use { it.readText() }
        }
        error("Could not locate $ASSET_FILE_NAME in assets or classpath")
    }

    @Suppress("UNCHECKED_CAST")
    fun parseCatalogJson(jsonText: String): List<Laptop> {
        val root = PureJsonParser(jsonText).parseValue() as? Map<String, Any?>
            ?: error("Invalid laptops.json root object")
        val array = root["laptops"] as? List<Map<String, Any?>>
            ?: error("Missing laptops array in laptops.json")

        val laptops = ArrayList<Laptop>(array.size)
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

            laptops.add(
                Laptop(
                    id = id,
                    name = obj.str("name"),
                    brand = brand,
                    tagline = obj.str("tagline"),
                    category = parseEnum(obj.optStr("category"), LaptopCategory.EVERYDAY_BUDGET),
                    chipBrand = parseEnum(obj.optStr("chipBrand"), ChipBrand.INTEL),
                    chipModel = obj.str("chipModel"),
                    ramGb = obj.intVal("ramGb", 8),
                    ramType = parseEnum(obj.optStr("ramType"), RamType.DDR4),
                    ramUpgradeable = obj.boolVal("ramUpgradeable", false),
                    storageGb = obj.intVal("storageGb", 512),
                    storageType = parseEnum(obj.optStr("storageType"), StorageType.NVME_GEN4),
                    storageUpgradeable = obj.boolVal("storageUpgradeable", true),
                    screenInches = obj.doubleVal("screenInches", 15.6),
                    screenSummary = obj.str("screenSummary"),
                    graphicsType = parseEnum(obj.optStr("graphicsType"), GraphicsType.INTEGRATED),
                    graphicsModel = obj.str("graphicsModel"),
                    batteryHours = obj.intVal("batteryHours", 7),
                    weightKg = obj.doubleVal("weightKg", 1.6),
                    os = parseEnum(obj.optStr("os"), OsType.WINDOWS_11),
                    durabilityTier = parseEnum(obj.optStr("durabilityTier"), DurabilityTier.EVERYDAY),
                    durabilityNotes = obj.str("durabilityNotes"),
                    portsSummary = obj.str("portsSummary"),
                    userRating = obj.doubleVal("userRating", 4.2),
                    mrp = obj.intVal("mrp"),
                    offers = aggregatedOffers,
                    reviewCount = obj.intVal("reviewCount", 240),
                    releaseYear = obj.intVal("releaseYear", 2025),
                    displayPanel = parseEnum(obj.optStr("displayPanel"), DisplayPanelFilter.IPS_ANTI_GLARE),
                    refreshRateHz = obj.intVal("refreshRateHz", 60),
                    touchscreen = obj.boolVal("touchscreen", false),
                    backlitKeyboard = obj.boolVal("backlitKeyboard", true),
                    thunderboltOrUsb4 = obj.boolVal("thunderboltOrUsb4", false),
                    hasFullPorts = obj.boolVal("hasFullPorts", true),
                    hasAiNpu = obj.boolVal("hasAiNpu", false),
                    companyName = obj.optStr("companyName")?.takeIf { it.isNotBlank() }
                        ?: LaptopCompanyDirectory.companyForBrand(brand)
                )
            )
        }
        return laptops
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

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: fallback
    }
}

internal class PureJsonParser(private val src: String) {
    private var idx = 0

    fun parseValue(): Any? {
        skipWs()
        if (idx >= src.length) error("Unexpected end of JSON")
        return when (val ch = src[idx]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> error("Unexpected char '$ch' at $idx")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        idx++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (idx < src.length && src[idx] == '}') {
            idx++
            return map
        }
        while (idx < src.length) {
            skipWs()
            val key = parseString()
            skipWs()
            if (idx >= src.length || src[idx] != ':') error("Expected ':' at $idx")
            idx++
            val value = parseValue()
            map[key] = value
            skipWs()
            if (idx < src.length && src[idx] == ',') {
                idx++
            } else if (idx < src.length && src[idx] == '}') {
                idx++
                return map
            } else {
                error("Expected ',' or '}' at $idx")
            }
        }
        error("Unterminated JSON object")
    }

    private fun parseArray(): List<Any?> {
        idx++ // '['
        val list = ArrayList<Any?>()
        skipWs()
        if (idx < src.length && src[idx] == ']') {
            idx++
            return list
        }
        while (idx < src.length) {
            list.add(parseValue())
            skipWs()
            if (idx < src.length && src[idx] == ',') {
                idx++
            } else if (idx < src.length && src[idx] == ']') {
                idx++
                return list
            } else {
                error("Expected ',' or ']' at $idx")
            }
        }
        error("Unterminated JSON array")
    }

    private fun parseString(): String {
        idx++ // opening '"'
        val sb = StringBuilder()
        while (idx < src.length) {
            val ch = src[idx++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) error("Unterminated escape")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, idx + 4)
                            idx += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        error("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
        val start = idx
        if (src[idx] == '-') idx++
        while (idx < src.length && src[idx] in '0'..'9') idx++
        var isFloat = false
        if (idx < src.length && src[idx] == '.') {
            isFloat = true
            idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        if (idx < src.length && (src[idx] == 'e' || src[idx] == 'E')) {
            isFloat = true
            idx++
            if (idx < src.length && (src[idx] == '+' || src[idx] == '-')) idx++
            while (idx < src.length && src[idx] in '0'..'9') idx++
        }
        val token = src.substring(start, idx)
        return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun parseBoolean(): Boolean {
        return if (src.startsWith("true", idx)) {
            idx += 4
            true
        } else if (src.startsWith("false", idx)) {
            idx += 5
            false
        } else {
            error("Invalid boolean at $idx")
        }
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", idx)) {
            idx += 4
            return null
        }
        error("Invalid null at $idx")
    }

    private fun skipWs() {
        while (idx < src.length && src[idx] in " \t\r\n") idx++
    }
}
