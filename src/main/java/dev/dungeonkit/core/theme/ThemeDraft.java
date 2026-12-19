package dev.dungeonkit.core.theme;

import dev.dungeonkit.core.theme.ThemeSpec.Background;
import dev.dungeonkit.core.theme.ThemeSpec.Corner;
import dev.dungeonkit.core.theme.ThemeSpec.Icons;
import dev.dungeonkit.core.theme.ThemeSpec.Motion;
import dev.dungeonkit.core.theme.ThemeSpec.PanelStyle;
import dev.dungeonkit.core.theme.ThemeSpec.Rule;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What one {@code theme.json} says, before its parent fills the rest in ({@link ThemeResolver}): every field is {@code null} where
 * the file doesn't set it (or set it wrongly, which {@link ThemeFile} reported).
 *
 * @param parent the id after {@code "extends"}, lower case; {@code null} means the default theme
 */
public record ThemeDraft(String id, String name, String description, String parent, PanelStyle panel, Corner corner,
		Rule rule, Boolean edge, Background background, Integer padX, Integer padY, Integer lineGap, Integer bigNumber, Motion motion,
		Icons icons, Map<ColourRole, Integer> colours, Map<String, Object> defaults) {

	public ThemeDraft {
		EnumMap<ColourRole, Integer> c = new EnumMap<>(ColourRole.class);
		c.putAll(colours);
		colours = Collections.unmodifiableMap(c);
		defaults = Collections.unmodifiableMap(new LinkedHashMap<>(defaults));
	}

	/** A draft that sets nothing: all from the parent. */
	public static ThemeDraft empty(String id, String parent) {
		return new ThemeDraft(id, null, null, parent, null, null, null, null, null, null, null, null, null, null, null,
				Map.of(), Map.of());
	}
}
