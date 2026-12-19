package dev.dungeonkit.ui.config;

import dev.dungeonkit.core.alerts.AlertSounds;
import dev.dungeonkit.core.config.OptionSpec;
import dev.dungeonkit.core.hud.Rect;
import dev.dungeonkit.core.terminal.board.Board;
import dev.dungeonkit.ui.Alerts;
import dev.dungeonkit.ui.Brand;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Panel;
import dev.dungeonkit.ui.SlotHighlight;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.Toasts;
import dev.dungeonkit.ui.hud.HudElement;
import dev.dungeonkit.ui.terminal.BoardLayout;
import dev.dungeonkit.ui.terminal.BoardPaint;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Where everything on the config screen goes (docs/DESIGN.md "Screens"): sizes, the window with its header, footer and sidebar, and
 * the cards with their options, previews and buttons. It only measures: what is shown, open or scrolled is decided by
 * {@link ConfigScreenModel}, which also runs it only when something changed. All coordinates are GUI pixels.
 */
public final class ConfigLayout {
	/** Gap between the window and the screen edge. */
	public static final int MARGIN = 8;
	/** Widest the window gets (GUI px). */
	public static final int MAX_WIDTH = 480;
	public static final int SIDEBAR_WIDTH = 80;
	/** From the window's top edge down to the seam below its header. */
	public static final int HEADER_HEIGHT = Brand.HEIGHT;
	/** Widest the search box gets, and where its text starts (no sigil: the box says "Search"). */
	public static final int SEARCH_WIDTH = 140;
	public static final int SEARCH_TEXT_X = Theme.PAD_X;
	/** Height of the search box and buttons. */
	public static final int CONTROL_HEIGHT = Theme.LINE_HEIGHT + Theme.PAD_Y * 2;
	/** A sidebar entry: room for its sigil, which starts {@link #ENTRY_SIGIL_X} from its left edge, and its name. */
	public static final int ENTRY_HEIGHT = Theme.SIGIL + 2;
	public static final int ENTRY_SIGIL_X = 7;
	public static final int ENTRY_TEXT_X = ENTRY_SIGIL_X + Theme.SIGIL + Theme.SIGIL_GAP;
	/** One option row. */
	public static final int OPTION_HEIGHT = Theme.LINE_HEIGHT + Theme.ROW_GAP;
	/** Width of an option's control (switch, slider + value, cycle box, swatch + hex). */
	public static final int CONTROL_WIDTH = 72;
	/** Slider value text column, right of the track. */
	public static final int VALUE_WIDTH = 28;
	/** Reset glyph column after each control (always reserved, so nothing shifts when it appears). */
	public static final int RESET_WIDTH = 12;
	/** Toggle switch: a small slab; its knob is a square. */
	public static final int SWITCH_W = 22;
	public static final int SWITCH_H = 10;
	/** From a card's left edge to its title: the padding (no sigil on a card; the title names it). */
	private static final int CARD_TEXT_X = Theme.PAD_X;
	/** Space above a card's title and below its description. */
	private static final int CARD_PAD = Theme.SECTION_GAP;
	/** Chevron column of a card, left of its switch. */
	public static final int CHEVRON_WIDTH = dev.dungeonkit.ui.draw.Chevron.WIDTH;
	public static final int SCROLLBAR_WIDTH = 2;
	/**
	 * Height of the alert preview plate: a live alert ({@code UiDraw.alert}) with a section gap above and below.
	 */
	public static int alertPreviewHeight() {
		return Theme.SECTION_GAP + Alerts.HEIGHT + Theme.SECTION_GAP;
	}

	private final ToIntFunction<String> textWidth;

	Rect window = new Rect(0, 0, 0, 0);
	Rect search = window;
	Rect searchClear = window;
	Rect searchText = window;
	Rect list = window;
	Rect editHud = window;
	Rect done = window;
	int brandKitX;
	int brandRight;
	int footerY;
	/** Height of all cards together, shown or scrolled away. */
	int contentHeight;

