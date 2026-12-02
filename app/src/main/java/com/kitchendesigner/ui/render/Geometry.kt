package com.kitchendesigner.ui.render

import com.kitchendesigner.model.Estimator
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.PlacedItem
import com.kitchendesigner.model.Project
import java.util.EnumMap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Materials are grouped so each group becomes one draw call with one material. */
enum class MatGroup { CABINET, COUNTER, FLOOR, WALL, STEEL, BLACK, HANDLE, GLASS }

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun normalized(): Vec3 {
        val len = sqrt(dot(this))
        return if (len < 1e-9f) this else this * (1f / len)
    }
}

/** Local frame of an item: right, up and front axes in world space (right x up = front). */
class Frame(val origin: Vec3, val right: Vec3, val up: Vec3, val front: Vec3) {
    /** Local point to world point. x runs along the right side, y is height, z points to the front. */
    fun at(x: Float, y: Float, z: Float): Vec3 = origin + right * x + up * y + front * z

    fun dir(x: Float, y: Float, z: Float): Vec3 = right * x + up * y + front * z
}

private class FloatList {
    var data = FloatArray(256)
    var size = 0
    fun add(v: Float) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }
}

private class IntList {
    var data = IntArray(256)
    var size = 0
    fun add(v: Int) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }
}

/**
 * Collects quads for one material group. Every vertex carries a position, a tangent frame
 * stored as a quaternion (w >= 0), and UV in metres measured on the face.
 */
