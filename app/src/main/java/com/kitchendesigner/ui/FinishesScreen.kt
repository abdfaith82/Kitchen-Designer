package com.kitchendesigner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kitchendesigner.R
import com.kitchendesigner.model.FinishPart
import com.kitchendesigner.model.Palette

@Composable
fun FinishesScreen(vm: EditorViewModel) {
    val f = vm.project.finishes
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(stringResource(R.string.finishes_title), style = MaterialTheme.typography.titleLarge)

        SwatchRow(stringResource(R.string.finish_cabinet), Palette.cabinet, f.cabinet) {
            vm.setFinish(FinishPart.CABINET, it)
        }
        SwatchRow(stringResource(R.string.finish_counter), Palette.counter, f.counter) {
            vm.setFinish(FinishPart.COUNTER, it)
        }
        SwatchRow(stringResource(R.string.finish_floor), Palette.floor, f.floor) {
            vm.setFinish(FinishPart.FLOOR, it)
        }
        SwatchRow(stringResource(R.string.finish_wall), Palette.wall, f.wall) {
            vm.setFinish(FinishPart.WALL, it)
        }

        Text(
            stringResource(R.string.finishes_note),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SwatchRow(label: String, colors: List<Long>, selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.forEachIndexed { index, argb ->
                val isSelected = index == selected
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                            shape = CircleShape,
                        )
                        .clickable { onPick(index) },
                )
            }
        }
    }
}