	ConfigLayout(ToIntFunction<String> textWidth) {
		this.textWidth = textWidth;
	}

	/** The dark line below the header. */
	int seamY() {
		return window.y() + HEADER_HEIGHT;
	}

	/** The dark line above the buttons at the bottom; the list ends there. */
	int footerSeamY() {
		return footerY - Theme.PAD_Y - 1;
	}

	/** The window and everything in it that doesn't scroll. */
	void frame(int screenW, int screenH, List<SidebarEntry> sidebar, boolean searching) {
		int w = Math.max(0, Math.min(MAX_WIDTH, screenW - MARGIN * 2));
		int h = Math.max(0, screenH - MARGIN * 2);
		window = new Rect((screenW - w) / 2, MARGIN, w, h);

		int scale = Math.round(Theme.DISPLAY_SCALE);
		brandKitX = window.x() + Brand.TEXT_X + textWidth.applyAsInt(Brand.DUNGEON) * scale;
		brandRight = brandKitX + textWidth.applyAsInt(Brand.KIT) * scale;
		int top = window.y() + (HEADER_HEIGHT + 2 - CONTROL_HEIGHT) / 2;
		int searchRight = window.right() - Theme.PAD_X;
		int searchW = Math.clamp(searchRight - brandRight - Theme.SECTION_GAP, 0, SEARCH_WIDTH);
		int clearW = textWidth.applyAsInt(ConfigScreenModel.CLEAR) + Theme.PAD_X * 2;
		if (searchW < SEARCH_TEXT_X + clearW) searchW = 0; // no room for a single letter: no box
		clearW = Math.min(clearW, searchW);
		search = new Rect(searchRight - searchW, top, searchW, CONTROL_HEIGHT);
		searchClear = new Rect(searchRight - clearW, top, clearW, CONTROL_HEIGHT);
		int textX = search.x() + SEARCH_TEXT_X;
		int textRight = searching ? searchClear.x() : searchRight - Theme.PAD_X;
		searchText = new Rect(textX, top, Math.max(0, textRight - textX), CONTROL_HEIGHT);

		footerY = window.bottom() - Theme.PAD_Y - CONTROL_HEIGHT;
		int doneW = textWidth.applyAsInt(ConfigScreenModel.DONE) + Theme.PAD_X * 2;
		int editW = textWidth.applyAsInt(ConfigScreenModel.EDIT_HUD) + Theme.PAD_X * 2;
		done = new Rect(window.right() - Theme.PAD_X - doneW, footerY, doneW, CONTROL_HEIGHT);
		editHud = new Rect(done.x() - Theme.SECTION_GAP - editW, footerY, editW, CONTROL_HEIGHT);

		int listX = window.x() + SIDEBAR_WIDTH + Theme.PAD_X;
		int listTop = seamY() + 1 + Theme.SECTION_GAP;
		list = new Rect(listX, listTop, Math.max(0, window.right() - Theme.PAD_X - listX),
				Math.max(0, footerSeamY() - listTop));

		int ey = listTop;
		for (SidebarEntry e : sidebar) {
			e.rect = new Rect(window.x() + 1, ey, SIDEBAR_WIDTH - 1, ENTRY_HEIGHT);
			ey += ENTRY_HEIGHT + Theme.ROW_GAP;
		}
	}

	/** The scrollbar's thumb on the right edge of the list: as tall a part of it as the list shows of the cards, a line at least. */
	Rect scrollThumb(int scroll, int maxScroll) {
		int h = Math.min(list.h(), Math.max(Theme.LINE_HEIGHT, list.h() * list.h() / Math.max(1, contentHeight)));
		int y = list.y() + Math.round((float) scroll / maxScroll * (list.h() - h));
		return new Rect(list.right() - SCROLLBAR_WIDTH, y, SCROLLBAR_WIDTH, h);
	}

