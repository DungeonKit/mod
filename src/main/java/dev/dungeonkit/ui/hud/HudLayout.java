package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.ToastSpots;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import java.util.Arrays;
import java.util.List;

/**
 * Where the live HUD draws each element this frame: moved ones at their saved position, the others in the default column
 * ({@link HudStack}). One that shows a temporary form ({@link HudElement#usual}) keeps its usual room in the column, and
 * the form itself looks for a spot once all the others have theirs; if only its narrower version ({@link HudElement#narrow}) finds
 * one clear of the chat, that is drawn, and if neither finds one clear of the others, the usual form stays. One that will have more rows later in the run ({@link Panel#roomHeight}) stands where it has room for
 * all of them; a moved one keeps its top edge while they come. One set small ({@link HudPosition#small}) shows its header line alone. Reused every frame; allocates nothing once it has
 * seen the largest number of elements.
 */
public final class HudLayout {
	private final HudStack stack = new HudStack(Theme.SECTION_GAP);
	/** Elements set small in the editor show their header line alone ({@link SmallForms}). */
	private final SmallForms small = new SmallForms();
	private int count;
	private Panel[] panels = new Panel[16];
	private int[] xs = new int[16];
	private int[] ys = new int[16];
	/** Bottom of the room an element has, which it may only use later. */
	private int[] roomEnds = new int[16];
	private float[] scales = new float[16];
	/** Place of each in the list of elements. */
	private int[] elementAt = new int[16];
	/** Place in the column of an element that shows a temporary form there, else -1. */
	private int[] growing = new int[16];
	/** The narrower version of that form, or {@code null}; only valid where {@link #growing} is set. */
	private Panel[] narrow = new Panel[16];
	/** The usual form, drawn when neither version of the other one has a free spot; only valid where {@link #growing} is set. */
	private Panel[] usual = new Panel[16];

	/** Lays out every visible element on a screen of {@code screenW}×{@code screenH} GUI px, in drawing order. */
	public void update(List<HudElement> elements, HudPositions positions, float globalScale, int screenW, int screenH) {
		stack.begin(screenW, screenH);
		count = 0;
		int inColumn = 0;
		for (int i = 0; i < elements.size(); i++) {
			HudElement e = elements.get(i);
			if (!e.enabled()) continue;
			Panel p = e.live();
			if (p == null) continue; // hidden: leaves no hole in the default column
			HudPosition pos = positions.getOr(e.id(), e.defaultPosition());
			boolean isSmall = false;
			if (pos.small() && !e.floats()) {
				// The usual form's line: a short form that comes for a while needs no room of its own.
				Panel usualForm = e.usual();
				Panel smallForm = small.of(e.id(), usualForm != null ? usualForm : p);
				if (smallForm != null) {
					p = smallForm;
					isSmall = true;
				}
			}
			float s = pos.scale() * globalScale;
			int n = add(p, s);
			elementAt[n] = i;
			if (HudStack.flows(pos)) {
				Panel usual = isSmall ? null : e.usual();
				Panel keeps = usual != null ? usual : p;
				int room = HudScale.size(keeps.roomHeight(), s);
				// The bigger form is there at once, so what stands below doesn't wait for the usual one to grow.
				stack.place(HudScale.size(keeps.width(), s), usual != null ? room : HudScale.size(p.height(), s), room);
				xs[n] = stack.x();
				ys[n] = stack.y();
				roomEnds[n] = stack.roomEnd();
				if (usual != null) {
					growing[n] = inColumn;
					narrow[n] = e.narrow();
					this.usual[n] = usual;
				}
				inColumn++;
			} else {
				xs[n] = pos.left(screenW, HudScale.size(p.width(), s));
				int room = HudScale.size(p.roomHeight(), s);
				ys[n] = pos.top(screenH, room);
				roomEnds[n] = ys[n] + room;
			}
		}
		for (int n = 0; n < count; n++) {
			if (growing[n] < 0) continue;
			int w = HudScale.size(panels[n].width(), scales[n]), h = HudScale.size(panels[n].height(), scales[n]);
			int narrowW = narrow[n] == null ? -1 : HudScale.size(narrow[n].width(), scales[n]);
			int narrowH = narrow[n] == null ? -1 : HudScale.size(narrow[n].height(), scales[n]);
			switch (stack.growOrKeep(growing[n], w, h, narrowW, narrowH)) {
				case NARROW -> panels[n] = narrow[n];
				case USUAL -> panels[n] = usual[n];
				case FULL -> { }
			}
			xs[n] = stack.x();
			ys[n] = stack.y();
			roomEnds[n] = stack.roomEnd();
		}
	}

