package dev.dungeonkit.feature.lowhealth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.dungeonkit.core.alerts.Severity;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class LowHealthFeatureTest {
	private final Config config = new Config();
	private final Alerts alerts = new Alerts(UiPrefs.fixed(false, false));
	private final long[] clock = {0};
	private final List<Severity> sounds = new ArrayList<>();
	private final LowHealthFeature feature = new LowHealthFeature(config, alerts, (severity, volume) -> sounds.add(severity), () -> clock[0], () -> "Alex");

	private static DungeonState clearing() {
		return SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false);
	}

	private void health(float h) {
		feature.onHealth(h, 40, false);
	}

	@Test
	void aFallUnderThirtyPercentInARunAlertsWithTheSharpSound() {
		feature.onState(clearing());
		health(40);
		health(11);
		assertEquals("Low health", alerts.title());
		assertEquals(List.of(Severity.CRITICAL), sounds);
		var sample = feature.alertSample();
		assertEquals(Sigil.HEART, sample.sigil());
		assertEquals(Theme.DANGER, sample.colour());
		assertEquals(Severity.CRITICAL, sample.severity());
	}

	@Test
	void itRingsOnceUntilHealedOverSixtyPercent() {
		feature.onState(clearing());
		health(40);
		health(10);
		alerts.clear();
		health(20);
		health(10);
		assertNull(alerts.title());
		health(30);
		health(10);
		assertEquals("Low health", alerts.title());
		assertEquals(2, sounds.size());
	}

	@Test
	void quietOutsideARun() {
		feature.onState(DungeonState.OUTSIDE);
		health(40);
		health(5);
		feature.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, 0, false, false));
		health(40);
		health(5);
		assertNull(alerts.title());
		assertEquals(List.of(), sounds);
	}

	@Test
	void quietWhileDeadOrSpectating() {
		feature.onState(clearing());
		health(40);
		feature.onHealth(0, 40, true);
		feature.onHealth(5, 40, false);
		assertNull(alerts.title(), "back from the dead at low health: wait for a heal");
	}

	@Test
	void quietWhileTheTabListSaysTheLocalPlayerIsDead() {
		DungeonState s = clearing();
		List<PartyMember> party = List.of(new PartyMember("alex", Optional.of(DungeonClass.HEALER), OptionalInt.empty(), true));
		DungeonState dead = new DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(),
				s.elapsedSeconds(), party, s.localClass(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(),
				s.puzzleCount(), s.puzzles(), s.witherKeysPicked(), s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(),
				s.boss(), s.bossPhase(), s.score(), s.scoreRank(), s.completedRooms(), s.bloodRoomCounted(), s.won());
		feature.onState(dead);
		health(40);
		health(5);
		assertNull(alerts.title(), "a ghost");
		feature.onState(clearing());
		health(40);
		health(5);
		assertEquals("Low health", alerts.title(), "revived and healed");
	}

	@Test
	void theThresholdOptionHasItsBoundsAndIsFollowed() {
		var options = config.feature(LowHealthFeature.SPEC.id()).orElseThrow().options();
		assertEquals(30, options.integer(LowHealthFeature.THRESHOLD_KEY));
		options.set(LowHealthFeature.THRESHOLD_KEY, 80);
		assertEquals(50, options.integer(LowHealthFeature.THRESHOLD_KEY));
		options.set(LowHealthFeature.THRESHOLD_KEY, 1);
		assertEquals(15, options.integer(LowHealthFeature.THRESHOLD_KEY));
		options.set(LowHealthFeature.THRESHOLD_KEY, 50);
		feature.onState(clearing());
		health(40);
		health(19);
		assertEquals("Low health", alerts.title());
	}

	@Test
	void offIsSilent() {
		config.feature(LowHealthFeature.SPEC.id()).orElseThrow().setEnabled(false);
		feature.onState(clearing());
		health(40);
		health(5);
		assertNull(alerts.title());
		assertEquals(List.of(), sounds);
	}
}