	/** The cards from the top of the list down, {@code scroll} px higher; {@code expanded} has the ids of the open ones. */
	void cards(List<Card> cards, Set<String> expanded, int scroll, long now) {
		int cardW = Math.max(0, list.w() - SCROLLBAR_WIDTH - Theme.ROW_GAP);
		int y = 0;
		for (Card c : cards) {
			y += card(c, list.x(), list.y() + y - scroll, cardW, expanded.contains(c.id), now) + Theme.SECTION_GAP;
		}
		contentHeight = cards.isEmpty() ? 0 : y - Theme.SECTION_GAP;
	}

	/** Lays one card out with its top-left at (x, y); returns its height. */
	private int card(Card c, int x, int y, int w, boolean expanded, long now) {
		int cx = x + Theme.PAD_X;
		int cw = Math.max(0, w - Theme.PAD_X * 2);
		int right = cx + cw;
		c.expandedNow = expanded;
		float open = (float) c.open.value(now);
		c.clipping = c.open.animating(now);
		boolean contentLaidOut = c.expandedNow || c.clipping;
		c.headerY = y + CARD_PAD;
		c.titleX = x + CARD_TEXT_X;
		// The card's switch ends where its options' controls end (left of the reset column), and the chevron has one
		// column in every card, also in one without a switch (General settings).
		int controlRight = right - RESET_WIDTH;
		c.toggle = c.feature == null ? null
				: new Rect(controlRight - SWITCH_W, c.headerY + (Theme.LINE_HEIGHT - SWITCH_H) / 2, SWITCH_W, SWITCH_H);
		c.chevronX = controlRight - SWITCH_W - Theme.NOTE_GAP - CHEVRON_WIDTH;
		c.shownTitle = TextFit.ellipsize(c.title, c.chevronX - Theme.NOTE_GAP - c.titleX, textWidth);

		int cy = c.headerY + Theme.LINE_HEIGHT + Theme.ROW_GAP;
		c.descY = cy;
		c.descLines = c.description == null || c.description.isBlank() ? List.of()
				: TextFit.wrap(c.description, Math.max(0, right - c.titleX), textWidth);
		cy += c.descLines.size() * Theme.LINE_HEIGHT;

		c.preview = null;
		c.altPreview = null;
		c.alertPreview = null;
		c.alertSample = null;
		c.toastPreview = null;
		c.toastSample = null;
		c.slotPreviews = List.of();
		c.moveHud = null;
		c.reset = null;
		c.testSound = null;
		int closedBottom = cy + CARD_PAD;
		c.header = new Rect(x, y, w, closedBottom - y);
		c.contentShown = contentLaidOut;
		if (contentLaidOut) {
			cy = closedBottom;
			if (!c.rows.isEmpty()) cy += Theme.SECTION_GAP;
			int labelRoom = right - RESET_WIDTH - CONTROL_WIDTH - Theme.LABEL_GAP - cx;
			for (int i = 0; i < c.rows.size(); i++) {
				OptionRow r = c.rows.get(i);
				if (i > 0) cy += Theme.ROW_GAP;
				r.y = cy;
				r.label = TextFit.ellipsize(r.spec.name(), labelRoom, textWidth);
				int controlX = right - RESET_WIDTH - CONTROL_WIDTH;
				r.control = new Rect(controlX, cy, CONTROL_WIDTH, OPTION_HEIGHT);
				r.reset = new Rect(right - RESET_WIDTH, cy, RESET_WIDTH, OPTION_HEIGHT);
				r.track = r.spec instanceof OptionSpec.IntOption
						? new Rect(controlX, cy, CONTROL_WIDTH - VALUE_WIDTH - Theme.DOT, OPTION_HEIGHT) : null;
				r.switchRect = r.knob == null ? null : new Rect(controlX + CONTROL_WIDTH - SWITCH_W,
						cy + (OPTION_HEIGHT - SWITCH_H) / 2, SWITCH_W, SWITCH_H);
				cy += OPTION_HEIGHT;
				if (r.picker != null) {
					cy = r.picker.layout(cx, cy + Theme.ROW_GAP, cw) + Theme.SECTION_GAP - Theme.ROW_GAP;
					r.control = r.picker.chosen().box();
				}
			}
			ToastSample toast = c.toast == null ? null : c.toast.get();
			AlertSample alert = c.currentAlert();
			c.alertSample = alert;
			// "Preview" over what has no caption of its own; captioned pieces of a GUI (slots, board) start with their caption.
			c.previewLabelY = -1;
			if (c.element != null || alert != null || toast != null) {
				cy += Theme.SECTION_GAP;
				c.previewLabelY = cy;
				cy += Theme.LINE_HEIGHT + Theme.ROW_GAP;
			} else if (c.slots != null) {
				cy += Theme.SECTION_GAP;
			}
			if (c.element != null) {
				Panel p = c.element.preview();
				c.previewScale = previewScale(p, cw);
				c.preview = scaledRect(p, cx, cy, c.previewScale);
				cy += c.preview.h();
				HudElement.AltPreview alt = c.element.altPreview();
				if (alt != null) {
					c.altCaptionY = cy + Theme.SECTION_GAP;
					c.altCaption = TextFit.ellipsize(alt.caption(), cw, textWidth);
					c.altPreviewScale = previewScale(alt.panel(), cw);
					c.altPreview = scaledRect(alt.panel(), cx, c.altCaptionY + Theme.LINE_HEIGHT + Theme.ROW_GAP,
							c.altPreviewScale);
					cy = c.altPreview.bottom();
				}
			}
			if (alert != null) {
				if (c.element != null) cy += Theme.SECTION_GAP;
				Look look = Look.current();
				c.alertPreview = new Rect(cx, cy, cw, alertPreviewHeight());
				c.alertTop = cy + Theme.SECTION_GAP;
				int room = Math.max(1, cw - Theme.PAD_X * 2);
				int titleW = Math.max(1, textWidth.applyAsInt(alert.title()));
				c.alertTitleScale = Math.min(Theme.DISPLAY_SCALE, room / (float) titleW);
				String subtitle = look.subtitle(alert.subtitle());
				c.alertSubtitle = subtitle == null ? null : TextFit.ellipsize(subtitle, room, textWidth);
				cy += c.alertPreview.h();
			}
			if (toast != null) {
				if (c.element != null || alert != null) cy += Theme.SECTION_GAP;
				toast(c, toast, cx, cy, cw);
				cy = c.toastPreview.bottom();
			}
			if (c.slots != null) {
				if (c.element != null || alert != null || toast != null) cy += Theme.SECTION_GAP;
				c.slotPreviews = slots(c.slots.get(), cx, cy, cw);
				for (SlotPreview p : c.slotPreviews) cy = Math.max(cy, p.plate().bottom());
			}
			cy += Theme.SECTION_GAP;
			int bx = cx;
			if (c.element != null) {
				int mw = textWidth.applyAsInt(ConfigScreenModel.MOVE_HUD) + Theme.PAD_X * 2;
				c.moveHud = new Rect(bx, cy, mw, CONTROL_HEIGHT);
				bx += mw + Theme.SECTION_GAP;
			}
			c.reset = new Rect(bx, cy, textWidth.applyAsInt(ConfigScreenModel.RESET) + Theme.PAD_X * 2, CONTROL_HEIGHT);
			bx += c.reset.w() + Theme.SECTION_GAP;
			if (alert != null && AlertSounds.declares(c.options)) {
				c.testSound = new Rect(bx, cy, textWidth.applyAsInt(ConfigScreenModel.TEST_SOUND) + Theme.PAD_X * 2, CONTROL_HEIGHT);
			}
			cy += CONTROL_HEIGHT;
		}
		cy += CARD_PAD;
		if (c.clipping) cy = closedBottom + Math.round((cy - closedBottom) * open);
		c.box = new Rect(x, y, w, cy - y);
		return c.box.h();
	}

