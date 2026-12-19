package dev.dungeonkit.feature.lineup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.event.WorldChangeEvent;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.SidebarSize;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Wired to the real tracker as in {@code DungeonKit}, so that what the hub's sidebar does is tested too. */
class PartyLineupFeatureTest {
	private static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";

	private long clock = 1_000;
	private boolean colourblind;
	private final AtomicInteger measures = new AtomicInteger();
	private final EventBus bus = new EventBus((e, ex) -> {
		throw new AssertionError(ex);
	});
	private final TrackerBinding tracker = new TrackerBinding(new DungeonTracker(), bus);
	private final UiPrefs prefs = new UiPrefs() {
		@Override
		public boolean reduceMotion() {
			return true;
		}

		@Override
		public boolean colourblind() {
			return colourblind;
		}
	};
	private final Config config = new Config();
	private final PartyLineupFeature lineup = new PartyLineupFeature(config, tracker::state, () -> "Me", () -> clock, s -> {
		measures.incrementAndGet();
		return HudEditorTest.vanillaWidth(s);
	}, prefs);
	private final TeammateHud teammates = new TeammateHud(config, tracker::state, HudEditorTest::vanillaWidth, prefs);

	PartyLineupFeatureTest() {
		bus.subscribe(DungeonStateChanged.class, e -> {
			lineup.onState(e.current());
			teammates.onState(e.current());
		});
		bus.subscribe(ChatLineEvent.class, e -> lineup.onChatLine(e.plain()));
		hub();
	}

	private void sidebar(String sample) {
		List<String> lines = Samples.lines(sample);
		List<String> body = lines.subList(1, lines.size());
		bus.post(new ScoreboardEvent(lines.getFirst(), body, ScoreboardParser.parse(lines.getFirst(), body)));
	}

	private void hub() {
		bus.post(WorldChangeEvent.INSTANCE);
		sidebar("scoreboard_hub.txt");
	}

	private void lobby() {
		bus.post(WorldChangeEvent.INSTANCE);
		sidebar("scoreboard_m3_lobby.txt");
	}

	private void say(String line) {
		bus.post(ChatLineEvent.of(line));
	}

	private void joins(String name, String cls, int level) {
		say("Party Finder > " + name + " joined the dungeon group! (" + cls + " Level " + level + ")");
	}

	private void fullParty() {
		joins("Me", "Mage", 42);
		joins("Alex", "Healer", 38);
		joins("Notch", "Berserk", 45);
		joins("jeb_", "Mage", 40);
		joins("Dinnerbone", "Tank", 36);
	}

