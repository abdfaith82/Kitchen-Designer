package com.kitchendesigner.ui.render

import com.kitchendesigner.model.SurfaceKind
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** Side length of every generated texture, in texels. */
const val TEX_SIZE = 256

/** Deterministic hash of an integer lattice point, returns a value in [0, 1). */
private fun hash(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 2147483647
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7fffffff) / 2147483647f
}

/** Tileable value noise: the lattice wraps every [cells], so the texture repeats without seams. */
private fun valueNoise(u: Float, v: Float, cells: Int, seed: Int): Float {
    val gx = u * cells
    val gy = v * cells
    val ix = floor(gx).toInt()
    val iy = floor(gy).toInt()
    val fx = gx - ix
    val fy = gy - iy
    val sx = fx * fx * (3f - 2f * fx)
    val sy = fy * fy * (3f - 2f * fy)
    val x0 = Math.floorMod(ix, cells)
    val x1 = Math.floorMod(ix + 1, cells)
    val y0 = Math.floorMod(iy, cells)
    val y1 = Math.floorMod(iy + 1, cells)
    val a = hash(x0, y0, seed)
    val b = hash(x1, y0, seed)
    val c = hash(x0, y1, seed)
    val d = hash(x1, y1, seed)
    val top = a + (b - a) * sx
    val bottom = c + (d - c) * sx
    return top + (bottom - top) * sy
}

/** Sum of noise octaves with halving amplitude. Result is roughly in [0, 1]. */
private fun fbm(u: Float, v: Float, baseCells: Int, octaves: Int, seed: Int): Float {
    var sum = 0f
    var amp = 0.5f
    var total = 0f
    var cells = baseCells
    for (i in 0 until octaves) {
        sum += amp * valueNoise(u, v, cells, seed + i * 17)
        total += amp
        amp *= 0.5f
        cells *= 2
    }
    return sum / total
}

/** Greyscale value in [0, 1] for one texel of a surface family. Colour comes later from the tint. */
private fun grey(kind: SurfaceKind, u: Float, v: Float, seed: Int): Float = when (kind) {
    SurfaceKind.PAINT -> 0.90f + 0.06f * fbm(u, v, 6, 3, seed) + 0.02f * fbm(u, v, 64, 1, seed + 3)
    SurfaceKind.WOOD -> {
        val g = fbm(u, v, 4, 3, seed)
        val stripes = 0.5f + 0.5f * sin((2.0 * PI * (v * 10f + 1.6f * g)).toFloat())
        0.55f + 0.25f * stripes + 0.05f * fbm(u, v, 32, 1, seed + 5)
    }
    SurfaceKind.STONE -> {
        val veins = 0.5f + 0.5f * sin((2.0 * PI * (u * 3f + 2.5f * fbm(u, v, 4, 4, seed))).toFloat())
        0.65f + 0.2f * veins * veins + 0.08f * fbm(u, v, 32, 2, seed + 7)
    }
    SurfaceKind.TILE -> {
        val tu = u * 2f
        val tv = v * 2f
        val fu = tu - floor(tu)
        val fv = tv - floor(tv)
        val edge = min(min(fu, 1f - fu), min(fv, 1f - fv))
        if (edge < 0.025f) 0.55f else 0.9f + 0.04f * fbm(u, v, 32, 2, seed + 9)
    }
    SurfaceKind.CONCRETE -> 0.72f + 0.18f * fbm(u, v, 8, 4, seed) + 0.05f * fbm(u, v, 64, 1, seed + 11)
}

/**
 * Builds a TEX_SIZE x TEX_SIZE RGBA texture for [kind] as a direct buffer in native byte order.
 * Alpha is always 255. The buffer is rewound and ready to upload.
 */
fun surfaceTexels(kind: SurfaceKind, seed: Int = 1): ByteBuffer {
    val buf = ByteBuffer.allocateDirect(TEX_SIZE * TEX_SIZE * 4).order(ByteOrder.nativeOrder())
    for (y in 0 until TEX_SIZE) {
        val v = y.toFloat() / TEX_SIZE
        for (x in 0 until TEX_SIZE) {
            val u = x.toFloat() / TEX_SIZE
            val g = (grey(kind, u, v, seed).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            buf.put(g.toByte())
            buf.put(g.toByte())
            buf.put(g.toByte())
            buf.put(255.toByte())
        }
    }
    buf.rewind()
    return buf
}

/** Converts an ARGB colour to linear RGB, using a 2.2 power curve as an approximation. */
fun linearRgb(argb: Long): FloatArray {
    fun channel(shift: Int): Float {
        val c = ((argb shr shift) and 0xFF).toFloat() / 255f
        return Math.pow(c.toDouble(), 2.2).toFloat()
    }
    return floatArrayOf(channel(16), channel(8), channel(0))
}
