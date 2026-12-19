package dev.dungeonkit.feature.sections;

import dev.dungeonkit.core.boss.GoldorGates;
import dev.dungeonkit.core.boss.SectionTracker;
import dev.dungeonkit.core.boss.SectionTracker.Gate;
import dev.dungeonkit.core.boss.SectionTracker.Task;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatEvent.TaskKind;
import dev.dungeonkit.core.party.PartyRoster;
import dev.dungeonkit.core.sample.SampleRun;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.config.TextFit;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;

/**
 * "Terminal progress": a panel during Goldor's phase on floor 7 with the tasks of the current section ("3/7") as a number and
 * a bar, and the last ones with who did them. Once all are done it says whether the gate still stands. The logic is
 * {@link SectionTracker}.
 *
 * <p>The tracker is fed while the feature is off too, so switching it on mid-phase shows the right count.
 */
public final class TerminalProgressFeature implements HudElement {
	static final String NAMES_KEY = "names";
	static final String GATE_BLOCKS_KEY = "gate_blocks";
	static final String OUTLINE_KEY = "gate_outline";
	public static final FeatureSpec SPEC = FeatureSpec.of("terminal_progress", "Terminal progress",
			"Shows how many terminals, devices and levers of the section are done (F7 and M7).", Category.BOSS, true,
			OptionSpec.bool(NAMES_KEY, "Who did what", "Lists the last three tasks with the player who did them.", true),
			OptionSpec.bool(GATE_BLOCKS_KEY, "Gate from its blocks",
					"Looks at the gate itself, so it shows as gone even if no chat line says so.", true),
			OptionSpec.bool(OUTLINE_KEY, "Outline the gate",
					"Outlines the gate while it stands after the section's last task.", true));

	/** In the default top-left column ({@link HudStack}); hidden outside the phase, so it leaves no hole. */
	public static final HudPosition DEFAULT_POSITION = HudStack.COLUMN;
	private static final Set<HudScene> SCENES = Set.of(HudScene.BOSS);

	static final String TITLE = "Terminals";
	static final String GATE = "Gate";
	static final String CLOSED = "Closed";
	static final String OPENING = "Opening";
	/** Rows below the bar, with the gate's: few, because this can be the sixth panel at GUI scale 4. */
	static final int ROWS = 3;
	private static final String TERMINAL = "Terminal";
	/**
	 * Room for a name, in px: a longer one ends in "…". So the panel is as wide with any party, and at GUI scale 4 on 1080p it fits
	 * between Score and Splits instead of lying on the chat.
	 */
	static final int NAME_PX = 48;

	/** Sample for the HUD editor and config screen, oldest first, by the sample run's party (its longest name is cut too). */
	static final List<Task> PREVIEW = List.of(new Task("Steve", TaskKind.TERMINAL), new Task("jeb_", TaskKind.DEVICE),
			new Task("Dinnerbone", TaskKind.LEVER));
	private static final List<PartyMember> PREVIEW_PARTY = SampleRun.party(RunPhase.BOSS);

	private final FeatureSettings settings;
	private final LongSupplier now;
	private final ToIntFunction<String> textWidth;
	private final UiPrefs prefs;
	private final SectionTracker tracker = new SectionTracker();
	private final PartyRoster roster = new PartyRoster();
	private final Panel livePanel;
	private final Panel previewPanel;
	private DungeonState fed;
	private boolean shown;
	private int shownVersion;
	private List<PartyMember> shownParty;
	private boolean shownColourblind;
	private boolean shownNames;
	/** The gate's outline as last built, for {@link #outlined}; the same list until that changes. */
	private List<WorldHighlight> outline = List.of();
	private int outlined;
	/** Null until the preview is first filled: names are measured, and there is no font while mods start. */
	private Boolean previewNames;