class MeshBuilder {
    private val pos = FloatList()
    private val tan = FloatList()
    private val uv = FloatList()
    private val idx = IntList()
    var vertexCount = 0
        private set
    var minP = Vec3(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        private set
    var maxP = Vec3(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        private set

    val indexCount: Int get() = idx.size
    val positions: FloatArray get() = pos.data
    val positionCount: Int get() = pos.size
    val tangents: FloatArray get() = tan.data
    val uvs: FloatArray get() = uv.data
    val indices: IntArray get() = idx.data

    /** Adds a planar quad. Winding is fixed so the front side faces [normal]. */
    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, normal: Vec3) {
        val n = normal.normalized()
        val ring = if ((b - a).cross(c - a).dot(n) >= 0f) listOf(a, b, c, d) else listOf(a, d, c, b)
        val edge = ring[1] - ring[0]
        val t = (edge - n * edge.dot(n)).normalized()
        val bt = n.cross(t)
        val base = vertexCount
        for (p in ring) addVertex(p, t, bt, n)
        idx.add(base); idx.add(base + 1); idx.add(base + 2)
        idx.add(base); idx.add(base + 2); idx.add(base + 3)
    }

    /** Same quad drawn for both sides. */
    fun quadTwoSided(a: Vec3, b: Vec3, c: Vec3, d: Vec3, normal: Vec3) {
        quad(a, b, c, d, normal)
        quad(a, b, c, d, -normal)
    }

    private fun addVertex(p: Vec3, t: Vec3, bt: Vec3, n: Vec3) {
        pos.add(p.x); pos.add(p.y); pos.add(p.z)
        val q = quaternionFromBasis(t, bt, n)
        for (v in q) tan.add(v)
        uv.add(p.dot(t)); uv.add(p.dot(bt))
        vertexCount++
        minP = Vec3(min(minP.x, p.x), min(minP.y, p.y), min(minP.z, p.z))
        maxP = Vec3(max(maxP.x, p.x), max(maxP.y, p.y), max(maxP.z, p.z))
    }

    /** Axis-aligned box in the given local frame. */
    fun box(f: Frame, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float) {
        quad(f.at(x0, y0, z1), f.at(x1, y0, z1), f.at(x1, y1, z1), f.at(x0, y1, z1), f.dir(0f, 0f, 1f))
        quad(f.at(x1, y0, z0), f.at(x0, y0, z0), f.at(x0, y1, z0), f.at(x1, y1, z0), f.dir(0f, 0f, -1f))
        quad(f.at(x1, y0, z0), f.at(x1, y0, z1), f.at(x1, y1, z1), f.at(x1, y1, z0), f.dir(1f, 0f, 0f))
        quad(f.at(x0, y0, z1), f.at(x0, y0, z0), f.at(x0, y1, z0), f.at(x0, y1, z1), f.dir(-1f, 0f, 0f))
        quad(f.at(x0, y1, z0), f.at(x1, y1, z0), f.at(x1, y1, z1), f.at(x0, y1, z1), f.dir(0f, 1f, 0f))
        quad(f.at(x0, y0, z0), f.at(x1, y0, z0), f.at(x1, y0, z1), f.at(x0, y0, z1), f.dir(0f, -1f, 0f))
    }
}

/** Unit-free quaternion (x, y, z, w) for the rotation whose columns are t, b, n. */
private fun quaternionFromBasis(t: Vec3, b: Vec3, n: Vec3): FloatArray {
    val m00 = t.x; val m01 = b.x; val m02 = n.x
    val m10 = t.y; val m11 = b.y; val m12 = n.y
    val m20 = t.z; val m21 = b.z; val m22 = n.z
    val trace = m00 + m11 + m22
    var w: Float
    var x: Float
    var y: Float
    var z: Float
    if (trace > 0f) {
        val s = sqrt(trace + 1f) * 2f
        w = 0.25f * s; x = (m21 - m12) / s; y = (m02 - m20) / s; z = (m10 - m01) / s
    } else if (m00 > m11 && m00 > m22) {
        val s = sqrt(1f + m00 - m11 - m22) * 2f
        w = (m21 - m12) / s; x = 0.25f * s; y = (m01 + m10) / s; z = (m02 + m20) / s
    } else if (m11 > m22) {
        val s = sqrt(1f + m11 - m00 - m22) * 2f
        w = (m02 - m20) / s; x = (m01 + m10) / s; y = 0.25f * s; z = (m12 + m21) / s
    } else {
        val s = sqrt(1f + m22 - m00 - m11) * 2f
        w = (m10 - m01) / s; x = (m02 + m20) / s; y = (m12 + m21) / s; z = 0.25f * s
    }
    if (w < 0f) { w = -w; x = -x; y = -y; z = -z }
    return floatArrayOf(x, y, z, w)
}

/** All geometry for one project, split by material group. */
class KitchenMeshes {
    val groups = EnumMap<MatGroup, MeshBuilder>(MatGroup::class.java)
    fun of(g: MatGroup): MeshBuilder = groups.getOrPut(g) { MeshBuilder() }
}

/** Builds the room shell and every placed item from plan coordinates. */
object KitchenGeometry {
    private const val DOOR_MAX_WIDTH = 0.4f
    private const val DOOR_THICKNESS = 0.018f
    private const val DOOR_GAP = 0.002f
    private const val HANDLE_LENGTH = 0.14f
    private const val HANDLE_HEIGHT = 0.018f
    private const val COUNTER_THICKNESS = 0.04f
    private const val WINDOW_HALF_WIDTH = 0.6f
    private const val WINDOW_SILL = 0.9f
    private const val WINDOW_TOP = 2.1f

    fun build(p: Project): KitchenMeshes {
        val out = KitchenMeshes()
        val w = p.roomWidthMm / 1000f
        val d = p.roomDepthMm / 1000f
        val h = Estimator.WALL_HEIGHT_MM / 1000f
        buildRoom(out, w, d, h)
        for (item in p.items) buildItem(out, item)
        return out
    }

