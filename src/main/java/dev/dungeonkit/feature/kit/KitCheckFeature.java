package dev.dungeonkit.feature.kit;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.kit.Kit;
import dev.dungeonkit.core.kit.KitItem;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.ToastSample;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;

/**
 * "Pre-run kit check": in the dungeon's lobby, a panel with how many Spirit Leaps and how much Superboom TNT the player
 * carries, as long as there is too little of one; a toast if that is still so when Mort starts the run. Nothing is short: nothing shows.
 * The counting is {@link Kit}; the inventory is only read, by {@code mc.KitScanner}.
 */
public final class KitCheckFeature implements HudElement {
	static final String LEAPS_KEY = "min_leaps", SUPERBOOM_KEY = "min_superboom", MESSAGE_KEY = "start_message";
	static final int DEFAULT_LEAPS = 4, DEFAULT_SUPERBOOM = 8;
	public static final FeatureSpec SPEC = FeatureSpec.of("kit_check", "Pre-run kit check",
			"Shows in the lobby when you have too few Spirit Leaps or too little Superboom TNT.", Category.RUN_INFO, true,
			OptionSpec.range(LEAPS_KEY, "Spirit Leaps", "Sets how many are enough, with 0 for no check.", DEFAULT_LEAPS, 0, 16),
			OptionSpec.range(SUPERBOOM_KEY, "Superboom TNT", "Sets how many are enough, with 0 for no check.", DEFAULT_SUPERBOOM, 0, 64),
			OptionSpec.bool(MESSAGE_KEY, "Start message", "Shows a small message if you are still short when the run starts.", true));

	static final String TITLE = "Kit";
	private static final String TOAST_TITLE = "Kit is short";
	/** The puzzle rows' symbol for done: there is nothing to count. */
	private static final String ENDLESS = "✔";
	private static final int SCAN_TICKS = 10;
	private static final KitItem[] ITEMS = KitItem.values();

	private static final Kit SAMPLE = new Kit(2, 16);
	private static final int[] SAMPLE_MINS = {DEFAULT_LEAPS, DEFAULT_SUPERBOOM};

	private final FeatureSettings settings;
	private final Toasts toasts;
	private final LongSupplier now;
	private final Panel livePanel;
	private final Panel previewPanel;
	private RunPhase phase = RunPhase.NONE;
	/** {@code null} until the lobby's inventory was read. */
	private Kit kit;
	private final int[] mins = new int[ITEMS.length];
	/** What the live panel says. */
	private Kit shownKit;
	private final int[] shownMins = new int[ITEMS.length];

	public KitCheckFeature(Config config, Toasts toasts, LongSupplier now, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.toasts = toasts;
		this.now = now;
		this.livePanel = new Panel(textWidth).sigil(Sigil.KIT).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.KIT);
		fill(previewPanel, SAMPLE, SAMPLE_MINS);
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		phase = s.phase();
		// Mort's line changes the phase first and is heard after that, so the count outlives the lobby by one phase.
		if (phase != RunPhase.LOBBY && phase != RunPhase.CLEARING) kit = null;
	}

	/** Every parsed chat event. */
	public void onChat(ChatEvent event) {
		if (!(event instanceof ChatEvent.RunStarted)) return;
		Kit last = kit;
		kit = null;
		if (last == null || !settings.enabled() || !settings.options().bool(MESSAGE_KEY)) return;
		readMins();
		if (shortItems(last, mins) > 0) {
			toasts.push(Sigil.KIT, TOAST_TITLE, shortText(last, mins), Theme.WARNING, now.getAsLong());
		}
	}

	/** Whether the inventory is wanted on this client tick. */
	public boolean scanDue(long tick) {
		return tick % SCAN_TICKS == 0 && phase == RunPhase.LOBBY && settings.enabled();
	}

	/** What the player carries; empty while that isn't known. */
	public void onKit(Optional<Kit> carried) {
		kit = carried.orElse(null);
	}

	@Override
	public String id() {
		return SPEC.id();
	}

	@Override
	public String name() {
		return SPEC.name();
	}

	@Override
	public HudPosition defaultPosition() {
		return HudStack.COLUMN;
	}

	@Override
	public boolean enabled() {
		return settings.enabled();
	}

	/** None: it goes when the run starts. */
	@Override
	public Set<HudScene> scenes() {
		return Set.of();
	}

	@Override
	public Panel preview() {
		return previewPanel.layout();
	}

	/** Preview for the config screen; {@code null} while the message is turned off. */
	public ToastSample toastSample() {
		if (!settings.options().bool(MESSAGE_KEY)) return null;
		return new ToastSample(Sigil.KIT, TOAST_TITLE, shortText(SAMPLE, SAMPLE_MINS), Theme.WARNING);
	}

	@Override
	public Panel live() {
		if (phase != RunPhase.LOBBY || kit == null) return null;
		readMins();
		if (shortItems(kit, mins) == 0) return null;
		livePanel.now(now.getAsLong());
		if (!kit.equals(shownKit) || !Arrays.equals(mins, shownMins)) {
			shownKit = kit;
			System.arraycopy(mins, 0, shownMins, 0, mins.length);
			fill(livePanel, kit, mins);
		}
		return livePanel.layout();
	}

	private void readMins() {
		mins[KitItem.LEAPS.ordinal()] = settings.options().integer(LEAPS_KEY);
		mins[KitItem.SUPERBOOM.ordinal()] = settings.options().integer(SUPERBOOM_KEY);
	}

	private static int shortItems(Kit kit, int[] mins) {
		int n = 0;
		for (KitItem item : ITEMS) if (kit.isShort(item, mins[item.ordinal()])) n++;
		return n;
	}

	/** A row per item that is asked for: "2/4" in warning while short, then the plain count. "1 short" says it without the colour. */
	private static void fill(Panel p, Kit kit, int[] mins) {
		p.clearRows();
		p.header(TITLE, shortItems(kit, mins) + " short", Theme.WARNING);
		for (KitItem item : ITEMS) {
			int min = mins[item.ordinal()];
			if (min == 0) continue;
			if (kit.isShort(item, min)) p.row(label(item), kit.count(item) + "/" + min).valueColour(Theme.WARNING);
			else p.row(label(item), kit.endless(item) ? ENDLESS : Integer.toString(kit.count(item)));
		}
	}

	/** "2/4 leaps, 3/8 TNT": only what is short. */
	private static String shortText(Kit kit, int[] mins) {
		StringBuilder out = new StringBuilder();
		for (KitItem item : ITEMS) {
			int min = mins[item.ordinal()];
			if (!kit.isShort(item, min)) continue;
			if (!out.isEmpty()) out.append(", ");
			out.append(kit.count(item)).append('/').append(min).append(item == KitItem.LEAPS ? " leaps" : " TNT");
		}
		return out.toString();
	}

	private static String label(KitItem item) {
		return switch (item) {
			case LEAPS -> "Leaps";
			case SUPERBOOM -> "TNT";
		};
	}
}
