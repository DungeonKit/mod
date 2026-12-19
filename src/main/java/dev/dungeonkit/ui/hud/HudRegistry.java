package dev.dungeonkit.ui.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Every HUD element, in registration (= draw) order: later elements draw on top. Client thread only. */
public final class HudRegistry {
	private final List<HudElement> elements = new ArrayList<>();

	public <T extends HudElement> T register(T element) {
		if (!element.id().matches("[a-z][a-z0-9_]*")) {
			throw new IllegalArgumentException("HUD element id must be lower_snake_case: " + element.id());
		}
		if (get(element.id()).isPresent()) throw new IllegalArgumentException("HUD element registered twice: " + element.id());
		elements.add(element);
		return element;
	}

	public List<HudElement> all() {
		return Collections.unmodifiableList(elements);
	}

	public Optional<HudElement> get(String id) {
		for (HudElement e : elements) {
			if (e.id().equals(id)) return Optional.of(e);
		}
		return Optional.empty();
	}
}
