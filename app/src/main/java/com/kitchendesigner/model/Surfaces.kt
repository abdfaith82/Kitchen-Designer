package com.kitchendesigner.model

/** Procedural texture families. The renderer generates these at run time; no image files are used. */
enum class SurfaceKind { PAINT, WOOD, STONE, TILE, CONCRETE }

/** How a chosen finish looks in the 3D view. Colour is ARGB from [Palette]. */
data class SurfaceChoice(
    val kind: SurfaceKind,
    val colorArgb: Long,
    val roughness: Float,
    val clearCoat: Float,
)

private val CABINET_KINDS = listOf(
    SurfaceKind.PAINT, SurfaceKind.PAINT, SurfaceKind.WOOD,
    SurfaceKind.PAINT, SurfaceKind.PAINT, SurfaceKind.PAINT,
)
private val COUNTER_KINDS = listOf(
    SurfaceKind.STONE, SurfaceKind.STONE, SurfaceKind.STONE, SurfaceKind.STONE, SurfaceKind.CONCRETE,
)
private val FLOOR_KINDS = listOf(
    SurfaceKind.TILE, SurfaceKind.WOOD, SurfaceKind.TILE, SurfaceKind.TILE, SurfaceKind.WOOD,
)
private val WALL_KINDS = List(Palette.wall.size) { SurfaceKind.PAINT }

/** Maps a finish choice from the Finishes tab to a surface look. Indexes are clamped. */
fun surfaceFor(part: FinishPart, index: Int): SurfaceChoice {
    val colors = when (part) {
        FinishPart.CABINET -> Palette.cabinet
        FinishPart.COUNTER -> Palette.counter
        FinishPart.FLOOR -> Palette.floor
        FinishPart.WALL -> Palette.wall
    }
    val kinds = when (part) {
        FinishPart.CABINET -> CABINET_KINDS
        FinishPart.COUNTER -> COUNTER_KINDS
        FinishPart.FLOOR -> FLOOR_KINDS
        FinishPart.WALL -> WALL_KINDS
    }
    val i = index.coerceIn(0, colors.lastIndex)
    val kind = kinds[i.coerceAtMost(kinds.lastIndex)]
    val (roughness, clearCoat) = when (kind) {
        SurfaceKind.PAINT -> 0.45f to 0.35f
        SurfaceKind.WOOD -> 0.55f to 0.25f
        SurfaceKind.STONE -> 0.28f to 0.4f
        SurfaceKind.TILE -> 0.22f to 0.2f
        SurfaceKind.CONCRETE -> 0.8f to 0.0f
    }
    return SurfaceChoice(kind, colors[i], roughness, clearCoat)
}
