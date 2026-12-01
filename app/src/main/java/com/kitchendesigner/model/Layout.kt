package com.kitchendesigner.model

import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

const val MIN_ROOM_MM = 1000
const val MAX_ROOM_MM = 30000
const val GRID_MM = 500
const val SNAP_MM = 50

/** Converts a number typed in the current unit (metres or feet) to millimetres. */
fun mmFromInput(value: Double, unit: LengthUnit): Int = when (unit) {
    LengthUnit.METRIC -> (value * 1000.0).roundToInt()
    LengthUnit.IMPERIAL -> (value * 304.8).roundToInt()
}

/** Parses a room side typed by the user; returns null when the text is not a valid size. */
fun parseRoomMm(text: String, unit: LengthUnit): Int? =
    text.trim().toDoubleOrNull()
        ?.let { mmFromInput(it, unit) }
        ?.takeIf { it in MIN_ROOM_MM..MAX_ROOM_MM }

fun inputFromMm(mm: Int, unit: LengthUnit): String {
    val v = when (unit) {
        LengthUnit.METRIC -> mm / 1000.0
        LengthUnit.IMPERIAL -> mm / 304.8
    }
    return if (v == floor(v)) v.toLong().toString() else String.format(Locale.ROOT, "%.2f", v)
}

fun snapMm(mm: Int): Int = (mm.toDouble() / SNAP_MM).roundToInt() * SNAP_MM

/** Keeps an item fully inside the room. */
fun PlacedItem.clampedTo(roomWidthMm: Int, roomDepthMm: Int): PlacedItem {
    val halfW = footprintWidthMm / 2
    val halfD = footprintDepthMm / 2
    val x = centerXMm.coerceIn(halfW, maxOf(halfW, roomWidthMm - halfW))
    val y = centerYMm.coerceIn(halfD, maxOf(halfD, roomDepthMm - halfD))
    return copy(centerXMm = x, centerYMm = y)
}

/** Formats a length. Suffixes are passed in so the caller can localise them. */
fun formatLength(mm: Int, unit: LengthUnit, meterSuffix: String, footSuffix: String, inchSuffix: String): String =
    when (unit) {
        LengthUnit.METRIC -> String.format(Locale.ROOT, "%.2f %s", mm / 1000.0, meterSuffix)
        LengthUnit.IMPERIAL -> {
            val totalInches = (mm / 25.4).roundToInt()
            "${totalInches / 12} $footSuffix ${totalInches % 12} $inchSuffix"
        }
    }
