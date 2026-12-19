package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.SecondLife;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.feature.alerts.RunAlertsFeature;
import dev.dungeonkit.feature.crystals.MaxorCrystalsFeature;
import dev.dungeonkit.feature.lowhealth.LowHealthFeature;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.score.ScoreHudTest;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.HudEditorTest;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.config.AlertPreview;
import dev.dungeonkit.ui.config.AlertSample;
import dev.dungeonkit.ui.config.Card;
import dev.dungeonkit.ui.config.ConfigScreenModel;
import dev.dungeonkit.ui.config.OptionRow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Every centred alert of the mod side by side (the table in docs/DESIGN.md "Components"): one grammar, one meaning per sound, and all of them fit. */
class AlertFamilyTest {
	private static final ToIntFunction<String> WIDTH = HudEditorTest::vanillaWidth;
	private static final UiPrefs PREFS = UiPrefs.fixed(true, false);
	/** GUI scale 4 on 1080p, and the window the game starts with. */
	private static final int[][] SCREENS = {{480, 270}, {427, 240}};
	/** As long and as wide as a player name gets. */
	private static final String LONG = "WWWWWWWWWWWWWWWW";
	private static final String LONG_2 = "MMMMMMMMMMMMMMMM";
	private static final int KINDS = 13;

	private final Config config = new Config();
	private final Alerts alerts = new Alerts(PREFS);
	private final long[] clock = {0};
	private final RunAlertsFeature run = new RunAlertsFeature(config, () -> clearing(), alerts, null, () -> clock[0], PREFS, () -> "Me");
	private final SplitBests bests = new SplitBests();
	private final ScoreHud score = new ScoreHud(config, () -> null, bests, alerts, null, () -> clock[0], WIDTH, PREFS);
	private final ThreeWeirdosFeature weirdos = new ThreeWeirdosFeature(config, () -> clearing(), alerts, null, () -> clock[0], WIDTH, PREFS);
	private final MaxorCrystalsFeature crystals = new MaxorCrystalsFeature(config, () -> "Me", alerts, null, () -> clock[0], WIDTH, PREFS);
	private final SecondLifeFeature secondLife = new SecondLifeFeature(config, alerts, null, null, () -> clock[0], WIDTH, PREFS);
	private final LowHealthFeature lowHealth = new LowHealthFeature(config, alerts, null, () -> clock[0], () -> "Me");

	@AfterEach
	void cryptlightAgain() {
		Look.use(Look.CRYPTLIGHT);
	}

