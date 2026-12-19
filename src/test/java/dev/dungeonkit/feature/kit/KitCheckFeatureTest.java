package dev.dungeonkit.feature.kit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.Samples;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.OptionValues;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.dungeon.RunPhase;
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
import dev.dungeonkit.core.kit.Kit;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.hud.HudLayout;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Wired to the real tracker as in {@code DungeonKit}. */
class KitCheckFeatureTest {
	private static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
	private static final int ENDLESS = Integer.MAX_VALUE;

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
	private final Toasts toasts = new Toasts(prefs);
	private final KitCheckFeature kit = new KitCheckFeature(config, toasts, () -> clock, s -> {
		measures.incrementAndGet();
		return HudEditorTest.vanillaWidth(s);
	}, prefs);

	KitCheckFeatureTest() {
		bus.subscribe(DungeonStateChanged.class, e -> kit.onState(e.current()));
		bus.subscribe(ChatEvent.class, kit::onChat);
		lobby();
	}

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private void sidebar(List<String> lines) {
		List<String> body = lines.subList(1, lines.size());
		bus.post(new ScoreboardEvent(lines.getFirst(), body, ScoreboardParser.parse(lines.getFirst(), body)));
	}

	private void lobby() {
		bus.post(WorldChangeEvent.INSTANCE);
		sidebar(Samples.lines("scoreboard_m3_lobby.txt"));
	}

	private void carrying(int leaps, int superboom) {
		kit.onKit(Optional.of(new Kit(leaps, superboom)));
	}

	private OptionValues options() {
		return config.feature("kit_check").orElseThrow().options();
	}

	private List<String> toastBodies() {
		return toasts.visible().stream().map(Toasts.Toast::body).toList();
	}

