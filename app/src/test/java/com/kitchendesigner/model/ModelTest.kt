package com.kitchendesigner.model

import com.kitchendesigner.data.ProjectStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelTest {

    @Test
    fun metricInputIsMetres() {
        assertEquals(3000, mmFromInput(3.0, LengthUnit.METRIC))
    }

    @Test
    fun imperialInputIsFeet() {
        assertEquals(3048, mmFromInput(10.0, LengthUnit.IMPERIAL))
    }

    @Test
    fun roomInputIsValidated() {
        assertNull(parseRoomMm("0.5", LengthUnit.METRIC))
        assertNull(parseRoomMm("31", LengthUnit.METRIC))
        assertNull(parseRoomMm("abc", LengthUnit.METRIC))
        assertEquals(3000, parseRoomMm(" 3 ", LengthUnit.METRIC))
    }

    @Test
    fun snapsToFiftyMillimetres() {
        assertEquals(250, snapMm(260))
        assertEquals(300, snapMm(275))
    }

    @Test
    fun sinkRotationSwapsFootprint() {
        val sink = PlacedItem(id = 1, kind = ItemKind.SINK, centerXMm = 1000, centerYMm = 1000, quarterTurns = 1)
        assertEquals(600, sink.footprintWidthMm)
        assertEquals(800, sink.footprintDepthMm)
    }

    @Test
    fun itemIsKeptInsideRoom() {
        val base = PlacedItem(id = 1, kind = ItemKind.BASE_CABINET, centerXMm = 100, centerYMm = 5000)
        val clamped = base.clampedTo(4000, 3000)
        assertEquals(300, clamped.centerXMm)
        assertEquals(2700, clamped.centerYMm)
    }

    @Test
    fun estimateForOneBaseCabinet() {
        val project = Project(
            roomWidthMm = 4000,
            roomDepthMm = 3000,
            items = listOf(PlacedItem(id = 1, kind = ItemKind.BASE_CABINET, centerXMm = 1000, centerYMm = 1000)),
        )
        val cost = Estimator.estimate(project)
        val eps = 1e-6
        assertEquals(250.0, cost.cabinetsUsd, eps)
        assertEquals(0.36 * 350.0, cost.countersUsd, eps)
        assertEquals(12.0 * 60.0, cost.floorUsd, eps)
        assertEquals(2.0 * 7000 * 2400 / 1_000_000.0 * 25.0, cost.wallsUsd, eps)
    }

    @Test
    fun safeNameFallsBackAndStripsBadCharacters() {
        assertEquals("Untitled", ProjectStore.safeName("   "))
        assertEquals("a_b_c", ProjectStore.safeName("a/b:c"))
        assertEquals(60, ProjectStore.safeName("x".repeat(100)).length)
    }
}
