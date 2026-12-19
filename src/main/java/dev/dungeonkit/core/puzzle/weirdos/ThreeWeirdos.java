package dev.dungeonkit.core.puzzle.weirdos;

import dev.dungeonkit.core.text.Text;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Three Weirdos solver: reads the NPCs' chat lines ({@code [NPC] Name: statement}) and says whose chest has the reward.
 * The NPC saying one of {@link WeirdoStatements#REWARD_LINES} is the answer; one saying another known line is wrong,
 * and once the answer is known every other NPC is wrong too. Lines that are neither are ignored (other NPCs talk in dungeons too).
 *
 * <p>Pure state; the caller feeds only lines from inside an active run and calls {@link #reset()} between runs. The
 * puzzle ends on Hypixel's "PUZZLE SOLVED! ... wasn't fooled by X!" or "PUZZLE FAIL! ... was fooled by X!" line, or
 * when the caller sees it solved in the tab list ({@link #finish()}).
 */
public final class ThreeWeirdos {
	/** At most three NPCs in the room; a fourth speaker isn't a weirdo. */
	public static final int MAX = 3;

	private static final Pattern NPC_LINE = Pattern.compile("^\\[NPC\\] ([A-Za-z0-9_]{1,24}): (.+)$");
	private static final Pattern PUZZLE_END = Pattern.compile("^PUZZLE (?:SOLVED|FAIL)! .* fooled by [A-Za-z0-9_]+!.*$");

	/** One NPC heard so far. {@code correct} is true for the answer, false for a wrong chest. */
	public record Weirdo(String name, boolean correct) {}

	private final List<Weirdo> weirdos = new ArrayList<>(MAX);
	private final List<Weirdo> view = Collections.unmodifiableList(weirdos);
	private String answer;
	private boolean done;
	private int version;

	/**
	 * Feeds one chat line (raw or stripped). Returns the answer's name when this line revealed it, empty otherwise
	 * (including when it was already known).
	 */
	public Optional<String> onLine(String raw) {
		if (done) return Optional.empty();
		String line = Text.cleanLine(raw);
		if (PUZZLE_END.matcher(line).matches()) {
			finish();
			return Optional.empty();
		}
		Matcher m = NPC_LINE.matcher(line);
		if (!m.matches()) return Optional.empty();
		String name = m.group(1);
		WeirdoStatements.Kind kind = WeirdoStatements.classify(m.group(2));
		if (kind == WeirdoStatements.Kind.UNKNOWN) return Optional.empty();
		boolean reward = kind == WeirdoStatements.Kind.REWARD;
		if (reward && answer != null && !answer.equals(name)) return Optional.empty(); // keep the first answer
		int at = indexOf(name);
		if (at < 0) {
			if (weirdos.size() >= MAX) return Optional.empty();
			weirdos.add(new Weirdo(name, false));
			at = weirdos.size() - 1;
		}
		version++;
		if (!reward || answer != null) return Optional.empty();
		answer = name;
		weirdos.set(at, new Weirdo(name, true));
		return Optional.of(name);
	}

	/** The puzzle is over (solved or failed): nothing more to show. */
	public void finish() {
		if (done) return;
		done = true;
		version++;
	}

	public void reset() {
		if (weirdos.isEmpty() && answer == null && !done) return;
		weirdos.clear();
		answer = null;
		done = false;
		version++;
	}

	/** Whose chest has the reward, once its line was heard. */
	public Optional<String> answer() {
		return Optional.ofNullable(answer);
	}

	/** NPCs heard, in the order they first spoke; read-only view, changes with {@link #version()}. */
	public List<Weirdo> weirdos() {
		return view;
	}

	public boolean done() {
		return done;
	}

	/** Whether there is anything to show: an NPC was heard and the puzzle isn't over. */
	public boolean active() {
		return !done && !weirdos.isEmpty();
	}

	/** Bumps on every change, so a display can rebuild only when something moved. */
	public int version() {
		return version;
	}

	private int indexOf(String name) {
		for (int i = 0; i < weirdos.size(); i++) if (weirdos.get(i).name().equals(name)) return i;
		return -1;
	}
}
