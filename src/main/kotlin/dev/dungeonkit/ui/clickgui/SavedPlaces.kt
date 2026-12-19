package dev.dungeonkit.ui.clickgui

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import dev.dungeonkit.core.config.Category
import java.util.Collections
import java.util.EnumMap
import java.util.EnumSet
import java.util.Locale

/**
 * The ClickGUI's moved and folded panels as saved in `config/dungeonkit-clickgui.json` (docs/DESIGN.md "ClickGUI",
 * "Remember places"): a file of its own, not the config, because it is where panels were left and not a setting
 * (no card, no default, no `/dk set`). `{"version":1,"panels":{"boss":{"x":0.5,"y":0.25}},"folded":["hud"]}`.
 * Reading never throws: anything it can't read is left out, so a broken file gives the start layout.
 *
 * Not a `data class`: the constructor keeps its own unmodifiable copies, so callers can't change it afterwards.
 */
class SavedPlaces(places: Map<Category, PanelPlace>, folds: Set<Category>) {
	@get:JvmName("places")
	val places: Map<Category, PanelPlace> =
		if (places.isEmpty()) emptyMap() else Collections.unmodifiableMap(EnumMap(places))

	@get:JvmName("folds")
	val folds: Set<Category> = if (folds.isEmpty()) emptySet() else Collections.unmodifiableSet(EnumSet.copyOf(folds))

	fun isEmpty(): Boolean = places.isEmpty() && folds.isEmpty()

	fun toJson(): JsonObject = JsonObject().apply {
		addProperty("version", VERSION)
		add("panels", JsonObject().also { panels ->
			for (c in Category.entries) {
				val p = places[c] ?: continue
				panels.add(word(c), JsonObject().apply {
					addProperty("x", p.fx())
					addProperty("y", p.fy())
				})
			}
		})
		add("folded", JsonArray().also { folded ->
			Category.entries.filter { it in folds }.forEach { folded.add(word(it)) }
		})
	}

	override fun equals(other: Any?): Boolean =
		other is SavedPlaces && places == other.places && folds == other.folds

	override fun hashCode(): Int = 31 * places.hashCode() + folds.hashCode()

	override fun toString(): String = "SavedPlaces(places=$places, folds=$folds)"

	companion object {
		const val VERSION = 1

		@JvmField
		val NONE = SavedPlaces(emptyMap(), emptySet())

		/** What a model has now. */
		@JvmStatic
		fun of(model: ClickGuiModel): SavedPlaces = SavedPlaces(model.places(), model.folds())

		@JvmStatic
		fun fromJson(root: JsonElement?): SavedPlaces {
			val obj = root?.takeIf { it.isJsonObject }?.asJsonObject ?: return NONE
			val places = EnumMap<Category, PanelPlace>(Category::class.java)
			obj.get("panels")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (key, value) ->
				val c = category(key) ?: return@forEach
				val at = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
				val x = number(at.get("x")) ?: return@forEach
				val y = number(at.get("y")) ?: return@forEach
				places[c] = PanelPlace(x, y)
			}
			val folds = EnumSet.noneOf(Category::class.java)
			obj.get("folded")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { e ->
				if (e.isJsonPrimitive && e.asJsonPrimitive.isString) category(e.asString)?.let(folds::add)
			}
			return SavedPlaces(places, folds)
		}

		private fun word(c: Category): String = c.name.lowercase(Locale.ROOT)

		private fun category(word: String): Category? = Category.entries.firstOrNull { word(it) == word }

		/** A finite number, or null. */
		private fun number(e: JsonElement?): Double? {
			if (e == null || !e.isJsonPrimitive || !e.asJsonPrimitive.isNumber) return null
			return e.asDouble.takeIf { it.isFinite() }
		}
	}
}
