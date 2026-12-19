package dev.dungeonkit.core.event;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * The "which entries does vanilla show, in what order" step of the sidebar and tab-list polls, kept free of Minecraft
 * types so it can be tested. The glue supplies accessors for its own entry type and a reusable scratch list, so a poll
 * whose text hasn't changed allocates nothing here.
 */
public final class PollSelect {
	/** Vanilla shows at most this many sidebar lines. */
	public static final int SIDEBAR_MAX_LINES = 15;
	/** Vanilla shows at most this many tab-list entries. */
	public static final int TAB_MAX_ENTRIES = 80;

	private PollSelect() {}

	/**
	 * The vanilla sidebar order: score descending, then owner name ignoring case. Ties on both keep insertion order
	 * (the sort is stable), as in vanilla.
	 */
	public static <T> Comparator<T> sidebarOrder(ToIntFunction<? super T> score, Function<? super T, String> owner) {
		Comparator<T> byScore = Comparator.comparingInt(score);
		return byScore.reversed().thenComparing(owner, String.CASE_INSENSITIVE_ORDER);
	}

	/**
	 * The vanilla tab-list order ({@code PlayerTabOverlay}'s comparator is private, so it is restated here): the
	 * server's own order descending, spectators last, team name, then profile name ignoring case.
	 */
	public static <T> Comparator<T> tabOrder(ToIntFunction<? super T> order, Predicate<? super T> spectator,
			Function<? super T, String> team, Function<? super T, String> name) {
		Comparator<T> byOrder = Comparator.comparingInt(t -> -order.applyAsInt(t));
		return byOrder.thenComparingInt(t -> spectator.test(t) ? 1 : 0).thenComparing(team)
				.thenComparing(name, String::compareToIgnoreCase);
	}

	/**
	 * Clears {@code out}, fills it with the entries of {@code all} that are not {@code hidden}, sorts it by
	 * {@code order} and trims it to {@code max}. Returns {@code out}.
	 */
	public static <T> List<T> top(Collection<? extends T> all, Predicate<? super T> hidden, Comparator<? super T> order,
			int max, List<T> out) {
		out.clear();
		for (T t : all) {
			if (!hidden.test(t)) out.add(t);
		}
		out.sort(order);
		while (out.size() > max) out.remove(out.size() - 1);
		return out;
	}
}