    private fun buildRoom(m: KitchenMeshes, w: Float, d: Float, h: Float) {
        val floor = m.of(MatGroup.FLOOR)
        floor.quad(Vec3(0f, 0f, 0f), Vec3(w, 0f, 0f), Vec3(w, 0f, d), Vec3(0f, 0f, d), Vec3(0f, 1f, 0f))

        val wall = m.of(MatGroup.WALL)
        val back = Vec3(0f, 0f, 1f)
        val hasWindow = w >= 2f * WINDOW_HALF_WIDTH + 0.4f && h >= WINDOW_TOP
        if (!hasWindow) {
            wall.quadTwoSided(Vec3(0f, 0f, 0f), Vec3(w, 0f, 0f), Vec3(w, h, 0f), Vec3(0f, h, 0f), back)
        } else {
            val wx0 = w / 2f - WINDOW_HALF_WIDTH
            val wx1 = w / 2f + WINDOW_HALF_WIDTH
            fun rect(x0: Float, y0: Float, x1: Float, y1: Float) =
                wall.quadTwoSided(Vec3(x0, y0, 0f), Vec3(x1, y0, 0f), Vec3(x1, y1, 0f), Vec3(x0, y1, 0f), back)
            rect(0f, 0f, w, WINDOW_SILL)
            rect(0f, WINDOW_TOP, w, h)
            rect(0f, WINDOW_SILL, wx0, WINDOW_TOP)
            rect(wx1, WINDOW_SILL, w, WINDOW_TOP)
            m.of(MatGroup.GLASS).quad(
                Vec3(wx0, WINDOW_SILL, 0f), Vec3(wx1, WINDOW_SILL, 0f),
                Vec3(wx1, WINDOW_TOP, 0f), Vec3(wx0, WINDOW_TOP, 0f), back,
            )
        }

        wall.quadTwoSided(Vec3(0f, 0f, 0f), Vec3(0f, 0f, d), Vec3(0f, h, d), Vec3(0f, h, 0f), Vec3(1f, 0f, 0f))
    }

    /** Right, up and front axes for a plan item. Quarter turns rotate the item about the vertical axis. */
    private fun frameFor(item: PlacedItem): Frame {
        val origin = Vec3(item.centerXMm / 1000f, 0f, item.centerYMm / 1000f)
        val up = Vec3(0f, 1f, 0f)
        return when (((item.quarterTurns % 4) + 4) % 4) {
            0 -> Frame(origin, Vec3(1f, 0f, 0f), up, Vec3(0f, 0f, 1f))
            1 -> Frame(origin, Vec3(0f, 0f, -1f), up, Vec3(1f, 0f, 0f))
            2 -> Frame(origin, Vec3(-1f, 0f, 0f), up, Vec3(0f, 0f, -1f))
            else -> Frame(origin, Vec3(0f, 0f, 1f), up, Vec3(-1f, 0f, 0f))
        }
    }

