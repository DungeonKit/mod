package dev.dungeonkit.ui.screens

import dev.dungeonkit.ui.Theme
import dev.dungeonkit.ui.draw.DrawGeometry
import kotlin.math.sqrt

/**
 * The planet in the bottom right of Orbit's title backdrop (docs/DESIGN.md "Themed screens"): a sphere big enough that its
 * curve reads, lit from the upper left (towards the buttons) so its day side is a crescent and most of it lies in night under the
 * copyright line. Shaded in four flat tones stepped along the light (clean pixel-art bands, no dither), crossed by a few faint
 * tilted bands that follow its curve, rimmed by 1 px of atmosphere: the accent where the sun is on it, the border at night. A
 * small moon above it, lit the same way, for balance.
 *
 * Every pixel's colour is worked out once per screen size into runs of one colour along a row ([Runs]); a frame only fills those
 * runs, nothing is allocated.
 */
object Planet {
	/** The planet's radius is this share of the screen's shorter side, inside [MIN_RADIUS]..[MAX_RADIUS]. */
	private const val SIZE = 0.42f
	const val MIN_RADIUS = 60
	const val MAX_RADIUS = 260

	/** Where its centre lies: this share of its radius right of the right edge and under the bottom one. */
	private const val RIGHT = 0.18f
	private const val BELOW = 0.30f

	/** The light, from the upper left and a little from behind: a crescent of day along the edge, the rest night. */
	private const val LX = -0.70f
	private const val LY = -0.50f
	private const val LZ = -0.45f

	/** The moon's light comes more from the front (it stands elsewhere against the sun): half of it lit. */
	private const val MOON_LZ = 0.15f

	/** Light past these is the second, third and fourth tone (night below the first). */
	private val STEPS = floatArrayOf(0.02f, 0.20f, 0.42f)

	/**
	 * The surface bands: stretches of latitude (sin, -1..1) one tone darker. The pole leans a little right and towards us, so
	 * the bands curve with the sphere instead of crossing it as straight lines.
	 */
	private const val POLE_X = 0.25f
	private const val POLE_Y = -0.90f
	private const val POLE_Z = 0.12f
	private val BANDS = floatArrayOf(-0.20f, -0.10f, 0.30f, 0.36f)

	/** The moon: its radius a share of the planet's (at least [MOON_MIN]); its centre these shares of the planet's radius left of the right edge and over the bottom one. */
	private const val MOON = 0.07f
	private const val MOON_MIN = 5
	private const val MOON_LEFT = 0.22f
	private const val MOON_UP = 1.45f

	/**
	 * The colours: [tones] from night to day (4), [rimLit] the atmosphere on the day side, [rimDusk] between, [rimNight] the
	 * night side's edge, [band] how much darker a band is (mixed this far towards [deep]).
	 */
	class Palette(
		@JvmField val tones: IntArray,
		@JvmField val rimLit: Int,
		@JvmField val rimDusk: Int,
		@JvmField val rimNight: Int,
		@JvmField val deep: Int,
	) {
		/** A band's tone: one step darker; none on the night side (it would only add noise there). */
		internal val banded = IntArray(tones.size) { if (it == 0) tones[0] else tones[it - 1] }

		companion object {
			/** From the night and day colours, the accent and the border, the shade. The sunlit edge leans a little to the accent. */
			@JvmStatic
			fun of(night: Int, day: Int, accent: Int, border: Int, shade: Int): Palette = Palette(
				intArrayOf(night, Theme.mix(night, day, 0.5f), day, Theme.mix(day, accent, 0.3f)),
				accent, Theme.mix(accent, border, 0.5f), border, shade,
			)
		}
	}

	/** Its radius on a [w]x[h] screen. */
	@JvmStatic
	fun radius(w: Int, h: Int): Int = (minOf(w, h) * SIZE).toInt().coerceIn(MIN_RADIUS, MAX_RADIUS)

	@JvmStatic
	fun centreX(w: Int, h: Int): Int = w + (radius(w, h) * RIGHT).toInt()

	@JvmStatic
	fun centreY(w: Int, h: Int): Int = h + (radius(w, h) * BELOW).toInt()

