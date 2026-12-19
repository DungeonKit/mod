package dev.dungeonkit.feature.terminal;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.terminal.TerminalSlot;
import dev.dungeonkit.core.terminal.TerminalTitle;
import dev.dungeonkit.core.config.SetCommand;
import dev.dungeonkit.core.terminal.board.BoardAnimation;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.terminal.BoardFeedback;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardView;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.config.SlotSample;
import java.util.List;
import org.junit.jupiter.api.Test;

class TerminalHelperFeatureTest {
	private final Config config = new Config();
	private final TerminalHelperFeature feature = new TerminalHelperFeature(config);
	private static final TerminalTitle ORDER = TerminalTitle.parse("Click in order!").orElseThrow();

	private static TerminalSlot red(int index, int count) {
		return new TerminalSlot(index, "minecraft:red_stained_glass_pane", "", count, false);
	}

	private static final List<TerminalSlot> FOUR = List.of(red(10, 4), red(11, 2), red(12, 3), red(13, 5));

	private FeatureSettings settings() {
		return config.feature(TerminalHelperFeature.SPEC.id()).orElseThrow();
	}

	@Test
	void onByDefaultUnderBoss() {
		assertEquals(Category.BOSS, TerminalHelperFeature.SPEC.category());
		assertTrue(feature.enabled());
	}

	@Test
	void inOrderFillsTheNextPaneAndOnlyOutlinesTheOnesAfter() {
		List<SlotHighlight> h = feature.highlights(ORDER, FOUR, false);
		assertEquals(List.of(11, 12, 10), h.stream().map(SlotHighlight::slot).toList());
		assertEquals(List.of(true, false, false), h.stream().map(SlotHighlight::filled).toList());
		assertEquals(Theme.INFO, h.get(0).outline());
	}

	@Test
	void panesAheadOptionLimitsTheMarks() {
		settings().options().set(TerminalHelperFeature.AHEAD_KEY, 1);
		assertEquals(List.of(11), feature.highlights(ORDER, FOUR, false).stream().map(SlotHighlight::slot).toList());
	}

	@Test
	void everyPaneToCorrectIsAPrimaryMark() {
		TerminalTitle panes = TerminalTitle.parse("Correct all the panes!").orElseThrow();
		List<SlotHighlight> h = feature.highlights(panes, FOUR, false);
		assertEquals(4, h.size());
		assertTrue(h.stream().allMatch(SlotHighlight::filled));
	}

	private static final TerminalTitle SAME = TerminalTitle.parse("Change all to same color!").orElseThrow();

	private static TerminalSlot pane(int index, String colour) {
		return new TerminalSlot(index, "minecraft:" + colour + "_stained_glass_pane", "", 1, false);
	}

	private List<String> sameColourLabels(String... colours) {
		List<TerminalSlot> slots = new java.util.ArrayList<>();
		for (int i = 0; i < colours.length; i++) slots.add(pane(10 + i, colours[i]));
		return feature.highlights(SAME, slots, false).stream().map(h -> h.slot() + ":" + h.label()).toList();
	}

	@Test
	void sameColourLabelsEachPaneWithItsClicks() {
		assertEquals(List.of("12:-1", "13:1", "14:-2"), sameColourLabels("red", "red", "orange", "blue", "yellow"));
	}

	/** The marked panes' numbers in the config card's preview, "now" first. */
	private List<String> previewNumbers() {
		SlotSample s = feature.slotSamples().get(0);
		return s.marks().stream().map(h -> s.cells().get(h.slot()).count()).toList();
	}

	@Test
	void previewMarksTheLowestOpenPanesAndFollowsTheOption() {
		SlotSample s = feature.slotSamples().get(0);
		assertEquals(3, s.columns());
		assertEquals(3, s.rows());
		assertEquals(List.of("5", "6", "7"), previewNumbers(), "1 to 4 are already clicked");
		assertEquals(List.of(true, false, false), s.marks().stream().map(SlotHighlight::filled).toList());
		settings().options().set(TerminalHelperFeature.AHEAD_KEY, 1);
		assertEquals(List.of("5"), previewNumbers());
	}

	@Test
	void previewPanesAreNumberedOneToNineWithTheOneLeftBlankLikeVanilla() {
		List<String> counts = feature.slotSamples().get(0).cells().stream().map(SlotSample.Cell::count).toList();
		assertEquals(1, counts.stream().filter(java.util.Objects::isNull).count());
		assertEquals(List.of("2", "3", "4", "5", "6", "7", "8", "9"),
				counts.stream().filter(java.util.Objects::nonNull).sorted().toList());
	}

