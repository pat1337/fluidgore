package dev.fluidgore.material;

import dev.fluidgore.anatomy.SheepSheet;

/**
 * A whole body in a fire, in real time, from the outside in. Plain numbers only, so the server can run it too (a kept
 * body burns on there, see {@code server/BurningBodies}) and every screen agrees.
 * <ol>
 * <li>Its fleece, if it has one, lies over the hide as a layer of wool that holds still air, and passes little heat on:
 *     the outside chars black while the skin under it may be untouched (Agriculture Victoria, Assessing sheep after a
 *     bushfire: "The outside of the fleece can be quite charred, yet the underlying skin may be completely unaffected").
 *     Wool puts itself out once nothing heats it, but burns while a fire does: loose sheep's wool in the cone
 *     calorimeter caught within 25 s at 25 to 75 kW/m2 and gave 15 to 16 kJ a gram (Sonnier et al. 2023, Molecules
 *     28:5175, section 2.1, Table 1). So in flames the fleece burns away from the outside, at the heat it was seen to
 *     give at the flux reaching it over the heat a gram gives, and what is left still insulates the hide.</li>
 * <li>Its hide, the sheep's {@link SheepSheet#SKIN_MM} of skin (every animal's, for now), over the fat under it, dries
 *     and chars layer by layer ({@link Slab}). Charred through to its back, it splits and the fat under it runs out
 *     into the fire (DeHaan and Nurbakhsh 2001: given "an external flame source sustained for several minutes", "the
 *     skin of a body can char and split and the melted subcutaneous fat be released").</li>
 * <li>Then it burns on its own fat, whether a fire is under it or not, at the rate a carcass was measured to: a 95 kg
 *     pig lost 1.5 g a second over more than six and a half hours (DeHaan and Nurbakhsh 2001, J. Forensic Sci.
 *     46:1076-1081, abstract). It goes out with about half of the body left, charred flesh and bone (DeHaan's other pig, burnt out
 *     after 6 h, as Yerman et al. 2018 report it, Fire Safety J. 98:63, p. 64).</li>
 * <li>A fire that goes on under it (a campfire, a fire on netherrack, lava) burns the rest away too: an open fire fed
 *     without end needs at least five times the body's weight in dry wood to leave less than a tenth of it (Yerman et
 *     al. 2018, conclusion 3), pine of 17.7 MJ/kg (their Table 2), so the body goes at the fire's heat over 88.5 MJ a
 *     kilogram.</li>
 * </ol>
 * How a body's own fire goes with its size has not been measured (the bodies burnt were of 50 to 95 kg): it is taken
 * to go with its surface, its weight to the two thirds. Lava, which no one has burnt a carcass in, burns a body away as
 * the flames of a fire block do (as {@link Exposure} counts its radiant heat). Every body has the sheep's share of bone
 * and a sheep's skin area for its weight; the fat's inner face takes no heat; the whole of a fire's heat counts against
 * the body, and "at least five times" its weight in wood is taken as five.
 */
