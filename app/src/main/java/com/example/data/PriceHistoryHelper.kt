package com.example.data

import com.example.model.Laptop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PriceTimeframe(val label: String, val daysCount: Int, val sampleStepDays: Int) {
    THIRTY_DAYS("30D", 30, 3),
    THREE_MONTHS("3M", 90, 9),
    SIX_MONTHS("6M", 180, 15)
}

enum class DealVerdict(val label: String, val explanation: String) {
    GREAT_DEAL(
        label = "Great Deal",
        explanation = "Today's price sits right near the lowest seen across this period."
    ),
    FAIR_PRICE(
        label = "Fair Price",
        explanation = "Today's price is close to its typical average Indian street price."
    ),
    WAIT_FOR_SALE(
        label = "Wait for Sale",
        explanation = "Currently higher than its recent average — a bank offer or sale drop could save money."
    )
}

data class PriceHistoryPoint(
    val utcMillis: Long,
    val label: String,
    val priceInr: Int
)

data class PriceHistorySummary(
    val timeframe: PriceTimeframe,
    val points: List<PriceHistoryPoint>,
    val lowestPriceInr: Int,
    val averagePriceInr: Int,
    val highestPriceInr: Int,
    val currentPriceInr: Int,
    val verdict: DealVerdict
)

object PriceHistoryHelper {
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun buildPriceHistory(
        laptop: Laptop,
        timeframe: PriceTimeframe,
        referenceUtcMillis: Long = PriceDateHelper.todayUtcMidnightMillis()
    ): PriceHistorySummary {
        val currentPrice = laptop.lowestPriceOverall.coerceAtLeast(11990)
        val mrpCeiling = laptop.mrp.coerceAtLeast(currentPrice)
        val floorPrice = ((currentPrice * 0.86).roundToInt()).coerceAtLeast(11990)
        val dateFormat = SimpleDateFormat("dd MMM", Locale.ENGLISH).apply {
            timeZone = utcZone
        }

        val offsets = buildList {
            var d = timeframe.daysCount
            while (d > 0) {
                add(d)
                d -= timeframe.sampleStepDays
            }
            add(0)
        }

        val modelSeed = abs(laptop.id.hashCode())
        val baseBiasPercent = when (modelSeed % 3) {
            0 -> 4   // Today looks like a great deal vs recent average
            1 -> 1   // Fair price near average
            else -> -4 // Currently slightly elevated vs recent sale low -> Wait for Sale
        }

        val points = offsets.map { daysAgo ->
            val utcMillis = PriceDateHelper.addDaysUtcMillis(referenceUtcMillis, -daysAgo)
            val label = if (daysAgo == 0) "Today" else dateFormat.format(Date(utcMillis))

            val priceInr = if (daysAgo == 0) {
                currentPrice
            } else {
                val epochDay = PriceDateHelper.toEpochDay(utcMillis)
                val pointSeed = abs((laptop.id + "|" + epochDay).hashCode())
                val isSaleDip = PriceDateHelper.saleWindowNameOrNull(utcMillis) != null
                val rawWavePercent = if (isSaleDip) {
                    -((pointSeed % 7) + 2)
                } else {
                    (pointSeed % 11) - 4 + baseBiasPercent
                }
                val rawVal = (currentPrice * (100.0 + rawWavePercent) / 100.0).roundToInt()
                val rounded = (((rawVal + 50) / 100) * 100 - 10)
                    .coerceIn(floorPrice, mrpCeiling)
                rounded
            }

            PriceHistoryPoint(
                utcMillis = utcMillis,
                label = label,
                priceInr = priceInr
            )
        }

        val lowest = points.minOf { it.priceInr }
        val highest = points.maxOf { it.priceInr }
        val average = points.map { it.priceInr.toLong() }.average().roundToInt()

        val verdict = when {
            currentPrice <= (lowest * 1.025).roundToInt() ||
                currentPrice <= (average * 0.965).roundToInt() -> DealVerdict.GREAT_DEAL
            currentPrice <= (average * 1.03).roundToInt() -> DealVerdict.FAIR_PRICE
            else -> DealVerdict.WAIT_FOR_SALE
        }

        return PriceHistorySummary(
            timeframe = timeframe,
            points = points,
            lowestPriceInr = lowest,
            averagePriceInr = average,
            highestPriceInr = highest,
            currentPriceInr = currentPrice,
            verdict = verdict
        )
    }
}
