package dev.dungeonkit.ui.clickgui;

/**
 * Where a ClickGUI panel was moved to, as fractions of the room it can move in (0 = left/top edge, 1 = right/bottom).
 * Fractions, not pixels: a GUI scale or window change resizes the screen in GUI
 * pixels (960x540 at scale 2 is 480x270 at scale 4), and a fraction keeps a panel in the same part of the screen and
 * always on it, where pixels from a larger screen would fall off a smaller one (docs/DESIGN.md "ClickGUI").
 */
public record PanelPlace(double fx, double fy) {
	public PanelPlace {
		fx = Double.isFinite(fx) ? Math.clamp(fx, 0, 1) : 0;
		fy = Double.isFinite(fy) ? Math.clamp(fy, 0, 1) : 0;
	}
}
