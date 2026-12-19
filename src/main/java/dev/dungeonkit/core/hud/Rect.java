package dev.dungeonkit.core.hud;

/** An on-screen rectangle in whole GUI pixels. */
public record Rect(int x, int y, int w, int h) {
	public int right() {
		return x + w;
	}

	public int bottom() {
		return y + h;
	}

	public int centreX() {
		return x + w / 2;
	}

	public int centreY() {
		return y + h / 2;
	}

	/** They share at least one pixel. */
	public boolean overlaps(Rect o) {
		return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
	}

	/** Half-open: the right and bottom edges are outside. */
	public boolean contains(double px, double py) {
		return px >= x && py >= y && px < x + w && py < y + h;
	}
}
