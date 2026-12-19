package dev.dungeonkit.feature.classtags;

import dev.dungeonkit.core.config.Category;
import dev.dungeonkit.core.config.Config;
import dev.dungeonkit.core.config.FeatureSettings;
import dev.dungeonkit.core.config.FeatureSpec;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.model.DungeonClass;
import dev.dungeonkit.core.model.PartyMember;
import dev.dungeonkit.core.party.SeenTeammates.Teammate;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.WorldLabel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * "Teammate class tags": in the boss fight a label over each living teammate with the letter of their class, in its colour.
 * The classes come from the tab list, the places from {@code mc.TeammateScanner}. Hidden behind blocks, so it shows nobody the
 * player couldn't see. No tag for yourself, the dead, and those whose class isn't known.
 */
public final class ClassTagsFeature {
	/** When the tags are up. */
	enum Show { BOSS_ONLY, ALWAYS }

	static final String SHOW_KEY = "show", FULL_NAME_KEY = "full_name";
	private static final OptionSpec<Show> SHOW =
			OptionSpec.choice(SHOW_KEY, "Show", "Sets whether the tags are up only in the boss fight or all through a dungeon.", Show.BOSS_ONLY);
	public static final FeatureSpec SPEC = FeatureSpec.of("class_tags", "Teammate class tags",
			"Shows the first letter of their class over each living teammate in the boss fight.", Category.BOSS, true,
			SHOW,
			OptionSpec.bool(FULL_NAME_KEY, "Full class name", "Writes the whole word over them, like Healer instead of H.", false));

	private final FeatureSettings settings;
	private final Supplier<String> localPlayer;
	private DungeonState state = DungeonState.OUTSIDE;
	private List<PartyMember> party = List.of();
	private final Map<String, DungeonClass> tagged = new HashMap<>();
	private List<Teammate> seen = List.of();
	private boolean scoreLine;
	/** What {@link #labels} was made from. */
	private List<Teammate> builtFrom = List.of();
	private boolean builtFull, builtScoreLine;
	private List<WorldLabel> labels = List.of();

	/** @param localPlayer the player's own username */
	public ClassTagsFeature(Config config, Supplier<String> localPlayer) {
		this.settings = config.register(SPEC);
		this.localPlayer = localPlayer;
	}

	/** Every state the tracker publishes. */
	public void onState(DungeonState s) {
		state = s;
		if (s.party().equals(party)) return;
		party = s.party();
		tagged.clear();
		String you = localPlayer.get();
		for (PartyMember m : party) {
			if (!m.dead() && m.dungeonClass().isPresent() && !m.name().equals(you)) tagged.put(m.name(), m.dungeonClass().get());
		}
	}

	/** Whether anybody can have a tag now. Outside a dungeon there is no party. */
	public boolean active() {
		return settings.enabled() && !tagged.isEmpty()
				&& (state.inBoss() || settings.options().choice(SHOW_KEY, Show.class) == Show.ALWAYS);
	}

	/** The class to write over the player called {@code name}; {@code null} for no tag. */
	public DungeonClass classOf(String name) {
		return tagged.get(name);
	}

	/**
	 * Who is loaded and where; the same list while nothing changed.
	 *
	 * @param scoreLine whether the game shows a score under names, which moves the names up by a line
	 */
	public void onTeammates(List<Teammate> seen, boolean scoreLine) {
		this.seen = seen;
		this.scoreLine = scoreLine;
	}

	/** The same list until something changes. */
	public List<WorldLabel> labels() {
		if (!active()) return List.of();
		boolean full = settings.options().bool(FULL_NAME_KEY);
		if (seen != builtFrom || full != builtFull || scoreLine != builtScoreLine) {
			builtFrom = seen;
			builtFull = full;
			builtScoreLine = scoreLine;
			List<WorldLabel> out = new ArrayList<>(seen.size());
			for (Teammate t : seen) {
				DungeonClass c = t.dungeonClass();
				out.add(WorldLabel.overName(full ? c.displayName() : c.letter(), t.x(), t.y(), t.z(), t.height(), scoreLine,
						Theme.classColour(c)).from(t.prevX(), t.prevY(), t.prevZ(), t.x(), t.y(), t.z()));
			}
			labels = List.copyOf(out);
		}
		return labels;
	}
}