	@Test
	void listsWhoJoinsWithClassAndLevel() {
		assertNull(lineup.live(), "nobody yet");
		joins("Alex", "Healer", 38);
		say("Notch joined the party.");
		Panel p = lineup.live();
		assertEquals("Lineup", p.title());
		assertEquals("1 known", p.status());
		assertEquals(2, p.rowCount());
		assertEquals("Alex", p.rowAt(0).label());
		assertEquals("Healer 38", p.rowAt(0).shownValue());
		assertEquals(Theme.CLASS_HEALER, p.rowAt(0).dot());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(0).shownColour());
		assertNull(p.rowAt(0).note());
		assertEquals(Theme.UNKNOWN, p.rowAt(1).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(1).shownColour());
	}

	/** Not by colour alone, in either palette; two unknown ones are no pair. */
	@Test
	void aClassPlayedTwiceSaysSo() {
		joins("Alex", "Mage", 38);
		joins("Notch", "Mage", 45);
		joins("jeb_", "Tank", 30);
		say("Grumm joined the party.");
		say("Dinnerbone joined the party.");
		Panel p = lineup.live();
		for (int i = 0; i < 2; i++) {
			assertEquals("2x", p.rowAt(i).note());
			assertEquals(Theme.WARNING, p.rowAt(i).noteColour());
			assertEquals(Theme.WARNING, p.rowAt(i).shownColour());
		}
		for (int i = 2; i < 5; i++) assertNull(p.rowAt(i).note());
		assertEquals(5, p.rowCount(), "nothing is called missing while somebody is unknown");
	}

	@Test
	void fiveKnownClassesShowWhatIsMissing() {
		fullParty();
		Panel p = lineup.live();
		assertEquals("5 known", p.status());
		assertEquals(6, p.rowCount());
		assertEquals("Missing", p.rowAt(5).label());
		assertEquals("Archer", p.rowAt(5).shownValue());
		assertEquals(0, p.rowAt(5).dot());
		say("jeb_ has left the party.");
		assertEquals(4, lineup.live().rowCount());
		joins("Grumm", "Archer", 30);
		assertEquals(5, lineup.live().rowCount(), "every class is there");
	}

	@Test
	void manyMissingClassesAreCounted() {
		for (String n : List.of("Me", "a", "b", "c", "d")) joins(n, n.equals("d") ? "Tank" : "Mage", 30);
		assertEquals("3 classes", lineup.live().rowAt(5).shownValue());
		say("c has left the party.");
		joins("c", "Healer", 30);
		assertEquals("Berserk, Archer", lineup.live().rowAt(5).shownValue());
		assertEquals("3x", lineup.live().rowAt(0).note());
	}

	@Test
	void somebodyOfflineIsDimmed() {
		joins("Alex", "Healer", 38);
		say("Alex has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
		Panel.Row r = lineup.live().rowAt(0);
		assertEquals("Offline", r.shownValue());
		assertEquals(Theme.TEXT_MUTED, r.shownColour());
		assertEquals(Theme.TEXT_MUTED, r.labelColour());
		assertEquals(Theme.CLASS_HEALER, r.dot());
		say("Alex has rejoined.");
		assertEquals("Healer 38", lineup.live().rowAt(0).shownValue());
	}

	@Test
	void aPartyForSomethingElseShowsNothing() {
		say("Party Finder > Alex joined the group! (Combat Level 50)");
		say("Notch joined the party.");
		assertNull(lineup.live());
		int measured = measures.get();
		lineup.live();
		assertEquals(measured, measures.get());
	}

	@Test
	void aChangeOfServerKeepsTheParty() {
		joins("Alex", "Healer", 38);
		bus.post(WorldChangeEvent.INSTANCE);
		assertNull(lineup.live(), "not in SkyBlock while the sidebar is missing");
		joins("Notch", "Mage", 45); // said on the way
		hub();
		assertEquals(2, lineup.live().rowCount());
	}

	@Test
	void disbandedIsGoneAtOnce() {
		fullParty();
		assertNotNull(lineup.live());
		say("The party was disbanded because all invites expired and the party was empty.");
		assertNull(lineup.live());
	}

	/** From the lobby on the tab list knows everybody, and Teammates shows it. */
	@Test
	void neverUpTogetherWithTeammates() {
		fullParty();
		List<Runnable> evening = List.of(() -> { }, this::lobby, () -> say(MORT), () -> joins("Grumm", "Archer", 3), this::hub);
		List<Boolean> up = new ArrayList<>();
		for (Runnable r : evening) {
			r.run();
			boolean here = lineup.live() != null;
			assertFalse(here && teammates.live() != null);
			up.add(here);
		}
		assertEquals(List.of(true, false, false, false, true), up);
	}

	@Test
	void afterTheRunItStaysAwayUntilThePartyChanges() {
		joins("Alex", "Healer", 38);
		lobby();
		say(MORT);
		List<String> tab = List.of("[312] Me ♲ (Mage XLII)", "[280] Alex (Healer 38)", "[150] Notch (Tank 30)");
		bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
		hub();
		assertNull(lineup.live());
		say("Notch has left the party.");
		Panel p = lineup.live();
		assertEquals("2 known", p.status());
		assertEquals("Me", p.rowAt(1).label(), "known from the run");
	}

	@Test
	void aLobbyLeftBeforeTheRunChangesNothing() {
		joins("Alex", "Healer", 38);
		lobby();
		hub();
		assertNotNull(lineup.live());
	}

	/** A "left" line the mod didn't understand must not leave the panel up all evening. */
	@Test
	void itGoesByItselfWhenNothingHappens() {
		joins("Alex", "Healer", 38);
		clock += PartyLineupFeature.SHOW_MS - 1;
		assertNotNull(lineup.live());
		clock++;
		assertNull(lineup.live());
		joins("Notch", "Mage", 45);
		assertEquals(2, lineup.live().rowCount(), "back with the next one");
	}

	@Test
	void whoLeavesDuringALongRunIsStillNewsAfterIt() {
		fullParty();
		lobby();
		say(MORT);
		say("Alex has left the party.");
		say("The BLOOD DOOR has been opened!"); // the run goes on, with another state
		clock += PartyLineupFeature.SHOW_MS;
		hub();
		assertEquals("4 known", lineup.live().status());
	}

	/** The line that they came back was missed; the next run's tab list names them. */
	@Test
	void whoLeftDuringOneRunMayBeInTheNext() {
		joins("Alex", "Healer", 38);
		joins("Notch", "Tank", 30);
		lobby();
		say(MORT);
		say("Alex has left the party.");
		hub();
		lobby();
		say(MORT);
		List<String> tab = List.of("[280] Alex (Healer 38)", "[150] Notch (Tank 30)");
		bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
		hub();
		joins("jeb_", "Mage", 40);
		assertEquals("3 known", lineup.live().status());
	}

	@Test
	void theNextPartyStartsNarrow() {
		joins("SixteenLettersXX", "Berserk", 50);
		int wide = lineup.live().width();
		say("You left the party.");
		assertNull(lineup.live());
		joins("Al", "Tank", 5);
		assertTrue(lineup.live().width() < wide);
	}

	@Test
	void anUnchangedFrameMeasuresNothing() {
		fullParty();
		lineup.live();
		int measured = measures.get();
		for (int i = 0; i < 50; i++) lineup.live();
		assertEquals(measured, measures.get());
	}

	@Test
	void thePreviewShowsAPairAndWhatIsMissing() {
		Panel p = lineup.preview();
		assertEquals("2x", p.rowAt(0).note());
		assertEquals("Archer", p.rowAt(5).shownValue());
	}

	/** GUI scale 2 to 4: the widest lineup in its usual place, against the chat, the hub's sidebar and the game. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void atItsDefaultSpotItCoversNeitherTheSidebarNorTheChat(Look look) {
		Look.use(look);
		joins("Me", "Berserk", 50);
		for (String n : List.of("a", "b", "c")) joins(n + "WWWWWWWWWWWWWWW", "Berserk", 50);
		joins("dWWWWWWWWWWWWWWW", "Tank", 50);
		List<String> hub = Samples.lines("scoreboard_hub.txt");
		int widest = hub.stream().mapToInt(HudEditorTest::vanillaWidth).max().orElseThrow() + hub.getFirst().length();
		for (boolean cb : new boolean[] {false, true}) {
			colourblind = cb;
			for (int[] s : new int[][] {{960, 540}, {640, 360}, {480, 270}}) {
				HudLayout layout = new HudLayout();
				layout.update(List.of(lineup, teammates), new HudPositions(() -> { }), 1f, s[0], s[1]);
				assertEquals(1, layout.count());
				Rect r = new Rect(layout.x(0), layout.y(0), layout.panel(0).width(), layout.panel(0).height());
				String what = r + " on " + s[0];
				assertEquals(4, r.x(), what);
				assertTrue(r.bottom() <= s[1] - HudStack.CHAT_RESERVE, "chat: " + what);
				assertFalse(r.overlaps(new SidebarSize(widest, hub.size() - 1).on(s[0], s[1])), "sidebar: " + what);
				assertFalse(r.overlaps(new Rect(s[0] / 2 - 91, 0, 182, 17)), "boss bar: " + what);
				assertFalse(r.overlaps(new Rect(s[0] / 2 - 12, s[1] / 2 - 12, 24, 24)), "crosshair: " + what);
			}
		}
	}

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}
}
