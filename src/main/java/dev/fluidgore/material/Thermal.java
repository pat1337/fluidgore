package dev.fluidgore.material;

import net.minecraft.util.Mth;

/**
 * Heat and water working on one piece over time, the same rule for every piece of a body whoever owns it. It runs
 * whether the piece moves or lies still, and what it does stays done: a piece taken out of the fire cools, but it stays
 * as cooked, as charred and as dry as it got.
 *
 * <ul>
 *   <li>Heat comes in at its surface from what lies round it and goes into it layer by layer through its own tissue
 *   ({@link Slab}), in real seconds times the burning speed.</li>
 *   <li>Where it still holds water, a layer stays at 100 C while the water boils off: the surface dries and grows hot
 *   while the inside is still wet.</li>
 *   <li>From 48 C the protein sets (cooked), as far as its surface's temperature takes it; from 237 C the surface
 *   chars. Both follow the surface's temperature at once: how long it is held there does not count.</li>
 *   <li>Dry enough (under 12% water left) and hot enough, what can burn in it catches: on its own at its
 *   {@link Material#ignites}, from a flame at its {@link Material#catches}. It burns while a fire or a flame feeds it
 *   and goes out without: a loose piece has no wick of char to keep a flame of its own. Water puts it out, and rain
 *   unless it lies in lava.</li>
 *   <li>Fat runs once it melts: grease drips from it.</li>
 *   <li>Charring cracks it: char past its material's {@link Material#brittle} and a hard landing breaks it up.</li>
 * </ul>
 *
 * The temperatures at which these happen and the heat reaching and going through it are read (see each); how fast
 * molten fat runs out, water soaks back in and loose blood sets, and how dry a surface must be to catch, are set by
 * hand.
 */
public final class Thermal {
	public static final int IGNITED = 1;
	public static final int EXTINGUISHED = 1 << 1;
	/** Boiling off its water. */
	public static final int STEAMING = 1 << 2;
	/** Charring now. */
	public static final int SMOKING = 1 << 3;
	public static final int FLAMING = 1 << 4;
	/** Hot fat running out of it. */
	public static final int DRIPPING = 1 << 5;
	/** A hot piece that went into water just now: a hiss and a puff of steam. */
	public static final int QUENCHED = 1 << 6;
	/** Water (or rain) at work on it: soaking back in, rinsing loose blood out. */
	public static final int WASHED = 1 << 7;
	/** Below freezing: frost on it, steaming off as it warms. */
	public static final int FROSTED = 1 << 8;

