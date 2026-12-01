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
import com.kitchendesigner.model.Currency
import com.kitchendesigner.model.Estimator
import com.kitchendesigner.model.formatMoney
import kotlin.math.floor

@Composable
fun CostScreen(vm: EditorViewModel) {
    val p = vm.project
    val cost = Estimator.estimate(p)
    var rateText by remember(p.currency, vm.revision) { mutableStateOf(rateToText(p.currencyRate)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.cost_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.cost_note), style = MaterialTheme.typography.bodySmall)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Currency.entries.chunked(3).forEach { chunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chunk.forEach { currency ->
                        ChoiceButton(
                            selected = currency == p.currency,
                            text = currency.name,
                            modifier = Modifier.weight(1f),
                        ) {
                            vm.setCurrency(currency)
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = rateText,
            onValueChange = { text ->
                rateText = text
                normalizeNumber(text).trim().toDoubleOrNull()
                    ?.takeIf { it > 0.0 }
                    ?.let { vm.setRate(it) }
            },
            label = { Text(stringResource(R.string.cost_rate, p.currency.name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )

        CostRow(stringResource(R.string.cost_cabinets), formatMoney(cost.cabinetsUsd, p.currencyRate, p.currency))
        CostRow(stringResource(R.string.cost_counters), formatMoney(cost.countersUsd, p.currencyRate, p.currency))
        CostRow(stringResource(R.string.cost_floor), formatMoney(cost.floorUsd, p.currencyRate, p.currency))
        CostRow(stringResource(R.string.cost_walls), formatMoney(cost.wallsUsd, p.currencyRate, p.currency))
        CostRow(
            label = stringResource(R.string.cost_total),
            value = formatMoney(cost.totalUsd, p.currencyRate, p.currency),
            bold = true,
        )
    }
}

@Composable
private fun CostRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = style)
        Text(value, style = style)
    }
}

private fun rateToText(rate: Double): String =
    if (rate == floor(rate)) rate.toLong().toString() else rate.toString()
