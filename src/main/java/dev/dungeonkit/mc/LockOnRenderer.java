package dev.dungeonkit.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.ui.LockOn;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.draw.DrawGeometry;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws {@link LockOn} brackets round boxes (docs/DESIGN.md "World highlights"). Each box is drawn as a flat sheet through
 * its centre that faces the camera, scaled so one unit is one GUI pixel at that depth: the brackets are whole GUI pixels
 * wide and a fixed number of pixels from the box, near or far. The box on that sheet is the hull of its eight corners in
 * perspective, so the brackets hug the box as the game draws it.
 *
 * <p>Never through walls: only boxes of mobs the feature saw in line of sight are given here (the scanner checks it), and
 * they are drawn on top (else the brackets under a mob's feet would be inside the floor). Display only.
 */
public final class LockOnRenderer {
	/** Closer than this (blocks, along the view) a box gets no brackets: they would fill the screen. */
	static final double NEAR = 1.0;
	/** The vertical field of view's {@code 1 / tan(fov / 2)} when the projection isn't known: 70°. */
	private static final float FALLBACK_M11 = (float) (1 / Math.tan(Math.toRadians(35)));

	private final List<Supplier<List<WorldHighlight>>> sources = new ArrayList<>();
	private final BooleanSupplier motion;
	private final Sink sink = new Sink();
	private final Vector3f right = new Vector3f(), up = new Vector3f(), forward = new Vector3f();
	private boolean failureLogged;

	/** The rectangles of one box's brackets, into the sheet's pose; one reused instance. */
	private static final class Sink implements DrawGeometry.FillSink {
		SubmitNodeCollector out;
		PoseStack pose;

		@Override
		public void fill(int x0, int y0, int x1, int y1, int argb) {
			out.submitTextBackground(pose, x0, y0, x1, y1, argb, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT);
		}
	}

	/** {@code motion}: whether the brackets breathe now (off with Reduce motion or a theme without motion). */
	public LockOnRenderer(BooleanSupplier motion) {
		this.motion = motion;
	}

	/** Adds boxes to bracket; call before {@link #register()}. */
	public LockOnRenderer add(Supplier<List<WorldHighlight>> source) {
		sources.add(source);
		return this;
	}

	public void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(this::draw);
	}

	private void draw(LevelRenderContext ctx) {
		try {
			boolean any = false;
			for (Supplier<List<WorldHighlight>> s : sources) any |= !s.get().isEmpty();
			if (!any) return;
			CameraRenderState camera = ctx.levelState().cameraRenderState;
			if (camera == null || camera.pos == null) return;
			Vec3 cam = camera.pos;
			camera.orientation.transform(right.set(1, 0, 0));
			camera.orientation.transform(up.set(0, 1, 0));
			camera.orientation.transform(forward.set(0, 0, -1));
			float m11 = camera.projectionMatrix.m11();
			if (!(m11 > 0)) m11 = FALLBACK_M11;
			int guiHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
			if (guiHeight <= 0) return;
			boolean moving = motion.getAsBoolean();
			long now = System.currentTimeMillis();
			double lag = WorldHighlight.lag(WorldHighlightRenderer.partialTick());
			Look look = Look.current();
			PoseStack pose = ctx.poseStack();
			sink.out = ctx.submitNodeCollector();
			sink.pose = pose;
			for (Supplier<List<WorldHighlight>> s : sources) {
				for (WorldHighlight h : s.get()) {
					double ox = -lag * h.dx() - cam.x, oy = -lag * h.dy() - cam.y, oz = -lag * h.dz() - cam.z;
					double cx = (h.minX() + h.maxX()) / 2 + ox, cy = (h.minY() + h.maxY()) / 2 + oy, cz = (h.minZ() + h.maxZ()) / 2 + oz;
					double depth = cx * forward.x + cy * forward.y + cz * forward.z;
					if (depth < NEAR) continue;
					// World blocks per GUI pixel on the sheet at this depth.
					double unit = 2 * depth / (m11 * guiHeight);
					double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
					boolean behind = false;
					for (int corner = 0; corner < 8; corner++) {
						double vx = ((corner & 1) == 0 ? h.minX() : h.maxX()) + ox - cx;
						double vy = ((corner & 2) == 0 ? h.minY() : h.maxY()) + oy - cy;
						double vz = ((corner & 4) == 0 ? h.minZ() : h.maxZ()) + oz - cz;
						double d = depth + vx * forward.x + vy * forward.y + vz * forward.z;
						if (d < 0.05) {
							behind = true;
							break;
						}
						// Onto the sheet through the centre, in perspective, then into pixels (y down).
						double k = depth / d / unit;
						double px = (vx * right.x + vy * right.y + vz * right.z) * k;
						double py = -(vx * up.x + vy * up.y + vz * up.z) * k;
						minX = Math.min(minX, px);
						maxX = Math.max(maxX, px);
						minY = Math.min(minY, py);
						maxY = Math.max(maxY, py);
					}
					if (behind) continue;
					int[] r = LockOn.enclose(minX, minY, maxX, maxY);
					pose.pushPose();
					pose.translate(cx, cy, cz);
					pose.rotate(camera.orientation);
					float scale = (float) unit;
					pose.scale(scale, -scale, scale);
					LockOn.brackets(sink, r[0], r[1], r[2], r[3], now, moving, look.labelTint(h.outline()));
					pose.popPose();
				}
			}
		} catch (RuntimeException ex) {
			// A render hook must never crash the frame; log the first failure only.
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("Lock-on brackets failed; further failures are not logged", ex);
			}
		}
	}
}
