package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.core.io.JsonFile;
import dev.dungeonkit.ui.clickgui.SavedPlaces;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Where the ClickGUI's panels were left, in {@code config/dungeonkit-clickgui.json} next to the config (docs/DESIGN.md
 * "ClickGUI", "Remember places"): read when first asked for, written when the screen closes with "Remember places" on and when
 * the places are reset. A broken file is kept as a backup and gives the start layout.
 */
public final class ClickGuiPlacesFile {
	private static ClickGuiPlacesFile instance;

	private final JsonFile json;
	private SavedPlaces saved;

	private ClickGuiPlacesFile(JsonFile json) {
		this.json = json;
		this.saved = json.read().map(SavedPlaces::fromJson).orElse(SavedPlaces.NONE);
	}

	static ClickGuiPlacesFile get() {
		if (instance == null) {
			instance = new ClickGuiPlacesFile(new JsonFile(
					FabricLoader.getInstance().getConfigDir().resolve("dungeonkit-clickgui.json"), "ClickGUI places",
					(message, cause) -> DungeonKit.LOG.warn(message, cause)));
		}
		return instance;
	}

	/** {@code /dk clickgui reset}: forgets every moved and folded panel. */
	public static void reset() {
		get().save(SavedPlaces.NONE);
	}

	SavedPlaces saved() {
		return saved;
	}

	/** Writes only when something changed. */
	void save(SavedPlaces places) {
		if (places.equals(saved)) return;
		saved = places;
		json.write(places.toJson());
	}
}
