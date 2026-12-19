package dev.dungeonkit.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.theme.BuiltinThemes;
import dev.dungeonkit.core.hud.SidebarRule;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The whole mod configuration and the feature registry. Features call {@link #register} once at startup; values read
 * from disk before or after registration both end up applied. Every change notifies the listeners (the mc layer saves).
 * Client thread only.
 */
public final class Config {
	public static final int VERSION = 1;

	/** How the HUD looks: a theme's id ({@link OptionSpec.ThemeOption}), and its one option. */
	public static final String THEME = "theme";
	public static final String PANEL_BACKGROUND = "panelBackground";
	/** Global option keys (Reduce motion, colourblind mode, HUD scale). */
	public static final String REDUCE_MOTION = "reduceMotion";
	public static final String COLOURBLIND = "colourblind";
	public static final String HUD_SCALE = "hudScale";
	/** When the game's own sidebar isn't drawn, a {@link SidebarRule.Hide}. */
	public static final String HIDE_SIDEBAR = "hideSidebar";
	/** Panels fade while the player list is held and hide under the debug screen ({@code ui.hud.StepAside}). */
	public static final String MAKE_WAY = "makeWay";

	/** What the global options are called together (their card in the config screen, {@code /dk reset general}). */
	public static final String GLOBAL_NAME = "General settings";

	static final String KEY_VERSION = "version";
	static final String KEY_GLOBAL = "global";
	static final String KEY_FEATURES = "features";
	static final String KEY_HUD = "hud";
	static final String KEY_FIRST_LAUNCH_SHOWN = "firstLaunchShown";

	private static final List<OptionSpec<?>> GLOBAL_SPECS = List.of(
			OptionSpec.theme(THEME, "Theme",
					"Picks the look of the HUD and menus: Cryptlight's stone, Orbit's navy, Vigil's plain lines or Competitive's bare facts.",
					BuiltinThemes.DEFAULT),
			OptionSpec.bool(PANEL_BACKGROUND, "Panel background",
					"Darkens what is behind Competitive's panels and toasts; without it, text over bright places is hard to read.", true),
			OptionSpec.bool(REDUCE_MOTION, "Reduce motion", "Turns every animation into an instant change.", false),
			OptionSpec.bool(COLOURBLIND, "Colourblind mode",
					"Swaps green/red for blue/orange and adds ▲/▼ glyphs.", false),
			OptionSpec.range(HUD_SCALE, "HUD scale", "Makes DungeonKit's panels bigger or smaller than the game's GUI scale, in percent.", 100, 50, 200, "%"),
			OptionSpec.choice(HIDE_SIDEBAR, "Hide sidebar",
					"Hides the game's own sidebar in a dungeon, always or only while a panel lies on it.",
					SidebarRule.Hide.IF_COVERED),
			OptionSpec.bool(MAKE_WAY, "Fade for Tab and F3",
					"Fades the panels while you hold the player list key and hides them while the debug screen is up.", true));

	private final List<Runnable> listeners = new ArrayList<>();
	/** Open {@link #beginBatch()} calls; while above zero, changes are held back and reported once at the end. */
	private int batchDepth;
	private boolean batchDirty;
	private final OptionValues global = new OptionValues(GLOBAL_SPECS, this::changed);
	/** Moved HUD elements (the HUD editor writes these). */
	private final HudPositions hud = new HudPositions(this::changed);
	/** The first-launch toast has been shown (docs/DESIGN.md "Screens"). Not a setting: no card, untouched by {@link ResetCommand}. */
	private boolean firstLaunchShown;
	private final Map<String, FeatureSettings> features = new LinkedHashMap<>();
	/** Saved sections for features not registered (yet, or any more). Kept so they survive a save. */
	private final Map<String, JsonObject> unclaimed = new LinkedHashMap<>();

	public OptionValues global() {
		return global;
	}

	public HudPositions hud() {
		return hud;
	}

	public boolean firstLaunchShown() {
		return firstLaunchShown;
	}

	/** Records that the first-launch toast was shown; saves (via the listeners) only if it wasn't already set. */
	public void markFirstLaunchShown() {
		if (firstLaunchShown) return;
		firstLaunchShown = true;
		changed();
	}

	/** Registers a feature with its defaults, applying any values already loaded for its id. */
	public FeatureSettings register(FeatureSpec spec) {
		if (features.containsKey(spec.id())) throw new IllegalArgumentException("Feature registered twice: " + spec.id());
		if (ResetCommand.WORDS.contains(spec.id()) || global.specs().stream().anyMatch(o -> o.key().equalsIgnoreCase(spec.id()))) {
			throw new IllegalArgumentException("Feature id already means something in /dk commands: " + spec.id());
		}
		FeatureSettings settings = new FeatureSettings(spec, this::changed);
		JsonObject saved = unclaimed.remove(spec.id());
		if (saved != null) settings.readSilently(saved);
		features.put(spec.id(), settings);
		return settings;
	}

	public Optional<FeatureSettings> feature(String id) {
		return Optional.ofNullable(features.get(id));
	}

	/** The feature a player typed: like {@link #feature}, ignoring case. */
	public Optional<FeatureSettings> featureNamed(String word) {
		return feature(word.toLowerCase(Locale.ROOT));
	}

	/** Registered features in registration order. */
	public Collection<FeatureSettings> features() {
		return Collections.unmodifiableCollection(features.values());
	}

	/** Registered features of one category, in registration order. */
	public List<FeatureSettings> features(Category category) {
		List<FeatureSettings> out = new ArrayList<>();
		for (FeatureSettings f : features.values()) {
			if (f.spec().category() == category) out.add(f);
		}
		return out;
	}

	public void addListener(Runnable listener) {
		listeners.add(listener);
	}

	/** Takes back {@link #addListener} for whoever listens only for a while (an open screen). Unknown ones are ignored. */
	public void removeListener(Runnable listener) {
		listeners.remove(listener);
	}

	public int listenerCount() {
		return listeners.size();
	}

	/**
	 * Holds back change notifications (and so saves) until the matching {@link #endBatch()}: values still change
	 * instantly, only the listeners wait. Used while dragging a slider so the file is written once, on release.
	 * Batches nest.
	 */
	public void beginBatch() {
		batchDepth++;
	}

	/** Ends a batch; if anything changed inside it (and it was the outermost), the listeners fire once. */
	public void endBatch() {
		if (batchDepth == 0) return;
		if (--batchDepth > 0 || !batchDirty) return;
		batchDirty = false;
		changed();
	}

	public boolean inBatch() {
		return batchDepth > 0;
	}

	private void changed() {
		if (batchDepth > 0) {
			batchDirty = true;
			return;
		}
		for (Runnable r : List.copyOf(listeners)) r.run();
	}

	/** Replaces current values from a parsed file. Unknown keys are ignored; missing keys become defaults. */
	public void read(JsonObject root) {
		global.resetSilently();
		JsonElement g = root.get(KEY_GLOBAL);
		if (g != null && g.isJsonObject()) global.readSilently(g.getAsJsonObject());

		hud.readSilently(root.get(KEY_HUD));

		JsonElement shown = root.get(KEY_FIRST_LAUNCH_SHOWN);
		firstLaunchShown = shown != null && shown.isJsonPrimitive() && shown.getAsJsonPrimitive().isBoolean()
				&& shown.getAsBoolean();

		unclaimed.clear();
		for (FeatureSettings f : features.values()) f.resetSilently();
		JsonElement fs = root.get(KEY_FEATURES);
		if (fs != null && fs.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : fs.getAsJsonObject().entrySet()) {
				if (!e.getValue().isJsonObject()) continue;
				FeatureSettings f = features.get(e.getKey());
				if (f != null) {
					f.readSilently(e.getValue().getAsJsonObject());
				} else {
					unclaimed.put(e.getKey(), e.getValue().getAsJsonObject().deepCopy());
				}
			}
		}
	}

	public JsonObject toJson() {
		JsonObject root = new JsonObject();
		root.addProperty(KEY_VERSION, VERSION);
		root.add(KEY_GLOBAL, global.toJson());
		JsonObject fs = new JsonObject();
		for (FeatureSettings f : features.values()) fs.add(f.id(), f.toJson());
		for (Map.Entry<String, JsonObject> e : unclaimed.entrySet()) fs.add(e.getKey(), e.getValue().deepCopy());
		root.add(KEY_FEATURES, fs);
		root.add(KEY_HUD, hud.toJson());
		root.addProperty(KEY_FIRST_LAUNCH_SHOWN, firstLaunchShown);
		return root;
	}
}
