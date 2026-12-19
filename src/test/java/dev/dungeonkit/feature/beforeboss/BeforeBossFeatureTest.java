package dev.dungeonkit.feature.beforeboss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.RunAlert;
import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonTracker;
import dev.dungeonkit.core.event.ChatLineEvent;
import dev.dungeonkit.core.event.DungeonStateChanged;
import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.ScoreboardEvent;
import dev.dungeonkit.core.event.TabListEvent;
import dev.dungeonkit.core.event.TrackerBinding;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ScoreboardParser;
import dev.dungeonkit.core.parse.TabListParser;
import dev.dungeonkit.feature.alerts.RunAlertsFeature;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** From the game's lines to the toast, wired like in {@code DungeonKit}. */
class BeforeBossFeatureTest {
	private static final String WATCHER = "[BOSS] The Watcher: You have proven yourself. You may pass.";

	private final EventBus bus = new EventBus((e, ex) -> {
		throw new AssertionError(ex);
	});
	private final Config config = new Config();
	private static final UiPrefs PREFS = UiPrefs.fixed(false, false);
	private static final long NOW = 1_000;
	private final Toasts toasts = new Toasts(PREFS);
	private final Alerts alerts = new Alerts(PREFS);

	private final RunAlertsFeature run;
	private final BeforeBossFeature f;

	BeforeBossFeatureTest() {
		TrackerBinding tracker = new TrackerBinding(new DungeonTracker(), bus);
		run = new RunAlertsFeature(config, tracker::state, alerts, null, () -> NOW, PREFS, () -> "Me");
		bus.subscribe(DungeonStateChanged.class, e -> run.onState(e.current()));
		bus.subscribe(ChatEvent.class, run::onChat);
		f = new BeforeBossFeature(config, tracker::state, toasts, alerts, run::clearedSample, () -> NOW);
		bus.subscribe(DungeonStateChanged.class, e -> f.onState(e.current()));
		bus.subscribe(ChatEvent.class, f::onChat);
		List<String> board = List.of("The Catacombs (F7)", "Cleared: 90% (0)", "Time Elapsed: 05m 00s");
		bus.post(new ScoreboardEvent("SKYBLOCK", board, ScoreboardParser.parse("SKYBLOCK", board)));
		tab("✔");
		bus.post(new ChatLineEvent("[BOSS] Mort: Here, I found this map when I first entered the dungeon."));
	}

	private void tab(String quiz) {
		List<String> tab = List.of("Secrets Found: 33", "Secrets Found: 82.5%", "Crypts: 3", "Puzzles: (3)",
				"Three Weirdos: [✔]", "Quiz: [" + quiz + "]", "Ice Fill: [✦]");
		bus.post(new TabListEvent(tab, TabListParser.parse(tab)));
	}

	private FeatureSettings settings() {
		return config.feature(BeforeBossFeature.SPEC.id()).orElseThrow();
	}

	private FeatureSettings runAlerts() {
		return config.feature(RunAlertsFeature.SPEC.id()).orElseThrow();
	}

	/** Without the "Blood cleared" alert the list comes as a toast. */
	private void alertOff() {
		runAlerts().options().set(RunAlert.WATCHER_DONE.optionKey(), false);
	}

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private List<String> bodies() {
		return toasts.visible().stream().map(Toasts.Toast::body).toList();
	}

	@Test
	void spec() {
		assertEquals(Category.ALERTS, BeforeBossFeature.SPEC.category());
		assertTrue(BeforeBossFeature.SPEC.enabledByDefault());
	}

