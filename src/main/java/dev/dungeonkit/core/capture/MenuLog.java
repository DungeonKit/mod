package dev.dungeonkit.core.capture;

import dev.dungeonkit.core.text.TimeFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The containers opened during a capture: what was in each, and what changed while it was open. {@link #look} compares
 * the slots once per tick and reads only those that changed.
 *
 * <p>The server fills a menu after it opened and may change several slots one after the other, so a state is kept once
 * nothing changed for a tick, or after {@link #MAX_WAIT_MS} of changes. A menu with nothing in it counts as not filled yet.
 */
final class MenuLog {
	static final int MAX_STATES = 20;
	static final int MAX_MENUS = 50;
	/** Some menus (Spirit Leap) open dozens of times a run. */
	static final int MAX_PER_TITLE = 5;
	/** Names and lore over all menus: the game stands still while the names are taken out of them. */
	static final int MAX_LINES = 20_000;
	private static final long MAX_WAIT_MS = 200;
	/** The server may open a terminal again after each click: within this time it is still the same one. */
	private static final long REOPEN_MS = 500;
	private static final long NEVER = -1;

	/** {@code item}: null when the slot became empty. */
	private record Change(int slot, MenuSlot item) {}

	private record State(long atMs, List<Change> changes) {}

	private static final class Menu {
		final String title;
		final int size;
		final List<State> states = new ArrayList<>();
		/** The slots as of the last state. */
		MenuSlot[] kept;
		int statesLeftOut;
		/** Over one of the limits: not looked at any more. */
		boolean dropped;

		Menu(String title, int size) {
			this.title = title;
			this.size = size;
			this.kept = new MenuSlot[size];
		}
	}

	private final long startMs;
	private final Consumer<String> names;
	/** Those with at least one state. */
	private final List<Menu> menus = new ArrayList<>();
	private int menusLeftOut;
	private int lines;

	/** The menu on screen, or the last one; null before the first. */
	private Menu current;
	private long lastSeenMs;
	// The window on screen. Nothing of the game's is held on to once it closes.
	private Object window;
	private Object[] stacks;
	private int[] counts;
	private MenuSlot[] slots;
	/** When the slots first differed from the last state, or {@link #NEVER}. */
	private long changedAt = NEVER;

	/** @param names told every player name the menus give away */
	MenuLog(long startMs, Consumer<String> names) {
		this.startMs = startMs;
		this.names = names;
	}

	int count() {
		return menus.size();
	}

	/** @param open the container on screen, or null */
	void look(CaptureMenu open, long nowMs) {
		if (open == null) {
			close();
			return;
		}
		if (open.menu() != window) {
			close();
			opened(open, nowMs);
		}
		lastSeenMs = nowMs;
		if (current.dropped) return;
		boolean moved = !open.carrying() && update(open);
		if (!filled() || Arrays.equals(slots, current.kept)) {
			changedAt = NEVER;
			return;
		}
		if (changedAt == NEVER) changedAt = nowMs;
		if (!moved || nowMs - changedAt >= MAX_WAIT_MS) keep();
	}

	/** The window is gone, or the capture ends: a change that was still waited on counts. */
	void close() {
		if (changedAt != NEVER) keep();
		window = null;
		stacks = null;
		slots = null;
	}

	private void opened(CaptureMenu open, long nowMs) {
		String title = open.title();
		int size = open.size();
		window = open.menu();
		stacks = new Object[size];
		counts = new int[size];
		slots = new MenuSlot[size];
		if (current != null && nowMs - lastSeenMs <= REOPEN_MS && current.size == size && current.title.equals(title)) return;
		current = new Menu(title, size);
	}

	/** Whether a slot holds something else than a tick ago. */
	private boolean update(CaptureMenu open) {
		boolean moved = false;
		for (int i = 0; i < slots.length; i++) {
			Object stack = open.stack(i);
			int count = open.count(i);
			if (stack == stacks[i] && count == counts[i]) continue;
			stacks[i] = stack;
			counts[i] = count;
			MenuSlot item = open.read(i);
			if (Objects.equals(item, slots[i])) continue;
			slots[i] = item;
			moved = true;
		}
		return moved;
	}

	private boolean filled() {
		for (MenuSlot s : slots) {
			if (s != null) return true;
		}
		return false;
	}

	private void keep() {
		long at = changedAt;
		changedAt = NEVER;
		List<Change> changes = new ArrayList<>();
		int more = 0;
		for (int i = 0; i < slots.length; i++) {
			if (Objects.equals(slots[i], current.kept[i])) continue;
			changes.add(new Change(i, slots[i]));
			if (slots[i] != null) more += 1 + slots[i].lore().size();
		}
		current.kept = slots.clone();
		boolean full = lines + more > MAX_LINES;
		if (current.states.isEmpty() && !admit(full)) return;
		if (full || current.states.size() >= MAX_STATES) {
			current.statesLeftOut++;
			return;
		}
		lines += more;
		for (Change c : changes) {
			if (c.item() == null) continue;
			MenuText.names(c.item().name(), names);
			MenuText.lore(c.item()).forEach(line -> MenuText.names(line, names));
		}
		current.states.add(new State(at - startMs, changes));
	}

	/** Takes the current menu into the list, unless there are enough. */
	private boolean admit(boolean full) {
		long sameTitle = menus.stream().filter(m -> m.title.equals(current.title)).count();
		if (full || menus.size() >= MAX_MENUS || sameTitle >= MAX_PER_TITLE) {
			current.dropped = true;
			menusLeftOut++;
			return false;
		}
		MenuText.names(current.title, names);
		menus.add(current);
		return true;
	}

	/** Adds {@code menu_<n>.txt} for each menu; {@code mask} takes the names out of a text. */
	void write(Map<String, List<String>> files, String header, UnaryOperator<String> mask) {
		// Filler panes and whole items come again and again, and taking names out is the slow part.
		Map<String, String> masked = new HashMap<>();
		UnaryOperator<String> text = raw -> masked.computeIfAbsent(raw, s -> mask.apply(s.replaceAll("\\R", " ")));
		for (int i = 0; i < menus.size(); i++) {
			List<String> file = new ArrayList<>();
			file.add(header);
			write(menus.get(i), file, text);
			if (i == menus.size() - 1 && menusLeftOut > 0) {
				file.add("# full: left out " + menusLeftOut + " other menu" + (menusLeftOut == 1 ? "" : "s"));
			}
			files.put("menu_" + (i + 1) + ".txt", file);
		}
	}

	/** Every line starts with a word that says what it is, so no item can pass for something else. */
	private static void write(Menu menu, List<String> file, UnaryOperator<String> text) {
		file.add("title " + text.apply(menu.title));
		file.add("slots " + menu.size);
		for (State state : menu.states) {
			file.add("state +" + TimeFormat.clock(state.atMs()));
			for (Change c : state.changes()) {
				MenuSlot item = c.item();
				if (item == null) {
					file.add("slot " + c.slot() + " empty");
					continue;
				}
				file.add("slot " + c.slot() + " " + item.itemId() + " " + item.count() + (item.glint() ? " glint" : "")
						+ (item.enchanted() ? " enchanted" : ""));
				file.add("name " + text.apply(item.name()));
				for (String line : MenuText.lore(item)) file.add("lore " + text.apply(line));
			}
		}
		if (menu.statesLeftOut > 0) {
			file.add("# full: left out " + menu.statesLeftOut + " later state" + (menu.statesLeftOut == 1 ? "" : "s"));
		}
	}
}
