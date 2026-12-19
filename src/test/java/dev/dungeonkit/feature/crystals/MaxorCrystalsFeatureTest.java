package dev.dungeonkit.feature.crystals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class MaxorCrystalsFeatureTest {
	private static final List<PartyMember> PARTY = List.of(
			new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(42), false),
			new PartyMember("Alex", Optional.of(DungeonClass.HEALER), OptionalInt.of(38), false));

	private final Config config = new Config();
	private final Alerts alerts = new Alerts(UiPrefs.fixed(false, false));
	private final List<Severity> played = new ArrayList<>();
	private final AtomicLong clock = new AtomicLong(1_000);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final AtomicInteger measures = new AtomicInteger();
	private final MaxorCrystalsFeature feature = new MaxorCrystalsFeature(config, () -> "Steve", alerts,
			(s, v) -> played.add(s), clock::get, s -> {
				measures.incrementAndGet();
				return s.length() * 6;
			}, new UiPrefs() {
				@Override
				public boolean reduceMotion() {
					return false;
				}

				@Override
				public boolean colourblind() {
					return colourblind.get();
				}
			});

	private static DungeonState withParty(DungeonState s, List<PartyMember> party) {
		return new DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(),
				s.elapsedSeconds(), party, s.localClass(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(),
				s.puzzleCount(), s.puzzles(), s.witherKeysPicked(), s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(),
				s.boss(), s.bossPhase(), s.score(), s.scoreRank());
	}

	private static DungeonState maxor(List<PartyMember> party) {
		return withParty(SplitStates.boss(SplitStates.F7, 240, BossPhase.MAXOR), party);
	}

	private void start() {
		feature.onState(withParty(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false), PARTY));
		feature.onState(withParty(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 0, false, false), PARTY));
		feature.onState(maxor(PARTY));
	}

	private void pick(String player) {
		feature.onChat(new ChatEvent.CrystalPickedUp(player));
	}

	private void place(String player) {
		feature.onChat(new ChatEvent.CrystalPlaced(player));
	}

	private FeatureSettings settings() {
		return config.feature(MaxorCrystalsFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void specIsABossFeatureWithATogglePerAlert() {
		assertEquals(Category.BOSS, MaxorCrystalsFeature.SPEC.category());
		assertTrue(MaxorCrystalsFeature.SPEC.enabledByDefault());
		assertTrue(feature.enabled());
		assertEquals(List.of("not_placed_alert", "laser_ready_alert", "sound", "volume"),
				MaxorCrystalsFeature.SPEC.options().stream().map(o -> o.key()).toList());
	}

	@Test
	void onlyShowsDuringMaxorsPhase() {
		assertNull(feature.live(), "outside");
		feature.onState(withParty(SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 100, true, true), PARTY));
		assertNull(feature.live(), "clearing");
		feature.onState(maxor(PARTY));
		assertNotNull(feature.live());
		feature.onState(SplitStates.boss(SplitStates.F7, 280, BossPhase.STORM));
		assertNull(feature.live(), "Storm");
	}

	@Test
	void thePanelGrowsWithTheClock() {
		start();
		int empty = feature.live().height();
		pick("Steve");
		assertEquals(empty, feature.live().height());
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		Panel p = feature.live();
		assertEquals(p.rowY(0) + Theme.LINE_HEIGHT + Theme.PAD_Y, p.height());
	}

	@Test
	void countAndCarriersWithClassDots() {
		start();
		Panel p = feature.live();
		assertEquals("Crystals", p.title());
		assertEquals("0/2", p.status());
		assertEquals(0, p.rowCount());

		pick("Steve");
		pick("Notch");
		place("Steve");
		p = feature.live();
		assertEquals("1/2", p.status());
		assertEquals("Steve", p.rowAt(0).label());
		assertEquals("Placed", p.rowAt(0).shownValue());
		assertEquals(Theme.SUCCESS, p.rowAt(0).shownColour());
		assertEquals(Theme.CLASS_MAGE, p.rowAt(0).dot());
		assertEquals("Carrying", p.rowAt(1).shownValue());
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(1).shownColour());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(1).dot(), "not in the tab list");

		place("Notch");
		p = feature.live();
		assertEquals("2/2", p.status());
		assertEquals(Theme.SUCCESS, p.statusColour());
	}

	@Test
	void unknownCountIsADash() {
		feature.onState(maxor(PARTY));
		Panel p = feature.live();
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		feature.onChat(new ChatEvent.CrystalsActive(1));
		p = feature.live();
		assertEquals("1/2", p.status());
		assertEquals("Crystal", p.rowAt(0).label(), "nobody to name");
	}

	@Test
	void aDeadPlacerKeepsTheirClassDot() {
		start();
		pick("Alex");
		place("Alex");
		feature.live();
		feature.onState(maxor(List.of(PARTY.get(0),
				new PartyMember("Alex", Optional.empty(), OptionalInt.empty(), true))));
		assertEquals(Theme.CLASS_HEALER, feature.live().rowAt(0).dot());
	}

	@Test
	void classReadLaterFillsTheDot() {
		feature.onState(maxor(List.of()));
		pick("Alex");
		assertEquals(Theme.TEXT_MUTED, feature.live().rowAt(0).dot());
		feature.onState(maxor(PARTY));
		assertEquals(Theme.CLASS_HEALER, feature.live().rowAt(0).dot());
	}

	@Test
	void warnsOnceWhenACrystalIsCarriedForTenSeconds() {
		start();
		pick("Alex");
		clock.set(10_999);
		feature.onTick();
		assertFalse(alerts.visible(clock.get()));
		clock.set(11_000);
		feature.onTick();
		feature.onTick();
		assertEquals("Crystal not placed", alerts.title());
		assertEquals("Alex is still carrying it", alerts.subtitle());
		assertEquals(Theme.WARNING, alerts.colour());
		assertEquals(dev.dungeonkit.ui.Sigil.CRYSTAL, alerts.sigil());
		assertEquals(List.of(Severity.WARNING), played);
		Panel.Row row = feature.live().rowAt(0);
		assertEquals("Late", row.shownValue(), "says it in words too, not by colour alone");
		assertEquals(Theme.WARNING, row.shownColour());
	}

	@Test
	void theWarningTalksToYou() {
		start();
		pick("Steve");
		clock.set(11_000);
		feature.onTick();
		assertEquals("You are still carrying it", alerts.subtitle());
	}

	@Test
	void theWarningNamesNobodyWhenItIsUnclear() {
		start();
		pick("Alex");
		pick("Notch");
		feature.onChat(new ChatEvent.CrystalsActive(1));
		clock.set(11_000);
		feature.onTick();
		assertEquals("One is still being carried", alerts.subtitle());
		try {
			dev.dungeonkit.ui.Look.use(dev.dungeonkit.ui.Look.COMPETITIVE);
			assertNull(alerts.subtitle(), "without a name it only repeats the title");
		} finally {
			dev.dungeonkit.ui.Look.use(dev.dungeonkit.ui.Look.CRYPTLIGHT);
		}
	}

	@Test
	void laserReadyOnce() {
		start();
		place("Alex");
		place("Steve");
		feature.onChat(new ChatEvent.CrystalsActive(2));
		assertEquals("Laser ready", alerts.title());
		assertEquals("Both crystals are placed", alerts.subtitle());
		assertEquals(Theme.SUCCESS, alerts.colour());
		assertEquals(dev.dungeonkit.ui.Sigil.LASER, alerts.sigil());
		assertEquals(List.of(Severity.INFO), played);
	}

	@Test
	void eachAlertHasItsOwnToggle() {
		start();
		settings().options().set(MaxorCrystalsFeature.NOT_PLACED_KEY, false);
		settings().options().set(MaxorCrystalsFeature.LASER_READY_KEY, false);
		pick("Alex");
		clock.set(11_000);
		feature.onTick();
		assertFalse(alerts.visible(clock.get()));
		settings().options().set(MaxorCrystalsFeature.NOT_PLACED_KEY, true);
		feature.onTick();
		assertFalse(alerts.visible(clock.get()), "switching it on doesn't replay an old moment");
		place("Alex");
		place("Steve");
		assertFalse(alerts.visible(clock.get()));
		assertTrue(played.isEmpty());
	}

	@Test
	void switchedOffStaysSilentButKeepsCounting() {
		settings().setEnabled(false);
		start();
		place("Alex");
		place("Steve");
		assertFalse(alerts.visible(clock.get()));
		assertFalse(feature.enabled());
		settings().setEnabled(true);
		assertEquals("2/2", feature.live().status());
	}

	@Test
	void twoLateCrystalsShareOneAlert() {
		start();
		pick("Alex");
		pick("Steve");
		clock.set(11_000);
		feature.onTick();
		feature.onTick();
		assertEquals("Crystals not placed", alerts.title());
		assertEquals(dev.dungeonkit.ui.Sigil.CRYSTAL, alerts.sigil());
		assertEquals("You and Alex are still carrying them", alerts.subtitle());
		assertEquals(List.of(Severity.WARNING), played, "one alert, one sound");
	}

	@Test
	void aSecondLateCrystalNamesBothCarriers() {
		start();
		pick("Notch");
		clock.set(4_000);
		pick("Alex");
		clock.set(11_000);
		feature.onTick();
		assertEquals("Notch is still carrying it", alerts.subtitle());
		clock.set(14_000);
		feature.onTick();
		assertEquals("Crystals not placed", alerts.title());
		assertEquals(dev.dungeonkit.ui.Sigil.CRYSTAL, alerts.sigil());
		assertEquals("Notch and Alex are still carrying them", alerts.subtitle());
	}

	@Test
	void onlyTheCarrierWhoIsStillLateIsNamed() {
		start();
		pick("Notch");
		clock.set(4_000);
		pick("Alex");
		clock.set(11_000);
		feature.onTick();
		place("Notch");
		clock.set(14_000);
		feature.onTick();
		assertEquals("Crystal not placed", alerts.title());
		assertEquals("Alex is still carrying it", alerts.subtitle());
	}

	@Test
	void widthIsReservedForThePartyBeforeAnyoneCarries() {
		start();
		int width = feature.live().width();
		pick("Steve"); // the longest name in the party
		assertEquals(width, feature.live().width(), "first row");
		pick("Alex");
		assertEquals(width, feature.live().width(), "second row");
		clock.set(11_000);
		feature.onTick();
		assertEquals(width, feature.live().width(), "Late");
		place("Steve");
		place("Alex");
		assertEquals(width, feature.live().width(), "Placed");
	}

	@Test
	void widthIsReservedForAnUnnamedCrystalWhileThePartyIsUnknown() {
		feature.onState(maxor(List.of()));
		int width = feature.live().width();
		feature.onChat(new ChatEvent.CrystalsActive(1));
		assertEquals("Crystal", feature.live().rowAt(0).label());
		assertEquals(width, feature.live().width());
	}

	@Test
	void widthIsReservedSoRowsMoveNothing() {
		start();
		pick("Alex");
		int width = feature.live().width();
		clock.set(11_000);
		feature.onTick();
		assertEquals(width, feature.live().width(), "Late");
		place("Alex");
		assertEquals(width, feature.live().width(), "Placed");
	}

	@Test
	void unchangedFramesMeasureNothing() {
		start();
		pick("Alex");
		feature.live();
		int before = measures.get();
		for (int i = 0; i < 100; i++) feature.live();
		assertEquals(before, measures.get());
	}

	@Test
	void colourblindAddsAGlyphToPlaced() {
		start();
		place("Alex");
		feature.live();
		colourblind.set(true);
		Panel.Row row = feature.live().rowAt(0);
		assertEquals("▲ Placed", row.shownValue());
		assertEquals(Theme.SUCCESS_CB, row.shownColour());
		assertEquals("▲ Placed", feature.preview().rowAt(0).shownValue());
	}

	@Test
	void previewAndAlertSample() {
		Panel p = feature.preview();
		assertEquals("1/2", p.status());
		assertEquals(2, p.rowCount());
		assertEquals("Placed", p.rowAt(0).shownValue());
		assertEquals("Carrying", p.rowAt(1).shownValue());
		var sample = feature.alertSample(null);
		assertEquals("Laser ready", sample.title());
		assertEquals(dev.dungeonkit.ui.Sigil.LASER, sample.sigil());
		assertEquals(Severity.INFO, sample.severity());
		assertEquals(Theme.SUCCESS, sample.colour());
	}

	@Test
	void theAlertPreviewFollowsItsOptions() {
		assertEquals("Crystal not placed", feature.alertSample(MaxorCrystalsFeature.NOT_PLACED_KEY).title());
		assertEquals("Laser ready", feature.alertSample(MaxorCrystalsFeature.LASER_READY_KEY).title());
		assertNull(feature.alertSample("sound"));
		settings().options().set(MaxorCrystalsFeature.LASER_READY_KEY, false);
		var sample = feature.alertSample(null);
		assertEquals("Crystal not placed", sample.title());
		assertEquals("Alex is still carrying it", sample.subtitle().text(), "the carrier on the panel above it");
		assertEquals(dev.dungeonkit.ui.Sigil.CRYSTAL, sample.sigil());
		assertEquals(Severity.WARNING, sample.severity());
		assertEquals(Theme.WARNING, sample.colour());
		settings().options().set(MaxorCrystalsFeature.NOT_PLACED_KEY, false);
		assertNull(feature.alertSample(null));
	}
}