	/** As wide as the live toast, unless the card has less room: then its lines are shortened. */
	private void toast(Card c, ToastSample t, int x, int y, int room) {
		int textRoom = Math.max(0, room - Toasts.cardWidth(0));
		String title = TextFit.ellipsize(t.title(), textRoom, textWidth);
		boolean hasBody = t.body() != null && !t.body().isEmpty();
		String body = hasBody ? TextFit.ellipsize(t.body(), textRoom, textWidth) : null;
		int widest = Math.max(textWidth.applyAsInt(title), hasBody ? textWidth.applyAsInt(body) : 0);
		c.toastSample = new ToastSample(t.sigil(), title, body, t.colour());
		c.toastPreview = new Rect(x, y, Toasts.cardWidth(widest), Toasts.cardHeight(hasBody));
	}

	/** 1, or what makes {@code p} fit {@code room}. */
	static float previewScale(Panel p, int room) {
		return p.width() > room ? (float) room / p.width() : 1f;
	}

	private static Rect scaledRect(Panel p, int x, int y, float scale) {
		return new Rect(x, y, (int) Math.ceil(p.width() * scale), (int) Math.ceil(p.height() * scale));
	}

	/** Tallest a board preview gets: a big "Board size" shrinks to this, so the card stays a card. */
	public static final int BOARD_PREVIEW_HEIGHT = 110;

