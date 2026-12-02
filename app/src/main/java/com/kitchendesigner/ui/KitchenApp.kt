package com.kitchendesigner.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kitchendesigner.R
import com.kitchendesigner.data.ProjectStore

private val TAB_TITLES = listOf(
    R.string.tab_room,
    R.string.tab_catalog,
    R.string.tab_plan,
    R.string.tab_finishes,
    R.string.tab_preview,
    R.string.tab_cost,
    R.string.tab_projects,
)

@Composable
fun KitchenDesignerApp(store: ProjectStore) {
    KitchenTheme {
        val vm = viewModel<EditorViewModel>(
            factory = viewModelFactory { initializer { EditorViewModel(store) } },
        )
        var tab by rememberSaveable { mutableStateOf(0) }

        Scaffold { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                    TAB_TITLES.forEachIndexed { index, titleRes ->
                        Tab(
                            selected = tab == index,
                            onClick = { tab = index },
                            text = { Text(stringResource(titleRes)) },
                        )
                    }
                }

                vm.notice?.let { notice ->
                    Text(
                        text = stringResource(noticeRes(notice)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                when (tab) {
                    0 -> RoomScreen(vm)
                    1 -> CatalogScreen(vm, onAdded = { tab = 2 })
                    2 -> PlanScreen(vm)
                    3 -> FinishesScreen(vm)
                    4 -> PreviewScreen(vm.project)
                    5 -> CostScreen(vm)
                    else -> ProjectsScreen(vm)
                }
            }
        }
    }
}

private fun noticeRes(notice: Notice): Int = when (notice) {
    Notice.SAVED -> R.string.notice_saved
    Notice.SAVE_FAILED -> R.string.notice_save_failed
    Notice.LOADED -> R.string.notice_loaded
    Notice.LOAD_FAILED -> R.string.notice_load_failed
    Notice.NEW -> R.string.notice_new
}
