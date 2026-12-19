package dev.dungeonkit.core.screens

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A theme's marks for a field: many [small] ones, a few [large] ones, about [gap] px apart box to box. */
class FieldVocabulary(@JvmField val small: Array<Engraving>, @JvmField val large: Array<Engraving>, @JvmField val gap: Int) {
	/** The least room between two marks: the gap varies by a third either way, so the spacing doesn't read as a lattice. */
	val minGap: Int get() = gap - gap / 3

	/** The widest and the tallest mark. */
	val maxW: Int = (small + large).maxOf { it.w }
	val maxH: Int = (small + large).maxOf { it.h }
}

/**
 * Engravings scattered over a backdrop like a carved wall or a star chart: mark i is [marks] at ([xs], [ys]), its top left.
 * Made once per canvas and theme by [scatter]; drawing walks the arrays and allocates nothing.
 *
 * The scatter is a dart throw with a spacing check (Poisson-disc like), never a grid: large marks first, far apart, then the
 * small ones between them. A slow wave of density over the canvas leaves some stretches busier and some quieter, and marks
 * may hang over the canvas's edges, so the surface reads as worked by hand rather than printed.
 */
class EngraveField private constructor(
	/** The canvas the marks were scattered over: the screen rounded up to [STEP]. */
	@JvmField val w: Int,
	@JvmField val h: Int,
	@JvmField val marks: Array<Engraving>,
	@JvmField val xs: IntArray,
	@JvmField val ys: IntArray,
	/** Whether mark i is one of the vocabulary's large ones. */
	@JvmField val large: BooleanArray,
) {
	val size: Int get() = marks.size

	companion object {
		/** The canvas grows in these steps, so a small resize keeps every mark in place (a screen shows the canvas's top left). */
		const val STEP = 256

		/** Large marks keep this much room between each other. */
		const val LARGE_GAP = 48

		/** Candidates thrown: one per this many px² of canvas. */
		private const val SMALL_AREA = 60
		private const val LARGE_AREA = 9000

		/** One small mark in this many may run into a large one, as later cuts on an old wall do. */
		private const val OVERLAP_IN = 12

		/** The density wave: its least acceptance, and its wavelength range in px. */
		private const val SPARSE = 0.3f
		private const val WAVE_MIN = 260.0
		private const val WAVE_MAX = 620.0

		private const val CELL = 32

		/** The field for a [screenW]x[screenH] screen: deterministic for [seed], the same for every size within a [STEP]. */
		@JvmStatic
		fun scatter(screenW: Int, screenH: Int, seed: Long, v: FieldVocabulary): EngraveField {
			val cw = canvas(screenW)
			val ch = canvas(screenH)
			val rnd = Random(seed xor (cw.toLong() shl 32) xor ch.toLong())
			val wave = Wave(rnd)
			val b = Builder(cw, ch, v)
			repeat(cw * ch / LARGE_AREA) {
				val e = v.large[rnd.nextInt(v.large.size)]
				val x = rnd.nextInt(-e.w / 2, cw - e.w / 2)
				val y = rnd.nextInt(-e.h / 2, ch - e.h / 2)
				if (rnd.nextFloat() < wave.at(x + e.w / 2, y + e.h / 2) && b.free(x, y, e, LARGE_GAP, LARGE_GAP)) b.add(e, x, y, true)
			}
			repeat(cw * ch / SMALL_AREA) {
				val e = v.small[rnd.nextInt(v.small.size)]
				val x = rnd.nextInt(-e.w / 2, cw - e.w / 2)
				val y = rnd.nextInt(-e.h / 2, ch - e.h / 2)
				val gap = v.minGap + rnd.nextInt(v.gap - v.minGap + v.gap / 3 + 1)
				val overLarge = if (rnd.nextInt(OVERLAP_IN) == 0) -1 else gap
				if (rnd.nextFloat() < wave.at(x + e.w / 2, y + e.h / 2) && b.free(x, y, e, gap, overLarge)) b.add(e, x, y, false)
			}
			return b.build()
		}

		/** [size] rounded up to a whole [STEP]. */
		@JvmStatic
		fun canvas(size: Int): Int = (maxOf(size, 1) + STEP - 1) / STEP * STEP

		/** Whether the boxes ([ax], [ay], [aw]x[ah]) and ([bx], [by], [bw]x[bh]) keep [gap] px between them. */
		@JvmStatic
		fun apart(ax: Int, ay: Int, aw: Int, ah: Int, bx: Int, by: Int, bw: Int, bh: Int, gap: Int): Boolean =
			ax + aw + gap <= bx || bx + bw + gap <= ax || ay + ah + gap <= by || by + bh + gap <= ay
	}

	/** Three slow waves in random directions, summed to a density in [SPARSE]..1. */
	private class Wave(rnd: Random) {
		private val kx = DoubleArray(3)
		private val ky = DoubleArray(3)
		private val phase = DoubleArray(3)

		init {
			for (i in 0 until 3) {
				val angle = rnd.nextDouble(2 * PI)
				val k = 2 * PI / rnd.nextDouble(WAVE_MIN, WAVE_MAX)
				kx[i] = cos(angle) * k
				ky[i] = sin(angle) * k
				phase[i] = rnd.nextDouble(2 * PI)
			}
		}

		fun at(x: Int, y: Int): Float {
			var s = 0.0
			for (i in 0 until 3) s += sin(x * kx[i] + y * ky[i] + phase[i])
			return SPARSE + (1 - SPARSE) * ((s / 3 + 1) / 2).toFloat()
		}
	}

	/** The marks placed so far, bucketed by their top left in [CELL] px cells for the spacing check. */
	private class Builder(private val cw: Int, private val ch: Int, private val v: FieldVocabulary) {
		private val pad = maxOf(v.maxW, v.maxH)
		private val cols = (cw + 2 * pad) / CELL + 1
		private val rows = (ch + 2 * pad) / CELL + 1
		private val head = IntArray(cols * rows) { -1 }
		private var next = IntArray(256)
		private var xs = IntArray(256)
		private var ys = IntArray(256)
		private var large = BooleanArray(256)
		private val marks = ArrayList<Engraving>()

		private fun col(x: Int) = ((x + pad) / CELL).coerceIn(0, cols - 1)

		private fun row(y: Int) = ((y + pad) / CELL).coerceIn(0, rows - 1)

		/** Whether [e] at ([x], [y]) keeps [gap] from every small mark and [largeGap] from every large one (-1: may overlap). */
		fun free(x: Int, y: Int, e: Engraving, gap: Int, largeGap: Int): Boolean {
			val reach = maxOf(gap, largeGap, LARGE_GAP) + pad
			for (r in row(y - reach)..row(y + e.h + reach)) {
				for (c in col(x - reach)..col(x + e.w + reach)) {
					var i = head[r * cols + c]
					while (i >= 0) {
						val o = marks[i]
						val g = if (large[i]) largeGap else gap
						if (g >= 0 && !apart(x, y, e.w, e.h, xs[i], ys[i], o.w, o.h, g)) return false
						i = next[i]
					}
				}
			}
			return true
		}

		fun add(e: Engraving, x: Int, y: Int, isLarge: Boolean) {
			val i = marks.size
			if (i == xs.size) {
				next = next.copyOf(i * 2)
				xs = xs.copyOf(i * 2)
				ys = ys.copyOf(i * 2)
				large = large.copyOf(i * 2)
			}
			marks.add(e)
			xs[i] = x
			ys[i] = y
			large[i] = isLarge
			val cell = row(y) * cols + col(x)
			next[i] = head[cell]
			head[cell] = i
		}

		fun build(): EngraveField {
			val n = marks.size
			return EngraveField(cw, ch, marks.toTypedArray(), xs.copyOf(n), ys.copyOf(n), large.copyOf(n))
		}
	}
}

