package dev.dungeonkit.core.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Tiny synchronous event bus. Not thread-safe: subscribe and post from the client thread only.
 *
 * <p>A subscriber to type {@code T} receives every posted event that is an instance of {@code T}, so subscribing to
 * a sealed interface (e.g. {@code ChatEvent}) receives all of its records. Subscribers run in subscription order.
 * An exception (or a {@link LinkageError}, e.g. a missing Minecraft class) thrown by one subscriber never stops the
 * remaining subscribers. Only the <em>first</em> failure of each subscriber is reported to the error handler; later
 * ones are counted silently, so a listener that throws every frame doesn't flood the log. {@link #failureCount()}
 * gives the total for debug output.
 *
 * <p>Re-entrant posts (a subscriber posting while another post is being delivered) are delivered depth-first, before
 * the outer post moves on to its next subscriber. A subscriber added during a post receives the next post, not the
 * current one; one removed during a post is skipped for the rest of it.
 *
 * <p>{@link #post} does not allocate once the dispatch table for an event class is cached, so it is safe on the
 * render path.
 */
public final class EventBus {
	private final List<Entry<?>> entries = new ArrayList<>();
	private final Map<Class<?>, Entry<?>[]> dispatch = new HashMap<>();
	private final BiConsumer<Object, Throwable> onError;
	private int failures;

	/** @param onError called with (event, throwable) the first time each subscriber throws; must not throw itself */
	public EventBus(BiConsumer<Object, Throwable> onError) {
		this.onError = onError;
	}

	/** Subscribes {@code handler} to every event that is an instance of {@code type}. */
	public <E> Subscription subscribe(Class<E> type, Consumer<? super E> handler) {
		Entry<E> entry = new Entry<>(type, handler);
		entries.add(entry);
		dispatch.clear();
		return () -> {
			// Deactivate first so a post already in progress skips it, then drop it from future dispatch.
			entry.active = false;
			if (entries.remove(entry)) dispatch.clear();
		};
	}

	/** Delivers {@code event} to its subscribers, in subscription order. */
	public void post(Object event) {
		Entry<?>[] targets = dispatch.computeIfAbsent(event.getClass(), this::resolve);
		for (Entry<?> e : targets) {
			if (!e.active) continue;
			try {
				e.deliver(event);
			} catch (RuntimeException | LinkageError ex) {
				failures++;
				if (e.failures++ == 0) onError.accept(event, ex);
			}
		}
	}

	/** Number of live subscriptions (for tests and debug output). */
	public int subscriberCount() {
		return entries.size();
	}

	/** Subscriber failures since start, including the unreported repeats (for debug output). */
	public int failureCount() {
		return failures;
	}

	private Entry<?>[] resolve(Class<?> eventClass) {
		List<Entry<?>> out = new ArrayList<>();
		for (Entry<?> e : entries) {
			if (e.type.isAssignableFrom(eventClass)) out.add(e);
		}
		return out.toArray(new Entry<?>[0]);
	}

	/** Handle returned by {@link #subscribe}; {@link #close()} unsubscribes. Idempotent. */
	@FunctionalInterface
	public interface Subscription extends AutoCloseable {
		@Override
		void close();
	}

	private static final class Entry<E> {
		final Class<E> type;
		final Consumer<? super E> handler;
		boolean active = true;
		int failures;

		Entry(Class<E> type, Consumer<? super E> handler) {
			this.type = type;
			this.handler = handler;
		}

		void deliver(Object event) {
			handler.accept(type.cast(event));
		}
	}
}