	/** Water boils at 99.97 C at sea level (NIST Chemistry WebBook, water at 0.101325 MPa, IAPWS-95). */
	private static final float BOIL = 100.0F;
	/**
	 * How far meat has cooked at each temperature: the share of its myoglobin denatured in lamb chops cooked to that
	 * centre temperature (Sen et al. 2014, J. Food Sci. Technol. 51:970, Table 1: 25.7 % at 51 C, 45.7 at 65, 62.6 at
	 * 71, 77.3 at 79), as a share of the most (at 79 C), from 48 C, where the muscle proteins of beef begin to denature
	 * (Agafonkina et al. 2019, Theory and Practice of Meat Processing 4(3):19-23). No lamb figure was found for that.
	 */
	private static final float[] COOK_C = {48.0F, 51.0F, 65.0F, 71.0F, 79.0F};
	private static final float[] COOKS = {0.0F, 25.7F / 77.3F, 45.7F / 77.3F, 62.6F / 77.3F, 1.0F};
	/**
	 * Tissue chars from 237 C, and fully by 318 C: the second and third peaks of mass loss of sheep collagen
	 * (thermogravimetry of native sheep fibrocartilage, Trindade et al. 2025, Front. Bioeng. Biotechnol. 13:1725134).
	 * The source gives the mass lost, not the colour: the char is taken to go with it, straight across between them.
	 */
	private static final float CHARS = 237.0F;
	private static final float PYROLYSIS = 318.0F;
	/**
	 * Fat runs from 41.2 C: the slip melting point of the subcutaneous fat of purebred Merino lambs on a plain diet
	 * (Flakemore et al. 2014, Animal and Veterinary Sciences 2(3):75-80, Table 3).
	 */
	private static final float FAT_MELTS = 41.2F;
	/**
	 * A piece burning on its own flame: 900 C, the continuous flame region of small fires (NUREG-1805 p. 3-14); DeHaan
	 * et al. (1999) measured up to 911 C over burning pork fat.
	 */
	private static final float OWN_FLAME = 900.0F;
	/**
	 * How fast burning fat goes, metres a second from each burning face: lard burns down 4 mm a minute (US Coast Guard
	 * CHRIS manual, "Oils, edible: lard", item 4.9).
	 */
	private static final double BURNS = 0.004 / 60.0;
	/** Heat carried in by the gas of a fire to a surface in it, W/m2K (EN 1991-1-2:2002, 3.2.1(2)). */
	private static final double ENGULFED = 25.0;
	/**
	 * How much of the heat radiated at it a surface takes, and gives off: raw tissue 0.972 (human skin, Charlton et al.
	 * 2020, PLoS One 15:e0241843), char 0.85 (Jones et al. 2019, J. Energy Inst. 92:523), a coat or keratin 0.86 (mammal
	 * pelage, McGowan et al. 2018). All are measured in the long-wave infrared; the flames' heat lies shorter.
	 */
	private static final double RAW = 0.972;
	private static final double CHAR = 0.85;
	private static final double COAT = 0.86;
	/** The Stefan-Boltzmann constant, W m^-2 K^-4 (NIST, CODATA: exact). */
	private static final double SIGMA = 5.670374419E-8;
	/** Standard gravity, m/s2 (exact by definition). */
	private static final double GRAVITY = 9.80665;
	/**
	 * Air at a 35 C film: Prandtl number, kinematic viscosity and thermal diffusivity (m2/s), conductivity (W/m K)
	 * (Lienhard and Lienhard, A Heat Transfer Textbook, 6th ed., Example 8.1). Taken at every temperature.
	 */
	private static final double[] AIR = {0.710, 1.643E-5, 2.315E-5, 0.02672};
	/**
	 * Water at 20 C and 0.101325 MPa (NIST Chemistry WebBook, IAPWS-95): Prandtl number, kinematic viscosity (m2/s),
	 * thermal diffusivity (m2/s) and conductivity (W/m K), from its density 998.207 kg/m3, viscosity 1001.60 uPa s,
	 * specific heat 4.18405 kJ/kg K and conductivity 0.598012 W/m K; its expansion 3.788e-4 /K is the mean from 20 to
	 * 60 C (density 983.196 kg/m3 at 60 C).
	 */
	private static final double[] WATER = {7.0078, 1.00340E-6, 1.43184E-7, 0.598012};
	private static final double WATER_EXPANDS = 3.788E-4;
	/** Set by hand: how fast molten fat runs out of a piece, a share of its fat a second, once it is past melting. */
	private static final double RENDERS = 0.006;
	/** Set by hand: how fast water soaks back into a piece in water, a share of its fresh water a second (rain a quarter). */
	private static final double SOAKS = 0.04;
	/** Set by hand: how fast the loose blood of a piece sets as it cooks, a share a second. */
	private static final float SETS_BLOOD = 0.04F;

	private Thermal() {
	}

