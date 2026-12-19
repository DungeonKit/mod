package dev.dungeonkit.feature.starred;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.mobs.MobCounts;
import dev.dungeonkit.core.mobs.HighlightStyle;
import dev.dungeonkit.core.mobs.MobKind;
import dev.dungeonkit.core.mobs.StarredMob;
import dev.dungeonkit.ui.DotShape;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Starred mobs": outlines the starred mobs, Fels and minibosses the player can see while clearing, one colour per
 * kind, and counts them in a small "Mobs" panel (option "Mobs panel", off in Competitive's defaults). The {@code mc} layer pairs each name tag ({@code StarredName}) with the
 * mob under it and keeps only mobs in line of sight; the boxes are depth-tested, so nothing shows through walls.
 * The kinds also differ by shape, so none rests on colour alone: starred mobs outline only, Fels an outline with a band
 * round the middle, minibosses filled (the primary style).
 *
 * <p>The count is mobs <em>in sight</em>, not mobs left in the room: the room's total isn't known.
 * Display only. Hidden outside a dungeon, before the run starts and in the boss room.
 */
public final class StarredMobsFeature implements HudElement {
	static final String MINIBOSSES_KEY = "minibosses";
	static final String FELS_KEY = "fels";
	static final String PANEL_KEY = "panel";
	static final String STYLE_KEY = "highlight_style";
	public static final FeatureSpec SPEC = new FeatureSpec("starred_mobs", "Starred mobs",
			"Outlines the starred mobs you can see while clearing and counts them.", Category.RUN_INFO, true,
			List.of(OptionSpec.bool(MINIBOSSES_KEY, "Minibosses",
					"Marks minibosses too, filled so they stand out.", true),
					OptionSpec.bool(FELS_KEY, "Fels", "Marks Fels too, with a band around the middle.", true),
					OptionSpec.bool(PANEL_KEY, "Mobs panel", "Counts the marked mobs in sight in a small panel.", true),
					OptionSpec.choice(STYLE_KEY, "Highlight style",
							"Draws each marked mob as a box, a thin box with lock-on brackets, or a thin box only.",
							HighlightStyle.LOCK_ON)));

	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.CLEARING);

	/** How often the scanner re-reads name tags and line of sight (positions follow every tick). */
	public static final int RESCAN_TICKS = 10;
	/** Name tags further than this from the player are not read. */
	public static final double SEARCH_RADIUS = 24;

	static final String TITLE = "Mobs";
	static final String STARRED = "Starred";
	static final String FELS = "Fels";
	static final String MINIBOSSES = "Minibosses";
	static final String OFF = "Off";

	/** Preview: a room with four starred mobs, a Fel and a miniboss in sight. */
	static final MobCounts PREVIEW = new MobCounts(4, 1, 1);

	/** Colour per kind: tokens that are not success/danger, so they never read as right/wrong. */
	public static int colour(MobKind kind) {
		return switch (kind) {
			case STARRED -> Theme.INFO;
			case FEL -> Theme.CLASS_HEALER;
			case MINIBOSS -> Theme.WARNING;
		};
	}

	/** The dot of a kind's row takes the shape of its box: outline, outline with a band, filled. */
	static DotShape shape(MobKind kind) {
		return switch (kind) {
			case STARRED -> DotShape.RING;
			case FEL -> DotShape.BAND;
			case MINIBOSS -> DotShape.SOLID;
		};
	}

	private static Panel.Row kindRow(Panel p, String label, MobKind kind) {
		return p.row(label, null).dot(colour(kind)).dotShape(shape(kind));
	}

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final LongSupplier now;
	private final Panel livePanel;
	private final Panel previewPanel;

	private boolean clearing;
	private boolean scanned;
	private List<StarredMob> mobs = List.of();
	private MobCounts counts = MobCounts.NONE;
	private long lastScan = Long.MIN_VALUE;
	private int version;
	private int shownVersion = -1;
	private List<WorldHighlight> highlights = List.of();
	private List<WorldHighlight> bracketsFrom;
	private List<WorldHighlight> brackets = List.of();
	private List<StarredMob> highlighted = null;

	public StarredMobsFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs) {
		this(config, state, textWidth, prefs, null);
	}

	/** @param now frame clock in milliseconds: the header's count counts (docs/DESIGN.md "Motion"); null = jump */
	public StarredMobsFeature(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth,
			UiPrefs prefs, LongSupplier now) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.now = now;
		this.livePanel = new Panel(textWidth).sigil(Sigil.EYE);
		if (now != null) livePanel.motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.EYE);
		fill(previewPanel, true, PREVIEW, true, true);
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
		return DEFAULT_POSITION;
	}

	@Override
	public boolean enabled() {
		return settings.enabled() && settings.options().bool(PANEL_KEY);
	}

	/** Every state the tracker publishes: only clearing counts; leaving it forgets what was seen. */
	public void onState(DungeonState s) {
		boolean now = clearing(s);
		if (clearing && !now) forget();
		clearing = now;
	}

	private static boolean clearing(DungeonState s) {
		return s != null && s.inDungeon() && s.phase() == RunPhase.CLEARING;
	}

	private void forget() {
		mobs = List.of();
		counts = MobCounts.NONE;
		scanned = false;
		lastScan = Long.MIN_VALUE;
		version++;
	}

	/** Whether the scanner should look at all this tick (positions); see {@link #scanDue} for the full re-read. */
	public boolean active() {
		return settings.enabled() && clearing && clearing(state.get());
	}

	/** Whether to re-read name tags and line of sight now: active, at most every {@link #RESCAN_TICKS}. */
	public boolean scanDue(long tick) {
		return active() && (lastScan == Long.MIN_VALUE || tick - lastScan >= RESCAN_TICKS || tick < lastScan);
	}

	/** Which kinds the scanner should keep (the options). */
	public boolean wants(MobKind kind) {
		return switch (kind) {
			case STARRED -> true;
			case FEL -> settings.options().bool(FELS_KEY);
			case MINIBOSS -> settings.options().bool(MINIBOSSES_KEY);
		};
	}

	/** A full scan: every wanted mob in sight. */
	public void scan(long tick, Collection<StarredMob> seen) {
		lastScan = tick;
		scanned = true;
		move(seen);
	}

	/**
	 * The same mobs, moved (between scans, only on ticks where something changed); a mob that died or unloaded is
	 * gone from the list.
	 */
	public void move(Collection<StarredMob> seen) {
		if (!mobs.equals(seen)) {
			mobs = List.copyOf(seen);
			MobCounts c = MobCounts.of(mobs);
			if (!c.equals(counts)) {
				counts = c;
				version++;
			}
		}
	}

	MobCounts counts() {
		return counts;
	}

	private boolean showing() {
		return settings.enabled() && clearing && clearing(state.get());
	}

	/**
	 * One box per mob in sight, in its kind's colour; minibosses filled, Fels followed by their band. Rebuilt only when a mob moved; each box
	 * carries the mob's last-tick motion so the renderer glides it between ticks.
	 */
	public List<WorldHighlight> highlights() {
		if (!showing() || mobs.isEmpty()) {
			highlighted = null;
			if (!highlights.isEmpty()) highlights = List.of();
			return highlights;
		}
		if (mobs != highlighted) {
			highlighted = mobs;
			highlights = highlights(mobs);
		}
		return highlights;
	}

	/** How the marked mobs are drawn (the "Highlight style" option). */
	public HighlightStyle style() {
		return settings.options().choice(STYLE_KEY, HighlightStyle.class);
	}

	/** The boxes the lock-on brackets go round: the mob boxes of {@link #highlights()} (no bands), when the style has brackets. */
	public List<WorldHighlight> bracketed() {
		List<WorldHighlight> all = highlights();
		if (all.isEmpty() || !style().brackets()) return List.of();
		if (all != bracketsFrom) {
			bracketsFrom = all;
			List<WorldHighlight> out = new ArrayList<>(all.size());
			for (int i = 0; i < all.size(); i++) {
				// A band follows its Fel's box and is the same colour: skip it.
				if (i > 0 && isBandOf(all.get(i), all.get(i - 1))) continue;
				out.add(all.get(i));
			}
			brackets = List.copyOf(out);
		}
		return brackets;
	}

	private static boolean isBandOf(WorldHighlight band, WorldHighlight box) {
		return band.minX() == box.minX() && band.maxX() == box.maxX() && band.minY() > box.minY() && band.maxY() < box.maxY();
	}

	static List<WorldHighlight> highlights(List<StarredMob> mobs) {
		List<WorldHighlight> out = new ArrayList<>(mobs.size());
		for (StarredMob m : mobs) {
			WorldHighlight box = WorldHighlight.mob(m.x(), m.y(), m.z(), m.prevX(), m.prevY(), m.prevZ(), m.width(), m.height(),
					colour(m.kind()), m.kind() == MobKind.MINIBOSS);
			out.add(box);
			if (m.kind() == MobKind.FEL) out.add(box.band());
		}
		return List.copyOf(out);
	}

	/** Starred mobs are only marked while clearing. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public Panel preview() {
		return previewPanel.layout();
	}

	@Override
	public Panel live() {
		if (!showing() || !settings.options().bool(PANEL_KEY)) {
			if (shownVersion != -1) {
				shownVersion = -1;
				livePanel.resetWidth();
			}
			return null;
		}
		if (now != null) livePanel.now(now.getAsLong());
		boolean fels = wants(MobKind.FEL), minis = wants(MobKind.MINIBOSS);
		int v = version * 8 + (scanned ? 0 : 4) + (fels ? 0 : 2) + (minis ? 0 : 1);
		if (v != shownVersion) {
			shownVersion = v;
			fill(livePanel, scanned, counts, fels, minis);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Mobs" + every marked mob in sight (the headline number, counting; muted "—" before the first scan);
	 * one row per kind with its colour and its box's shape as the dot. A kind switched off in the options reads "Off" (muted) instead of a
	 * misleading 0, and keeps its row, so the panel never jumps.
	 */
	static void fill(Panel p, boolean known, MobCounts c, boolean fels, boolean minibosses) {
		p.clearRows();
		if (!known) {
			p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
			kindRow(p, STARRED, MobKind.STARRED);
			kindRow(p, FELS, MobKind.FEL);
			kindRow(p, MINIBOSSES, MobKind.MINIBOSS);
			return;
		}
		p.headerCount(TITLE, c.total(), "", "", Theme.TEXT_PRIMARY);
		kindRow(p, STARRED, MobKind.STARRED).count(c.starred(), "", "");
		Panel.Row f = kindRow(p, FELS, MobKind.FEL);
		if (fels) f.count(c.fels(), "", "");
		else f.value(OFF).valueColour(Theme.TEXT_MUTED);
		Panel.Row m = kindRow(p, MINIBOSSES, MobKind.MINIBOSS);
		if (minibosses) m.count(c.minibosses(), "", "");
		else m.value(OFF).valueColour(Theme.TEXT_MUTED);
	}
}