    private fun buildItem(m: KitchenMeshes, item: PlacedItem) {
        val k: ItemKind = item.kind
        val f = frameFor(item)
        val w = k.widthMm / 1000f
        val d = k.depthMm / 1000f
        val hgt = k.heightMm / 1000f
        val e = k.elevationMm / 1000f
        val x0 = -w / 2f
        val x1 = w / 2f
        val z0 = -d / 2f
        val z1 = d / 2f
        val cab = m.of(MatGroup.CABINET)
        val steel = m.of(MatGroup.STEEL)
        val black = m.of(MatGroup.BLACK)
        val handle = m.of(MatGroup.HANDLE)
        val counter = m.of(MatGroup.COUNTER)
        val top = e + hgt

        when (k) {
            ItemKind.BASE_CABINET, ItemKind.WALL_CABINET, ItemKind.TALL_CABINET -> {
                cab.box(f, x0, x1, e, top, z0, z1 - DOOR_THICKNESS)
                doorRow(m, f, x0, x1, e, top, z1 - DOOR_THICKNESS, 1f, handleAtTop = k != ItemKind.WALL_CABINET)
            }
            ItemKind.ISLAND -> {
                cab.box(f, x0, x1, e, top, z0 + DOOR_THICKNESS, z1 - DOOR_THICKNESS)
                doorRow(m, f, x0, x1, e, top, z1 - DOOR_THICKNESS, 1f, handleAtTop = true)
                doorRow(m, f, x0, x1, e, top, z0 + DOOR_THICKNESS, -1f, handleAtTop = true)
            }
            ItemKind.SINK -> {
                cab.box(f, x0, x1, e, top, z0, z1 - DOOR_THICKNESS)
                doorRow(m, f, x0, x1, e, top, z1 - DOOR_THICKNESS, 1f, handleAtTop = true)
                steel.box(f, -0.3f, 0.3f, top + 0.001f, top + 0.003f, -0.2f, 0.2f)
                handle.box(f, -0.02f, 0.02f, top + 0.04f, top + 0.3f, z0 + 0.08f, z0 + 0.12f)
                handle.box(f, -0.015f, 0.015f, top + 0.28f, top + 0.3f, z0 + 0.08f, z0 + 0.2f)
            }
            ItemKind.STOVE -> {
                cab.box(f, x0, x1, e, top, z0, z1 - DOOR_THICKNESS)
                black.box(f, x0 + 0.03f, x1 - 0.03f, e + 0.1f, top - 0.05f, z1 - DOOR_THICKNESS, z1 + 0.012f)
                steel.box(f, x0, x1, top - 0.05f, top - 0.005f, z1 - DOOR_THICKNESS, z1 + 0.012f)
                handle.box(f, -0.22f, 0.22f, e + 0.82f, e + 0.838f, z1 + 0.012f, z1 + 0.03f)
                black.box(f, x0 + 0.04f, x1 - 0.04f, top + COUNTER_THICKNESS, top + COUNTER_THICKNESS + 0.005f, z0 + 0.04f, z1 - 0.04f)
                counter.box(f, x0 - 0.02f, x1 + 0.02f, top, top + COUNTER_THICKNESS, z0 - 0.02f, z1 + 0.02f)
                steel.box(f, x0, x1, 1.65f, 1.75f, z0, z0 + 0.5f)
            }
            ItemKind.DISHWASHER -> {
                cab.box(f, x0, x1, e, top, z0, z1 - DOOR_THICKNESS)
                steel.box(f, x0 + 0.002f, x1 - 0.002f, e + 0.005f, top - 0.04f, z1 - DOOR_THICKNESS, z1 + 0.01f)
                handle.box(f, -HANDLE_LENGTH / 2f, HANDLE_LENGTH / 2f, top - 0.08f, top - 0.08f + HANDLE_HEIGHT, z1 + 0.01f, z1 + 0.022f)
            }
            ItemKind.FRIDGE -> {
                steel.box(f, x0, x1, e, top, z0, z1)
                black.box(f, x0 + 0.02f, x1 - 0.02f, e, e + 0.08f, z1 - 0.1f, z1 - 0.01f)
                black.box(f, x0, x1, 1.08f, 1.084f, z1, z1 + 0.002f)
                handle.box(f, x1 - 0.06f, x1 - 0.045f, 1.2f, 1.6f, z1 + 0.002f, z1 + 0.02f)
                handle.box(f, x1 - 0.06f, x1 - 0.045f, 0.25f, 0.7f, z1 + 0.002f, z1 + 0.02f)
            }
        }
        if (k.isCounterRun && k != ItemKind.STOVE) {
            counter.box(f, x0 - 0.02f, x1 + 0.02f, top, top + COUNTER_THICKNESS, z0 - 0.02f, z1 + 0.02f)
        }
    }

    /** Door panels across one face, split so no door is wider than [DOOR_MAX_WIDTH]. */
    private fun doorRow(
        m: KitchenMeshes,
        f: Frame,
        x0: Float,
        x1: Float,
        y0: Float,
        y1: Float,
        face: Float,
        sign: Float,
        handleAtTop: Boolean,
    ) {
        val cab = m.of(MatGroup.CABINET)
        val handle = m.of(MatGroup.HANDLE)
        val width = x1 - x0
        val count = max(1, ceil(width / DOOR_MAX_WIDTH).toInt())
        val dw = width / count
        val zOuter = face + sign * DOOR_THICKNESS
        val zTip = face + sign * (DOOR_THICKNESS + 0.012f)
        val handleY = if (handleAtTop) y1 - 0.08f else y0 + 0.08f
        for (i in 0 until count) {
            val a = x0 + i * dw + DOOR_GAP
            val b = x0 + (i + 1) * dw - DOOR_GAP
            cab.box(f, a, b, y0 + DOOR_GAP, y1 - DOOR_GAP, min(face, zOuter), max(face, zOuter))
            val c = (a + b) / 2f
            handle.box(
                f, c - HANDLE_LENGTH / 2f, c + HANDLE_LENGTH / 2f, handleY, handleY + HANDLE_HEIGHT,
                min(zOuter, zTip), max(zOuter, zTip),
            )
        }
    }
}
