package dev.dungeonkit.feature.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.mobs.MobKind;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.target.BossHealth;
import dev.dungeonkit.core.target.Target;
import dev.dungeonkit.core.target.TargetKind;
import dev.dungeonkit.core.target.TargetTracker;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.ui.DotShape;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.TargetCard;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TargetCardFeatureTest {
	private final Config config = new Config();
	private final long[] clock = {1_000};
	private final boolean[] reduce = {false};
	private final TargetCardFeature card = new TargetCardFeature(config, () -> clock[0], s -> s.length() * 6, new UiPrefs() {
		@Override
		public boolean reduceMotion() {
			return reduce[0];
		}

		@Override
		public boolean colourblind() {
			return false;
		}
	});

	private static final DungeonState IN_RUN = new DungeonState(true, true, Optional.empty(), RunPhase.CLEARING,
			OptionalInt.of(30), OptionalInt.of(200), List.of(), Optional.empty(), OptionalInt.empty(), OptionalDouble.empty(),
			OptionalInt.empty(), OptionalInt.empty(), OptionalInt.of(3), List.of(), 0, false, false, false, Optional.empty(),
			Optional.empty(), OptionalInt.empty(), Optional.empty());

	private static final Target ZOMBIE = new Target(5, TargetKind.STARRED, "Zombie Commander", 600_000, 1_200_000);

	private FeatureSettings settings() {
		return config.feature(TargetCardFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void onByDefaultInRunInfo() {
		assertTrue(TargetCardFeature.SPEC.enabledByDefault());
		assertEquals(Category.RUN_INFO, TargetCardFeature.SPEC.category());
		assertTrue(card.floats());
	}

	@Test
	void previewIsAStarredMobWithItsBar() {
		Panel p = card.preview();
		assertEquals("Skeleton Master", p.title());
		assertEquals(2, p.rowCount());
		assertEquals("Starred", p.rowAt(0).label());
		assertEquals("512k/1.2M", p.rowAt(0).shownValue());
		assertEquals(DotShape.RING, p.rowAt(0).dotShape());
		assertTrue(p.rowAt(1).isBar());
		assertEquals(512_000 / 1_200_000.0, p.rowAt(1).barFill(), 1e-9);
	}

	@Test
	void nothingOutsideADungeon() {
		card.see(ZOMBIE);
		assertNull(card.live());
		assertFalse(card.active());
	}

	@Test
	void aSeenMobShowsThenLingersThenFades() {
		card.onState(IN_RUN);
		card.see(ZOMBIE);
		Panel p = card.live();
		assertNotNull(p);
		assertEquals("Zombie Commander", p.title());
		assertEquals(1f, card.opacity());
		card.see(null);
		clock[0] += TargetTracker.LINGER_MS + Theme.MOTION_EXIT_MS / 2;
		assertNotNull(card.live());
		assertTrue(card.opacity() < 1f && card.opacity() > 0f, "fading: " + card.opacity());
		clock[0] += Theme.MOTION_EXIT_MS;
		assertNull(card.live());
	}

	@Test
	void reduceMotionEndsItWithoutAFade() {
		reduce[0] = true;
		card.onState(IN_RUN);
		card.see(ZOMBIE);
		card.see(null);
		clock[0] += TargetTracker.LINGER_MS;
		assertNull(card.live());
	}

	@Test
	void leavingTheDungeonDropsItAtOnce() {
		card.onState(IN_RUN);
		card.see(ZOMBIE);
		card.onState(DungeonState.OUTSIDE);
		assertNull(card.live());
	}

	@Test
	void turnedOffShowsNothing() {
		card.onState(IN_RUN);
		card.see(ZOMBIE);
		settings().setEnabled(false);
		assertNull(card.live());
	}

	@Test
	void unknownHealthSaysWhyAndHasNoBar() {
		Panel p = new Panel(s -> s.length() * 6);
		TargetCardFeature.fill(p, new Target(1, TargetKind.FEL, "Fel", -1, -1));
		assertEquals(1, p.rowCount());
		assertEquals(TargetCardFeature.NO_HEALTH_TAG, p.rowAt(0).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).shownColour());
		assertEquals(DotShape.BAND, p.rowAt(0).dotShape());
	}

	@Test
	void healthWithoutMaxHasNoBar() {
		Panel p = new Panel(s -> s.length() * 6);
		TargetCardFeature.fill(p, new Target(1, TargetKind.MINIBOSS, "Shadow Assassin", 3_500_000, -1));
		assertEquals(1, p.rowCount());
		assertEquals("3.5M", p.rowAt(0).shownValue());
		assertEquals(StarredMobsFeature.colour(MobKind.MINIBOSS), p.rowAt(0).dot());
	}

	@Test
	void aDeadMobReadsZeroMuted() {
		Panel p = new Panel(s -> s.length() * 6);
		TargetCardFeature.fill(p, new Target(1, TargetKind.STARRED, "Zombie", 0, 100));
		assertEquals("0/100", p.rowAt(0).shownValue());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(0).shownColour());
	}

	@Test
	void teammateShowsClassAndLevelInTheClassColour() {
		Panel p = new Panel(s -> s.length() * 6);
		TargetCardFeature.fill(p, new Target(2, TargetKind.TEAMMATE, "Steve", -1, -1, "Mage 42", DungeonClass.MAGE));
		assertEquals("Mage 42", p.rowAt(0).label());
		assertEquals("", p.rowAt(0).shownValue(), "the tab list has no health: nothing to miss");
		assertEquals(Theme.CLASS_MAGE, p.rowAt(0).dot());
	}

	@Test
	void aDeadTeammateSaysSoWithoutAZero() {
		Panel p = new Panel(s -> s.length() * 6).card(new TargetCard(s -> s.length() * 6));
		TargetCardFeature.fill(p, new Target(2, TargetKind.TEAMMATE, "Steve", 0, -1, "Mage 42, dead", DungeonClass.MAGE));
		assertEquals("Mage 42, dead", p.rowAt(0).label());
		assertEquals("", p.rowAt(0).shownValue(), "their health was never known: dead is in the words, not a 0");
		assertEquals("Mage 42, dead", p.card().line(), "the card's line says it too");
	}

	@Test
	void teammatesCanBeLeftOut() {
		card.onState(IN_RUN);
		settings().options().set(TargetCardFeature.TEAMMATES_KEY, false);
		card.see(new Target(2, TargetKind.TEAMMATE, "Steve", -1, -1, "Mage 42", DungeonClass.MAGE));
		assertNull(card.live());
	}

	@Test
	void theCardHasTheNameAndTheHealthLeftInTheBar() {
		TargetCard c = card.preview().card();
		assertNotNull(c, "drawn as its own card");
		assertEquals("Skeleton Master", c.name());
		assertFalse(c.hasFace(), "a mob has no face");
		assertFalse(c.layout(Look.CRYPTLIGHT).hasPicture(), "and no picture in its place");
		assertEquals(512_000 / 1_200_000.0, c.fill(), 1e-9);
		assertEquals("512k", c.number(), "the bar's length is the maximum");
		assertEquals(StarredMobsFeature.colour(MobKind.STARRED), c.barColour());
	}

	@Test
	void aTeammatesCardHasTheirFaceAndClassInsteadOfABar() {
		TargetCard c = new TargetCard(s -> s.length() * 6);
		TargetCardFeature.card(c, new Target(-102, TargetKind.TEAMMATE, "Steve", -1, -1, "Mage 42", DungeonClass.MAGE));
		assertTrue(c.hasFace());
		assertEquals(-102, c.face(), "ids can be negative");
		assertFalse(c.hasBar());
		assertEquals("Mage 42", c.line());
		assertEquals(Theme.CLASS_MAGE, c.lineColour());
	}

	@Test
	void withoutAShareTheCardSaysTheHealthOrWhyThereIsNone() {
		TargetCard c = new TargetCard(s -> s.length() * 6);
		TargetCardFeature.card(c, new Target(3, TargetKind.MINIBOSS, "Shadow Assassin", 3_500_000, -1));
		assertEquals("3.5M", c.line());
		TargetCardFeature.card(c, new Target(4, TargetKind.FEL, "Fels", -1, -1));
		assertEquals(TargetCardFeature.NO_HEALTH_TAG, c.line());
		assertEquals(Theme.TEXT_MUTED, c.lineColour());
		TargetCardFeature.card(c, new Target(5, TargetKind.STARRED, "Zombie", 0, 100));
		assertEquals("0", c.number());
		assertEquals(Theme.TEXT_MUTED, c.numberColour(), "dead");
	}

	private static final Target MAXOR = BossHealth.of("Maxor", 0.5f, Optional.empty());

	@Test
	void theBossShowsWhileNothingElseIs() {
		card.onState(IN_RUN);
		card.see(null, MAXOR);
		assertEquals("Maxor", card.shown().name());
		assertEquals(TargetKind.BOSS, card.shown().kind());
		card.see(ZOMBIE, MAXOR);
		assertEquals("Zombie Commander", card.shown().name(), "a mob looked at wins");
	}

	@Test
	void bossesCanBeLeftOut() {
		card.onState(IN_RUN);
		settings().options().set(TargetCardFeature.BOSSES_KEY, false);
		assertFalse(card.bosses());
		card.see(null, MAXOR);
		assertNull(card.live(), "the boss bar alone gives no card");
		card.see(ZOMBIE, MAXOR);
		assertEquals("Zombie Commander", card.shown().name(), "a mob looked at still does");
	}

	@Test
	void bossesAreOnByDefault() {
		assertTrue(card.bosses(), "the number the boss bar doesn't show");
	}

	@Test
	void aMobLookedAwayFromLingersBeforeTheBossComesBack() {
		card.onState(IN_RUN);
		card.see(ZOMBIE, MAXOR);
		clock[0] += 1_000;
		card.see(null, MAXOR);
		assertEquals("Zombie Commander", card.shown().name());
		clock[0] += TargetTracker.LINGER_MS + Theme.MOTION_EXIT_MS;
		card.see(null, MAXOR);
		assertEquals("Maxor", card.shown().name());
	}

	@Test
	void aBossBarThatMovesUpdatesTheCard() {
		card.onState(IN_RUN);
		card.see(null, MAXOR);
		assertEquals("50M", card.live().card().number());
		card.see(null, BossHealth.of("Maxor", 0.25f, Optional.empty()));
		assertEquals("25M", card.live().card().number());
	}

	@Test
	void anUnchangedBossBarEachTickKeepsTheTargetAlreadyShown() {
		card.onState(IN_RUN);
		Target first = BossHealth.of("Maxor", 0.5f, Optional.empty());
		card.see(null, first);
		clock[0] += 50;
		card.see(null, BossHealth.of("Maxor", 0.5f, Optional.empty()));
		assertSame(first, card.shown(), "an equal target from the next tick doesn't replace it, so the card isn't refilled");
	}
}
