package dev.dungeonkit.feature.lineup;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.party.PartyChat;
import dev.dungeonkit.core.party.PartyLine;
import dev.dungeonkit.core.party.PartyLineup;
import dev.dungeonkit.core.party.PartyLineup.Member;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudScene;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * "Party lineup": who is in the party and as which class, while it forms outside a dungeon. A class played twice is in
 * {@code warning} with a "2x"; once five classes are known, the last row names what is missing. In a dungeon, from the
 * lobby on, Teammates takes over: the two never show together.
 *
 * <p>It comes up when somebody joins or leaves and goes when the run has started. After the run it stays away until
 * the party changes again, and at the latest {@link #SHOW_MS} after the last change it goes by itself: a "left" line that
 * was missed must not leave it on the screen for good.
 */
public final class PartyLineupFeature implements HudElement {
	public static final FeatureSpec SPEC = FeatureSpec.of("party_lineup", "Party lineup",
			"Shows who joined your party and as which class, until the run starts.", Category.RUN_INFO, true);

	static final String TITLE = "Lineup";
	static final String OFFLINE = "Offline";
	static final String MISSING = "Missing";
	/** How long it stays without anybody joining or leaving. */
	static final long SHOW_MS = 10 * 60_000;

	static final List<Member> PREVIEW = List.of(
			member("Steve", DungeonClass.MAGE, 42), member("Alex", DungeonClass.HEALER, 38),
			member("Notch", DungeonClass.BERSERK, 45), member("jeb_", DungeonClass.MAGE, 40),
			member("Dinnerbone", DungeonClass.TANK, 36));

	private final FeatureSettings settings;
	private final Supplier<DungeonState> state;
	private final LongSupplier now;
	private final PartyLineup lineup;
	private final Panel livePanel;
	private final Panel previewPanel;
	/** Somebody came or went since the last run began, and when; leaving the dungeon counts too, if that was during the run. */
	private boolean changed;
	private long changedAt;
	private boolean inDungeon;
	private boolean running;
	/** {@link PartyLineup#version} on the panel, -1 for none yet. */
	private int shownVersion = -1;
	private int knownClasses;
	private boolean shown;

	/**
	 * @param localPlayer the player's own username
	 * @param now         frame clock in milliseconds
	 */
	public PartyLineupFeature(Config config, Supplier<DungeonState> state, Supplier<String> localPlayer, LongSupplier now,
			ToIntFunction<String> textWidth, UiPrefs prefs) {
		this.settings = config.register(SPEC);
		this.state = state;
		this.now = now;
		this.lineup = new PartyLineup(localPlayer);
		this.livePanel = new Panel(textWidth).sigil(Sigil.LINEUP).motion(prefs);
		this.previewPanel = new Panel(textWidth).sigil(Sigil.LINEUP);
		fill(previewPanel, PREVIEW);
	}

	/** Every chat message, wherever the player is: the party outlives a change of server. Also while the feature is off. */
	public void onChatLine(String plain) {
		for (PartyLine line : PartyChat.parse(plain)) {
			if (!lineup.onLine(line)) continue;
			changed = true;
			changedAt = now.getAsLong();
		}
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		boolean runs = s.inDungeon() && s.phase() != RunPhase.LOBBY && s.phase() != RunPhase.NONE;
		if (s.inDungeon() && !inDungeon) lineup.dungeonEntered();
		if (runs && !running) changed = false;
		if (runs) lineup.seenInRun(s.party());
		if (inDungeon && !s.inDungeon()) changedAt = now.getAsLong();
		running = runs;
		inDungeon = s.inDungeon();
	}

	@Override
	public String id() {
		return SPEC.id();
	}

	@Override
	public String name() {
		return SPEC.name();
	}

	/** Outside a dungeon no other panel is up, so this is the top-left corner. */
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

	@Override
	public Panel live() {
		DungeonState s = state.get();
		long t = now.getAsLong();
		if (!changed || s == null || s.inDungeon() || !s.inSkyblock() || t - changedAt >= SHOW_MS) return hide();
		livePanel.now(t);
		if (lineup.version() != shownVersion) {
			shownVersion = lineup.version();
			List<Member> members = lineup.members();
			knownClasses = PartyLineup.known(members);
			fill(livePanel, members);
		}
		if (knownClasses == 0) return hide(); // a party for something else, as far as we know
		shown = true;
		return livePanel.layout();
	}

	private Panel hide() {
		if (shown) {
			livePanel.resetWidth(); // the next party starts narrow again
			shownVersion = -1;
		}
		shown = false;
		return null;
	}

	private static void fill(Panel p, List<Member> members) {
		p.clearRows();
		p.headerCount(TITLE, PartyLineup.known(members), "", " known", Theme.TEXT_SECONDARY);
		for (Member m : members) {
			DungeonClass cls = m.dungeonClass().orElse(null);
			Panel.Row row = p.row(m.name(), classText(m)).dot(Theme.classColour(cls));
			int same = cls == null ? 0 : PartyLineup.playing(members, cls);
			if (!m.online()) {
				row.value(OFFLINE).valueColour(Theme.TEXT_MUTED).labelColour(Theme.TEXT_MUTED);
			} else if (same > 1) {
				row.valueColour(Theme.WARNING).note(same + "x", Theme.WARNING);
			}
		}
		List<DungeonClass> missing = PartyLineup.missing(members);
		if (!missing.isEmpty()) p.row(MISSING, missingText(missing)).valueColour(Theme.WARNING);
	}

	/** "Mage 42"; {@code null} (muted "—") when the class is unknown. */
	private static String classText(Member m) {
		if (m.dungeonClass().isEmpty()) return null;
		String cls = m.dungeonClass().get().displayName();
		return m.level().isPresent() ? cls + " " + m.level().getAsInt() : cls;
	}

	/** Up to two names, then only how many: the rows above say the rest. */
	private static String missingText(List<DungeonClass> missing) {
		return switch (missing.size()) {
			case 1 -> missing.get(0).displayName();
			case 2 -> missing.get(0).displayName() + ", " + missing.get(1).displayName();
			default -> missing.size() + " classes";
		};
	}

	private static Member member(String name, DungeonClass cls, int level) {
		return new Member(name, Optional.of(cls), OptionalInt.of(level), true);
	}
}
