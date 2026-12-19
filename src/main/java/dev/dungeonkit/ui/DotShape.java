package dev.dungeonkit.ui;

/**
 * The shape of a row's dot ({@link Panel.Row#dot}). Most dots are solid squares in a colour (a class, a lantern pair);
 * a dot that stands for something drawn in the world takes that drawing's shape, so a row and its mark match without
 * the colour (docs/DESIGN.md "World highlights").
 */
public enum DotShape {
	/** The whole square: a class, a pair, a filled box. */
	SOLID,
	/** Only the edge: an outlined box. */
	RING,
	/** The two sides and a bar across the middle: an outlined box with a band round it. */
	BAND
}
