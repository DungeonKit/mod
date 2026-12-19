package dev.dungeonkit.feature;

import static org.junit.jupiter.api.Assertions.*;

import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.feature.blood.BloodMobsFeature;
import dev.dungeonkit.feature.ultimate.UltimateMomentFeature;
import dev.dungeonkit.feature.alerts.RunAlertsFeature;
import dev.dungeonkit.feature.beforeboss.BeforeBossFeature;
import dev.dungeonkit.feature.classtags.ClassTagsFeature;
import dev.dungeonkit.feature.leap.LeapClassesFeature;
import dev.dungeonkit.feature.wanted.WantedItemsFeature;
import dev.dungeonkit.feature.briefing.LobbyBriefingFeature;
import dev.dungeonkit.feature.crystals.MaxorCrystalsFeature;
import dev.dungeonkit.feature.clickgui.ClickGuiSettings;
import dev.dungeonkit.feature.debuglog.DebugLogging;
import dev.dungeonkit.feature.kit.KitCheckFeature;
import dev.dungeonkit.feature.lineup.PartyLineupFeature;
import dev.dungeonkit.feature.puzzles.PuzzleFailsFeature;
import dev.dungeonkit.feature.puzzles.PuzzleStatusFeature;
import dev.dungeonkit.feature.roomsecrets.RoomSecretsFeature;
import dev.dungeonkit.feature.runoverview.RunOverview;
import dev.dungeonkit.feature.score.ScoreHud;
import dev.dungeonkit.feature.sections.TerminalProgressFeature;
import dev.dungeonkit.feature.lowhealth.LowHealthFeature;
import dev.dungeonkit.feature.secondlife.SecondLifeFeature;
import dev.dungeonkit.feature.splits.RunSplits;
import dev.dungeonkit.feature.teammates.TeammateHud;
import dev.dungeonkit.feature.blaze.HigherOrLowerFeature;
import dev.dungeonkit.feature.creeper.CreeperBeamFeature;
import dev.dungeonkit.feature.starred.StarredMobsFeature;
import dev.dungeonkit.feature.target.TargetCardFeature;
import dev.dungeonkit.feature.terminal.TerminalHelperFeature;
import dev.dungeonkit.feature.tictactoe.TicTacToeFeature;
import dev.dungeonkit.feature.weirdos.ThreeWeirdosFeature;
import dev.dungeonkit.feature.screens.ScreensSettings;
import dev.dungeonkit.feature.livid.RealLividFeature;
import dev.dungeonkit.feature.dragons.DragonBoardFeature;
import dev.dungeonkit.feature.arrows.ArrowAlignFeature;
import dev.dungeonkit.feature.openterminals.OpenTerminalsFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * docs/DESIGN.md "Wording" over every real setting: names in sentence case, descriptions one short sentence that starts
 * with a verb ("Shows …", "Plays …", "Alerts when …") and ends with a full stop, so the config screen, its search and
 * {@code /dk list} read as one product.
 */
public class SettingsWordingTest {
	public static final List<FeatureSpec> SPECS = List.of(ClickGuiSettings.SPEC, DebugLogging.SPEC, RunOverview.SPEC, BloodMobsFeature.SPEC,
			RunSplits.SPEC, ScoreHud.SPEC,
			TeammateHud.SPEC, RunAlertsFeature.SPEC, ThreeWeirdosFeature.SPEC, TicTacToeFeature.SPEC,
			HigherOrLowerFeature.SPEC, CreeperBeamFeature.SPEC, StarredMobsFeature.SPEC, TerminalHelperFeature.SPEC,
			MaxorCrystalsFeature.SPEC, RoomSecretsFeature.SPEC, BeforeBossFeature.SPEC, PuzzleStatusFeature.SPEC,
			SecondLifeFeature.SPEC, TerminalProgressFeature.SPEC, PartyLineupFeature.SPEC, KitCheckFeature.SPEC,
			ClassTagsFeature.SPEC, LowHealthFeature.SPEC, TargetCardFeature.SPEC, LeapClassesFeature.SPEC,
			WantedItemsFeature.SPEC, LobbyBriefingFeature.SPEC, ScreensSettings.SPEC, RealLividFeature.SPEC, DragonBoardFeature.SPEC,
			ArrowAlignFeature.SPEC, UltimateMomentFeature.SPEC, PuzzleFailsFeature.SPEC,
			OpenTerminalsFeature.SPEC);

	/** A new feature must be added to {@link #SPECS}; this counts the declarations in the source tree. */
	@Test
	void everyFeatureSpecIsChecked() throws IOException {
		long declared = 0;
		// Java declares "public static final FeatureSpec SPEC", Kotlin "val SPEC: FeatureSpec" in a companion.
		for (String root : List.of("src/main/java/dev/dungeonkit/feature", "src/main/kotlin/dev/dungeonkit/feature")) {
			if (!Files.isDirectory(Path.of(root))) continue;
			try (Stream<Path> files = Files.walk(Path.of(root))) {
				declared += files.filter(p -> p.toString().endsWith(".java") || p.toString().endsWith(".kt")).filter(p -> {
					try {
						String src = Files.readString(p);
						return src.contains("public static final FeatureSpec SPEC") || src.contains("val SPEC: FeatureSpec");
					} catch (IOException e) {
						throw new RuntimeException(e);
					}
				}).count();
			}
		}
		assertEquals(SPECS.size(), declared);
	}

	@Test
	void featureIdsAreUnique() {
		Set<String> ids = new HashSet<>();
		for (FeatureSpec s : SPECS) assertTrue(ids.add(s.id()), s.id());
	}

	@Test
	void namesAndDescriptionsFollowTheWordingRules() {
		for (FeatureSpec f : SPECS) {
			checkName(f.name());
			checkDescription(f.id(), f.description());
			for (OptionSpec<?> o : f.options()) {
				checkName(o.name());
				checkDescription(f.id() + "." + o.key(), o.description());
			}
		}
		Config config = new Config();
		for (OptionSpec<?> o : config.global().specs()) {
			checkName(o.name());
			checkDescription(o.key(), o.description());
		}
	}

	private static void checkName(String name) {
		assertFalse(name.isBlank());
		assertTrue(Character.isUpperCase(name.charAt(0)), "starts upper-case: " + name);
		assertFalse(name.length() > 3 && name.equals(name.toUpperCase(Locale.ROOT)), "not ALL CAPS: " + name);
		assertFalse(name.endsWith("."), "names have no full stop: " + name);
		assertTrue(name.length() <= 24, "short enough for a card title: " + name);
	}

	/**
	 * One term per thing: an alert is a "title" (always centred, so the word adds nothing), the editor is the
	 * "HUD editor", and an option names its colours instead of calling one "the wrong colour".
	 */
	static final List<String> AVOID = List.of("centred title", "Move HUD", "Edit HUD layout", "wrong colour", "!!");

	private static void checkDescription(String where, String d) {
		for (String a : AVOID) assertFalse(d.contains(a), where + ": say it the one way (\"" + a + "\"): " + d);
		assertTrue(d.endsWith("."), where + ": ends with a full stop: " + d);
		assertFalse(d.contains("!"), where + ": no exclamation marks: " + d);
		assertTrue(d.length() <= 120, where + ": one short sentence (" + d.length() + " chars)");
		String first = d.substring(0, d.indexOf(' '));
		assertTrue(Character.isUpperCase(first.charAt(0)) && first.endsWith("s"),
				where + ": starts with a verb like \"Shows\": " + d);
	}
}
