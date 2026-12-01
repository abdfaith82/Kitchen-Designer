package com.kitchendesigner.data

import android.content.Context
import com.kitchendesigner.model.Currency
import com.kitchendesigner.model.Finishes
import com.kitchendesigner.model.ItemKind
import com.kitchendesigner.model.LengthUnit
import com.kitchendesigner.model.PlacedItem
import com.kitchendesigner.model.Project
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Converts projects to and from JSON. Plain org.json, which ships with Android. */
object ProjectJson {
    private const val FORMAT_VERSION = 1

    fun toJson(p: Project): JSONObject {
        val items = JSONArray()
        for (item in p.items) {
            items.put(
                JSONObject()
                    .put("id", item.id)
                    .put("kind", item.kind.name)
                    .put("x", item.centerXMm)
                    .put("y", item.centerYMm)
                    .put("turns", item.quarterTurns)
            )
        }
        val finishes = JSONObject()
            .put("cabinet", p.finishes.cabinet)
            .put("counter", p.finishes.counter)
            .put("floor", p.finishes.floor)
            .put("wall", p.finishes.wall)
        return JSONObject()
            .put("format", FORMAT_VERSION)
            .put("name", p.name)
            .put("unit", p.unit.name)
            .put("currency", p.currency.name)
            .put("currencyRate", p.currencyRate)
            .put("roomWidthMm", p.roomWidthMm)
            .put("roomDepthMm", p.roomDepthMm)
            .put("finishes", finishes)
            .put("items", items)
    }

    fun fromJson(o: JSONObject): Project {
        val f = o.getJSONObject("finishes")
        val arr = o.getJSONArray("items")
        val items = (0 until arr.length()).map { i ->
            val e = arr.getJSONObject(i)
            PlacedItem(
                id = e.getLong("id"),
                kind = ItemKind.valueOf(e.getString("kind")),
                centerXMm = e.getInt("x"),
                centerYMm = e.getInt("y"),
                quarterTurns = e.getInt("turns") and 3,
            )
        }
        return Project(
            name = o.optString("name", ""),
            unit = LengthUnit.valueOf(o.getString("unit")),
            currency = Currency.valueOf(o.getString("currency")),
            currencyRate = o.optDouble("currencyRate", 1.0),
            roomWidthMm = o.getInt("roomWidthMm"),
            roomDepthMm = o.getInt("roomDepthMm"),
            items = items,
            finishes = Finishes(
                cabinet = f.getInt("cabinet"),
                counter = f.getInt("counter"),
                floor = f.getInt("floor"),
                wall = f.getInt("wall"),
            ),
        )
    }
}

/** Saves projects as JSON files in the app's private storage. */
class ProjectStore(private val dir: File) {
    constructor(context: Context) : this(File(context.filesDir, "projects"))

    init {
        dir.mkdirs()
    }

    fun list(): List<String> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.map { it.name.removeSuffix(".json") }
            ?.sorted()
            ?: emptyList()

    /** Returns the file base name used for the save. */
    fun save(p: Project): String {
        val base = safeName(p.name)
        File(dir, "$base.json").writeText(ProjectJson.toJson(p).toString(2))
        return base
    }

    fun load(name: String): Project {
        val text = File(dir, "${safeName(name)}.json").readText()
        return ProjectJson.fromJson(org.json.JSONObject(text))
    }

    companion object {
        fun safeName(name: String): String {
            val cleaned = name.trim()
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .take(60)
            return cleaned.ifEmpty { "Untitled" }
        }
    }
}
