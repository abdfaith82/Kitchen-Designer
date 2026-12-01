package com.kitchendesigner.model

import java.util.Locale

data class CostBreakdown(
    val cabinetsUsd: Double,
    val countersUsd: Double,
    val floorUsd: Double,
    val wallsUsd: Double,
) {
    val totalUsd: Double
        get() = cabinetsUsd + countersUsd + floorUsd + wallsUsd
}

/**
 * Rough estimate only. Every rate here is a placeholder, not a supplier price.
 * All amounts are in US dollars; the UI multiplies by the user's exchange rate.
 */
object Estimator {
    const val COUNTER_USD_PER_M2 = 350.0
    const val FLOOR_USD_PER_M2 = 60.0
    const val WALL_USD_PER_M2 = 25.0
    const val WALL_HEIGHT_MM = 2400

    fun estimate(p: Project): CostBreakdown {
        val cabinets = p.items.sumOf { it.kind.priceUsd }
        val counterM2 = p.items
            .filter { it.kind.isCounterRun }
            .sumOf { it.footprintWidthMm.toDouble() * it.footprintDepthMm / 1_000_000.0 }
        val floorM2 = p.roomWidthMm.toDouble() * p.roomDepthMm / 1_000_000.0
        val wallM2 = 2.0 * (p.roomWidthMm + p.roomDepthMm) * WALL_HEIGHT_MM / 1_000_000.0
        return CostBreakdown(
            cabinetsUsd = cabinets,
            countersUsd = counterM2 * COUNTER_USD_PER_M2,
            floorUsd = floorM2 * FLOOR_USD_PER_M2,
            wallsUsd = wallM2 * WALL_USD_PER_M2,
        )
    }
}

fun formatMoney(usd: Double, rate: Double, currency: Currency): String =
    "${currency.symbol} " + String.format(Locale.ROOT, "%.0f", usd * rate)