	/** One thing to read, not two at once; a list, so Competitive keeps it. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theBloodClearedAlertCarriesTheList(Look look) {
		Look.use(look);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("Blood cleared", alerts.title());
		assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", alerts.subtitle());
		assertEquals(List.of(), bodies());
		assertEquals(1f, alerts.alpha(NOW + Theme.MOTION_ENTER_MS + 4_000), "long enough for a list");
		assertFalse(alerts.visible(NOW + alerts.totalMs()));
	}

	@Test
	void theAlertNamesTheRankThatIsLeft() {
		tab("✖");
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("For S: Ice Fill, Quiz failed, 2 crypts", alerts.subtitle());
	}

	/** The check off, or nothing left to list: the alert is what it is without it. */
	@Test
	void withoutAListTheAlertStaysAsItIs() {
		settings().setEnabled(false);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("The way to the boss is open", alerts.subtitle());
		assertEquals(Theme.MOTION_ENTER_MS + Alerts.DEFAULT_HOLD_MS + Theme.MOTION_EXIT_MS, alerts.totalMs());
		assertEquals(List.of(), bodies());
	}

	@Test
	void withAllKindsOffTheAlertStaysAsItIs() {
		for (String key : List.of("puzzles", "secrets", "crypts")) settings().options().set(key, false);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("The way to the boss is open", alerts.subtitle());
		assertEquals(List.of(), bodies());
	}

	@Test
	void runAlertsOffAsAWholeLeavesTheToast() {
		runAlerts().setEnabled(false);
		bus.post(new ChatLineEvent(WATCHER));
		assertFalse(alerts.visible(NOW));
		assertEquals(List.of("Ice Fill, 4 secrets, 2 crypts"), bodies());
	}

	@Test
	void bothOffShowsNothing() {
		alertOff();
		settings().setEnabled(false);
		bus.post(new ChatLineEvent(WATCHER));
		assertFalse(alerts.visible(NOW));
		assertEquals(List.of(), bodies());
	}

	/** The alert may have to wait for another one to be read; the list waits with it. */
	@Test
	void anAlertThatHasToWaitGetsTheListToo() {
		alerts.show(Sigil.SPEED, "Speed drops soon", null, Theme.WARNING, Severity.WARNING, NOW);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("Speed drops soon", alerts.title());
		assertEquals(List.of(), bodies());
		assertTrue(alerts.visible(NOW + Alerts.MIN_READ_MS));
		assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", alerts.subtitle());
	}

	/** At GUI scale 4 on 1080p, and in the window the game starts with. */
	@Test
	void theLongestListFitsBelowTheTitle() {
		for (String list : new String[] {"Higher Or Lower, 112 secrets, 5 crypts", "3 puzzles, 112 secrets, 5 crypts"}) {
			int w = HudEditorTest.vanillaWidth(BeforeBossFeature.subtitle(300, list).text());
			assertTrue(w <= 427 - 2 * 60, list + ": " + w);
		}
	}

	@Test
	void theWatchersLastLineShowsOneWarningToast() {
		alertOff();
		assertEquals(List.of(), bodies());
		bus.post(new ChatLineEvent(WATCHER));
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals(List.of("Ice Fill, 4 secrets, 2 crypts"), bodies());
		Toasts.Toast t = toasts.visible().getFirst();
		assertEquals("Still open for S+", t.title());
		assertEquals(Theme.WARNING, t.colour());
		assertEquals(Sigil.SEAL, t.sigil());
		assertTrue(t.sigil().has(Sigil.Tone.of(t.colour())));
	}

	/** One failed puzzle and S+ is gone; the secrets are enough for S. */
	@Test
	void theTitleNamesTheRankThatIsLeft() {
		alertOff();
		tab("✖");
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals("Still open for S", toasts.visible().getFirst().title());
		assertEquals(List.of("Ice Fill, Quiz failed, 2 crypts"), bodies());
	}

	/** It is a list. */
	@Test
	void staysLongerThanOtherToasts() {
		alertOff();
		bus.post(new ChatLineEvent(WATCHER));
		toasts.update(1_000 + Theme.MOTION_MOVE_MS + 5_999);
		assertEquals(1f, toasts.alpha(toasts.visible().getFirst(), 1_000 + Theme.MOTION_MOVE_MS + 5_999));
	}

