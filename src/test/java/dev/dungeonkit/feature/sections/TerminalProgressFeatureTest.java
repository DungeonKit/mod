package dev.dungeonkit.feature.sections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.boss.GoldorGates;
import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.model.BossPhase;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.parse.ChatEvent;
import dev.dungeonkit.core.parse.ChatParser;
import dev.dungeonkit.core.splits.SplitStates;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Sigil;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.WorldHighlight;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TerminalProgressFeatureTest {
	private static final List<PartyMember> PARTY = List.of(
			new PartyMember("Steve", Optional.of(DungeonClass.MAGE), OptionalInt.of(42), false),
			new PartyMember("LongPlayerName", Optional.of(DungeonClass.HEALER), OptionalInt.of(38), false));

	private final Config config = new Config();
	private final AtomicLong clock = new AtomicLong(100_000);
	private final AtomicBoolean colourblind = new AtomicBoolean();
	private final AtomicInteger measures = new AtomicInteger();
	private final TerminalProgressFeature feature = new TerminalProgressFeature(config, clock::get, s -> {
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

	private static DungeonState state(BossPhase phase, List<PartyMember> party) {
		DungeonState s = SplitStates.boss(SplitStates.F7, 300, phase);
		return new DungeonState(s.inSkyblock(), s.inDungeon(), s.floor(), s.phase(), s.clearedPercent(),
				s.elapsedSeconds(), party, s.localClass(), s.secretsFound(), s.secretsPercent(), s.crypts(), s.deaths(),
				s.puzzleCount(), s.puzzles(), s.witherKeysPicked(), s.bloodKeyPicked(), s.bloodOpened(), s.bloodCleared(),
				s.boss(), s.bossPhase(), s.score(), s.scoreRank());
	}

	private void start() {
		feature.onState(state(BossPhase.STORM, PARTY));
		feature.onState(state(BossPhase.GOLDOR, PARTY));
	}

	/** The game's line as chat and as a subtitle; then the panel once everything has stopped moving. */
	private Panel say(String line) {
		clock.addAndGet(5_000);
		ChatParser.parse(line).ifPresent(feature::onChat);
		ChatParser.parseSubtitle(line).ifPresent(feature::onChat);
		return settled();
	}

	private Panel settled() {
		feature.live();
		clock.addAndGet(Theme.MOTION_MOVE_MS);
		return feature.live();
	}

	private void terminals(int from, int to, int total) {
		for (int i = from; i <= to; i++) say("Steve activated a terminal! (" + i + "/" + total + ")");
	}

	private FeatureSettings settings() {
		return config.feature(TerminalProgressFeature.SPEC.id()).orElseThrow();
	}

	private static List<String> rows(Panel p) {
		return java.util.stream.IntStream.range(0, p.rowCount()).mapToObj(p::rowAt)
				.map(r -> r.isBar() ? "bar" : r.label() + " " + r.shownValue()).toList();
	}

	@Test
	void specIsABossFeatureThatIsOn() {
		assertEquals(Category.BOSS, TerminalProgressFeature.SPEC.category());
		assertTrue(feature.enabled());
		settings().setEnabled(false);
		assertFalse(feature.enabled());
	}

	@Test
	void onlyShowsInGoldorsPhaseUntilTheCoreOpens() {
		assertNull(feature.live());
		feature.onState(state(BossPhase.STORM, PARTY));
		assertNull(feature.live());
		feature.onState(state(BossPhase.GOLDOR, PARTY));
		assertNotNull(feature.live());
		assertNull(say("The Core entrance is opening!"));
	}

	@Test
	void fromTheGamesLineToThePanel() {
		start();
		Panel p = settled();
		assertEquals("Terminals", p.title());
		assertEquals(Sigil.TERMINAL, p.sigil());
		assertEquals("0/7", p.status());
		assertEquals(List.of("bar"), rows(p));
		assertEquals(0, p.rowAt(0).barFill());

		p = say("§bSteve§a activated a terminal! (§c1§a/7)");
		assertEquals("1/7", p.status());
		assertEquals(Theme.TEXT_PRIMARY, p.statusColour());
		p = say("§6Notch§a completed a device! (§c2§a/7)");
		assertEquals(List.of("bar", "Notch Device", "Steve Terminal"), rows(p), "newest first, each once");
		assertEquals(2 / 7.0, p.rowAt(0).barFill(), 1e-6);
		assertEquals(Theme.ACCENT, p.rowAt(0).barColour());
		assertEquals(Theme.TEXT_MUTED, p.rowAt(1).dot(), "not in the tab list");
		assertEquals(Theme.CLASS_MAGE, p.rowAt(2).dot());
	}

	@Test
	void numberAndBarMoveTogether() {
		start();
		settled();
		clock.addAndGet(5_000);
		feature.live(); // it was on screen all the time
		feature.onChat(new ChatEvent.SectionTask("Steve", ChatEvent.TaskKind.LEVER, 4, 7));
		assertEquals(0, feature.live().rowAt(0).barFill(), 1e-6);
		assertEquals("0/7", feature.live().status());
		clock.addAndGet(Theme.MOTION_MOVE_MS / 2);
		double mid = feature.live().rowAt(0).barFill();
		assertTrue(mid > 0 && mid < 4 / 7.0, "half way: " + mid);
		assertEquals("4/7", settled().status());
	}

	@Test
	void onlyTheLastThreeTasksAreListed() {
		start();
		terminals(1, 3, 7);
		Panel p = say("LongPlayerName activated a lever! (4/7)");
		assertEquals(List.of("bar", "LongPla… Lever", "Steve Terminal", "Steve Terminal"), rows(p));
	}

	/** A long name is cut, so the panel is as wide with any party and fits between Score and Splits at GUI scale 4. */
	@Test
	void aLongNameIsCutToItsRoom() {
		assertEquals("Steve", TerminalProgressFeature.shown("Steve", s -> s.length() * 6));
		String cut = TerminalProgressFeature.shown("LongPlayerName", s -> s.length() * 6);
		assertEquals("LongPla…", cut);
		assertEquals(TerminalProgressFeature.NAME_PX, cut.length() * 6);
	}

	@Test
	void theGateTakesARowOnceEverythingIsDone() {
		start();
		terminals(1, 7, 7);
		Panel p = settled();
		int height = p.height();
		assertEquals("7/7", p.status());
		assertEquals(Theme.SUCCESS, p.statusColour());
		assertEquals(Theme.SUCCESS, p.rowAt(0).barColour());
		assertEquals(List.of("bar", "Gate Closed", "Steve Terminal", "Steve Terminal"), rows(p));
		assertEquals(Theme.WARNING, p.rowAt(1).shownColour());
		p = say("The gate will open in 5 seconds!");
		assertEquals("Gate Opening", rows(p).get(1));
		assertEquals(Theme.TEXT_PRIMARY, p.rowAt(1).shownColour());
		assertEquals(height, p.height());
		p = say("The gate has been destroyed!");
		assertEquals("0/8", p.status());
		assertEquals(List.of("bar"), rows(p));
	}

	@Test
	void theNextSectionShrinksThePanelGradually() {
		start();
		terminals(1, 7, 7);
		int tall = settled().height();
		clock.addAndGet(100);
		ChatParser.parse("The gate has been destroyed!").ifPresent(feature::onChat);
		assertEquals(tall, feature.live().height(), "the stone starts from where it is");
		clock.addAndGet(Theme.MOTION_MOVE_MS / 4);
		int mid = feature.live().height();
		int low = settled().height();
		assertTrue(low < mid && mid < tall, low + " < " + mid + " < " + tall);
	}

	@Test
	void unknownAfterJoiningPartWay() {
		feature.onState(state(BossPhase.GOLDOR, PARTY));
		Panel p = feature.live();
		assertEquals(Theme.UNKNOWN, p.status());
		assertEquals(Theme.TEXT_MUTED, p.statusColour());
		assertEquals(0, p.rowAt(0).barFill());
		assertEquals("5/7", say("Steve activated a terminal! (5/7)").status());
	}

	@Test
	void namesCanBeLeftOut() {
		start();
		terminals(1, 7, 7);
		int wide = settled().width();
		settings().options().set(TerminalProgressFeature.NAMES_KEY, false);
		Panel p = settled();
		assertEquals(List.of("bar", "Gate Closed"), rows(p));
		assertTrue(p.width() < wide, "no room kept for names");
		assertEquals("3/7", feature.preview().status());
		assertEquals(List.of("bar"), rows(feature.preview()));
	}

	@Test
	void widthIsReservedForThePartyFromTheStart() {
		start();
		int width = feature.live().width();
		assertEquals(width, say("LongPlayerName activated a terminal! (1/7)").width());
		terminals(2, 7, 7);
		assertEquals(width, settled().width());
		assertEquals(width, say("The gate will open in 5 seconds!").width());
	}

	@Test
	void aClassReadLaterFillsTheDot() {
		feature.onState(state(BossPhase.GOLDOR, List.of()));
		assertEquals(Theme.TEXT_MUTED, say("Steve activated a terminal! (1/7)").rowAt(1).dot());
		feature.onState(state(BossPhase.GOLDOR, PARTY));
		assertEquals(Theme.CLASS_MAGE, feature.live().rowAt(1).dot());
	}

	@Test
	void aNewRunKeepsNeitherClassesNorWidth() {
		start();
		int wide = settled().width();
		List<PartyMember> next = List.of(new PartyMember("Steve", Optional.empty(), OptionalInt.empty(), true));
		feature.onState(SplitStates.at(SplitStates.F7, RunPhase.LOBBY, null, false, false));
		assertNull(feature.live());
		feature.onState(state(BossPhase.STORM, next));
		feature.onState(state(BossPhase.GOLDOR, next));
		assertTrue(settled().width() < wide);
		assertEquals(Theme.TEXT_MUTED, say("Steve activated a terminal! (1/7)").rowAt(1).dot());
	}

	@Test
	void switchedOffItKeepsCounting() {
		settings().setEnabled(false);
		start();
		terminals(1, 2, 7);
		settings().setEnabled(true);
		assertEquals("2/7", feature.live().status());
	}

	@Test
	void colourblindSwapsTheColourOfDone() {
		start();
		terminals(1, 7, 7);
		settled();
		colourblind.set(true);
		Panel p = settled();
		assertEquals(Theme.SUCCESS_CB, p.statusColour());
		assertEquals(Theme.SUCCESS_CB, p.rowAt(0).barColour());
		assertEquals("7/7", p.status(), "the number says it without the colour");
	}

	@Test
	void unchangedFramesMeasureNothing() {
		start();
		terminals(1, 2, 7);
		settled();
		int before = measures.get();
		for (int i = 0; i < 100; i++) feature.live();
		assertEquals(before, measures.get());
	}

	@Test
	void previewIsASectionUnderWay() {
		Panel p = feature.preview();
		assertEquals("3/7", p.status());
		assertEquals(List.of("bar", "Dinnerb… Lever", "jeb_ Device", "Steve Terminal"), rows(p));
		assertEquals(Theme.CLASS_TANK, p.rowAt(1).dot());
	}

	@Test
	void outlinesTheStandingGateAfterTheLastTask() {
		start();
		feature.onGateBlock(feature.gateToRead(), GoldorGates.Reading.STANDING);
		assertTrue(feature.highlights().isEmpty(), "tasks open");
		terminals(1, 7, 7);
		feature.onGateBlock(feature.gateToRead(), GoldorGates.Reading.STANDING);
		List<WorldHighlight> boxes = feature.highlights();
		assertEquals(List.of(new WorldHighlight(95, 114, 122, 106, 134, 124, Theme.WARNING, 0)), boxes);
		assertSame(boxes, feature.highlights(), "the same list until something changes");
		settings().options().set(TerminalProgressFeature.OUTLINE_KEY, false);
		assertTrue(feature.highlights().isEmpty(), "option off");
		settings().options().set(TerminalProgressFeature.OUTLINE_KEY, true);
		assertEquals(boxes, feature.highlights());
		feature.onGateBlock(feature.gateToRead(), GoldorGates.Reading.GONE);
		assertTrue(feature.highlights().isEmpty(), "gone when it falls");
	}

	@Test
	void theOutlineAloneReadsTheBlockButLeavesTheSectionToTheLine() {
		settings().options().set(TerminalProgressFeature.GATE_BLOCKS_KEY, false);
		start();
		terminals(1, 7, 7);
		assertEquals(1, feature.gateToRead(), "the outline needs the block");
		feature.onGateBlock(1, GoldorGates.Reading.STANDING);
		assertFalse(feature.highlights().isEmpty());
		feature.onGateBlock(1, GoldorGates.Reading.GONE);
		assertTrue(feature.highlights().isEmpty(), "a fallen gate's outline goes");
		assertEquals("7/7", settled().status(), "without Gate from its blocks only the line ends the section");
		settings().options().set(TerminalProgressFeature.OUTLINE_KEY, false);
		assertEquals(0, feature.gateToRead(), "neither option: nothing read");
	}
}