	/**
	 * {@code ticks} of {@code exposure} on a piece of {@code material} in {@code condition}, {@code thickness} model
	 * pixels through at its thinnest, at {@code pace} times real time (the burning speed). Heat works through it as
	 * through a slab of its tissue ({@link Slab}). Returns what happened, as the flags above.
	 */
	public static int step(Material material, Condition c, Exposure exposure, float thickness, int ticks, float pace) {
		double seconds = ticks / 20.0 * pace;
		int events = 0;
		float before = c.temperature;
		boolean wasBurning = c.burning;
		if (c.burning && (exposure.submerged() || exposure.rained() && exposure.heat() < Exposure.LAVA)) {
			c.burning = false;
		}

		c.layers();
		float surfaceWater = c.wet[0];
		double half = material.half(thickness);
		double surface = Slab.step(material.made(), c.cells, c.wet, half, around(material, c, exposure, 2.0 * half), seconds);
		c.laid((float) surface);
		if (exposure.submerged() && before > BOIL) {
			events |= QUENCHED;
		}

		if (c.wet[0] < surfaceWater) {
			// Its water boiling off at the surface; the loose blood dries with it.
			c.fluid *= surfaceWater > 0.0F ? c.wet[0] / surfaceWater : 0.0F;
			events |= STEAMING;
		} else if (exposure.submerged() || exposure.rained()) {
			// Soaks back in at the surface, less the more it is cooked or charred; the loose blood washes away.
			float cap = soaks(c);
			float wet = (float) (seconds * SOAKS * (exposure.submerged() ? 1.0 : 0.25));
			if (c.wet[0] < cap) {
				c.wet[0] = Math.min(cap, c.wet[0] + wet);
				c.laid(c.temperature);
			}

			c.fluid = Math.max(0.0F, c.fluid - wet * 2.0F);
			events |= WASHED;
		}

		float done = cooks(c.temperature);
		if (done > c.cooked) {
			c.cooked = done;
			// Set blood does not run.
			c.fluid *= 1.0F - Math.min(1.0F, (float) seconds * SETS_BLOOD);
		}

		if (material.bone()) {
			// Bone goes as far as its temperature takes it (BurntBone: the colours of sheep bone heated to it), once its
			// water has boiled off.
			float most = dev.fluidgore.wound.BurntBone.heat(c.temperature);
			if (c.temperature > BOIL && c.charred < most) {
				c.charred = most;
				events |= SMOKING;
			}
		} else {
			float chars = Mth.clamp((c.temperature - CHARS) / (PYROLYSIS - CHARS), 0.0F, 1.0F);
			if (chars > c.charred) {
				c.charred = chars;
				events |= SMOKING;
			}
		}

		if (!c.burning && c.fuel > 0.05F && material.fuel() > 0.0F && !exposure.submerged() && material.water() * c.wet[0] < 0.12F
				&& (c.temperature > material.ignites() || exposure.flame() && c.temperature > material.catches())
				&& !(exposure.rained() && exposure.heat() < Exposure.LAVA)) {
			c.burning = true;
		}

		if (c.burning) {
			// Nothing loose burns on its own: bare pork fat and skin, charred, went out when the igniter was taken away, and
			// only a wick of charred cloth kept their flame going (DeHaan et al. 1999, Sci. Justice 39:27, pp. 31, 37); wool
			// puts itself out (Woolmark). It burns while a fire or a flame feeds it, its fat going from both faces.
			boolean fed = exposure.flame() || exposure.heat() >= Exposure.FIRE;
			c.fuel = Math.max(0.0F, c.fuel - (float) (seconds * BURNS / half));
			if (c.fuel <= 0.02F || !fed) {
				c.burning = false;
			} else {
				events |= FLAMING;
			}
		}

		if (material.fuel() >= 0.5F && c.temperature > FAT_MELTS && c.fuel > 0.1F && !exposure.submerged()) {
			// The fat renders out.
			c.fuel = Math.max(0.0F, c.fuel - (float) (seconds * RENDERS));
			events |= DRIPPING;
		}

		if (c.temperature < 0.0F) {
			events |= FROSTED;
		}

		float cracked = material.bone() ? 1.0F - 0.8F * Mth.clamp((c.charred - 0.75F) / 0.25F, 0.0F, 1.0F) : 1.0F - 0.6F * c.charred;
		c.integrity = Math.min(c.integrity, cracked);
		if (c.burning && !wasBurning) {
			events |= IGNITED;
		} else if (wasBurning && !c.burning && (exposure.submerged() || exposure.rained())) {
			// Put out by water, not gone out for want of anything to burn.
			events |= EXTINGUISHED;
		}

		return events;
	}