public final class Carcass {
	/** What a carcass's own fire burns, kg a second: DeHaan and Nurbakhsh's 95 kg pig, 1.5 g/s. */
	static final double OWN_KG_S = 1.5E-3;
	static final double PIG_KG = 95.0;
	/** The share of the body its own fire takes before it goes out: half (DeHaan, as Yerman et al. report it). */
	public static final float OWN_TAKES = 0.5F;
	/** Joules an open wood fire spends on each kilogram of body it burns away: 5 x 17.7 MJ (Yerman et al. 2018). */
	static final double DESTROYS = 5.0 * 17.7E6;
	/**
	 * The fleece's conductivity, W/m K: about 1.5 clo a centimetre in still air, on a model sheep (Bennett and Hutchinson
	 * 1964, Aust. J. Agric. Res. 15:427-445, abstract), a clo being 0.155 m2 K/W (ISO 9920). On live wethers the slope
	 * was as little as 0.6 clo a centimetre (Joyce and Blaxter 1964, Br. J. Nutr. 18:5, Table 9).
	 */
	static final double FLEECE_K = 0.01 / (1.5 * 0.155);
	/**
	 * The fleece's density, kg of clean wool in a cubic metre of it: 0.189 g on a square centimetre of mid-side skin under
	 * a 6.9 cm staple (Young and Chapman 1958, Aust. J. Agric. Res. 9:363, as Woolwise WOOL412/512 Topic 2, Fig. 2.3,
	 * gives them), about 2 % of it fibre, as Bosman (1934, Onderstepoort J. Vet. Sci. Anim. Ind. 3:217, Table 1) counted
	 * on Merino ewes.
	 */
	static final double FLEECE_DENSITY = 0.189 / 6.9 * 1000.0;
	/**
	 * The heat loose sheep's wool gave at each flux in the cone calorimeter, W/m2, peak, without a grid: 186, 208, 284
	 * and 333 kW/m2 at 25, 35, 50 and 75 kW/m2 (Sonnier et al. 2023, Table 1). Below 25 it was not tested, and is taken
	 * not to burn; above 75 it is held at 333.
	 */
	private static final double[] WOOL_FLUX = {25.0E3, 35.0E3, 50.0E3, 75.0E3};
	private static final double[] WOOL_GIVES = {186.0E3, 208.0E3, 284.0E3, 333.0E3};
	/** Joules a kilogram of wool gives burning: 15.5 kJ/g, the middle of Sonnier et al.'s 15 to 16. */
	private static final double WOOL_JOULES = 15.5E6;
	/**
	 * How deep a full fleece is, metres: the vanilla fleece stands 1.75 pixels off the body, and the ewe is drawn at 45/9.5
	 * cm a pixel (her 45 cm, the most that fits the fleece; tools/SheepAnatomyModels): 8.3 cm.
	 */
	public static final double FLEECE_M = 1.75 * 0.45 / 9.5;
	/** Where the visible burn stands when the hide has split and the body catches (see {@code wound/Cremation}): set by hand. */
	public static final float CATCHES = 0.06F;
	/** What of a body is bone, the sheet's carcase bones: the rest can burn away. */
	private static final double BONE = SheepSheet.kg("bone") / SheepSheet.LIVE_KG;
	/** Where the visible burn stands when its own fire has burnt out (see {@link #burn}). */
	public static final float OWN_END = (float) (CATCHES + (1.0F - CATCHES) * OWN_TAKES / (1.0 - BONE));

	private final double kg;
	/** What can burn away: all but the bones of the carcase (the sheet's share). */
	private final double soft;
	/** Whether it had a fleece. */
	private final boolean fleeced;
	/** The hide's layers, then the fat's under it. */
	private final int hideCells;
	private final double[] dx;
	/** Each layer's temperature, degrees C, and the share of its water it still holds. */
	public final float[] temp;
	public final float[] water;
	/** Metres of fleece left on it, 0 for a shorn or bare body. */
	public double fleece;
	/** Kilograms burnt away. */
	public double lost;
	/** The hide has charred through: the body burns on its own fat. */
	public boolean split;

	/** A body of {@code kg}, at {@code celsius}, in a full fleece if {@code fleeced}. */
	public Carcass(double kg, boolean fleeced, float celsius) {
		this.kg = kg;
		this.soft = kg * (1.0 - BONE);
		this.fleeced = fleeced;
		this.fleece = fleeced ? FLEECE_M : 0.0;
		double[] hide = Slab.layers(SheepSheet.SKIN_MM / 1000.0);
		// The fat under the hide: the sheet's subcutaneous fat, this body's share of it by weight, spread over its skin.
		double fatKg = SheepSheet.kg("fat_subcutaneous") / SheepSheet.LIVE_KG * kg;
		double[] fat = Slab.layers(fatKg / SheepSheet.SEPARABLE_FAT.density(Condition.AMBIENT) / area(kg));
		this.hideCells = hide.length;
		this.dx = new double[hide.length + fat.length];
		System.arraycopy(hide, 0, dx, 0, hide.length);
		System.arraycopy(fat, 0, dx, hide.length, fat.length);
		this.temp = new float[dx.length];
		this.water = new float[dx.length];
		java.util.Arrays.fill(temp, celsius);
		java.util.Arrays.fill(water, 1.0F);
	}

	/**
	 * A sheep's skin area, square metres, from its weight in kilograms: 0.12 W^0.57, measured on farm animals with a
	 * rolling cylinder (Brody 1945, Bioenergetics and Growth, Table 13.9, p. 403): 1.1 m2 for the sheet's ewe.
	 */
	static double area(double kg) {
		return 0.12 * Math.pow(kg, 0.57);
	}

