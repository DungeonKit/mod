package dev.dungeonkit.ui.hud;

import dev.dungeonkit.core.hud.HudPosition;
import dev.dungeonkit.core.hud.HudPositions;
import dev.dungeonkit.core.hud.HudScale;
import dev.dungeonkit.core.hud.HudStack;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.hud.Snapper;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.Theme;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * State and rules of the HUD editor (docs/DESIGN.md "Screens"), without any drawing: working positions, hover, selection,
 * drag with snapping, scroll to scale, reset, grid. The screen feeds it the frame size, each element's unscaled size and
 * mouse input, draws what it reports, and calls {@link #changes()} once on close to save.
 *
 * <p>Elements left at the default top-left column ({@link HudStack}) are laid out the way the live HUD lays them out:
 * enabled ones flow down the column in order, then the disabled ones (shown dimmed) below them. Dragging or nudging
 * one takes it out of the column; "Reset element" puts it back. One that is scaled stays in it, and the others make room.
 *
 * <p>Everything works by keyboard too: Tab selects elements and then focuses the buttons ({@link #selectNext}), arrows nudge
 * the selection ({@link #arrow}), + and - scale it ({@link #scaleSelected}), S sets it small ({@link #toggleSelectedSmall}; right click
 * with the mouse, {@link #toggleSmallAt}), Enter goes to the buttons and presses them
 * ({@link #enter}). Keys do nothing while the mouse drags.
 *
 * <p>{@link #undo} and {@link #redo}: one step per finished drag, per reset, and per run of scaling or nudges on one element.
 *
 * <p>{@link #showScene}: only what is up at one moment of a run. Whatever is shown, every element keeps its working position
 * and is saved.
 *
 * <p>Element rectangles are laid out once and cached until the frame size, an element's size, its enabled state or a
 * position changes, so hover and hit tests on an idle frame allocate nothing.
 */
public final class HudEditor {
	/** Grid spacing when the grid is on (GUI px, a multiple of the 4px grid in docs/DESIGN.md "Type and spacing"). */
	public static final int GRID = 8;

	/** The editor's button row (docs/DESIGN.md "Screens"), in this order; indexes below. */
	public static final List<String> BUTTONS = List.of("Reset element", "Reset all", "Scene", "Grid", "Done");
	public static final int BUTTON_RESET_ELEMENT = 0;
	public static final int BUTTON_RESET_ALL = 1;
	public static final int BUTTON_SCENE = 2;
	public static final int BUTTON_GRID = 3;
	public static final int BUTTON_DONE = 4;
	public static final int NO_BUTTON = -1;
	private static final List<List<String>> BUTTON_TOOLTIPS = List.of(
			List.of("Put the selected element back to its", "default place and size"),
			List.of("Put every element back to its", "default place and size"),
			List.of("Show only the panels that are up together:", "while clearing, in the boss or after a run"),
			List.of("Show or hide an " + GRID + " px grid to align to"),
			List.of("Save the layout and close"));
	private static final List<String> RESET_ELEMENT_NONE = List.of("Select an element first");
	private static final List<String> RESET_ALL_IN_SCENE = List.of("Put every element back to its default place",
			"and size, also those not shown now");
	private static final List<String> SCENE_WITH_TURNS = List.of("The panels that are up together then.",
			"Some take turns: Tab shows the next one");
	private static final List<String> SCENE_AFTER_RUN = List.of("The panels that are up together", "right after a run");
	/** What an editor with nothing to show says in the middle of the screen. */
	public static final String EMPTY_ALL_OFF = "Every panel is off. Turn one on in /dk.";
	public static final String EMPTY_IN_SCENE = "No panel that is on shows in this scene.";
	public static final String EMPTY_NONE = "No panels to place.";
	/** Arrow-key nudge in GUI px; with Shift, one grid step. */
	public static final int NUDGE = 1;
	public static final int NUDGE_FAST = GRID;
	/** Undo steps kept per editor session. */
	public static final int UNDO_LIMIT = 64;

	/**
	 * A fresh {@link ButtonBar} with {@link #BUTTONS}. The scene's button says which one is shown, as many texts as there are
	 * scenes; in a narrow window only its name.
	 */
	public static ButtonBar buttonBar() {
		List<List<String>> full = new ArrayList<>(), brief = new ArrayList<>();
		for (String b : BUTTONS) {
			full.add(List.of(b));
			brief.add(List.of(b));
		}
		List<String> names = Arrays.stream(HudScene.values()).map(HudScene::label).toList();
		full.set(BUTTON_SCENE, names.stream().map(n -> BUTTONS.get(BUTTON_SCENE) + ": " + n).toList());
		brief.set(BUTTON_SCENE, names);
		brief.set(BUTTON_RESET_ELEMENT, List.of("Reset"));
		return new ButtonBar(full, brief);
	}

	/** Tooltip lines for button {@code i}; the same list object every call (nothing built per frame). */
	public static List<String> buttonTooltip(int i, boolean hasSelection, HudScene scene) {
		if (i == BUTTON_RESET_ELEMENT && !hasSelection) return RESET_ELEMENT_NONE;
		if (scene != HudScene.ALL) {
			if (i == BUTTON_RESET_ALL) return RESET_ALL_IN_SCENE;
			if (i == BUTTON_SCENE) return scene == HudScene.AFTER_RUN ? SCENE_AFTER_RUN : SCENE_WITH_TURNS;
		}
		return i >= 0 && i < BUTTON_TOOLTIPS.size() ? BUTTON_TOOLTIPS.get(i) : List.of();
	}

	private final List<HudElement> elements;
	private HudScene scene = HudScene.ALL;
	/** What the scene has, in registration order: where Tab goes. Everything in {@link HudScene#ALL}. */
	private List<HudElement> inScene;
	/** {@link #inScene} without those that wait for their turn: what is drawn and reached by mouse. */
	private List<HudElement> shown;
	/** Which element is up of those that take turns, once Tab chose one ({@link HudElement#turn}). */
	private final Map<String, String> up = new HashMap<>();
	private final Map<String, HudPosition> working = new LinkedHashMap<>();
	private final Map<String, int[]> baseSize = new HashMap<>();
	/** Size at scale 1 of the usual form of an element that shows another one in this scene: the room it keeps in the column. */
	private final Map<String, int[]> usualSize = new HashMap<>();
	/** Size of the narrower version of the form an element has in this scene, if there is one ({@link HudElement#narrow}). */
	private final Map<String, int[]> narrowSize = new HashMap<>();
	/** The elements that are drawn in that version, because only it keeps off the chat. */
	private final Set<String> narrowed = new HashSet<>();
	/** The elements that are drawn in their usual form, because neither version of the other one finds a free spot. */
	private final Set<String> kept = new HashSet<>();

	private int screenW = 1;
	private int screenH = 1;
	private float globalScale = 1f;
	private int guiScale = 1;
	/** Same gap as the live HUD's column ({@code HudRenderer}). */
	private final HudStack stack = new HudStack(Theme.SECTION_GAP);
	/** The previews of the elements set small. */
	private final SmallForms smallForms = new SmallForms();

	private String hovered;
	private String selected;
	private String dragging;
	private int grabX;
	private int grabY;
	private Snapper.Snap snap;
	private boolean grid;
	/** The element the wheel scaled last and where the mouse was: until it moves the wheel means this one, also if it is gone from under it. */
	private String wheeled;
	private double wheelX;
	private double wheelY;

	/** The button with the keyboard focus; the selected element stays selected meanwhile. */
	private int focusedButton = NO_BUTTON;
	/** The button clicked last, if nothing was selected since: Tab goes on from there. */
	private int clickedButton = NO_BUTTON;
	/** A key was used after the mouse last moved. */
	private boolean keysLead;

	private final Map<String, Rect> rects = new HashMap<>();
	private boolean dirty = true;
	private long enabledMask = -1;
	private long sceneMask = -1;

	private final Deque<Map<String, HudPosition>> undo = new ArrayDeque<>();
	private final Deque<Map<String, HudPosition>> redo = new ArrayDeque<>();
	/** Positions when the current drag started ({@code null} when not dragging). */
	private Map<String, HudPosition> dragStart;
	/** What the last undo step was for ("scale:id", "nudge:id"); the same again extends that step. */
	private String lastStep;

	public HudEditor(List<HudElement> elements, HudPositions saved) {
		this.elements = List.copyOf(elements);
		inScene = shown = this.elements;
		for (HudElement e : this.elements) working.put(e.id(), saved.getOr(e.id(), e.defaultPosition()));
	}

	/** Start of a frame: screen size in GUI px, the global HUD scale (1 = 100%) and the window's GUI scale. */
	public void frame(int screenW, int screenH, float globalScale, int guiScale) {
		int w = Math.max(1, screenW), h = Math.max(1, screenH);
		float g = globalScale > 0 && !Float.isNaN(globalScale) ? globalScale : 1f;
		long mask = 0;
		for (int i = 0; i < elements.size() && i < Long.SIZE; i++) {
			if (elements.get(i).enabled()) mask |= 1L << i;
		}
		if (w != this.screenW || h != this.screenH || g != this.globalScale || mask != enabledMask) dirty = true;
		this.screenW = w;
		this.screenH = h;
		this.globalScale = g;
		this.guiScale = guiScale;
		this.enabledMask = mask;
		if (scene != HudScene.ALL && sceneMask() != sceneMask) refreshScene();
	}

	// Scenes

	/** Is the element up in the scene, alone or in turn? One that is turned off never is. */
	private boolean belongs(HudElement e) {
		return scene == HudScene.ALL || e.enabled() && e.scenes().contains(scene);
	}

	private long sceneMask() {
		long mask = 0;
		for (int i = 0; i < elements.size() && i < Long.SIZE; i++) {
			if (belongs(elements.get(i))) mask |= 1L << i;
		}
		return mask;
	}

	public HudScene scene() {
		return scene;
	}

	/**
	 * Shows only what is up in {@code next}. A selected element that isn't there is no longer selected; the focus stays on its
	 * button. Positions and undo steps are the same in every scene.
	 */
	public void showScene(HudScene next) {
		if (dragging != null || next == scene) return;
		scene = next;
		wheeled = null;
		refreshScene();
	}

	private void refreshScene() {
		sceneMask = sceneMask();
		dirty = true;
		if (scene == HudScene.ALL) {
			inScene = shown = elements;
			return;
		}
		inScene = elements.stream().filter(this::belongs).toList();
		List<HudElement> now = new ArrayList<>(inScene.size());
		for (HudElement e : inScene) {
			if (e.turn() == null || e == upInTurn(e.turn())) now.add(e);
		}
		shown = now;
		if (dragging != null && !isShown(dragging)) release();
		if (hovered != null && !isShown(hovered)) hovered = null;
		if (selected != null && !isShown(selected)) selected = null;
		if (wheeled != null && !isShown(wheeled)) wheeled = null;
	}

	/** The one Tab chose, else the first. */
	private HudElement upInTurn(String turn) {
		HudElement first = null;
		for (HudElement e : inScene) {
			if (!turn.equals(e.turn())) continue;
			if (e.id().equals(up.get(turn))) return e;
			if (first == null) first = e;
		}
		return first;
	}

	/** The elements to draw, in drawing order. The list changes only with the scene. */
	public List<HudElement> shown() {
		return shown;
	}

	/**
	 * The one line the editor says when nothing is drawn, or {@code null} while something is: every panel switched off (a scene
	 * shows only those that are on), or the ones that are on don't come up in this scene. In All the panels that are off are drawn faded,
	 * so there it is only said without any panel at all.
	 */
	public String emptyNote() {
		if (!shown.isEmpty()) return null;
		if (elements.isEmpty()) return EMPTY_NONE;
		for (int i = 0; i < elements.size(); i++) {
			if (elements.get(i).enabled()) return EMPTY_IN_SCENE;
		}
		return EMPTY_ALL_OFF;
	}

	private boolean isShown(String id) {
		for (int i = 0; i < shown.size(); i++) {
			if (shown.get(i).id().equals(id)) return true;
		}
		return false;
	}

	/** What to draw of an element: its preview in this scene, or the other form it has there, narrow if that has to be. */
	public Panel panel(HudElement e) {
		HudElement.AltPreview alt = altHere(e);
		if (alt == null) return usualHere(e);
		if (dirty) relayout();
		if (kept.contains(e.id())) return e.preview(scene);
		return narrowed.contains(e.id()) ? alt.narrow() : alt.panel();
	}

	/** The preview in this scene, or its small form for an element set small. */
	private Panel usualHere(HudElement e) {
		Panel p = e.preview(scene);
		if (!isSmall(e.id()) || e.floats()) return p;
		Panel small = smallForms.of(e.id(), p);
		return small != null ? small : p;
	}

	/** One set small shows its header line in every scene, also where it has another form. */
	private HudElement.AltPreview altHere(HudElement e) {
		if (scene == HudScene.ALL || isSmall(e.id())) return null;
		HudElement.AltPreview alt = e.altPreview();
		return alt != null && alt.scene() == scene ? alt : null;
	}

	/** The element's size at scale 1 (its laid-out panel), updated each frame before {@link #rect}. */
	public void size(String id, int baseW, int baseH) {
		size(baseSize, id, baseW, baseH, baseH);
	}

	/** {@code room}: the height it has later in the run ({@link Panel#roomHeight}), by which it gets its spot. */
	private void size(Map<String, int[]> sizes, String id, int baseW, int baseH, int room) {
		int[] s = sizes.computeIfAbsent(id, k -> new int[] {-1, -1, -1});
		int w = Math.max(0, baseW), h = Math.max(0, baseH), r = Math.max(h, room);
		if (s[0] == w && s[1] == h && s[2] == r) return;
		s[0] = w;
		s[1] = h;
		s[2] = r;
		dirty = true;
	}

	/** Takes the size of every element shown from its panel as it is now: an option, the palette or the theme can change it. Each frame. */
	public void measure() {
		for (int i = 0; i < shown.size(); i++) {
			HudElement e = shown.get(i);
			HudElement.AltPreview alt = altHere(e);
			Panel usual = usualHere(e), p = alt == null ? usual : alt.panel(), narrow = alt == null ? null : alt.narrow();
			size(baseSize, e.id(), p.width(), p.height(), p.roomHeight());
			if (alt != null) size(usualSize, e.id(), usual.width(), usual.height(), usual.roomHeight());
			else if (usualSize.remove(e.id()) != null) dirty = true;
			if (narrow != null) size(narrowSize, e.id(), narrow.width(), narrow.height(), narrow.height());
			else if (narrowSize.remove(e.id()) != null) dirty = true;
		}
	}

	public List<HudElement> elements() {
		return elements;
	}

	public HudPosition position(String id) {
		HudPosition p = working.get(id);
		if (p == null) throw new IllegalArgumentException("Unknown HUD element: " + id);
		return p;
	}

	/** Element scale alone (what the scale pill shows). */
	public float scale(String id) {
		return position(id).scale();
	}

	/** Whether the element shows its small form, its header line alone (what the "Small" pill says). */
	public boolean isSmall(String id) {
		return position(id).small();
	}

	/**
	 * Sets the element small, or back to its usual form: one undo step. False when it has no small form
	 * ({@link SmallForms#possible}). It keeps its place: in the column, or its anchor and offset.
	 */
	public boolean toggleSmall(String id) {
		if (id == null || dragging != null) return false;
		HudElement e = element(id);
		if (e == null || !SmallForms.possible(e)) return false;
		HudPosition p = position(id);
		step(null);
		set(id, p.withSmall(!p.small()));
		return true;
	}

	/** Right click: the element under the mouse small or back, and selected. False if there is none or it has no small form. */
	public boolean toggleSmallAt(double mx, double my) {
		String id = elementAt(mx, my);
		if (!toggleSmall(id)) return false;
		mouseTook(NO_BUTTON);
		selected = id;
		return true;
	}

	/** S: the selection small or back, as {@link #toggleSmallAt} does. */
	public boolean toggleSelectedSmall() {
		if (selected == null) return false;
		keysLead = true;
		return toggleSmall(selected);
	}

	private HudElement element(String id) {
		for (HudElement e : elements) {
			if (e.id().equals(id)) return e;
		}
		return null;
	}

	/** Scale to draw at: element scale × global HUD scale. */
	public float drawScale(String id) {
		return position(id).scale() * globalScale;
	}

	/** On-screen rectangle of an element at its working position (cached; see the class comment); {@code null} if it isn't shown. */
	public Rect rect(String id) {
		position(id);
		if (dirty) relayout();
		return rects.get(id);
	}

	/**
	 * Lays every element shown out: free ones at their position, column ones the way the live HUD stacks them (enabled
	 * elements first, in order, then disabled ones). One that has another form in this scene keeps its usual room there, and
	 * the form looks for a spot once all have theirs, as in {@link HudLayout}.
	 */
	private void relayout() {
		rects.clear();
		narrowed.clear();
		kept.clear();
		stack.begin(screenW, screenH);
		List<String> inColumn = new ArrayList<>(shown.size());
		for (int pass = 0; pass < 2; pass++) {
			boolean enabledPass = pass == 0;
			for (HudElement e : shown) {
				HudPosition p = working.get(e.id());
				if (e.enabled() != enabledPass || !HudStack.flows(p)) continue;
				boolean other = usualSize.containsKey(e.id());
				Map<String, int[]> sizes = other ? usualSize : baseSize;
				Rect r = rectAt(sizes, e.id(), p);
				int room = room(sizes, e.id(), p.scale());
				stack.place(r.w(), other ? room : r.h(), room);
				rects.put(e.id(), new Rect(stack.x(), stack.y(), r.w(), r.h()));
				inColumn.add(e.id());
			}
		}
		for (int i = 0; i < inColumn.size(); i++) {
			String id = inColumn.get(i);
			if (!usualSize.containsKey(id)) continue;
			Rect r = rectAt(id, working.get(id));
			Rect narrow = narrowSize.containsKey(id) ? rectAt(narrowSize, id, working.get(id)) : null;
			switch (stack.growOrKeep(i, r.w(), r.h(), narrow == null ? -1 : narrow.w(), narrow == null ? -1 : narrow.h())) {
				case NARROW -> {
					narrowed.add(id);
					r = narrow;
				}
				case USUAL -> {
					kept.add(id);
					r = rectAt(usualSize, id, working.get(id));
				}
				case FULL -> { }
			}
			rects.put(id, new Rect(stack.x(), stack.y(), r.w(), r.h()));
		}
		for (HudElement e : shown) {
			HudPosition p = working.get(e.id());
			if (!HudStack.flows(p)) rects.put(e.id(), rectAt(e.id(), p));
		}
		dirty = false;
	}

	private Rect rectAt(String id, HudPosition p) {
		return rectAt(baseSize, id, p);
	}

	private Rect rectAt(Map<String, int[]> sizes, String id, HudPosition p) {
		int[] s = sizes.get(id);
		int w = s == null ? 0 : Math.max(0, s[0]), h = s == null ? 0 : Math.max(0, s[1]);
		float drawScale = p.scale() * globalScale;
		Rect all = p.toScreen(screenW, screenH, HudScale.size(w, drawScale), room(sizes, id, p.scale()));
		return new Rect(all.x(), all.y(), all.w(), HudScale.size(h, drawScale));
	}

	/** Height of the room of an element of its own {@code scale}: a moved one keeps its top edge while its rows come, as in {@link HudLayout}. */
	private int room(Map<String, int[]> sizes, String id, float scale) {
		int[] s = sizes.get(id);
		return s == null ? 0 : HudScale.size(s[2], scale * globalScale);
	}

	private void set(String id, HudPosition p) {
		if (!p.equals(working.put(id, p))) dirty = true;
	}

	/** True if any element's rectangle overlaps the given area (half-open, like {@link Rect#contains}). */
	public boolean anyElementIn(int x, int y, int w, int h) {
		for (HudElement e : shown) {
			Rect r = rect(e.id());
			if (r.x() < x + w && x < r.right() && r.y() < y + h && y < r.bottom()) return true;
		}
		return false;
	}

	/**
	 * Bottom edge for the button row ({@code barW}×{@code barH}, centred): {@code margin} above the screen's bottom,
	 * unless an element (say one dragged to the bottom centre) is under that spot and the spot below the header
	 * ({@code topBelow}) is free, then there. Only the bottom spot decides, so the row can't flip back and forth.
	 */
	public int buttonRowBottom(int barW, int barH, int margin, int topBelow) {
		int x = screenW / 2 - barW / 2;
		int bottom = screenH - margin;
		if (!anyElementIn(x, bottom - barH, barW, barH)) return bottom;
		int top = topBelow + margin + barH;
		return anyElementIn(x, top - barH, barW, barH) ? bottom : top;
	}

	/** Topmost element under the mouse (the last drawn wins), or {@code null}. */
	public String elementAt(double mx, double my) {
		for (int i = shown.size() - 1; i >= 0; i--) {
			String id = shown.get(i).id();
			if (rect(id).contains(mx, my)) return id;
		}
		return null;
	}

	/** Mouse at this place: the dragged element stays "hovered" even if the mouse outruns it, and so does one the wheel just scaled. */
	public void hover(double mx, double my) {
		hovered = dragging != null ? dragging : wheeledAt(mx, my) ? wheeled : elementAt(mx, my);
	}

	/** Has the mouse been at this place since the wheel scaled something? Whole pixels, as the screen knows them when it draws. */
	private boolean wheeledAt(double mx, double my) {
		return wheeled != null && Math.floor(mx) == Math.floor(wheelX) && Math.floor(my) == Math.floor(wheelY);
	}

	/** Left button down. Returns true if it grabbed an element (which also becomes the selection). */
	public boolean press(double mx, double my) {
		String id = elementAt(mx, my);
		mouseTook(NO_BUTTON);
		selected = id;
		if (id == null) return false;
		Rect r = rect(id);
		dragging = id;
		hovered = id;
		dragStart = snapshot();
		lastStep = null;
		grabX = (int) Math.floor(mx) - r.x();
		grabY = (int) Math.floor(my) - r.y();
		snap = null;
		return true;
	}

	/** Mouse moved with the button held. {@code snapping} false while Shift is held. */
	public void drag(double mx, double my, boolean snapping) {
		if (dragging == null) return;
		Rect r = rect(dragging);
		Rect moved = new Rect((int) Math.floor(mx) - grabX, (int) Math.floor(my) - grabY, r.w(), r.h());
		int x = moved.x(), y = moved.y();
		if (snapping) {
			snap = Snapper.snap(moved, screenW, screenH, others(dragging), grid ? GRID : 0);
			x = snap.x();
			y = snap.y();
		} else {
			snap = null;
		}
		HudPosition p = position(dragging);
		set(dragging, HudPosition.fromScreen(x, y, r.w(), room(baseSize, dragging, p.scale()), screenW, screenH, p.scale(), p.small()));
	}

	/** Left button up: ends the drag and hides the guides. A drag that moved something is one undo step. */
	public void release() {
		if (dragStart != null && !dragStart.equals(working)) pushUndo(dragStart);
		dragStart = null;
		dragging = null;
		snap = null;
	}

	/**
	 * Arrow key: moves the selection by ({@code dx}, {@code dy}) GUI px, without snapping (a column element leaves
	 * the column, like a drag). Ignored while dragging. Returns true if something moved.
	 */
	public boolean nudge(int dx, int dy) {
		if (selected == null || dragging != null || (dx == 0 && dy == 0)) return false;
		Rect r = rect(selected);
		HudPosition p = position(selected);
		int room = room(baseSize, selected, p.scale());
		HudPosition moved = HudPosition.fromScreen(r.x() + dx, r.y() + dy, r.w(), room, screenW, screenH, p.scale(), p.small());
		Rect to = moved.toScreen(screenW, screenH, r.w(), room);
		if (to.x() == r.x() && to.y() == r.y()) return false;
		step("nudge:" + selected);
		set(selected, moved);
		return true;
	}

	/** Ctrl+Z: back one step. Ignored while dragging. If nothing of it is in the scene, every panel is shown, so it can be seen. */
	public boolean undo() {
		return swap(undo, redo);
	}

	/** Ctrl+Y (or Ctrl+Shift+Z): forward one undone step, seen as with {@link #undo}. */
	public boolean redo() {
		return swap(redo, undo);
	}

	public boolean canUndo() {
		return !undo.isEmpty();
	}

	public boolean canRedo() {
		return !redo.isEmpty();
	}

	private boolean swap(Deque<Map<String, HudPosition>> from, Deque<Map<String, HudPosition>> to) {
		if (dragging != null || from.isEmpty()) return false;
		wheeled = null;
		to.push(snapshot());
		trim(to);
		Map<String, HudPosition> back = from.pop();
		boolean seen = false;
		for (Map.Entry<String, HudPosition> e : back.entrySet()) {
			seen |= isShown(e.getKey()) && !e.getValue().equals(working.get(e.getKey()));
			set(e.getKey(), e.getValue());
		}
		if (!seen) showScene(HudScene.ALL);
		lastStep = null;
		return true;
	}

	/** Starts a new undo step unless it continues the last one ({@code key} equal and non-null). */
	private void step(String key) {
		if (key != null && key.equals(lastStep)) return;
		pushUndo(snapshot());
		lastStep = key;
	}

	private void pushUndo(Map<String, HudPosition> before) {
		wheeled = null;
		undo.push(before);
		trim(undo);
		redo.clear();
		lastStep = null;
	}

	private static void trim(Deque<Map<String, HudPosition>> d) {
		while (d.size() > UNDO_LIMIT) d.removeLast();
	}

	private Map<String, HudPosition> snapshot() {
		return new LinkedHashMap<>(working);
	}

	/**
	 * Scroll over an element (or, if over nothing, the selected one) changes its scale by one step per notch ({@link HudScale#step}:
	 * only to sizes that are drawn sharp). A moved one keeps its centre where it is, one in the column its place there. Until the
	 * mouse moves, the wheel goes on with the same element, wherever the column put it. Returns true if something was scaled.
	 */
	public boolean scroll(double mx, double my, double notches) {
		String id = wheeledAt(mx, my) ? wheeled : elementAt(mx, my);
		if (id == null) id = selected;
		if (id == null || !scale(id, notches)) return false;
		mouseTook(NO_BUTTON);
		selected = id;
		wheeled = id;
		wheelX = mx;
		wheelY = my;
		return true;
	}

	/** + and -: scales the selection by {@code notches} steps, as the wheel does. */
	public boolean scaleSelected(int notches) {
		if (selected == null || dragging != null) return false;
		keysLead = true;
		return scale(selected, notches);
	}

	private boolean scale(String id, double notches) {
		HudPosition p = position(id);
		float next = HudScale.step(p.scale(), notches, globalScale, guiScale);
		if (next == p.scale()) return false;
		HudPosition scaled = p.withScale(next);
		if (HudStack.flows(p)) {
			step("scale:" + id);
			set(id, scaled);
			return true;
		}
		Rect old = rect(id);
		Rect sized = rectAt(id, scaled);
		int left = old.centreX() - sized.w() / 2;
		int top = old.centreY() - sized.h() / 2;
		step("scale:" + id);
		set(id, HudPosition.fromScreen(left, top, sized.w(), room(baseSize, id, next), screenW, screenH, next, p.small()));
		return true;
	}

	/** "Reset element": the selected element back to its default position and scale. False if nothing is selected. */
	public boolean resetSelected() {
		if (selected == null) return false;
		HudPosition d = defaultOf(selected);
		if (!d.equals(working.get(selected))) {
			step(null);
			set(selected, d);
		}
		return true;
	}

	/** "Reset all": every element back to its default (one undo step, none if nothing was moved). */
	public void resetAll() {
		boolean any = false;
		for (HudElement e : elements) any |= !e.defaultPosition().equals(working.get(e.id()));
		if (!any) return;
		step(null);
		for (HudElement e : elements) set(e.id(), e.defaultPosition());
	}

	/**
	 * Tab ({@code dir} 1) and Shift+Tab (-1): selects the next element, then focuses the buttons, round at the ends. From the
	 * first button back it is the selected element again, so a trip to the buttons with {@link #enter} ends where it began.
	 * In a scene it goes through what is up then; one that waits for its turn comes up in the place of the one before.
	 */
	public void selectNext(int dir) {
		if (dragging != null) return;
		keysLead = true;
		int n = inScene.size(), stops = n + BUTTONS.size();
		int button = focusedButton != NO_BUTTON ? focusedButton : clickedButton;
		if (button == 0 && dir < 0 && selected != null) {
			focus(NO_BUTTON);
			return;
		}
		int from = button != NO_BUTTON ? n + button : selected != null ? indexOf(selected) : dir > 0 ? -1 : stops;
		int to = Math.floorMod(from + dir, stops);
		focus(to < n ? NO_BUTTON : to - n);
		if (to < n) select(inScene.get(to));
	}

	private void select(HudElement e) {
		if (!isShown(e.id())) {
			up.put(e.turn(), e.id());
			refreshScene();
		}
		selected = e.id();
	}

	/**
	 * Arrow key, one of {@code dirX} and {@code dirY} being 1 or -1: nudges the selection, {@code fast} by a grid step. While a
	 * button has the focus, Left and Right go along the buttons and Up goes back to the selected element.
	 */
	public void arrow(int dirX, int dirY, boolean fast) {
		if (dragging != null) return;
		keysLead = true;
		if (focusedButton == NO_BUTTON) {
			int step = fast ? NUDGE_FAST : NUDGE;
			nudge(dirX * step, dirY * step);
		} else if (dirX != 0) {
			focus(Math.clamp(focusedButton + dirX, 0, BUTTONS.size() - 1));
		} else if (dirY < 0 && selected != null) {
			focus(NO_BUTTON);
		}
	}

	/** Enter: the button to press, or {@link #NO_BUTTON} after it only went from the selected element to the buttons. */
	public int enter() {
		if (dragging != null) return NO_BUTTON;
		keysLead = true;
		if (focusedButton == NO_BUTTON && selected != null) {
			focus(0);
			return NO_BUTTON;
		}
		return focusedButton;
	}

	/** Does what button {@code i} says. True if the editor is to close. */
	public boolean pressButton(int i) {
		switch (i) {
			case BUTTON_RESET_ELEMENT -> resetSelected();
			case BUTTON_RESET_ALL -> resetAll();
			case BUTTON_SCENE -> showScene(scene.next());
			case BUTTON_GRID -> toggleGrid();
			default -> { }
		}
		return i == BUTTON_DONE;
	}

	/** {@link #pressButton} by mouse, which takes the keyboard focus away. */
	public boolean clickButton(int i) {
		mouseTook(i);
		return pressButton(i);
	}

	/** The mouse moved: name tag, tooltip and hint are the mouse's again. */
	public void mouseMoved() {
		keysLead = false;
		wheeled = null;
	}

	private void mouseTook(int button) {
		wheeled = null;
		focusedButton = NO_BUTTON;
		clickedButton = button;
		keysLead = false;
	}

	private void focus(int button) {
		focusedButton = button;
		clickedButton = NO_BUTTON;
	}

	private int indexOf(String id) {
		for (int i = 0; i < inScene.size(); i++) {
			if (inScene.get(i).id().equals(id)) return i;
		}
		return -1;
	}

	/** The button with the keyboard focus, or {@link #NO_BUTTON}. */
	public int focusedButton() {
		return focusedButton;
	}

	/** Was a key used after the mouse last moved? */
	public boolean keysLead() {
		return keysLead;
	}

	/** The element with the name tag: the selected one while the keys lead, otherwise the hovered one; or {@code null}. */
	public String tagged() {
		return keysLead && selected != null ? selected : hovered;
	}

	public boolean toggleGrid() {
		grid = !grid;
		return grid;
	}

	public boolean grid() {
		return grid;
	}

	public String hovered() {
		return hovered;
	}

	public String selected() {
		return selected;
	}

	public String dragging() {
		return dragging;
	}

	/** Current snap while dragging with snapping on ({@code null} otherwise): where to draw the guide lines. */
	public Snapper.Snap snap() {
		return snap;
	}

	/** What to save: every element's position, or {@code null} for "back to default" (for {@link HudPositions#apply}). */
	public Map<String, HudPosition> changes() {
		Map<String, HudPosition> out = new LinkedHashMap<>();
		for (HudElement e : elements) {
			HudPosition p = working.get(e.id());
			out.put(e.id(), p.equals(e.defaultPosition()) ? null : p);
		}
		return out;
	}

	private HudPosition defaultOf(String id) {
		for (HudElement e : elements) {
			if (e.id().equals(id)) return e.defaultPosition();
		}
		throw new IllegalArgumentException("Unknown HUD element: " + id);
	}

	private List<Rect> others(String id) {
		List<Rect> out = new ArrayList<>(shown.size());
		for (HudElement e : shown) {
			if (!e.id().equals(id)) out.add(rect(e.id()));
		}
		return out;
	}
}
