package com.kitchendesigner.model

enum class LengthUnit { METRIC, IMPERIAL }

enum class Currency(val symbol: String) {
    USD("\$"),
    EUR("€"),
    GBP("£"),
    SAR("SAR"),
    AED("AED"),
    EGP("EGP"),
}

/** Catalog sizes are in millimetres. Prices are rough placeholder estimates in US dollars. */
enum class ItemKind(
    val widthMm: Int,
    val depthMm: Int,
    val heightMm: Int,
    val elevationMm: Int,
    val priceUsd: Double,
    val isCounterRun: Boolean,
) {
    BASE_CABINET(600, 600, 900, 0, 250.0, true),
    WALL_CABINET(600, 350, 720, 1500, 180.0, false),
    TALL_CABINET(600, 600, 2100, 0, 420.0, false),
    SINK(800, 600, 900, 0, 300.0, true),
    STOVE(600, 600, 900, 0, 650.0, true),
    DISHWASHER(600, 600, 900, 0, 500.0, true),
    FRIDGE(700, 700, 1800, 0, 900.0, false),
    ISLAND(1800, 900, 900, 0, 1200.0, true),
}

/** A piece placed in the room. Position is the centre point in millimetres. */
data class PlacedItem(
    val id: Long,
    val kind: ItemKind,
    val centerXMm: Int,
    val centerYMm: Int,
    val quarterTurns: Int = 0,
) {
    val footprintWidthMm: Int
        get() = if (quarterTurns % 2 == 0) kind.widthMm else kind.depthMm

    val footprintDepthMm: Int
        get() = if (quarterTurns % 2 == 0) kind.depthMm else kind.widthMm
}

enum class FinishPart { CABINET, COUNTER, FLOOR, WALL }

data class Finishes(
    val cabinet: Int = 0,
    val counter: Int = 0,
    val floor: Int = 0,
    val wall: Int = 0,
) {
    fun withPart(part: FinishPart, index: Int): Finishes = when (part) {
        FinishPart.CABINET -> copy(cabinet = index)
        FinishPart.COUNTER -> copy(counter = index)
        FinishPart.FLOOR -> copy(floor = index)
        FinishPart.WALL -> copy(wall = index)
    }
}

object Palette {
    val cabinet: List<Long> = listOf(0xFFF5F5F0L, 0xFFFFFFFFL, 0xFF8D6E63L, 0xFF37474FL, 0xFF2E7D6BL, 0xFFC62828L)
    val counter: List<Long> = listOf(0xFFE0E0E0L, 0xFF3E2723L, 0xFFF5F5DCL, 0xFF263238L, 0xFFB0BEC5L)
    val floor: List<Long> = listOf(0xFFD7CCC8L, 0xFF8D6E63L, 0xFF546E7AL, 0xFFEEEEEEL, 0xFF5D4037L)
    val wall: List<Long> = listOf(0xFFFFFFFFL, 0xFFFFF8E1L, 0xFFE3F2FDL, 0xFFE8F5E9L, 0xFF90A4ACL)
}

fun pickColor(list: List<Long>, index: Int): Long = list[index.coerceIn(0, list.lastIndex)]

data class Project(
    val name: String = "",
    val unit: LengthUnit = LengthUnit.METRIC,
    val currency: Currency = Currency.USD,
    val currencyRate: Double = 1.0,
    val roomWidthMm: Int = 4000,
    val roomDepthMm: Int = 3000,
    val items: List<PlacedItem> = emptyList(),
    val finishes: Finishes = Finishes(),
)