/** Each theme's field vocabulary; Competitive has none (plain). */
object FieldMarks {
	/** Fixed per theme: every screen of a theme shows the same wall, as one surface behind them all. */
	const val SEED = 0x2F6B_91C3L

	private val ORBIT = FieldVocabulary(
		arrayOf(
			Engravings.ORBIT_F_STAR, Engravings.ORBIT_F_STAR, Engravings.ORBIT_F_SPARK, Engravings.ORBIT_F_SPARK,
			Engravings.ORBIT_F_SPARK, Engravings.ORBIT_F_PLANET, Engravings.ORBIT_F_MOONLET, Engravings.ORBIT_F_CRESCENT,
			Engravings.ORBIT_F_RINGED, Engravings.ORBIT_F_ORBIT, Engravings.ORBIT_F_FIGURE_A, Engravings.ORBIT_F_FIGURE_B,
			Engravings.ORBIT_F_TICKS, Engravings.ORBIT_F_GRID,
		),
		arrayOf(Engravings.ORBIT_MOON, Engravings.ORBIT_STARS, Engravings.ORBIT_ELLIPSE),
		18,
	)
	private val CRYPT = FieldVocabulary(
		arrayOf(
			Engravings.CRYPT_F_RUNE_A, Engravings.CRYPT_F_RUNE_B, Engravings.CRYPT_F_RUNE_C, Engravings.CRYPT_F_RUNE_D,
			Engravings.CRYPT_F_RUNE_E, Engravings.CRYPT_F_SKULL, Engravings.CRYPT_F_FLAME, Engravings.CRYPT_F_CRACK,
			Engravings.CRYPT_F_CRACK_B, Engravings.CRYPT_F_CRACK_B, Engravings.CRYPT_F_CRESCENT, Engravings.CRYPT_F_SLAB,
			Engravings.CRYPT_F_CHISEL, Engravings.CRYPT_F_CHISEL,
		),
		arrayOf(Engravings.CRYPT_MOON, Engravings.CRYPT_RUNES, Engravings.CRYPT_STONES),
		16,
	)
	private val VIGIL = FieldVocabulary(
		arrayOf(
			Engravings.VIGIL_F_EYE, Engravings.VIGIL_F_EYE_SMALL, Engravings.VIGIL_F_EYE_SMALL, Engravings.VIGIL_F_FIRE,
			Engravings.VIGIL_F_EMBER, Engravings.VIGIL_F_EMBER, Engravings.VIGIL_F_DIAL, Engravings.VIGIL_F_KEYSTONE,
			Engravings.VIGIL_F_TOWER,
		),
		arrayOf(Engravings.VIGIL_EYE, Engravings.VIGIL_FIRES, Engravings.VIGIL_SUNDIAL),
		20,
	)

	@JvmStatic
	fun of(family: ScreenFamily): FieldVocabulary? = when (family) {
		ScreenFamily.SPACE -> ORBIT
		ScreenFamily.CRYPT -> CRYPT
		ScreenFamily.FLAT -> VIGIL
		ScreenFamily.PANORAMA -> null
	}
}
