package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.deaths.DeathLog;
import dev.dungeonkit.core.splits.SplitBests;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import dev.dungeonkit.feature.crystals.MaxorCrystalsFeature;
import dev.dungeonkit.feature.kit.KitCheckFeature;
import dev.dungeonkit.feature.lineup.PartyLineupFeature;
import dev.dungeonkit.feature.puzzles.PuzzleStatusFeature;
import dev.dungeonkit.feature.roomsecrets.RoomSecretsFeature;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.sections.TerminalProgressFeature;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.feature.target.TargetCardFeature;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.feature.tictactoe.TicTacToeFeature;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import dev.dungeonkit.ui.UiPrefs;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.feature.livid.RealLividFeature;
import dev.dungeonkit.feature.dragons.DragonBoardFeature;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Mods start inside Minecraft's constructor, before the font exists. A feature that measures text while it is built
 * would stop the game from starting; its preview is measured when it is first shown.
 */
class StartWithoutFontTest {
	private static final UiPrefs UI = UiPrefs.fixed(false, false);
	private static final LongSupplier CLOCK = () -> 0;

	/** Every HUD element as a fresh install has it, in the order the mod registers them, with its text widths and palette. */
	static final List<BiFunction<ToIntFunction<String>, UiPrefs, HudElement>> MAKERS = List.of(
			(w, ui) -> new RunOverview(new Config(), () -> null, w, ui, CLOCK),
			(w, ui) -> new RunSplits(new Config(), new SplitBests(), () -> true, null, CLOCK, w, ui),
			(w, ui) -> new ScoreHud(new Config(), () -> null, null, CLOCK, w, ui),
			(w, ui) -> new TeammateHud(new Config(), () -> null, w, ui, CLOCK, new DeathLog(() -> null), () -> null, null),
			(w, ui) -> new PuzzleStatusFeature(new Config(), () -> null, w, ui, CLOCK),
			(w, ui) -> new ThreeWeirdosFeature(new Config(), () -> null, null, null, CLOCK, w, ui),
			(w, ui) -> new TicTacToeFeature(new Config(), () -> null, w, ui),
			(w, ui) -> new HigherOrLowerFeature(new Config(), () -> null, w, ui),
			(w, ui) -> new CreeperBeamFeature(new Config(), () -> null, w, ui, CLOCK),
			(w, ui) -> new StarredMobsFeature(new Config(), () -> null, w, ui, CLOCK),
			(w, ui) -> new RealLividFeature(new Config(), w, ui, CLOCK),
			(w, ui) -> new MaxorCrystalsFeature(new Config(), () -> null, null, null, CLOCK, w, ui),
			(w, ui) -> new TerminalProgressFeature(new Config(), CLOCK, w, ui),
			(w, ui) -> new DragonBoardFeature(new Config(), w, ui, CLOCK),
			(w, ui) -> new SecondLifeFeature(new Config(), null, null, null, CLOCK, w, ui),
			(w, ui) -> new RoomSecretsFeature(new Config(), () -> null, CLOCK, w),
			(w, ui) -> new PartyLineupFeature(new Config(), () -> null, () -> "", CLOCK, w, ui),
			(w, ui) -> new KitCheckFeature(new Config(), null, CLOCK, w, ui),
			(w, ui) -> new TargetCardFeature(new Config(), CLOCK, w, ui));

	static final List<Function<ToIntFunction<String>, HudElement>> ELEMENTS = MAKERS.stream()
			.<Function<ToIntFunction<String>, HudElement>>map(make -> w -> make.apply(w, UI)).toList();

	/** Every HUD element of a fresh install. */
	static List<HudElement> elements(ToIntFunction<String> width, UiPrefs ui) {
		return MAKERS.stream().map(make -> make.apply(width, ui)).toList();
	}

	@TestFactory
	List<DynamicTest> everyHudElementIsBuiltWithoutMeasuringText() {
		return ELEMENTS.stream().map(make -> {
			String name = make.apply(String::length).name();
			return DynamicTest.dynamicTest(name, () -> {
				boolean[] font = {false};
				HudElement e = make.apply(s -> {
					if (!font[0]) throw new NullPointerException("no font yet, measuring \"" + s + '"');
					return s.length() * 6;
				});
				font[0] = true;
				assertTrue(e.preview().width() > 0);
			});
		}).toList();
	}
}
