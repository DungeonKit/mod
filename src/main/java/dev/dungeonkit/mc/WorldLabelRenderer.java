package dev.dungeonkit.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.ui.FontVersion;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLabel;
import dev.dungeonkit.ui.draw.DrawGeometry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Draws {@link WorldLabel}s the way vanilla draws name tags: on Fabric's {@code COLLECT_SUBMITS}, each label is
 * translated to its spot relative to the camera, turned to face it, scaled by {@link WorldLabel#scale} and submitted
 * as text with the plate's stone as its background colour and the rest of the plate beside it. Depth-tested, apart
 * from the sources added with {@link #addOnTop}. Display only.
 *
 * <p>Each source returns the same list instance until it changes; the text sequences and widths are built once per
 * change (and again if the language or the font changes), so an unchanged frame allocates nothing of ours.
 */
public final class WorldLabelRenderer {
	private final List<Source> sources = new ArrayList<>();
	private Language builtFor;
	private Object builtIn;
	private final PlateSink plate = new PlateSink();
	private boolean failureLogged;
	/** Hidden behind blocks, and the text a little in front of its plate, so that they never fight. */
	private static final Font.DisplayMode MODE = Font.DisplayMode.POLYGON_OFFSET;
	/**
	 * Drawn last and over everything, as the game draws a name tag seen through a wall: for labels over mobs that keep
	 * putting particles around themselves (a blaze's smoke rises through its label every tick).
	 */
	private static final Font.DisplayMode ON_TOP = Font.DisplayMode.SEE_THROUGH;

	/** The parts of a plate as standalone text backgrounds, placed relative to the text; one reused instance. */
	private static final class PlateSink implements DrawGeometry.FillSink {
		private SubmitNodeCollector out;
		private PoseStack pose;
		private float x, y;
		private Font.DisplayMode mode;

		@Override
		public void fill(int x0, int y0, int x1, int y1, int argb) {
			out.submitTextBackground(pose, x + x0, y + y0, x + x1, y + y1, argb, mode, LightCoordsUtil.FULL_BRIGHT);
		}
	}

	private static final class Source {
		final Supplier<List<WorldLabel>> supplier;
		final Font.DisplayMode mode;
		List<WorldLabel> built;
		final List<FormattedCharSequence> texts = new ArrayList<>();
		final List<Integer> widths = new ArrayList<>();

		Source(Supplier<List<WorldLabel>> supplier, Font.DisplayMode mode) {
			this.supplier = supplier;
			this.mode = mode;
		}

		void rebuild(List<WorldLabel> list, Font font, Language language) {
			built = list;
			texts.clear();
			widths.clear();
			for (WorldLabel l : list) {
				FormattedCharSequence seq = language.getVisualOrder(FormattedText.of(l.text()));
				texts.add(seq);
				widths.add(font.width(seq));
			}
		}
	}

	/** Adds a feature's labels; call before {@link #register()}. */
	public WorldLabelRenderer add(Supplier<List<WorldLabel>> source) {
		sources.add(new Source(source, MODE));
		return this;
	}

	/** Adds a feature's labels that are drawn over everything, walls and particles included; call before {@link #register()}. */
	public WorldLabelRenderer addOnTop(Supplier<List<WorldLabel>> source) {
		sources.add(new Source(source, ON_TOP));
		return this;
	}

	public void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(this::draw);
	}

	private void draw(LevelRenderContext ctx) {
		try {
			Font font = Minecraft.getInstance().font;
			Language language = Language.getInstance();
			boolean stale = language != builtFor || FontVersion.current() != builtIn;
			builtFor = language;
			builtIn = FontVersion.current();
			CameraRenderState camera = ctx.levelState().cameraRenderState;
			if (camera == null || camera.pos == null) return;
			Vec3 cam = camera.pos;
			PoseStack pose = ctx.poseStack();
			Look look = Look.current();
			int stone = look.surface();
			double lag = WorldHighlight.lag(WorldHighlightRenderer.partialTick());
			for (Source s : sources) {
				List<WorldLabel> list = s.supplier.get();
				if (list != s.built || stale) s.rebuild(list, font, language);
				for (int i = 0; i < list.size(); i++) {
					WorldLabel l = list.get(i);
					double distSq = l.distanceSq(cam.x, cam.y, cam.z);
					if (!WorldLabel.visible(distSq)) continue;
					float scale = WorldLabel.scale(Math.sqrt(distSq));
					pose.pushPose();
					pose.translate(l.x() - lag * l.dx() - cam.x, l.y() - lag * l.dy() - cam.y, l.z() - lag * l.dz() - cam.z);
					pose.rotate(camera.orientation);
					pose.scale(scale, -scale, scale);
					// The anchor is the bottom centre: text grows up from it (y flipped above), one line high.
					int width = s.widths.get(i);
					float x = -width / 2f, y = -WorldLabel.TEXT_RISE;
					// The stone behind the text stays the text's own background: that keeps both in one submit, so the
					// text is always drawn after it. Only what lies beside it is added.
					plate.out = ctx.submitNodeCollector();
					plate.pose = pose;
					plate.x = x;
					plate.y = y;
					plate.mode = s.mode;
					if (look.plain() || look.flat()) DrawGeometry.flatLabelPlate(plate, width, stone);
					else DrawGeometry.labelPlate(plate, width, stone);
					ctx.submitNodeCollector().submitText(pose, x, y, s.texts.get(i), false, s.mode,
							LightCoordsUtil.FULL_BRIGHT, look.label(l.colour()), stone, 0);
					pose.popPose();
				}
			}
		} catch (RuntimeException ex) {
			// A render hook must never crash the frame; log the first failure only.
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("World label failed; further failures are not logged", ex);
			}
		}
	}
}