	@Test
	void eachOptionLeavesItsKindOut() {
		alertOff();
		settings().options().set(BeforeBossFeature.PUZZLES_KEY, false);
		settings().options().set(BeforeBossFeature.CRYPTS_KEY, false);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals(List.of("4 secrets"), bodies());
	}

	@Test
	void secretsOptionOff() {
		alertOff();
		settings().options().set(BeforeBossFeature.SECRETS_KEY, false);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals(List.of("Ice Fill, 2 crypts"), bodies());
	}

	@Test
	void offShowsNothing() {
		alertOff();
		settings().setEnabled(false);
		bus.post(new ChatLineEvent(WATCHER));
		settings().setEnabled(true);
		bus.post(new ChatLineEvent(WATCHER));
		assertEquals(List.of(), bodies(), "the moment has passed");
	}

	@Test
	void theSampleListsWhatTheOptionsLeaveOn() {
		alertOff();
		assertNull(f.alertSample());
		assertEquals("Still open for S+", f.toastSample().title());
		assertEquals("Ice Fill, 4 secrets, 2 crypts", f.toastSample().body());
		settings().options().set("secrets", false);
		assertEquals("Ice Fill, 2 crypts", f.toastSample().body());
		settings().setEnabled(false);
		assertEquals("Ice Fill, 2 crypts", f.toastSample().body(), "the card dims it while the feature is off");
		settings().options().set("puzzles", false);
		settings().options().set("crypts", false);
		assertNull(f.toastSample(), "nothing would ever show");
	}

	/** The card shows what would come: the alert with the list while that one is on. */
	@Test
	void theSampleIsTheAlertWhileItIsOn() {
		assertNull(f.toastSample());
		assertEquals("Blood cleared", f.alertSample().title());
		assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", f.alertSample().subtitle().text());
		settings().setEnabled(false);
		assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", f.alertSample().subtitle().text(), "the card dims it");
		settings().options().set("puzzles", false);
		settings().options().set("secrets", false);
		settings().options().set("crypts", false);
		assertNull(f.alertSample(), "nothing would ever show");
		assertNull(f.toastSample());
		settings().options().set("crypts", true);
		runAlerts().setEnabled(false);
		assertNull(f.alertSample());
		assertEquals("2 crypts", f.toastSample().body());
	}

	/** On the card of Run alerts, too, but only what both switches give. */
	@Test
	void theSampleOfRunAlertsHasTheListWhileTheCheckIsOn() {
		AlertSample cleared = run.alertSample(null), key = run.alertSample(RunAlert.KEY.optionKey());
		assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", f.withList(cleared).subtitle().text());
		assertSame(key, f.withList(key));
		assertNull(f.withList(null));
		settings().setEnabled(false);
		assertSame(cleared, f.withList(cleared));
	}

	/** Both cards show the whole list, at GUI scale 4 and in the window the game starts with. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void theSampleFitsTheCard(Look look) {
		Look.use(look);
		Map<String, AlertPreview> previews = Map.of(BeforeBossFeature.SPEC.id(), o -> f.alertSample(),
				RunAlertsFeature.SPEC.id(), o -> f.withList(run.alertSample(o)));
		for (int[] s : new int[][] {{480, 270}, {427, 240}}) {
			ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), previews, Map.of(BeforeBossFeature.SPEC.id(), f::toastSample),
					Map.of(), null, HudEditorTest::vanillaWidth, PREFS);
			m.selectCategory(Category.ALERTS);
			for (String id : previews.keySet()) {
				m.toggleExpanded(id);
				m.layout(s[0], s[1]);
				Card c = m.cards().stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
				assertEquals("For S+: Ice Fill, 4 secrets, 2 crypts", c.alertSubtitle(), id + " on " + s[0]);
				assertNull(c.toastPreview());
			}
		}
	}
}