	@Test
	void countsWhatIsShortInTheLobby() {
		assertNull(kit.live(), "nothing known yet");
		carrying(2, 16);
		Panel p = kit.live();
		assertEquals("Kit", p.title());
		assertEquals("1 short", p.status());
		assertEquals(2, p.rowCount());
		assertEquals("Leaps", p.rowAt(0).label());
		assertEquals("2/4", p.rowAt(0).shownValue());
		assertEquals(Theme.WARNING, p.rowAt(0).shownColour());
		assertEquals("TNT", p.rowAt(1).label());
		assertEquals("16", p.rowAt(1).shownValue());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(1).shownColour());
	}

	@Test
	void whatNeverRunsOutHasATick() {
		carrying(ENDLESS, 0);
		Panel p = kit.live();
		assertEquals("✔", p.rowAt(0).shownValue());
		assertEquals("0/8", p.rowAt(1).shownValue());
	}

	@Test
	void itGoesOnceNothingIsShortAndComesBack() {
		carrying(3, 8);
		assertNotNull(kit.live());
		carrying(4, 8);
		assertNull(kit.live());
		carrying(1, 8);
		assertEquals("1/4", kit.live().rowAt(0).shownValue());
	}

	@Test
	void anInventoryThatHasNotArrivedIsNotShort() {
		kit.onKit(Optional.empty());
		assertNull(kit.live());
		bus.post(ChatLineEvent.of(MORT));
		assertEquals(List.of(), toastBodies());
	}

	@Test
	void minimumsFollowTheirOptions() {
		carrying(3, 8);
		assertEquals("3/4", kit.live().rowAt(0).shownValue());
		options().set(KitCheckFeature.LEAPS_KEY, 5);
		assertEquals("3/5", kit.live().rowAt(0).shownValue(), "at once, without another count");
		options().set(KitCheckFeature.LEAPS_KEY, 0);
		assertNull(kit.live());
		carrying(0, 3);
		Panel p = kit.live();
		assertEquals(1, p.rowCount(), "what isn't asked for has no row");
		assertEquals("TNT", p.rowAt(0).label());
	}

	@Test
	void mortsLineBringsTheMessageOnceAndEndsThePanel() {
		carrying(2, 3);
		assertNotNull(kit.live());
		bus.post(ChatLineEvent.of(MORT));
		assertNull(kit.live());
		assertEquals(List.of("2/4 leaps, 3/8 TNT"), toastBodies());
		Toasts.Toast t = toasts.visible().getFirst();
		assertEquals("Kit is short", t.title());
		assertEquals(Sigil.KIT, t.sigil());
		assertEquals(Theme.WARNING, t.colour());
		bus.post(ChatLineEvent.of(MORT));
		assertEquals(1, toastBodies().size());
	}

	@Test
	void noMessageWhenAllIsThereOrNotWanted() {
		carrying(4, ENDLESS);
		bus.post(ChatLineEvent.of(MORT));
		lobby();
		options().set(KitCheckFeature.MESSAGE_KEY, false);
		carrying(0, 0);
		bus.post(ChatLineEvent.of(MORT));
		lobby();
		options().set(KitCheckFeature.MESSAGE_KEY, true);
		config.feature("kit_check").orElseThrow().setEnabled(false);
		carrying(0, 0);
		bus.post(ChatLineEvent.of(MORT));
		assertEquals(List.of(), toastBodies());
	}

	/** After a rejoin the sidebar can look like the lobby for a moment; then the run time comes, and no line of Mort's. */
	@Test
	void aRunJoinedPartWayHasNoMessage() {
		carrying(0, 0);
		sidebar(Samples.lines("scoreboard_f7_clearing.txt"));
		assertEquals(RunPhase.CLEARING, tracker.state().phase());
		assertNull(kit.live());
		assertEquals(List.of(), toastBodies());
	}

	@Test
	void anotherWorldForgetsTheCount() {
		carrying(0, 0);
		bus.post(WorldChangeEvent.INSTANCE);
		assertNull(kit.live());
		sidebar(Samples.lines("scoreboard_m3_lobby.txt"));
		assertNull(kit.live(), "not the count from before");
		bus.post(ChatLineEvent.of(MORT));
		assertEquals(List.of(), toastBodies());
	}

	@Test
	void theInventoryIsReadOnlyInTheLobbyAndWhileItIsOn() {
		assertTrue(kit.scanDue(20));
		assertFalse(kit.scanDue(21), "not every tick");
		config.feature("kit_check").orElseThrow().setEnabled(false);
		assertFalse(kit.scanDue(20));
		config.feature("kit_check").orElseThrow().setEnabled(true);
		bus.post(ChatLineEvent.of(MORT));
		assertFalse(kit.scanDue(20));
		bus.post(WorldChangeEvent.INSTANCE);
		assertFalse(kit.scanDue(20));
	}

	@Test
	void anUnchangedFrameMeasuresNothing() {
		carrying(2, 3);
		kit.live();
		int measured = measures.get();
		for (int i = 0; i < 50; i++) {
			carrying(2, 3);
			kit.live();
		}
		assertEquals(measured, measures.get());
	}

	@Test
	void previewAndSampleSayTheSame() {
		assertEquals("2/4", kit.preview().rowAt(0).shownValue());
		assertEquals("2/4 leaps", kit.toastSample().body());
		options().set(KitCheckFeature.MESSAGE_KEY, false);
		assertNull(kit.toastSample());
		assertEquals(java.util.Set.of(), kit.scenes(), "never up in a run");
	}

	/** At GUI scale 4 a line of up to 107 px finds a free spot right of the hotbar (docs/DESIGN.md "Toast"). */
	@Test
	void theLongestUsualMessageFitsBesideTheHotbar() {
		assertTrue(HudEditorTest.vanillaWidth("3/4 leaps, 7/8 TNT") <= 107);
	}

	/** GUI scale 2 to 4 beside the panels that are up in the lobby, in both palettes, on F7 and M7. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void inTheLobbyItCoversNeitherTheGameNorAnotherPanel(Look look) {
		Look.use(look);
		List<String> tab = Samples.lines("tab_f7_clearing.txt");
		for (String floor : List.of("F7", "M7")) {
			bus.post(WorldChangeEvent.INSTANCE);
			sidebar(Samples.lines("scoreboard_m3_lobby.txt").stream().map(l -> l.replace("M3", floor)).toList());
			bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
			assertEquals(RunPhase.LOBBY, tracker.state().phase());
			carrying(0, 0);
			for (boolean cb : new boolean[] {false, true}) {
				colourblind = cb;
				Config c = new Config();
				RunSplits splits = new RunSplits(c, new SplitBests(), () -> true, null, () -> clock, HudEditorTest::vanillaWidth, prefs);
				splits.onState(tracker.state());
				TeammateHud party = new TeammateHud(c, tracker::state, HudEditorTest::vanillaWidth, prefs, () -> clock,
						new DeathLog(() -> null), () -> null, null);
				party.onState(tracker.state());
				List<HudElement> panels = List.of(new RunOverview(c, tracker::state, HudEditorTest::vanillaWidth, prefs), splits,
						new ScoreHud(c, tracker::state, null, () -> clock, HudEditorTest::vanillaWidth, prefs), party, kit);
				for (int[] s : new int[][] {{960, 540}, {640, 360}, {480, 270}}) {
					HudLayout layout = new HudLayout();
					layout.update(panels, new HudPositions(() -> { }), 1f, s[0], s[1]);
					assertEquals(3, layout.count(), "Run, Party and Kit: Splits and Score aren't up in the lobby");
					Rect r = rect(layout, 2);
					String what = r + " on " + s[0] + " " + floor + (cb ? " colourblind" : "");
					assertTrue(r.x() >= 0 && r.y() >= 0 && r.right() <= s[0] && r.bottom() <= s[1], "screen: " + what);
					assertFalse(r.overlaps(new Rect(0, s[1] - HudStack.CHAT_RESERVE, HudStack.CHAT_WIDTH, 90)), "chat: " + what);
					assertFalse(r.overlaps(new Rect(s[0] / 2 - 91, s[1] - 49, 182, 49)), "hotbar: " + what);
					assertFalse(r.overlaps(new Rect(s[0] / 2 - 91, 0, 182, 17)), "boss bar: " + what);
					assertFalse(r.overlaps(new Rect((s[0] - 15) / 2, (s[1] - 15) / 2, 15, 15)), "crosshair: " + what);
					for (int i = 0; i < 2; i++) assertFalse(r.overlaps(rect(layout, i)), i + ": " + what);
				}
			}
		}
	}

	private static Rect rect(HudLayout layout, int i) {
		return new Rect(layout.x(i), layout.y(i), layout.panel(i).width(), layout.panel(i).height());
	}
}
