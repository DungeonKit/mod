package dev.dungeonkit.mc;

import dev.dungeonkit.DungeonKit;
import dev.dungeonkit.ui.Look;
import dev.dungeonkit.ui.Theme;
import dev.dungeonkit.ui.WorldHighlight;
import dev.dungeonkit.ui.WorldLine;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws {@link WorldHighlight}s through vanilla's gizmo pipeline: Fabric's {@code BEFORE_GIZMOS} fires just before
 * the level renderer drains this frame's render-thread gizmos, so cuboids added there are drawn the same frame,
 * depth-tested (never through walls) and never persist. Display only.
 *
 * <p>Each source returns the same list instance until it changes; the boxes and styles built from it are cached, so
 * an unchanged frame only allocates what the gizmo API itself does. {@link WorldLine}s (puzzle beams) go the same way
 * through {@code Gizmos.line}. A {@linkplain WorldHighlight#moving() moving} box (a mob) is drawn back along its last
 * tick's motion by the frame's partial tick, so it glides with the mob like vanilla's own entity rendering.
 */
public final class WorldHighlightRenderer {
	private final List<Source> sources = new ArrayList<>();
	private final List<LineSource> lineSources = new ArrayList<>();
	private boolean failureLogged;

	private static final class Source {
		final Supplier<List<WorldHighlight>> supplier;
		/** The outline's width in pixels, asked every frame (a feature's style option can change it). */
		final DoubleSupplier width;
		List<WorldHighlight> built;
		double builtWidth;
		/** The look and the blue ({@link Look#state} of {@link Theme#INFO}) the styles were made in: a theme switch remakes them. */
		Look builtLook;
		int builtBlue;
		final List<AABB> boxes = new ArrayList<>();
		final List<GizmoStyle> styles = new ArrayList<>();
		boolean anyMoving;

		Source(Supplier<List<WorldHighlight>> supplier, DoubleSupplier width) {
			this.supplier = supplier;
			this.width = width;
		}

		void rebuild(List<WorldHighlight> list, Look look, double lineWidth) {
			built = list;
			builtWidth = lineWidth;
			float w = (float) lineWidth;
			builtLook = look;
			builtBlue = look.state(Theme.INFO);
			boxes.clear();
			styles.clear();
			anyMoving = false;
			for (WorldHighlight h : list) {
				anyMoving |= h.moving();
				boxes.add(new AABB(h.minX(), h.minY(), h.minZ(), h.maxX(), h.maxY(), h.maxZ()));
				int outline = look.labelTint(h.outline());
				styles.add(h.filled() ? GizmoStyle.strokeAndFill(outline, w, look.labelTint(h.fill()))
						: GizmoStyle.stroke(outline, w));
			}
		}
	}

	private static final class LineSource {
		final Supplier<List<WorldLine>> supplier;
		List<WorldLine> built;
		final List<Vec3> ends = new ArrayList<>();
		final List<WorldLine> lines = new ArrayList<>();

		LineSource(Supplier<List<WorldLine>> supplier) {
			this.supplier = supplier;
		}

		void rebuild(List<WorldLine> list) {
			built = list;
			ends.clear();
			lines.clear();
			for (WorldLine l : list) {
				ends.add(new Vec3(l.x1(), l.y1(), l.z1()));
				ends.add(new Vec3(l.x2(), l.y2(), l.z2()));
				lines.add(l);
			}
		}
	}

	/** Adds a feature's lines; call before {@link #register()}. */
	public WorldHighlightRenderer addLines(Supplier<List<WorldLine>> source) {
		lineSources.add(new LineSource(source));
		return this;
	}

	/** Adds a feature's highlights; call before {@link #register()}. */
	public WorldHighlightRenderer add(Supplier<List<WorldHighlight>> source) {
		return add(source, () -> WorldHighlight.OUTLINE_WIDTH);
	}

	/** Adds a feature's highlights with an outline as wide as {@code width} says each frame; call before {@link #register()}. */
	public WorldHighlightRenderer add(Supplier<List<WorldHighlight>> source, DoubleSupplier width) {
		sources.add(new Source(source, width));
		return this;
	}

	/** This frame's progress through the current tick (0..1), as vanilla uses for entity interpolation. */
	static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	public void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(this::draw);
	}

	private void draw(LevelRenderContext ctx) {
		try {
			boolean any = false;
			Look look = Look.current();
			for (Source s : sources) {
				List<WorldHighlight> list = s.supplier.get();
				double width = s.width.getAsDouble();
				if (list != s.built || look != s.builtLook || look.state(Theme.INFO) != s.builtBlue || width != s.builtWidth) {
					s.rebuild(list, look, width);
				}
				any |= !list.isEmpty();
			}
			for (LineSource s : lineSources) {
				List<WorldLine> list = s.supplier.get();
				if (list != s.built) s.rebuild(list);
				any |= !list.isEmpty();
			}
			if (!any) return;
			// Opened here, not assumed open: restores whatever collector was active when it closes.
			try (Gizmos.TemporaryCollection ignored = ctx.levelRenderer().collectPerFrameRenderThreadGizmos()) {
				double lag = WorldHighlight.lag(partialTick());
				for (Source s : sources) {
					for (int i = 0; i < s.boxes.size(); i++) {
						AABB box = s.boxes.get(i);
						if (s.anyMoving && lag > 0) {
							WorldHighlight h = s.built.get(i);
							// AABB is immutable and the gizmo keeps it for the frame: one per moving box per frame.
							if (h.moving()) box = box.move(-lag * h.dx(), -lag * h.dy(), -lag * h.dz());
						}
						Gizmos.cuboid(box, s.styles.get(i));
					}
				}
				for (LineSource s : lineSources) {
					for (int i = 0; i < s.lines.size(); i++) {
						Gizmos.line(s.ends.get(2 * i), s.ends.get(2 * i + 1), look.labelTint(s.lines.get(i).colour()), WorldLine.WIDTH);
					}
				}
			}
		} catch (RuntimeException ex) {
			// A render hook must never crash the frame; log the first failure only.
			if (!failureLogged) {
				failureLogged = true;
				DungeonKit.LOG.error("World highlight failed; further failures are not logged", ex);
			}
		}
	}
}
