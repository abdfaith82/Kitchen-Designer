package com.kitchendesigner.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.kitchendesigner.data.ProjectStore
import com.kitchendesigner.model.Currency
import com.kitchendesigner.model.FinishPart
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.LengthUnit
import com.kitchendesigner.model.PlacedItem
import com.kitchendesigner.model.Project
import com.kitchendesigner.model.clampedTo
import com.kitchendesigner.model.snapMm

/** Short status messages shown under the tabs. */
enum class Notice { SAVED, SAVE_FAILED, LOADED, LOAD_FAILED, NEW }

/** Holds the project being edited. Survives screen rotation. */
class EditorViewModel(private val store: ProjectStore) : ViewModel() {
    var project by mutableStateOf(Project())
        private set

    var selectedId by mutableStateOf<Long?>(null)
        private set

    var notice by mutableStateOf<Notice?>(null)
        private set

    var savedNames by mutableStateOf<List<String>>(emptyList())
        private set

    /** Changes whenever the whole project is replaced, so text fields reset. */
    var revision by mutableStateOf(0)
        private set

    private var nextId = 1L

    init {
        savedNames = store.list()
    }

    fun setUnit(unit: LengthUnit) {
        project = project.copy(unit = unit)
    }

    /** Sets the room size in millimetres and pulls any item back inside the new walls. */
    fun setRoom(widthMm: Int, depthMm: Int) {
        project = project.copy(
            roomWidthMm = widthMm,
            roomDepthMm = depthMm,
            items = project.items.map { it.clampedTo(widthMm, depthMm) },
        )
    }

    /** Adds an item at the room centre and selects it. */
    fun addItem(kind: ItemKind) {
        val id = nextId++
        val item = PlacedItem(
            id = id,
            kind = kind,
            centerXMm = snapMm(project.roomWidthMm / 2),
            centerYMm = snapMm(project.roomDepthMm / 2),
        ).clampedTo(project.roomWidthMm, project.roomDepthMm)
        project = project.copy(items = project.items + item)
        selectedId = id
    }

    fun select(id: Long?) {
        selectedId = id
    }

    fun moveItem(id: Long, xMm: Int, yMm: Int) {
        updateItem(id) { it.copy(centerXMm = xMm, centerYMm = yMm) }
    }

    fun rotateItem(id: Long) {
        updateItem(id) { it.copy(quarterTurns = (it.quarterTurns + 1) % 4) }
    }

    fun deleteItem(id: Long) {
        project = project.copy(items = project.items.filter { it.id != id })
        if (selectedId == id) selectedId = null
    }

    private fun updateItem(id: Long, change: (PlacedItem) -> PlacedItem) {
        val w = project.roomWidthMm
        val d = project.roomDepthMm
        project = project.copy(
            items = project.items.map { if (it.id == id) change(it).clampedTo(w, d) else it },
        )
    }

    fun setFinish(part: FinishPart, index: Int) {
        project = project.copy(finishes = project.finishes.withPart(part, index))
    }

    /** Changing currency resets the rate, because the old rate was for the other currency. */
    fun setCurrency(currency: Currency) {
        project = project.copy(currency = currency, currencyRate = 1.0)
    }

    fun setRate(rate: Double) {
        project = project.copy(currencyRate = rate)
    }

    fun save(name: String) {
        project = project.copy(name = name.trim())
        notice = try {
            store.save(project)
            savedNames = store.list()
            Notice.SAVED
        } catch (e: Exception) {
            Notice.SAVE_FAILED
        }
    }

    fun load(name: String) {
        notice = try {
            replaceProject(store.load(name))
            Notice.LOADED
        } catch (e: Exception) {
            Notice.LOAD_FAILED
        }
    }

    /** Starts an empty room but keeps the chosen unit and currency. */
    fun newProject() {
        replaceProject(
            Project(
                unit = project.unit,
                currency = project.currency,
                currencyRate = project.currencyRate,
            ),
        )
        notice = Notice.NEW
    }

    private fun replaceProject(p: Project) {
        project = p
        selectedId = null
        nextId = (p.items.maxOfOrNull { it.id } ?: 0L) + 1
        revision++
    }
}
