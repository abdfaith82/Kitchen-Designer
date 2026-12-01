package com.kitchendesigner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kitchendesigner.R
import com.kitchendesigner.model.LengthUnit
import com.kitchendesigner.model.inputFromMm
import com.kitchendesigner.model.parseRoomMm

@Composable
fun RoomScreen(vm: EditorViewModel) {
    val p = vm.project
    val metric = p.unit == LengthUnit.METRIC

    var widthText by remember(p.unit, p.roomWidthMm, p.roomDepthMm, vm.revision) {
        mutableStateOf(inputFromMm(p.roomWidthMm, p.unit))
    }
    var depthText by remember(p.unit, p.roomWidthMm, p.roomDepthMm, vm.revision) {
        mutableStateOf(inputFromMm(p.roomDepthMm, p.unit))
    }

    val width = parseRoomMm(normalizeNumber(widthText), p.unit)
    val depth = parseRoomMm(normalizeNumber(depthText), p.unit)
    val valid = width != null && depth != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.room_title), style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton(selected = metric, text = stringResource(R.string.unit_metric)) {
                vm.setUnit(LengthUnit.METRIC)
            }
            ChoiceButton(selected = !metric, text = stringResource(R.string.unit_imperial)) {
                vm.setUnit(LengthUnit.IMPERIAL)
            }
        }

        OutlinedTextField(
            value = widthText,
            onValueChange = { widthText = it },
            label = { Text(stringResource(if (metric) R.string.room_width_m else R.string.room_width_ft)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = depthText,
            onValueChange = { depthText = it },
            label = { Text(stringResource(if (metric) R.string.room_depth_m else R.string.room_depth_ft)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.room_hint),
            style = MaterialTheme.typography.bodySmall,
            color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )

        Button(
            onClick = {
                if (width != null && depth != null) vm.setRoom(width, depth)
            },
            enabled = valid,
        ) {
            Text(stringResource(R.string.room_apply))
        }

        Text(
            text = stringResource(
                R.string.room_summary,
                lengthText(p.roomWidthMm, p.unit),
                lengthText(p.roomDepthMm, p.unit),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
