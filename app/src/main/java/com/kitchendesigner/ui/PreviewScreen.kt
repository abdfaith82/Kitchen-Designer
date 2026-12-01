package com.kitchendesigner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kitchendesigner.R
import com.kitchendesigner.model.Estimator
import com.kitchendesigner.model.Palette
import com.kitchendesigner.model.Project
import com.kitchendesigner.model.pickColor
import kotlin.math.min

private const val COS30 = 0.8660254f
private const val SIN30 = 0.5f
private val EDGE_COLOR = Color(0x33000000)

/** Draws a flat-coloured polygon with a thin edge. */
private fun DrawScope.poly(color: Color, vararg pts: Offset) {
    val path = Path()
    pts.forEachIndexed { i, o ->
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    path.close()
    drawPath(path, color)
    drawPath(path, EDGE_COLOR, style = Stroke(width = 1f))
}

/**
 * Simplified isometric view with flat colours. Floor and back walls are drawn first,
 * then boxes from back to front. Not a realistic rendering.
 */
@Composable
fun PreviewScreen(p: Project) {
    val f = p.finishes
    val floorC = Color(pickColor(Palette.floor, f.floor))
    val wallC = Color(pickColor(Palette.wall, f.wall))
    val cabinetC = Color(pickColor(Palette.cabinet, f.cabinet))
    val counterC = Color(pickColor(Palette.counter, f.counter))
    val applianceC = Color(0xFFB0BEC5)

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val w = p.roomWidthMm.toFloat()
            val d = p.roomDepthMm.toFloat()
            val h = Estimator.WALL_HEIGHT_MM.toFloat()
            val pad = 24f

            // Bounds of the projected room in millimetres, used to fit the view.
            val minX = -d * COS30
            val maxX = w * COS30
            val minY = -h
            val maxY = (w + d) * SIN30
            val s = min((size.width - 2 * pad) / (maxX - minX), (size.height - 2 * pad) / (maxY - minY))

            fun pt(x: Float, y: Float, z: Float): Offset = Offset(
                pad + ((x - y) * COS30 - minX) * s,
                pad + ((x + y) * SIN30 - z - minY) * s,
            )

            // Floor and the two back walls.
            poly(floorC, pt(0f, 0f, 0f), pt(w, 0f, 0f), pt(w, d, 0f), pt(0f, d, 0f))
            poly(wallC, pt(0f, 0f, 0f), pt(w, 0f, 0f), pt(w, 0f, h), pt(0f, 0f, h))
            poly(lerp(wallC, Color.Black, 0.08f), pt(0f, 0f, 0f), pt(0f, d, 0f), pt(0f, d, h), pt(0f, 0f, h))

            // Boxes, back to front by the centre's x + y.
            for (item in p.items.sortedBy { it.centerXMm + it.centerYMm }) {
                val x0 = (item.centerXMm - item.footprintWidthMm / 2).toFloat()
                val x1 = x0 + item.footprintWidthMm
                val y0 = (item.centerYMm - item.footprintDepthMm / 2).toFloat()
                val y1 = y0 + item.footprintDepthMm
                val z0 = item.kind.elevationMm.toFloat()
                val z1 = z0 + item.kind.heightMm
                val base = if (item.kind.isAppliance) applianceC else cabinetC
                val top = if (item.kind.isCounterRun) counterC else lerp(base, Color.White, 0.15f)

                poly(top, pt(x0, y0, z1), pt(x1, y0, z1), pt(x1, y1, z1), pt(x0, y1, z1))
                poly(base, pt(x1, y0, z0), pt(x1, y1, z0), pt(x1, y1, z1), pt(x1, y0, z1))
                poly(lerp(base, Color.Black, 0.2f), pt(x0, y1, z0), pt(x1, y1, z0), pt(x1, y1, z1), pt(x0, y1, z1))
            }
        }

        Text(stringResource(R.string.preview_note), style = MaterialTheme.typography.bodySmall)
    }
}
