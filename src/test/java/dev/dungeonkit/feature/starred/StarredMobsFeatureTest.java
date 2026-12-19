package dev.dungeonkit.feature.starred;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.mobs.MobCounts;
import dev.dungeonkit.core.mobs.MobKind;
import dev.dungeonkit.core.mobs.StarredMob;
import dev.dungeonkit.ui.DotShape;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class StarredMobsFeatureTest {
	private final Config config = new Config();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final StarredMobsFeature feature = new StarredMobsFeature(config, state::get, s -> s.length() * 6,
			new UiPrefs() {
				@Override
				public boolean reduceMotion() {
					return false;
				}

				@Override
				public boolean colourblind() {
					return false;
				}
			});

	private static DungeonState phase(RunPhase p) {
		return new DungeonState(true, true, Optional.empty(), p, OptionalInt.of(30), OptionalInt.of(200), List.of(),
				Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(), OptionalInt.empty(), OptionalInt.empty(),
				OptionalInt.of(3), List.of(), 0, false, false, false, Optional.empty(),
				Optional.empty(), OptionalInt.empty(),
				Optional.empty());
	}

	private void feed(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	private FeatureSettings settings() {
		return config.feature(StarredMobsFeature.SPEC.id()).orElseThrow();
	}

	private static StarredMob mob(int id, MobKind k, double x) {
		return new StarredMob(id, k, x, 70, 0, 0.6, 1.95);
	}

	private static final List<StarredMob> ROOM = List.of(mob(1, MobKind.STARRED, 0), mob(2, MobKind.STARRED, 3),
			mob(3, MobKind.FEL, 6), mob(4, MobKind.MINIBOSS, 9));

	@Test
	void specIsOnInRunInfoInTheColumn() {
		assertTrue(StarredMobsFeature.SPEC.enabledByDefault());
		assertEquals(Category.RUN_INFO, StarredMobsFeature.SPEC.category());
		assertSame(HudStack.COLUMN, feature.defaultPosition());
	}

	@Test
	void hiddenOutsideLobbyAndBoss() {
		assertNull(feature.live());
		assertFalse(feature.active());
		feed(phase(RunPhase.LOBBY));
		assertNull(feature.live());
		assertFalse(feature.scanDue(1));
		feed(phase(RunPhase.BOSS));
		assertNull(feature.live());
		assertFalse(feature.scanDue(1));
	}

	@Test
	void unknownBeforeTheFirstScan() {
		feed(phase(RunPhase.CLEARING));
		Panel p = feature.live();
		assertNotNull(p);
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(3, p.rowCount());
	}

	@Test
	void countsAndHighlightsWhatIsInSight() {
		feed(phase(RunPhase.CLEARING));
		assertTrue(feature.scanDue(1));
		feature.scan(1, ROOM);
		assertEquals(new MobCounts(2, 1, 1), feature.counts());
		Panel p = feature.live();
		assertEquals("4", p.status());
		assertEquals("2", p.rowAt(0).shownValue());
		assertEquals("1", p.rowAt(1).shownValue());
		assertEquals("1", p.rowAt(2).shownValue());
		assertEquals(StarredMobsFeature.colour(MobKind.STARRED), p.rowAt(0).dot());
		assertEquals(DotShape.RING, p.rowAt(0).dotShape(), "the dot has the shape of the box: hollow");
		assertEquals(DotShape.BAND, p.rowAt(1).dotShape(), "an outline with a band");
		assertEquals(DotShape.SOLID, p.rowAt(2).dotShape(), "filled");
		List<WorldHighlight> h = feature.highlights();
		assertEquals(5, h.size(), "one box per mob, plus the Fel's band");
		assertFalse(h.get(0).filled());
		assertEquals(Theme.INFO, h.get(0).outline());
		assertEquals(Theme.CLASS_HEALER, h.get(2).outline());
		assertEquals(h.get(2).band(), h.get(3));
		assertTrue(h.get(4).filled(), "minibosses use the primary style");
		assertEquals(Theme.WARNING, h.get(4).outline());
		assertSame(h, feature.highlights(), "same list until something moves");
	}

	@Test
	void rescansAtMostEveryTenTicks() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(100, ROOM);
		assertFalse(feature.scanDue(105));
		assertTrue(feature.scanDue(110));
		assertTrue(feature.scanDue(5), "tick counter went back: scan");
	}

	@Test
	void movingRebuildsBoxesButNotCounts() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, ROOM);
		List<WorldHighlight> before = feature.highlights();
		feature.move(List.of(mob(1, MobKind.STARRED, 0.5), mob(2, MobKind.STARRED, 3), mob(3, MobKind.FEL, 6),
				mob(4, MobKind.MINIBOSS, 9)));
		List<WorldHighlight> after = feature.highlights();
		assertNotEquals(before, after);
		assertEquals(0.5 - 0.3, after.get(0).minX(), 1e-9);
		assertEquals(new MobCounts(2, 1, 1), feature.counts());
	}

	@Test
	void aDeadMobDropsOutOfTheCount() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, ROOM);
		feature.move(ROOM.subList(1, 4));
		assertEquals(new MobCounts(1, 1, 1), feature.counts());
		assertEquals("3", feature.live().status());
	}

	@Test
	void leavingClearingForgets() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, ROOM);
		feed(phase(RunPhase.BOSS));
		assertTrue(feature.highlights().isEmpty());
		assertEquals(MobCounts.NONE, feature.counts());
		feed(phase(RunPhase.CLEARING));
		assertEquals(Theme.UNKNOWN, feature.live().status());
	}

	@Test
	void offHidesEverything() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, ROOM);
		settings().setEnabled(false);
		assertNull(feature.live());
		assertTrue(feature.highlights().isEmpty());
		assertFalse(feature.active());
	}

	@Test
	void withoutTheMobsPanelTheBoxesStay() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, ROOM);
		assertNotNull(feature.live());
		settings().options().set(StarredMobsFeature.PANEL_KEY, false);
		assertNull(feature.live());
		assertFalse(feature.enabled(), "the panel is off in the HUD editor");
		assertEquals(5, feature.highlights().size());
		assertTrue(feature.active(), "still scanning for the boxes");
		settings().options().set(StarredMobsFeature.PANEL_KEY, true);
		assertEquals("4", feature.live().status());
	}

	@Test
	void kindsSwitchedOffReadOffAndAreNotWanted() {
		feed(phase(RunPhase.CLEARING));
		assertTrue(feature.wants(MobKind.FEL));
		settings().options().set("fels", false);
		settings().options().set("minibosses", false);
		assertTrue(feature.wants(MobKind.STARRED));
		assertFalse(feature.wants(MobKind.FEL));
		assertFalse(feature.wants(MobKind.MINIBOSS));
		feature.scan(1, ROOM.subList(0, 2));
		Panel p = feature.live();
		assertEquals(StarredMobsFeature.OFF, p.rowAt(1).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(1).shownColour());
		assertEquals(StarredMobsFeature.OFF, p.rowAt(2).shownValue());
		assertEquals(3, p.rowCount());
	}

	@Test
	void previewShowsARealisticRoom() {
		Panel p = feature.preview();
		assertEquals("Mobs", p.title());
		assertEquals("6", p.status());
		assertEquals(3, p.rowCount());
	}

	@Test
	void kindColoursAreDistinctAndNeverVerdicts() {
		for (MobKind k : MobKind.values()) {
			int c = StarredMobsFeature.colour(k);
			assertNotEquals(Theme.SUCCESS, c);
			assertNotEquals(Theme.DANGER, c);
		}
		assertEquals(3, java.util.Arrays.stream(MobKind.values()).mapToInt(StarredMobsFeature::colour).distinct()
				.count());
	}

	@Test
	void kindsDifferByShapeNotOnlyColour() {
		List<String> shapes = java.util.Arrays.stream(MobKind.values()).map(k -> {
			List<WorldHighlight> h = StarredMobsFeature.highlights(List.of(mob(1, k, 0)));
			return h.size() + (h.get(0).filled() ? " filled" : " outline");
		}).distinct().toList();
		assertEquals(MobKind.values().length, shapes.size(), shapes.toString());
	}

	@Test
	void boxesCarryTheMobsMotionSoTheyGlide() {
		feed(phase(RunPhase.CLEARING));
		feature.scan(1, List.of(new StarredMob(1, MobKind.STARRED, 1, 70, 0, 0.6, 1.95, 0.75, 70, 0.1)));
		WorldHighlight h = feature.highlights().get(0);
		assertTrue(h.moving());
		assertEquals(0.25, h.dx(), 1e-9);
		assertEquals(0, h.dy());
		assertEquals(-0.1, h.dz(), 1e-9);
		feature.move(List.of(new StarredMob(1, MobKind.STARRED, 1, 70, 0, 0.6, 1.95)));
		assertFalse(feature.highlights().get(0).moving(), "stopped: the glide ends");
	}
}