	/** What its own fire burns, kg a second: the pig's, by its surface. */
	public static double ownRate(double kg) {
		return OWN_KG_S * Math.pow(kg / PIG_KG, 2.0 / 3.0);
	}

	/** Seconds a body of {@code kg} burns on its own fat once it has caught. */
	public static double ownSeconds(double kg) {
		return OWN_TAKES * kg / ownRate(kg);
	}

	/** True while it burns on its own fat: caught, and with its own fire's share still to burn. */
	public boolean ownFire() {
		return split && lost < OWN_TAKES * kg;
	}

	/** True once there is nothing left to burn but bone. */
	public boolean spent() {
		return lost >= soft;
	}

	/**
	 * Advances it {@code seconds} in {@code around}: the fleece and hide take heat; once split, it burns on its own fat
	 * if {@code own} (not put out), and a fire under it ({@code around.kw()}) burns it away besides.
	 */
	public void step(Exposure around, boolean own, double seconds) {
		Slab.Surround surround = surround(around);
		if (fleece > 0.0) {
			// The fleece burns away from the outside while the fire heats it hard enough, at the heat wool gave at that
			// flux over the heat a gram gives; the rest of it lies between the fire and the hide.
			double gives = woolGives(incident(around));
			if (gives > 0.0) {
				fleece = Math.max(0.0, fleece - gives / WOOL_JOULES / FLEECE_DENSITY * seconds);
			}

			surround = through(surround, fleece / FLEECE_K);
		}

		int n = dx.length;
		double[] capacity = new double[n];
		double[] conductivity = new double[n];
		double[] waterKg = new double[n];
		Slab.tissue(SheepSheet.SKIN, temp, water, dx, 0, hideCells, capacity, conductivity, waterKg);
		Slab.tissue(SheepSheet.SEPARABLE_FAT, temp, water, dx, hideCells, n, capacity, conductivity, waterKg);
		Slab.solve(dx, capacity, conductivity, waterKg, temp, water, surround, seconds);
		if (!split && temp[hideCells - 1] >= Thermal.PYROLYSIS) {
			split = true;
		}

		if (split && !spent()) {
			double rate = (own && ownFire() ? ownRate(kg) : 0.0) + around.kw() * 1000.0 / DESTROYS;
			lost = Math.min(soft, lost + rate * seconds);
		}
	}

	/**
	 * The heat flux reaching a cold surface in {@code around}, W/m2: in flames or lava their radiation and convection, and
	 * beside a fire its radiant heat.
	 */
	private static double incident(Exposure around) {
		if (around.flame() || around.heat() >= Exposure.MAGMA) {
			double t = Math.max(around.heat(), Exposure.FIRE) + 273.15;
			double cold = Condition.AMBIENT + 273.15;
			return Thermal.SIGMA * (t * t * t * t - cold * cold * cold * cold) + Thermal.ENGULFED * (t - cold);
		}

		return around.beside();
	}

	/** The heat burning wool gives at {@code flux}, W/m2 (Sonnier et al.): none below the lowest flux tested. */
	static double woolGives(double flux) {
		if (flux < WOOL_FLUX[0]) {
			return 0.0;
		}

		for (int i = 1; i < WOOL_FLUX.length; i++) {
			if (flux <= WOOL_FLUX[i]) {
				return WOOL_GIVES[i - 1] + (WOOL_GIVES[i] - WOOL_GIVES[i - 1]) * (flux - WOOL_FLUX[i - 1]) / (WOOL_FLUX[i] - WOOL_FLUX[i - 1]);
			}
		}

		return WOOL_GIVES[WOOL_GIVES.length - 1];
	}

	/**
	 * {@code s} seen through a layer of {@code resistance} m2 K/W: the film and the layer in series, as one coefficient
	 * carrying heat from what lies round it (its radiation and gas taken together at their weighted temperature).
	 */
	private static Slab.Surround through(Slab.Surround s, double resistance) {
		if (resistance <= 0.0) {
			return s;
		}

		double radiative = s.emissivity() * Thermal.SIGMA * 4.0 * Math.pow((s.radiant() + s.gas()) / 2.0 + 273.15, 3.0);
		double film = s.convection() + radiative;
		double outside = film <= 0.0 ? s.gas() : (s.convection() * s.gas() + radiative * s.radiant()) / film;
		return new Slab.Surround(outside, 1.0 / (1.0 / Math.max(1.0E-6, film) + resistance), outside, 0.0);
	}

