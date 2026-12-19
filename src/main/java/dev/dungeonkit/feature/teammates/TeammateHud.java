package dev.dungeonkit.feature.teammates;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.deaths.Revives;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.party.PartyRoster;
import dev.dungeonkit.core.sample.SampleRun;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import dev.dungeonkit.ui.hud.PreviewPanels;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Teammates": one row per party member from the dungeon tab list, with a class-colour dot, the name, and the class and
 * level ("Mage 42"). A dead member's row says "Dead" in {@code danger} (▼ in colourblind mode) and their name dims to
 * {@code text.muted}; their dot keeps the class colour they had alive ({@link PartyRoster}). The header says how many
 * are alive ("4/5 alive"). Who has died this run has a count left of the class ("☠ 2", {@link DeathLog}), and a toast
 * says when a dead teammate is back ({@link Revives}).
 *
 * <p>Fed every published state through {@link #onState}, so a class seen before a death is remembered even while the
 * HUD is hidden. Rows are rebuilt only when the party, a death count, the option for it or the colourblind pref changes.
 */
public final class TeammateHud implements HudElement {
	static final String DEATHS_KEY = "death_count";
	static final String BACK_KEY = "back_toast";
	public static final FeatureSpec SPEC = FeatureSpec.of("teammates", "Teammates",
			"Shows your party's names, classes and levels, and who is dead, while in a dungeon.", Category.RUN_INFO, true,
			OptionSpec.bool(DEATHS_KEY, "Death count", "Shows how often each player has died this run, beside their class.",
					true),
			OptionSpec.bool(BACK_KEY, "Back alive toast", "Shows a small message when a dead teammate is back.", true));

	/** In the default top-left column ({@link HudStack}), after Score estimate. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;

	static final String TITLE = "Party";
	static final String DEAD = "Dead";
	private static final String SKULL = "☠ ";
	/** Room every row keeps for a count, so the first death moves nothing. */
	private static final String WIDEST_COUNT = SKULL + 9;
	private static final String DEAD_CB = Theme.verdictPrefix(false, true) + DEAD;

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final UiPrefs prefs;
	private final LongSupplier now;
	private final DeathLog deaths;
	private final Revives revives;
	private final Toasts toasts;
	private final PartyRoster roster = new PartyRoster();
	private final Panel livePanel;
	private final PreviewPanels previews;
	private DungeonState fed;
	/** Set when the roster resets, so the live panel shrinks to the next run's party. */
	private boolean rosterReset;
	private List<PartyMember> shown;
	private boolean shownColourblind;
	private int shownDeaths;
	private boolean shownCounts;

	/** Display preferences read live from {@code config}'s globals. */
	public TeammateHud(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth) {
		this(config, state, textWidth, UiPrefs.of(config));
	}

	public TeammateHud(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this(config, state, textWidth, prefs, null, new DeathLog(() -> null), () -> null, null);
	}

	/**
	 * @param now         frame clock in milliseconds: the header's alive count counts (docs/DESIGN.md "Motion"); {@code null} = jump
	 * @param deaths      fed by the caller, before this element sees the same state or chat line
	 * @param localPlayer the player's own username
	 * @param toasts      where "jeb_ is back" goes; {@code null} for none
	 */
	public TeammateHud(Config config, Supplier<DungeonState> state, ToIntFunction<String> textWidth, UiPrefs prefs,
			LongSupplier now, DeathLog deaths, Supplier<String> localPlayer, Toasts toasts) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.prefs = prefs;
		this.now = now;
		this.deaths = deaths;
		this.revives = new Revives(localPlayer);
		this.toasts = toasts;
		this.livePanel = new Panel(textWidth).sigil(Sigil.PARTY);
		if (now != null) livePanel.motion(prefs);
		this.previews = new PreviewPanels(() -> new Panel(textWidth).sigil(Sigil.PARTY),
				() -> (prefs.colourblind() ? 1 : 0) | (counts() ? 2 : 0),
				(p, at) -> fill(p, SampleRun.party(at), counts() ? name -> SampleRun.deaths(at, name) : null, prefs.colourblind()));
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
		return settings.enabled();
	}

	/** Every state the tracker publishes; keeps the roster (classes of dead members) for the current run. */
	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon() || !settings.enabled()) {
			if (fed != null) rosterReset = true;
			roster.reset();
			revives.reset();
			fed = null;
			return;
		}
		if (fed != null && RunBoundary.newRun(fed, s)) {
			roster.reset();
			revives.reset();
			rosterReset = true;
		}
		fed = s;
		roster.update(s.party());
		List<String> back = revives.update(s);
		if (!back.isEmpty() && toasts != null && now != null && settings.options().bool(BACK_KEY)) {
			toasts.push(Sigil.PARTY, backText(back), null, Theme.ACCENT, now.getAsLong());
		}
	}

	/** One toast for everyone who came back together: "jeb_ is back", "Alex and jeb_ are back", "3 teammates are back". */
	private static String backText(List<String> back) {
		return switch (back.size()) {
			case 1 -> back.get(0) + " is back";
			case 2 -> back.get(0) + " and " + back.get(1) + " are back";
			default -> back.size() + " teammates are back";
		};
	}

	private boolean counts() {
		return settings.options().bool(DEATHS_KEY);
	}

	@Override
	public Panel preview() {
		return previews.at(RunPhase.BOSS);
	}

	@Override
	public Panel preview(HudScene scene) {
		return previews.at(scene.moment());
	}

	@Override
	public Panel live() {
		DungeonState s = state.get();
		if (s == null || !s.inDungeon()) {
			if (shown != null) {
				shown = null;
				livePanel.resetWidth(); // next run starts narrow again
			}
			return null;
		}
		if (now != null) livePanel.now(now.getAsLong());
		List<PartyMember> party = roster.party();
		boolean cb = prefs.colourblind();
		boolean counts = counts();
		if (party != shown || deaths.version() != shownDeaths || counts != shownCounts || cb != shownColourblind) {
			if (rosterReset || counts != shownCounts) livePanel.resetWidth(); // new run or requeue: fit the new party
			rosterReset = false;
			shown = party;
			shownDeaths = deaths.version();
			shownCounts = counts;
			shownColourblind = cb;
			fill(livePanel, party, counts ? deaths::count : null, cb);
		}
		return livePanel.layout();
	}

	/**
	 * Header and one row per member. An empty party shows the header with a muted "—" and no rows.
	 *
	 * @param deaths how often a player died; {@code null} for no counts and no room for them
	 */
	private static void fill(Panel p, List<PartyMember> party, ToIntFunction<String> deaths, boolean colourblind) {
		p.clearRows();
		if (party.isEmpty()) {
			p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
			return;
		}
		int alive = PartyRoster.alive(party);
		int status = alive < party.size() ? Theme.verdict(false, colourblind) : Theme.TEXT_SECONDARY;
		p.headerCount(TITLE, alive, "", "/" + party.size() + " alive", status);
		for (PartyMember m : party) {
			Panel.Row row = p.row(m.name(), classText(m));
			row.dot(Theme.classColour(m.dungeonClass().orElse(null)));
			if (m.dead()) {
				row.value(colourblind ? DEAD_CB : DEAD).valueColour(Theme.verdict(false, colourblind))
						.labelColour(Theme.TEXT_MUTED);
			}
			if (deaths == null) continue;
			p.reserveDotted(m.name(), WIDEST_COUNT, row.shownValue());
			int died = deaths.applyAsInt(m.name());
			if (died > 0) row.note(SKULL + died, Theme.verdict(false, colourblind));
		}
	}

	/** "Mage 42", "Mage" without a level, {@code null} (muted "—") when the class is unknown. */
	static String classText(PartyMember m) {
		if (m.dungeonClass().isEmpty()) return null;
		String cls = m.dungeonClass().get().displayName();
		return m.classLevel().isPresent() ? cls + " " + m.classLevel().getAsInt() : cls;
	}
}