	/** Runs of one colour, x0, y, x1, argb each, for one screen size and palette; rebuilt only when they change. */
	private object Runs {
		var w = -1
		var h = -1
		var palette: Palette? = null
		var data = IntArray(0)
		var size = 0

		fun add(x0: Int, y: Int, x1: Int, argb: Int) {
			if (size + 4 > data.size) data = data.copyOf(maxOf(256, data.size * 2))
			data[size] = x0
			data[size + 1] = y
			data[size + 2] = x1
			data[size + 3] = argb
			size += 4
		}
	}

	/** The planet and its moon over a [w]x[h] backdrop. */
	@JvmStatic
	fun draw(w: Int, h: Int, palette: Palette, sink: DrawGeometry.FillSink) {
		if (w <= 0 || h <= 0) return
		if (Runs.w != w || Runs.h != h || Runs.palette !== palette) build(w, h, palette)
		val d = Runs.data
		var i = 0
		while (i < Runs.size) {
			sink.fill(d[i], d[i + 1], d[i + 2], d[i + 1] + 1, d[i + 3])
			i += 4
		}
	}

	private fun build(w: Int, h: Int, palette: Palette) {
		Runs.w = w
		Runs.h = h
		Runs.palette = palette
		Runs.size = 0
		val r = radius(w, h)
		val cx = centreX(w, h)
		val cy = centreY(w, h)
		sphere(w, h, cx, cy, r, palette, moon = false)
		val m = maxOf(MOON_MIN, (r * MOON).toInt())
		sphere(w, h, w - (r * MOON_LEFT).toInt(), h - (r * MOON_UP).toInt(), m, palette, moon = true)
	}

	/**
	 * One lit sphere of radius [r] at ([cx], [cy]), row by row, its colours in runs, cut to the screen. The planet has bands and a
	 * rim all round; the [moon] has neither and its night side is the sky's: a crescent.
	 */
	private fun sphere(w: Int, h: Int, cx: Int, cy: Int, r: Int, p: Palette, moon: Boolean) {
		val z = if (moon) MOON_LZ else LZ
		val len = sqrt(LX * LX + LY * LY + z * z)
		val lx = LX / len
		val ly = LY / len
		val lz = z / len
		val pl = sqrt(POLE_X * POLE_X + POLE_Y * POLE_Y + POLE_Z * POLE_Z)
		val px = POLE_X / pl
		val py = POLE_Y / pl
		val pz = POLE_Z / pl
		val r2 = (r + 0.5f) * (r + 0.5f)
		val inner2 = (r - 0.5f) * (r - 0.5f)
		for (y in maxOf(0, cy - r) until minOf(h, cy + r + 1)) {
			var runX = -1
			var runC = 0
			for (x in maxOf(0, cx - r) until minOf(w, cx + r + 1)) {
				val dx = x - cx + 0.5f
				val dy = y - cy + 0.5f
				val d2 = dx * dx + dy * dy
				val c = if (d2 > r2) 0 else {
					val nx = dx / r
					val ny = dy / r
					val nz = sqrt(maxOf(0f, 1f - nx * nx - ny * ny))
					val light = nx * lx + ny * ly + nz * lz
					if (d2 > inner2) {
						// the edge: the atmosphere where the sun is on it, the border where it isn't
						when {
							light > STEPS[1] -> p.rimLit
							light > STEPS[0] - 0.12f -> p.rimDusk
							moon -> 0
							else -> p.rimNight
						}
					} else {
						var tone = 0
						while (tone < STEPS.size && light > STEPS[tone]) tone++
						val lat = nx * px + ny * py + nz * pz
						when {
							moon && tone == 0 -> 0
							!moon && inBand(lat) -> p.banded[tone]
							else -> p.tones[tone]
						}
					}
				}
				if (c != runC) {
					if (runC != 0) Runs.add(runX, y, x, runC)
					runX = x
					runC = c
				}
			}
			if (runC != 0) Runs.add(runX, y, minOf(w, cx + r + 1), runC)
		}
	}

	private fun inBand(lat: Float): Boolean {
		var i = 0
		while (i < BANDS.size) {
			if (lat >= BANDS[i] && lat < BANDS[i + 1]) return true
			i += 2
		}
		return false
	}
}