	/**
	 * What lies round a piece {@code size} metres through: engulfed in a fire, lava, its own flame or on a magma block,
	 * the gas and its radiation at that temperature (EN 1991-1-2:2002 3.1: the fire's emissivity 1, so the exchange is
	 * the surface's); in water, still water at its temperature; in the air, still air at its temperature and, as what it
	 * sees, a black body giving the fires beside it their radiant heat. Still air and water carry heat by the
	 * free-convection of a sphere (Lienhard, eq. 8.33).
	 */
	static Slab.Surround around(Material material, Condition c, Exposure exposure, double size) {
		double surfaceTakes = material == Material.WOOL || material == Material.KERATIN ? COAT : RAW + (CHAR - RAW) * c.charred;
		double gas = c.burning ? Math.max(exposure.heat(), OWN_FLAME) : exposure.heat();
		if (exposure.submerged()) {
			return new Slab.Surround(gas, sphere(WATER, WATER_EXPANDS, size, c.temperature - gas), gas, 0.0);
		}

		if (gas >= Exposure.MAGMA) {
			return new Slab.Surround(gas, ENGULFED, gas, surfaceTakes);
		}

		double ambient = gas + 273.15;
		double radiant = Math.pow(ambient * ambient * ambient * ambient + exposure.beside() / SIGMA, 0.25) - 273.15;
		return new Slab.Surround(gas, sphere(AIR, 1.0 / (273.15 + 35.0), size, c.temperature - gas), radiant, surfaceTakes);
	}

	/**
	 * The free-convection coefficient of a sphere {@code size} metres across, {@code difference} degrees warmer or cooler
	 * than the fluid ({@code fluid}: Prandtl number, kinematic viscosity, thermal diffusivity, conductivity), W/m2K:
	 * {@code Nu = 2 + 0.589 Ra^(1/4) / [1 + (0.492/Pr)^(9/16)]^(4/9)} (Lienhard, A Heat Transfer Textbook, eq. 8.33).
	 */
	static double sphere(double[] fluid, double expands, double size, double difference) {
		double ra = GRAVITY * expands * Math.abs(difference) * size * size * size / (fluid[1] * fluid[2]);
		double nu = 2.0 + 0.589 * Math.pow(ra, 0.25) / Math.pow(1.0 + Math.pow(0.492 / fluid[0], 9.0 / 16.0), 4.0 / 9.0);
		return nu * fluid[3] / size;
	}

	/** How far meat at {@code celsius} cooks, 0..1 ({@link #COOKS}), straight across between the temperatures read. */
	static float cooks(float celsius) {
		if (celsius <= COOK_C[0]) {
			return 0.0F;
		}

		for (int i = 1; i < COOK_C.length; i++) {
			if (celsius <= COOK_C[i]) {
				return Mth.lerp((celsius - COOK_C[i - 1]) / (COOK_C[i] - COOK_C[i - 1]), COOKS[i - 1], COOKS[i]);
			}
		}

		return 1.0F;
	}

	/** How much of its speed a piece keeps bouncing: a dried, cooked piece is firmer and bounces more than a raw one. */
	public static float restitution(Material material, Condition c) {
		return Math.min(0.6F, material.restitution() + 0.25F * (1.0F - c.moisture) * c.cooked + 0.1F * c.charred);
	}

	/** True if landing at {@code speed} (blocks per tick) breaks it up: charred brittle, it crumbles. */
	public static boolean crumbles(Material material, Condition c, double speed) {
		// About a block's fall: v^2 = 2 g h at 0.06 blocks per tick per tick.
		return c.charred >= material.brittle() && speed > 0.3;
	}

	/** The loose fluid it leaves where it lands, at most {@code most}, taken out of what it has left. */
	public static float release(Condition c, float most) {
		float amount = Math.min(c.fluid, most);
		c.fluid -= amount;
		return amount;
	}

	/** How much water it can take back in: less the more it is cooked or charred. */
	private static float soaks(Condition c) {
		return 1.0F - 0.6F * c.cooked - 0.3F * c.charred;
	}

	/** True if a step would change anything: hot, burning, near heat, or in water or rain with work for it. */
	public static boolean active(Condition c, Exposure exposure) {
		// Water always works on what is in it, cold or not; rain only while there is blood to rinse or water to soak back in.
		return c.burning || c.hottest() > 35.0F || c.coolest() < 10.0F || exposure.heat() > 35.0F || exposure.beside() > 0.0F
				|| exposure.submerged() || exposure.rained() && (c.fluid > 0.0F || c.moisture < soaks(c));
	}
}
