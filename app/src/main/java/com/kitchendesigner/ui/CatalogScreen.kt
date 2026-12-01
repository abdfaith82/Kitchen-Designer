package com.kitchendesigner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kitchendesigner.R
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.formatMoney

@Composable
fun CatalogScreen(vm: EditorViewModel, onAdded: () -> Unit) {
    val p = vm.project
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.catalog_title), style = MaterialTheme.typography.titleLarge)

        ItemKind.entries.forEach { kind ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(kind.labelRes()), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(
                            R.string.catalog_size,
                            lengthText(kind.widthMm, p.unit),
                            lengthText(kind.depthMm, p.unit),
                            lengthText(kind.heightMm, p.unit),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(
                            R.string.catalog_price,
                            formatMoney(kind.priceUsd, p.currencyRate, p.currency),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = {
                        vm.addItem(kind)
                        onAdded()
                    }) {
                        Text(stringResource(R.string.add_to_plan))
                    }
                }
            }
        }
    }
}