	private static DungeonState clearing() {
		return SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false);
	}

	/** By feature id, as {@code DungeonKit} hands them to the settings screen. */
	private Map<String, AlertPreview> previews() {
		Map<String, AlertPreview> m = new LinkedHashMap<>();
		m.put(RunAlertsFeature.SPEC.id(), run::alertSample);
		m.put(ScoreHud.SPEC.id(), score::alertSample);
		m.put(ThreeWeirdosFeature.SPEC.id(), o -> weirdos.alertSample());
		m.put(MaxorCrystalsFeature.SPEC.id(), crystals::alertSample);
		m.put(SecondLifeFeature.SPEC.id(), secondLife::alertSample);
		m.put(LowHealthFeature.SPEC.id(), o -> lowHealth.alertSample());
		return m;
	}

	/** One of each kind, as the cards preview them. */
	private List<AlertSample> samples() {
		Set<AlertSample> all = new java.util.LinkedHashSet<>();
		for (FeatureSpec s : List.of(RunAlertsFeature.SPEC, ScoreHud.SPEC, ThreeWeirdosFeature.SPEC, MaxorCrystalsFeature.SPEC,
				SecondLifeFeature.SPEC, LowHealthFeature.SPEC)) {
			for (OptionSpec<?> o : s.options()) {
				AlertSample a = previews().get(s.id()).sample(o.key());
				if (a != null) all.add(a);
			}
		}
		return List.copyOf(all);
	}

	@Test
	void everyKindHasItsOwnSigilAndItsOptionShowsIt() {
		Set<Sigil> sigils = new HashSet<>();
		for (AlertSample a : samples()) assertTrue(sigils.add(a.sigil()), a.title());
		assertEquals(KINDS, sigils.size(), sigils.toString());
	}

	/**
	 * Yellow is for "act now" and nothing else, and good news never has that sound, except where it opens the way on. The
	 * sharp one is for the player's own life alone: red for blood is no danger.
	 */
	@Test
	void theSoundSaysWhatTheColourSays() {
		for (AlertSample a : samples()) {
			boolean urgent = a.colour() == Theme.WARNING || a.sigil() == Sigil.EYE;
			Severity expected = a.sigil() == Sigil.HEART ? Severity.CRITICAL : urgent ? Severity.WARNING : Severity.INFO;
			assertEquals(expected, a.severity(), a.title());
		}
	}

	@Test
	void titlesAreShortAndTheSubtitleAddsSomething() {
		for (AlertSample a : samples()) {
			for (String text : new String[] {a.title(), text(a)}) {
				if (text == null) continue;
				assertTrue(Character.isUpperCase(text.charAt(0)), text);
				assertTrue(!text.endsWith(".") && !text.endsWith("!"), text);
			}
			assertTrue(a.title().length() <= 20, a.title());
			if (text(a) != null) assertTrue(!text(a).contains(a.title()), a.title());
		}
	}

	private static String text(AlertSample a) {
		return Look.CRYPTLIGHT.subtitle(a.subtitle());
	}

	/** The table in docs/DESIGN.md "Components": Competitive keeps a subtitle with a name or a time and leaves out one that explains. */
	@Test
	void competitiveKeepsTheSubtitlesWithANameOrATime() {
		List<String> kept = new ArrayList<>(), left = new ArrayList<>();
		for (AlertSample a : samples()) {
			assertEquals(text(a), Look.CRYPTLIGHT.subtitle(a.subtitle()));
			if (text(a) == null) continue;
			(Look.COMPETITIVE.subtitle(a.subtitle()) == null ? left : kept).add(text(a));
		}
		assertEquals(Set.of("Picked up by Steve", "Called by Steve", "Full points until 14:00", "Alex is still carrying it",
				"You can't die for 3 seconds"), Set.copyOf(kept));
		assertEquals(Set.of("The way to the boss is open", "Estimate is 300 or more", "The reward is inside",
				"Both crystals are placed", "Heal or step back", "No more will come", "He can take damage from now on"),
				Set.copyOf(left));
		bests.record(SplitStates.F7, ScoreHudTest.wonF7());
		assertNull(Look.COMPETITIVE.subtitle(score.alertSample("speedWarning").subtitle()), "the time is in the title then");
	}

	/** The live ones say the same as their samples do. */
	@Test
	void competitiveKeepsTheNamesOfLiveAlertsToo() {
		Look.use(Look.COMPETITIVE);
		run.onState(clearing());
		run.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of("Alex")));
		assertEquals("Picked up by Alex", alerts.subtitle());
		alerts.clear();
		run.onChat(new ChatEvent.BloodCleared());
		assertEquals("Blood cleared", alerts.title());
		assertNull(alerts.subtitle());
		alerts.clear();
		run.onChat(new ChatEvent.MimicKilled("Alex"));
		assertEquals("Called by Alex", alerts.subtitle());
		alerts.clear();
		weirdos.onState(clearing());
		weirdos.onChatLine("[NPC] Hope: The reward is not in my chest!");
		assertEquals("Open Hope's chest", alerts.title());
		assertNull(alerts.subtitle());
	}

	/** The previews on the cards are the live alerts at full size, nothing scaled down or cut off. */
	@ParameterizedTest
	@MethodSource("dev.dungeonkit.ui.Looks#themes")
	void everyPreviewFitsItsPlate(Look look) {
		Look.use(look);
		for (int[] s : SCREENS) {
			ConfigScreenModel m = new ConfigScreenModel(config, Map.of(), previews(), Map.of(), Map.of(), null, WIDTH, PREFS);
			m.layout(s[0], s[1]);
			Set<String> seen = new HashSet<>();
			for (Card c : List.copyOf(m.cards())) {
				if (!previews().containsKey(c.id())) continue;
				m.selectCategory(c.category());
				m.toggleExpanded(c.id());
				m.layout(s[0], s[1]);
				for (OptionRow r : c.rows()) {
					focus(m, r);
					m.layout(s[0], s[1]);
					m.layout(s[0], s[1]);
					AlertSample a = c.alertSample();
					assertNotNull(a, c.title());
					assertEquals(Theme.DISPLAY_SCALE, c.alertTitleScale(), s[0] + ": " + a.title());
					assertEquals(look.subtitle(a.subtitle()), c.alertSubtitle(), s[0] + ": " + a.title());
					seen.add(a.title());
				}
			}
			assertEquals(KINDS, seen.size(), seen.toString());
		}
	}

	/** With a best boss fight the speed warning has other words, and they keep the same rules. */
	@Test
	void theSpeedWarningAboutTheBossRoomIsOneOfTheFamily() {
		String limit = score.alertSample("speedWarning").title();
		bests.record(SplitStates.F7, ScoreHudTest.wonF7());
		assertNotEquals(limit, score.alertSample("speedWarning").title());
		everyKindHasItsOwnSigilAndItsOptionShowsIt();
		theSoundSaysWhatTheColourSays();
		titlesAreShortAndTheSubtitleAddsSomething();
		everyPreviewFitsItsPlate(Look.CRYPTLIGHT);
		everyPreviewFitsItsPlate(Look.VIGIL);
		everyPreviewFitsItsPlate(Look.COMPETITIVE);
		Look.use(Look.CRYPTLIGHT);
		for (AlertSample a : samples()) fits(a.title(), text(a));
		fits("Enter boss by 13:59", null);
	}

	private static void focus(ConfigScreenModel m, OptionRow r) {
		for (int i = 0; i < 200 && m.focus().row() != r; i++) m.focusNext(1);
		assertEquals(r, m.focus().row());
	}

	/** Live ones name players, and the longest name there is must fit as well. */
	@Test
	void everyLiveAlertFitsTheScreenWithTheLongestNames() {
		List<String> seen = new ArrayList<>();
		run.onState(clearing());
		run.onChat(new ChatEvent.KeyPickedUp(ChatEvent.KeyType.WITHER, Optional.of(LONG)));
		check(seen);
		run.onChat(new ChatEvent.BloodOpened());
		check(seen);
		run.onChat(new ChatEvent.BloodCleared());
		check(seen);
		run.onChat(new ChatEvent.MimicKilled(LONG));
		check(seen);

		weirdos.onState(clearing());
		weirdos.onChatLine("[NPC] " + LONG + ": The reward is not in my chest!");
		check(seen);

		crystals.onState(clearing());
		crystals.onState(SplitStates.boss(SplitStates.F7, 240, BossPhase.MAXOR));
		crystals.onChat(new ChatEvent.CrystalPickedUp(LONG));
		clock[0] += 4_000;
		crystals.onChat(new ChatEvent.CrystalPickedUp(LONG_2));
		clock[0] += 6_000;
		crystals.onTick();
		check(seen);
		clock[0] += 4_000;
		crystals.onTick();
		assertTrue(alerts.subtitle().contains(LONG) && alerts.subtitle().contains(LONG_2), alerts.subtitle());
		check(seen);

		for (SecondLife item : SecondLife.values()) {
			assertTrue(WIDTH.applyAsInt(item.itemName() + " used") * Theme.DISPLAY_SCALE <= SCREENS[1][0], item.itemName());
		}
		lowHealth.onState(clearing());
		lowHealth.onHealth(40, 40, false);
		lowHealth.onHealth(5, 40, false);
		check(seen);
		for (AlertSample a : samples()) fits(a.title(), text(a));
		assertEquals(8, seen.size(), seen.toString());
	}

	private void check(List<String> seen) {
		assertTrue(alerts.visible(clock[0]));
		fits(alerts.title(), alerts.subtitle());
		seen.add(alerts.title());
		alerts.clear();
		clock[0] += 5_000;
	}

	private static void fits(String title, String subtitle) {
		for (int[] s : SCREENS) {
			assertTrue(WIDTH.applyAsInt(title) * Theme.DISPLAY_SCALE <= s[0], title);
			assertTrue(subtitle == null || WIDTH.applyAsInt(subtitle) <= s[0], subtitle);
		}
	}
}
