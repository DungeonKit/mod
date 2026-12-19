package dev.dungeonkit.core.splits;

import dev.dungeonkit.core.model.Floor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * {@code /dk bests reset}: forgets the bests of one floor or all, with one undo, like {@code /dk reset} for settings. Undo
 * puts the old times back where no faster one was set since.
 */
public final class BestsReset {
	private final SplitBests bests;
	private final Runnable onChange;
	private Map<String, SplitBests.Saved> undo = Map.of();

	/** @param onChange called after every change, to save the file and refresh what is on screen */
	public BestsReset(SplitBests bests, Runnable onChange) {
		this.bests = bests;
		this.onChange = onChange;
	}

	public SplitBests bests() {
		return bests;
	}

	/** Forgets the bests of {@code floors}. Returns false, and keeps the last undo, if there were none. */
	public boolean reset(List<Floor> floors) {
		Map<String, SplitBests.Saved> old = new TreeMap<>();
		for (Floor f : floors) {
			SplitBests.Saved saved = bests.saved(f);
			if (bests.clear(f)) old.put(f.code(), saved);
		}
		if (old.isEmpty()) return false;
		undo = old;
		onChange.run();
		return true;
	}

	public boolean canUndo() {
		return !undo.isEmpty();
	}

	/** Takes the last reset back. Returns the floors it was about; empty if there is nothing to undo. */
	public List<Floor> undo() {
		List<Floor> floors = new ArrayList<>();
		undo.forEach((code, saved) -> Floor.parse(code).ifPresent(f -> {
			bests.restore(f, saved);
			floors.add(f);
		}));
		undo = Map.of();
		if (!floors.isEmpty()) onChange.run();
		return floors;
	}
}
