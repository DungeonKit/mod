package dev.dungeonkit.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.dungeonkit.core.event.EventBus;
import dev.dungeonkit.core.event.TickEvent;
import dev.dungeonkit.core.parse.ChatEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventBusTest {
	private final List<String> log = new ArrayList<>();
	private final List<Throwable> errors = new ArrayList<>();
	private final EventBus bus = new EventBus((event, ex) -> errors.add(ex));

	@Test
	void subscribersRunInSubscriptionOrder() {
		bus.subscribe(String.class, s -> log.add("a:" + s));
		bus.subscribe(String.class, s -> log.add("b:" + s));
		bus.subscribe(String.class, s -> log.add("c:" + s));
		bus.post("x");
		assertEquals(List.of("a:x", "b:x", "c:x"), log);
	}

	@Test
	void onlyMatchingTypesAreDelivered() {
		bus.subscribe(String.class, s -> log.add("string"));
		bus.subscribe(Integer.class, i -> log.add("int"));
		bus.post(5);
		assertEquals(List.of("int"), log);
	}

	@Test
	void supertypeSubscribersReceiveSubtypes() {
		bus.subscribe(ChatEvent.class, e -> log.add("any:" + e.getClass().getSimpleName()));
		bus.subscribe(ChatEvent.BloodOpened.class, e -> log.add("blood"));
		bus.post(new ChatEvent.BloodOpened());
		bus.post(new ChatEvent.RunStarted());
		assertEquals(List.of("any:BloodOpened", "blood", "any:RunStarted"), log);
	}

	@Test
	void unsubscribeStopsDelivery() {
		EventBus.Subscription sub = bus.subscribe(String.class, s -> log.add("a"));
		bus.subscribe(String.class, s -> log.add("b"));
		bus.post("1");
		sub.close();
		sub.close(); // idempotent
		bus.post("2");
		assertEquals(List.of("a", "b", "b"), log);
		assertEquals(1, bus.subscriberCount());
	}

	@Test
	void unsubscribeDuringDispatchSkipsTheRemovedSubscriber() {
		EventBus.Subscription[] later = new EventBus.Subscription[1];
		bus.subscribe(String.class, s -> {
			log.add("first");
			later[0].close();
		});
		later[0] = bus.subscribe(String.class, s -> log.add("second"));
		bus.post("x");
		assertEquals(List.of("first"), log);
	}

	@Test
	void subscribeAfterFirstPostIsPickedUp() {
		bus.post("before");
		bus.subscribe(String.class, log::add);
		bus.post("after");
		assertEquals(List.of("after"), log);
	}

	@Test
	void exceptionInOneSubscriberDoesNotStopTheOthers() {
		RuntimeException boom = new IllegalStateException("boom");
		bus.subscribe(String.class, s -> log.add("a"));
		bus.subscribe(String.class, s -> {
			throw boom;
		});
		bus.subscribe(String.class, s -> log.add("c"));
		bus.post("x");
		assertEquals(List.of("a", "c"), log);
		assertEquals(1, errors.size());
		assertSame(boom, errors.get(0));
	}

	@Test
	void reusableTickEventCounts() {
		TickEvent tick = new TickEvent();
		List<Long> seen = new ArrayList<>();
		bus.subscribe(TickEvent.class, t -> seen.add(t.tick()));
		bus.post(tick.advance());
		bus.post(tick.advance());
		assertEquals(List.of(1L, 2L), seen);
	}

	@Test
	void repeatedFailuresOfOneSubscriberAreReportedOnceButCounted() {
		bus.subscribe(String.class, s -> {
			throw new IllegalStateException("every frame");
		});
		bus.subscribe(String.class, s -> log.add(s));
		for (int i = 0; i < 100; i++) bus.post("f" + i);
		assertEquals(1, errors.size(), "a listener that throws every frame must not flood the log");
		assertEquals(100, bus.failureCount());
		assertEquals(100, log.size(), "the healthy subscriber still ran every time");
	}

	@Test
	void eachFailingSubscriberIsReportedOnce() {
		bus.subscribe(String.class, s -> {
			throw new IllegalStateException("a");
		});
		bus.subscribe(Object.class, s -> {
			throw new IllegalArgumentException("b");
		});
		bus.post("x");
		bus.post("y");
		assertEquals(2, errors.size());
		assertEquals("a", errors.get(0).getMessage());
		assertEquals("b", errors.get(1).getMessage());
		assertEquals(4, bus.failureCount());
	}

	@Test
	void linkageErrorIsContainedLikeAnException() {
		// e.g. a feature touching a Minecraft class that moved between versions
		bus.subscribe(String.class, s -> {
			throw new NoClassDefFoundError("net/minecraft/Gone");
		});
		bus.subscribe(String.class, log::add);
		bus.post("x");
		assertEquals(List.of("x"), log);
		assertEquals(1, errors.size());
		assertEquals(NoClassDefFoundError.class, errors.get(0).getClass());
	}

	@Test
	void otherErrorsAreNotSwallowed() {
		bus.subscribe(String.class, s -> {
			throw new AssertionError("fatal");
		});
		org.junit.jupiter.api.Assertions.assertThrows(AssertionError.class, () -> bus.post("x"));
	}

	@Test
	void reentrantPostIsDeliveredDepthFirst() {
		bus.subscribe(String.class, s -> {
			log.add("a:" + s);
			if (s.equals("outer")) bus.post(7);
		});
		bus.subscribe(Integer.class, i -> log.add("int:" + i));
		bus.subscribe(String.class, s -> log.add("b:" + s));
		bus.post("outer");
		assertEquals(List.of("a:outer", "int:7", "b:outer"), log);
	}

	@Test
	void reentrantPostOfTheSameTypeReachesEverySubscriberOnce() {
		bus.subscribe(String.class, s -> {
			log.add("a:" + s);
			if (s.equals("outer")) bus.post("inner");
		});
		bus.subscribe(String.class, s -> log.add("b:" + s));
		bus.post("outer");
		assertEquals(List.of("a:outer", "a:inner", "b:inner", "b:outer"), log);
	}

	@Test
	void subscriberAddedDuringDispatchGetsTheNextPostOnly() {
		bus.subscribe(String.class, s -> {
			log.add("first:" + s);
			if (s.equals("1")) bus.subscribe(String.class, t -> log.add("late:" + t));
		});
		bus.subscribe(String.class, s -> log.add("second:" + s));
		bus.post("1");
		bus.post("2");
		assertEquals(List.of("first:1", "second:1", "first:2", "second:2", "late:2"), log);
		assertEquals(0, errors.size());
	}
}