	/** What lies round it: engulfed in flames or lava, or still air with the radiant heat of fires beside it. */
	private Slab.Surround surround(Exposure around) {
		double takes = fleece > 0.0 ? Thermal.COAT : charred() > 0.0F ? Thermal.CHAR : Thermal.RAW;
		double gas = around.heat();
		if (around.submerged()) {
			return new Slab.Surround(gas, Thermal.sphere(Thermal.WATER, Thermal.WATER_EXPANDS, size(), temp[0] - gas), gas, 0.0);
		}

		if (gas >= Exposure.MAGMA || around.flame()) {
			return new Slab.Surround(Math.max(gas, Exposure.FIRE), Thermal.ENGULFED, Math.max(gas, Exposure.FIRE), takes);
		}

		double ambient = gas + 273.15;
		double radiant = Math.pow(ambient * ambient * ambient * ambient + around.beside() / Thermal.SIGMA, 0.25) - 273.15;
		return new Slab.Surround(gas, Thermal.sphere(Thermal.AIR, 1.0 / (273.15 + 35.0), size(), temp[0] - gas), radiant, takes);
	}

	/** About how big it is across, metres: a sphere of its weight in water. */
	private double size() {
		return Math.cbrt(6.0 * kg / 1000.0 / Math.PI);
	}

	/** How much of a full fleece has burnt away, 0..1 (0 for a body that had none). */
	public float fleeceBurnt() {
		return fleeced ? (float) (1.0 - fleece / FLEECE_M) : 0.0F;
	}

	/** How far the char has gone into the hide, 0..1. */
	public float charred() {
		return charred(0, hideCells, Thermal.CHARS);
	}

	/**
	 * How the outside of its hide looks, on the scale of {@code wound/Burns}' tint (0.4 roasted brown, 1 charred black):
	 * seared as far as its surface has cooked, then charred as a loose piece's surface chars ({@link Thermal}), black
	 * at the heat that pyrolyses it. Under a fleece it cannot be seen, but it is the hide's all the same.
	 */
	public float surface() {
		float t = temp[0];
		float chars = (t - Thermal.CHARS) / (Thermal.PYROLYSIS - Thermal.CHARS);
		return chars > 0.0F ? 0.4F + 0.6F * Math.min(1.0F, chars) : 0.4F * Thermal.cooks(t);
	}

	/** The share of its water the hide still holds, 0..1: it hisses and steams while this falls. */
	public float hideWater() {
		float sum = 0.0F;
		for (int i = 0; i < hideCells; i++) {
			sum += water[i];
		}

		return sum / hideCells;
	}

	/** The share of the depth of layers {@code from} to {@code to} at {@code celsius} or hotter, from the outside in. */
	private float charred(int from, int to, float celsius) {
		double depth = 0.0;
		double done = 0.0;
		for (int i = from; i < to; i++) {
			depth += dx[i];
			if (temp[i] >= celsius) {
				done += dx[i];
			}
		}

		return (float) (done / depth);
	}

	/**
	 * How far it has burnt, 0..1, for the picture: up to {@link #CATCHES} as the char goes through the fleece and the
	 * hide, then by the share of what can burn that is gone.
	 */
	public float burn() {
		if (!split) {
			float into = fleeced ? 0.5F * fleeceBurnt() + 0.5F * charred() : charred();
			return CATCHES * Math.min(1.0F, into);
		}

		return (float) (CATCHES + (1.0F - CATCHES) * Math.min(1.0, lost / soft));
	}

	/** Takes the burn the picture says (a body read from a record, or burnt alive) as kilograms gone and the hide split. */
	public void burnt(float burn) {
		if (burn >= CATCHES) {
			split = true;
			fleece = 0.0;
			lost = Math.max(lost, soft * (burn - CATCHES) / (1.0F - CATCHES));
			for (int i = 0; i < hideCells; i++) {
				temp[i] = Math.max(temp[i], Thermal.PYROLYSIS);
				water[i] = 0.0F;
			}
		}
	}
}