	@Test
	void previewKeepsItsMarksWhileTheFeatureIsOff() {
		settings().setEnabled(false);
		assertEquals(3, feature.slotSamples().get(0).marks().size());
	}

	@Test
	void theBoardPreviewIsClickInOrderThreePanesInWithTheCardsOptions() {
		dev.dungeonkit.ui.config.BoardSample b = feature.boardSample();
		assertEquals("3/10", b.board().progress());
		assertEquals(5, b.board().cols());
		assertEquals(2, b.board().rows());
		assertTrue(b.marks());
		assertEquals(1.5, b.size());
		settings().options().set(TerminalHelperFeature.MARKS_KEY, false);
		settings().options().set(TerminalHelperFeature.SIZE_KEY, 75);
		b = feature.boardSample();
		assertFalse(b.marks());
		assertEquals(0.75, b.size());
		assertEquals(b, feature.slotSamples().get(2).board());
	}

	private SlotSample sameColourSample() {
		List<SlotSample> all = feature.slotSamples();
		assertEquals(List.of("Click in order", "Same colour", "Terminal board"), all.stream().map(SlotSample::caption).toList());
		return all.get(1);
	}

	@Test
	void theSameColourPreviewShowsLeftAndRightClicksAndPanesThatAreDone() {
		SlotSample s = sameColourSample();
		assertEquals(9, s.cells().size());
		List<String> labels = s.marks().stream().map(SlotHighlight::label).toList();
		assertTrue(labels.containsAll(List.of("1", "2", "-1", "-2")), "every label a player can meet: " + labels);
		assertTrue(s.marks().size() < s.cells().size(), "a pane that is right already has no mark");
	}

	@Test
	void theSameColourPreviewIsMarkedLikeTheRealTerminal() {
		SlotSample s = sameColourSample();
		List<TerminalSlot> slots = new java.util.ArrayList<>();
		for (int i = 0; i < s.cells().size(); i++) slots.add(new TerminalSlot(i, s.cells().get(i).itemId(), "", 1, false));
		assertEquals(feature.highlights(SAME, slots, false), s.marks());
	}

	@Test
	void boardOptionsHaveTheirDefaultsAndFollowSet() {
		assertEquals(BoardLayout.DEFAULT_SIZE, feature.size());
		assertTrue(feature.marks());
		assertTrue(feature.hover());
		assertTrue(feature.clickSound());
		assertEquals(BoardAnimation.THEME, feature.animation());
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper size 250"));
		assertEquals(BoardLayout.MAX_SIZE, feature.size());
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper size 75"));
		assertEquals(BoardLayout.MIN_SIZE, feature.size());
		SetCommand.run(config, "terminal_helper size 300");
		assertEquals(BoardLayout.MAX_SIZE, feature.size(), "kept in range");
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper marks off"));
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper hover off"));
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper click_sound off"));
		assertInstanceOf(SetCommand.Changed.class, SetCommand.run(config, "terminal_helper animation off"));
		assertFalse(feature.marks() || feature.hover() || feature.clickSound());
		assertEquals(BoardAnimation.OFF, feature.animation());
	}

	@Test
	void theViewCarriesTheOptionsAndADangerEdge() {
		BoardFeedback feedback = new BoardFeedback();
		settings().options().set("marks", false);
		BoardView v = feature.view(Look.CRYPTLIGHT, UiPrefs.fixed(false, false), feedback, 42);
		assertFalse(v.marks());
		assertTrue(v.hover());
		assertSame(feedback, v.feedback());
		assertEquals(42, v.now());
		assertEquals(Look.CRYPTLIGHT.paint(Theme.DANGER), v.flash());
		assertEquals(Look.CRYPTLIGHT.paint(Theme.DANGER_CB), feature.view(Look.CRYPTLIGHT, UiPrefs.fixed(false, true),
				feedback, 0).flash());
		assertTrue(feature.animates(Look.CRYPTLIGHT, UiPrefs.fixed(false, false)));
		assertFalse(feature.animates(Look.CRYPTLIGHT, UiPrefs.fixed(true, false)));
		assertFalse(feature.animates(Look.COMPETITIVE, UiPrefs.fixed(false, false)));
	}
}
