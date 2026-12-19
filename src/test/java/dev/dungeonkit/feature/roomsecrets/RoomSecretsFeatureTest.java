package dev.dungeonkit.feature.roomsecrets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoomSecretsFeatureTest {
	private static final DungeonState CLEARING = SplitStates.at(SplitStates.F7, RunPhase.CLEARING, 60, false, false);
	private static final DungeonState LOBBY = SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false);

	private final Config config = new Config();
	private final AtomicLong clock = new AtomicLong(1_000);
	private final AtomicInteger measures = new AtomicInteger();
	private final AtomicReference<DungeonState> state = new AtomicReference<>(DungeonState.OUTSIDE);
	private final RoomSecretsFeature feature = new RoomSecretsFeature(config, state::get, clock::get, s -> {
		measures.incrementAndGet();
		return s.length() * 6;
	});

	@BeforeEach
	void inARun() {
		to(CLEARING);
	}

	private void to(DungeonState s) {
		state.set(s);
		feature.onState(s);
	}

	private void bar(String secrets) {
		feature.onActionBar("1,234/1,234❤     " + secrets + "     567/890✎ Mana");
	}

	private Panel.Row count() {
		Panel p = feature.live();
		assertNotNull(p, "shown");
		assertEquals(0, p.rowCount());
		return p.hero();
	}

	@Test
	void showsTheCountOfTheRoomYouAreIn() {
		bar("3/5 Secrets");
		assertEquals("Room", feature.live().title());
		assertEquals("secrets", count().label());
		assertEquals("3/5", count().shownValue());
		assertEquals(Theme.TEXT_PRIMARY, count().shownColour());
		bar("0/2 Secrets");
		assertEquals("0/2", count().shownValue(), "the next room");
	}

	/** Gold is earned: a finished room. "5/5" says it without the colour, so colourblind mode needs no glyph. */
	@Test
	void aCompleteRoomTurnsGoldAndTheNextOneDoesNot() {
		bar("5/5 Secrets");
		assertEquals("5/5", count().shownValue());
		assertEquals(Theme.GOLD, count().shownColour());
		assertTrue(feature.live().gold());
		bar("4/5 Secrets");
		assertEquals(Theme.TEXT_PRIMARY, count().shownColour());
		assertFalse(feature.live().gold());
	}

	/** The unknown state: without a count there is no panel, so never a "0/0" or an old number. */
	@Test
	void hiddenUntilACountIsSeen() {
		assertNull(feature.live());
		feature.onActionBar("1,234/1,234❤     567/890✎ Mana");
		assertNull(feature.live());
	}

	@Test
	void hiddenOnceNoCountHasBeenSeenForTwoSeconds() {
		bar("3/5 Secrets");
		clock.addAndGet(1_500);
		feature.onActionBar("1,234/1,234❤");
		clock.addAndGet(499);
		assertEquals("3/5", count().shownValue(), "other texts in between don't hide it");
		clock.addAndGet(1);
		assertNull(feature.live());
		bar("3/5 Secrets");
		assertEquals("3/5", count().shownValue(), "back with the next count");
	}

	@Test
	void theSameCountAgainKeepsItUp() {
		bar("3/5 Secrets");
		clock.addAndGet(1_500);
		bar("3/5 Secrets");
		clock.addAndGet(1_500);
		assertEquals("3/5", count().shownValue());
	}

	@Test
	void aRoomWithoutSecretsHidesItAtOnce() {
		bar("3/5 Secrets");
		bar("0/0 Secrets");
		assertNull(feature.live());
	}

	@Test
	void hiddenOutsideDungeonsAndCountsThereAreNotKept() {
		to(DungeonState.OUTSIDE);
		bar("3/5 Secrets");
		assertNull(feature.live());
		to(CLEARING);
		assertNull(feature.live());
	}

	@Test
	void leavingTheDungeonHidesIt() {
		bar("3/5 Secrets");
		to(DungeonState.OUTSIDE);
		assertNull(feature.live());
		to(CLEARING);
		assertNull(feature.live(), "not the old room's count");
	}

	@Test
	void aWorldChangeHidesItEvenIfTheStateStillSaysDungeon() {
		bar("3/5 Secrets");
		feature.onWorldChange();
		assertNull(feature.live());
	}

	@Test
	void aRequeueHidesTheLastRunsRoom() {
		bar("3/5 Secrets");
		to(LOBBY);
		assertNull(feature.live());
	}

	@Test
	void nothingIsReadWhileTheFeatureIsOff() {
		config.feature(RoomSecretsFeature.SPEC.id()).orElseThrow().setEnabled(false);
		bar("3/5 Secrets");
		config.feature(RoomSecretsFeature.SPEC.id()).orElseThrow().setEnabled(true);
		assertNull(feature.live());
	}

	@Test
	void findingTheLastSecretMovesNothing() {
		bar("9/10 Secrets");
		int width = feature.live().width();
		bar("10/10 Secrets");
		assertEquals(width, feature.live().width());
	}

	@Test
	void theWidthStaysForTheRunAndStartsAgainInTheNext() {
		bar("3/5 Secrets");
		int narrow = feature.live().width();
		bar("10/12 Secrets");
		int wide = feature.live().width();
		assertTrue(wide > narrow);
		clock.addAndGet(RoomSecretsFeature.GONE_MS);
		assertNull(feature.live());
		bar("3/5 Secrets");
		assertEquals(wide, feature.live().width(), "still the same run");
		to(LOBBY);
		bar("3/5 Secrets");
		assertEquals(narrow, feature.live().width());
	}

	@Test
	void anUnchangedCountMeasuresNothing() {
		bar("3/5 Secrets");
		feature.live();
		int before = measures.get();
		for (int i = 0; i < 100; i++) {
			bar("3/5 Secrets");
			clock.addAndGet(50);
			feature.live();
		}
		assertEquals(before, measures.get());
	}

	@Test
	void thePreviewShowsASampleRoomOutsideARun() {
		to(DungeonState.OUTSIDE);
		Panel p = feature.preview();
		assertEquals("Room", p.title());
		assertEquals("3/5", p.hero().shownValue());
		assertTrue(p.width() > 0 && p.height() > 0, "laid out");
	}

	@Test
	void thePreviewIsNotTheLivePanel() {
		bar("1/2 Secrets");
		feature.live();
		assertEquals("3/5", feature.preview().hero().shownValue());
		assertEquals("1/2", count().shownValue());
	}
}