	/**
	 * {@code sample}'s board at its size in the current look, from (left, top), shrunk until it fits {@code room} wide and
	 * {@link #BOARD_PREVIEW_HEIGHT} high ({@link BoardLayout#of} keeps a margin round the frame, given back here).
	 */
	private BoardLayout boardPreview(BoardSample sample, int left, int top, int room) {
		Look look = Look.current();
		Board b = sample.board();
		int headerW = BoardPaint.headerWidth(textWidth.applyAsInt(b.heading()), textWidth.applyAsInt(b.progress()));
		int m = BoardLayout.MARGIN;
		BoardLayout l = BoardLayout.of(b, look, room + 2 * m, BOARD_PREVIEW_HEIGHT + 2 * m, sample.size(), headerW);
		return l.moved(left - l.frame().x(), top - l.frame().y());
	}

	/** Slot previews from (left, top): side by side while they fit in {@code room}, then on the next line. */
	private List<SlotPreview> slots(List<SlotSample> samples, int left, int top, int room) {
		List<SlotPreview> out = new ArrayList<>(samples.size());
		int x = left, y = top, lineBottom = top;
		for (SlotSample s : samples) {
			String caption = TextFit.ellipsize(s.caption(), room, textWidth);
			if (s.board() != null) {
				// A board takes a line of its own, as wide as the card lets it be.
				if (x > left) {
					x = left;
					y = lineBottom + Theme.SECTION_GAP;
				}
				BoardLayout board = boardPreview(s.board(), left, y + Theme.LINE_HEIGHT + Theme.ROW_GAP, room);
				out.add(new SlotPreview(s, caption, y, board.frame(), board));
				lineBottom = Math.max(lineBottom, board.frame().bottom());
				y = lineBottom + Theme.SECTION_GAP;
				continue;
			}
			int plateW = s.columns() * SlotHighlight.CELL + Theme.PAD_X * 2;
			int w = Math.max(plateW, textWidth.applyAsInt(caption));
			if (x > left && x + w > left + room) {
				x = left;
				y = lineBottom + Theme.SECTION_GAP;
			}
			Rect plate = new Rect(x, y + Theme.LINE_HEIGHT + Theme.ROW_GAP, plateW,
					s.rows() * SlotHighlight.CELL + Theme.PAD_Y * 2);
			out.add(new SlotPreview(s, caption, y, plate, null));
			x += w + Theme.SECTION_GAP;
			lineBottom = Math.max(lineBottom, plate.bottom());
		}
		return out;
	}
}