	public TerminalProgressFeature(Config config, LongSupplier now, ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.now = now;
		this.textWidth = textWidth;
		this.prefs = prefs;
		this.livePanel = new Panel(textWidth).sigil(Sigil.TERMINAL).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.TERMINAL);
	}

	private boolean names() {
		return settings.options().bool(NAMES_KEY);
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

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		tracker.onState(s);
		if (s == null || !s.inDungeon()) {
			roster.reset();
			fed = null;
			return;
		}
		if (fed != null && RunBoundary.newRun(fed, s)) roster.reset();
		fed = s;
		roster.update(s.party());
	}

	/** Every parsed chat event. */
	public void onChat(ChatEvent event) {
		tracker.onChat(event, now.getAsLong());
	}

	/**
	 * Which section's gate block {@code mc.GateScanner} should look at ({@link dev.dungeonkit.core.boss.GoldorGates#spot}), or 0
	 * for none: only while the panel is on, "Gate from its blocks" or "Outline the gate" too, and the gate may still stand.
	 */
	public int gateToRead() {
		return enabled() && (gateBlocks() || settings.options().bool(OUTLINE_KEY)) ? tracker.gateToRead() : 0;
	}

	private boolean gateBlocks() {
		return settings.options().bool(GATE_BLOCKS_KEY);
	}

	/**
	 * What that block says. Without "Gate from its blocks" a fallen gate's block only takes the outline away; the chat line still
	 * ends the section.
	 */
	public void onGateBlock(int section, GoldorGates.Reading reading) {
		if (reading == GoldorGates.Reading.GONE && !gateBlocks()) reading = GoldorGates.Reading.UNKNOWN;
		tracker.onGateBlock(section, reading, now.getAsLong());
	}

	/**
	 * "Outline the gate": the box of the current section's gate in {@link Theme#WARNING}, outline only, while every task is done
	 * and its block says it stands; empty otherwise. The same list until that changes ({@code mc.WorldHighlightRenderer}).
	 */
	public List<WorldHighlight> highlights() {
		int gate = enabled() && settings.options().bool(OUTLINE_KEY) ? tracker.gateToOutline() : 0;
		if (gate != outlined) {
			outlined = gate;
			GoldorGates.Box b = GoldorGates.box(gate);
			outline = b == null ? List.of()
					: List.of(new WorldHighlight(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, Theme.WARNING, 0));
		}
		return outline;
	}

	/** Goldor's phase, after Maxor's. */
	@Override
	public Set<HudScene> scenes() {
		return SCENES;
	}

	@Override
	public String turn() {
		return BOSS_PHASE;
	}

	@Override
	public Panel preview() {
		if (previewNames == null || names() != previewNames) {
			previewNames = names();
			previewPanel.resetWidth();
			fillPreview();
		}
		return previewPanel.layout();
	}

	/** Under way, so nothing in it depends on the palette. */
	private void fillPreview() {
		fill(previewPanel, PREVIEW.size(), 7, Gate.NONE, PREVIEW, PREVIEW_PARTY, previewNames, false, textWidth);
	}

	@Override
	public Panel live() {
		if (!tracker.active()) {
			if (shown) {
				shown = false;
				livePanel.resetWidth();
			}
			return null;
		}
		livePanel.now(now.getAsLong());
		boolean cb = prefs.colourblind(), names = names();
		List<PartyMember> party = roster.party();
		if (!shown || tracker.version() != shownVersion || party != shownParty || cb != shownColourblind || names != shownNames) {
			if (shown && names != shownNames) livePanel.resetWidth();
			shown = true;
			shownVersion = tracker.version();
			shownParty = party;
			shownColourblind = cb;
			shownNames = names;
			fill(livePanel, tracker.done(), tracker.total(), tracker.gate(), tracker.tasks(), party, names, cb, textWidth);
		}
		return livePanel.layout();
	}

	/**
	 * Header "Terminals 3/7" (muted "—" while the count is unknown) over the bar, then at most {@link #ROWS} rows: the gate once
	 * the tasks are done, and the latest tasks, newest first. Names have {@link #NAME_PX} at most; as wide as the longest of the
	 * party needs from the start.
	 */
	private static void fill(Panel p, int done, int total, Gate gate, List<Task> tasks, List<PartyMember> party, boolean names,
			boolean colourblind, ToIntFunction<String> textWidth) {
		p.clearRows();
		boolean full = total > 0 && done == total;
		if (total == 0) p.header(TITLE, Theme.UNKNOWN, Theme.TEXT_MUTED);
		else p.headerCount(TITLE, done, "", "/" + total, full ? Theme.success(colourblind) : Theme.TEXT_PRIMARY);
		p.bar(total == 0 ? 0 : done / (double) total, full ? Theme.success(colourblind) : Theme.ACCENT);
		int room = ROWS;
		if (gate != Gate.NONE) {
			room--;
			if (gate == Gate.OPENING) p.row(GATE, OPENING);
			else p.row(GATE, CLOSED).valueColour(Theme.WARNING);
		}
		if (!names) return;
		for (PartyMember m : party) p.reserveDotted(shown(m.name(), textWidth), TERMINAL);
		for (int i = tasks.size() - 1; i >= 0 && room > 0; i--, room--) {
			Task t = tasks.get(i);
			p.row(shown(t.player(), textWidth), word(t.kind())).reserve(TERMINAL).dot(Theme.classColour(classOf(t.player(), party)));
		}
	}

	/** The name as the panel shows it. */
	static String shown(String name, ToIntFunction<String> textWidth) {
		return TextFit.ellipsize(name, NAME_PX, textWidth);
	}

	private static String word(TaskKind kind) {
		return switch (kind) {
			case TERMINAL -> TERMINAL;
			case DEVICE -> "Device";
			case LEVER -> "Lever";
		};
	}

	private static DungeonClass classOf(String player, List<PartyMember> party) {
		for (PartyMember m : party) if (m.name().equals(player)) return m.dungeonClass().orElse(null);
		return null;
	}
}
