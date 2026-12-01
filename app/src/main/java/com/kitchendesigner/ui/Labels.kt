package com.kitchendesigner.ui

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kitchendesigner.R
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.LengthUnit
import com.kitchendesigner.model.formatLength

fun ItemKind.labelRes(): Int = when (this) {
    ItemKind.BASE_CABINET -> R.string.kind_base_cabinet
    ItemKind.WALL_CABINET -> R.string.kind_wall_cabinet
    ItemKind.TALL_CABINET -> R.string.kind_tall_cabinet
    ItemKind.SINK -> R.string.kind_sink
    ItemKind.STOVE -> R.string.kind_stove
    ItemKind.DISHWASHER -> R.string.kind_dishwasher
    ItemKind.FRIDGE -> R.string.kind_fridge
    ItemKind.ISLAND -> R.string.kind_island
}

/** Appliances and sinks use a fixed steel grey instead of the cabinet colour. */
val ItemKind.isAppliance: Boolean
    get() = this == ItemKind.SINK || this == ItemKind.STOVE ||
        this == ItemKind.DISHWASHER || this == ItemKind.FRIDGE

/** A length in the project's unit, with localised suffixes. */
@Composable
fun lengthText(mm: Int, unit: LengthUnit): String = formatLength(
    mm,
    unit,
    stringResource(R.string.unit_m),
    stringResource(R.string.unit_ft),
    stringResource(R.string.unit_in),
)

/** Turns Arabic-Indic digits and comma decimals into text the number parser accepts. */
fun normalizeNumber(text: String): String = buildString {
    for (ch in text) {
        when (ch) {
            in '٠'..'٩' -> append('0' + (ch - '٠'))
            '٫', ',' -> append('.')
            else -> append(ch)
        }
    }
}

/** Shows a filled button when selected, an outlined one otherwise. */
@Composable
fun ChoiceButton(
    selected: Boolean,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(text) }
    }
}
