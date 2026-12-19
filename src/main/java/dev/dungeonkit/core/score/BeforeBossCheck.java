package dev.dungeonkit.core.score;

import dev.dungeonkit.core.dungeon.DungeonState;
import dev.dungeonkit.core.dungeon.RunBoundary;
import dev.dungeonkit.core.dungeon.RunPhase;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What is still open for S+ at the moment blood is cleared, as one line: "Ice Fill, 4 secrets, 2 crypts". Once per run.
 * For S when S+ is out of reach ({@link RunGoal}). Nothing when the estimate has that rank already or S is out of reach
 * too, nor on the Entrance, whose boss is the Watcher himself.
 * The estimate counts the blood and boss room as done, but not the other rooms still open: such a run hears what is left.
 *
 * <p>One item for each kind, most points first, and never more than three: at GUI scale 4 the alert's line has no room for a
 * fourth. A failed puzzle is listed too ("Quiz failed"): an Architect's First Draft resets it. Feed every published state to
 * {@link #onState}, which starts over at run boundaries.
 */
public final class BeforeBossCheck {
	private record Item(String text, int worth) {}

	static final int MAX_ITEMS = 3;

	private final Predicate<MissingPoint.Kind> enabled;
	private DungeonState followed;
	private boolean done;

	/** @param enabled whether a kind is listed (read when blood is cleared) */
	public BeforeBossCheck(Predicate<MissingPoint.Kind> enabled) {
		this.enabled = enabled;
	}

	public void onState(DungeonState s) {
		if (s == null || !s.inDungeon()) {
			followed = null;
			done = false;
			return;
		}
		if (followed != null && RunBoundary.newRun(followed, s)) done = false;
		followed = s;
	}

	/**
	 * The line for {@code event} given the state after it was applied, or empty. A run whose moment passed with
	 * everything turned off is done too, so turning it on later doesn't bring it back.
	 */
	public Optional<String> onChat(ChatEvent event, DungeonState s) {
		if (!(event instanceof ChatEvent.BloodCleared) || done) return Optional.empty();
		if (s == null || !s.inDungeon() || s.phase() != RunPhase.CLEARING) return Optional.empty();
		done = true;
		int goal = RunGoal.of(s).threshold(); // with RunGoal.NONE every score is enough
		if (ScoreEstimate.of(s).total().orElse(0) >= goal) return Optional.empty();
		return line(MissingPoint.of(s));
	}

	/** {@code missing} as one line, with only the kinds that are on; empty if that leaves nothing. */
	public Optional<String> line(List<MissingPoint> missing) {
		List<Item> items = new ArrayList<>();
		for (MissingPoint.Kind kind : MissingPoint.Kind.values()) {
			List<MissingPoint> ofKind = missing.stream().filter(m -> m.kind() == kind).toList();
			if (ofKind.isEmpty() || !enabled.test(kind)) continue;
			items.add(new Item(text(kind, ofKind), ofKind.stream().mapToInt(MissingPoint::worth).sum()));
		}
		if (items.isEmpty()) return Optional.empty();
		items.sort(Comparator.comparingInt(Item::worth).reversed());
		return Optional.of(String.join(", ", items.stream().limit(MAX_ITEMS).map(Item::text).toList()));
	}

	/** "Ice Fill" ("Quiz failed") for a single puzzle with a name, otherwise how many. */
	private static String text(MissingPoint.Kind kind, List<MissingPoint> entries) {
		if (entries.size() == 1 && entries.getFirst().name().isPresent())
			return entries.getFirst().name().get() + (kind == MissingPoint.Kind.FAILED_PUZZLE ? " failed" : "");
		int count = entries.stream().mapToInt(MissingPoint::count).sum();
		String one = switch (kind) {
			case PUZZLE -> "puzzle";
			case FAILED_PUZZLE -> "failed puzzle";
			case SECRETS -> "secret";
			case CRYPTS -> "crypt";
		};
		return count + " " + one + (count == 1 ? "" : "s");
	}
}