	private int add(Panel p, float scale) {
		if (count == panels.length) {
			int size = count * 2;
			panels = Arrays.copyOf(panels, size);
			xs = Arrays.copyOf(xs, size);
			ys = Arrays.copyOf(ys, size);
			roomEnds = Arrays.copyOf(roomEnds, size);
			scales = Arrays.copyOf(scales, size);
			growing = Arrays.copyOf(growing, size);
			narrow = Arrays.copyOf(narrow, size);
			usual = Arrays.copyOf(usual, size);
			elementAt = Arrays.copyOf(elementAt, size);
		}
		panels[count] = p;
		scales[count] = scale;
		growing[count] = -1;
		return count++;
	}

	/** Tells {@code spots} where the panels of this frame are and will be when they have all their rows: a toast outlasts Mort's line. */
	public void occupy(ToastSpots spots) {
		for (int i = 0; i < count; i++) {
			spots.panel(xs[i], ys[i], HudScale.size(panels[i].width(), scales[i]), roomEnds[i] - ys[i]);
		}
	}

	/**
	 * Once after each {@link #update}: a toast that a panel lies on, however it got there (it came up, grew or moved), looks for
	 * another spot, and leaves early if there is none ({@link Toasts#displace}).
	 */
	public void displace(Toasts toasts) {
		List<Toasts.Toast> up = toasts.visible();
		for (int t = 0; t < up.size(); t++) {
			Toasts.Toast toast = up.get(t);
			for (int i = 0; i < count; i++) {
				if (covers(i, toast.x(), toast.y(), toast.x() + toast.width(), toast.y() + toast.height())) {
					toasts.displace(toast);
					break;
				}
			}
		}
	}

	/** Whether the {@code i}th element lies on {@code area}. */
	public boolean covers(int i, Rect area) {
		return covers(i, area.x(), area.y(), area.right(), area.bottom());
	}

	private boolean covers(int i, int left, int top, int right, int bottom) {
		return xs[i] < right && left < xs[i] + HudScale.size(panels[i].width(), scales[i])
				&& ys[i] < bottom && top < ys[i] + HudScale.size(panels[i].height(), scales[i]);
	}

	/** Whether any element lies on {@code area}. */
	/** Whether elements {@code i} and {@code j} of this frame lie on each other ({@code i != j}). */
	public boolean overlap(int i, int j) {
		return i != j && covers(i, xs[j], ys[j], xs[j] + HudScale.size(panels[j].width(), scales[j]),
				ys[j] + HudScale.size(panels[j].height(), scales[j]));
	}

	public boolean covers(Rect area) {
		for (int i = 0; i < count; i++) if (covers(i, area)) return true;
		return false;
	}

	/** Visible elements this frame. */
	public int count() {
		return count;
	}

	/** Which element of the list given to {@link #update} the {@code i}th one is; the same in every frame. */
	public int element(int i) {
		return elementAt[i];
	}

	public Panel panel(int i) {
		return panels[i];
	}

	public int x(int i) {
		return xs[i];
	}

	public int y(int i) {
		return ys[i];
	}

	/** Element scale × global HUD scale. */
	public float scale(int i) {
		return scales[i];
	}
}
