package com.kitchendesigner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kitchendesigner.R
import com.kitchendesigner.model.GRID_MM
import com.kitchendesigner.model.Palette
import com.kitchendesigner.model.PlacedItem
import com.kitchendesigner.model.Project
import com.kitchendesigner.model.pickColor
import com.kitchendesigner.model.snapMm
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Maps room millimetres to screen pixels, centred in the canvas. */
private class PlanMap(canvas: IntSize, val roomW: Int, val roomD: Int) {
    private val pad = 24f
    private val cw = canvas.width.toFloat()
    private val ch = canvas.height.toFloat()
    val scale: Float = max(0.001f, min((cw - 2 * pad) / roomW, (ch - 2 * pad) / roomD))
    val left: Float = (cw - roomW * scale) / 2f
    val top: Float = (ch - roomD * scale) / 2f

    fun pxX(mm: Int): Float = left + mm * scale
    fun pxY(mm: Int): Float = top + mm * scale
    fun mmX(px: Float): Float = (px - left) / scale
    fun mmY(py: Float): Float = (py - top) / scale
}

private fun itemAt(p: Project, map: PlanMap, offset: Offset): PlacedItem? {
    val mx = map.mmX(offset.x)
    val my = map.mmY(offset.y)
    return p.items.lastOrNull { item ->
        abs(mx - item.centerXMm) <= item.footprintWidthMm / 2f &&
            abs(my - item.centerYMm) <= item.footprintDepthMm / 2f
    }
}

@Composable
fun PlanScreen(vm: EditorViewModel) {
    val p = vm.project
    val selected = p.items.firstOrNull { it.id == vm.selectedId }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val map = PlanMap(canvasSize, p.roomWidthMm, p.roomDepthMm)

    // Gesture handlers are set up once, so they read the latest values through these.
    val latestProject by rememberUpdatedState(p)
    val latestMap by rememberUpdatedState(map)

    val floorC = Color(pickColor(Palette.floor, p.finishes.floor))
    val wallC = Color(pickColor(Palette.wall, p.finishes.wall))
    val cabinetC = Color(pickColor(Palette.cabinet, p.finishes.cabinet))
    val applianceC = Color(0xFFB0BEC5)
    val gridC = Color(0x22000000)
    val outlineC = Color(0x66000000)
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.plan_hint), style = MaterialTheme.typography.bodySmall)

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        vm.select(itemAt(latestProject, latestMap, offset)?.id)
                    }
                }
                .pointerInput(Unit) {
                    var dragId: Long? = null
                    var startX = 0
                    var startY = 0
                    var accX = 0f
                    var accY = 0f
                    detectDragGestures(
                        onDragStart = { offset ->
                            val hit = itemAt(latestProject, latestMap, offset)
                            dragId = hit?.id
                            if (hit != null) {
                                vm.select(hit.id)
                                startX = hit.centerXMm
                                startY = hit.centerYMm
                                accX = 0f
                                accY = 0f
                            }
                        },
                        onDrag = { change, amount ->
                            val id = dragId
                            if (id != null) {
                                change.consume()
                                accX += amount.x
                                accY += amount.y
                                val m = latestMap
                                val nx = snapMm(startX + (accX / m.scale).roundToInt())
                                val ny = snapMm(startY + (accY / m.scale).roundToInt())
                                vm.moveItem(id, nx, ny)
                            }
                        },
                        onDragEnd = { dragId = null },
                        onDragCancel = { dragId = null },
                    )
                },
        ) {
            val m = map
            val roomSize = Size(m.roomW * m.scale, m.roomD * m.scale)
            val roomTopLeft = Offset(m.left, m.top)

            drawRect(color = floorC, topLeft = roomTopLeft, size = roomSize)

            var gx = 0
            while (gx <= m.roomW) {
                drawLine(
                    color = gridC,
                    start = Offset(m.pxX(gx), m.top),
                    end = Offset(m.pxX(gx), m.top + roomSize.height),
                    strokeWidth = 1f,
                )
                gx += GRID_MM
            }
            var gy = 0
            while (gy <= m.roomD) {
                drawLine(
                    color = gridC,
                    start = Offset(m.left, m.pxY(gy)),
                    end = Offset(m.left + roomSize.width, m.pxY(gy)),
                    strokeWidth = 1f,
                )
                gy += GRID_MM
            }

            drawRect(
                color = wallC,
                topLeft = roomTopLeft,
                size = roomSize,
                style = Stroke(width = 6f),
            )

            for (item in p.items) {
                val x0 = m.pxX(item.centerXMm - item.footprintWidthMm / 2)
                val y0 = m.pxY(item.centerYMm - item.footprintDepthMm / 2)
                val w = item.footprintWidthMm * m.scale
                val d = item.footprintDepthMm * m.scale
                val fill = if (item.kind.isAppliance) applianceC else cabinetC
                drawRect(color = fill, topLeft = Offset(x0, y0), size = Size(w, d))
                drawRect(
                    color = outlineC,
                    topLeft = Offset(x0, y0),
                    size = Size(w, d),
                    style = Stroke(width = 1f),
                )
                if (item.id == vm.selectedId) {
                    drawRect(
                        color = primary,
                        topLeft = Offset(x0, y0),
                        size = Size(w, d),
                        style = Stroke(width = 4f),
                    )
                }
            }
        }

        val sel = selected
        if (sel != null) {
            Text(
                stringResource(
                    R.string.plan_selected,
                    stringResource(sel.kind.labelRes()),
                    lengthText(sel.footprintWidthMm, p.unit),
                    lengthText(sel.footprintDepthMm, p.unit),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.rotateItem(sel.id) }) {
                    Text(stringResource(R.string.plan_rotate))
                }
                OutlinedButton(onClick = { vm.deleteItem(sel.id) }) {
                    Text(stringResource(R.string.plan_delete))
                }
            }
        }
    }
}
