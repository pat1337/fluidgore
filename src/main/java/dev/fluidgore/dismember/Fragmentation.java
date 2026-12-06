package dev.fluidgore.dismember;

import dev.fluidgore.anatomy.Anatomy;
import dev.fluidgore.anatomy.SheepSheet;
import dev.fluidgore.material.Condition;

/**
 * How big the pieces are when a blast pulls soft tissue apart: the faster it is pulled apart, the smaller they are, and
 * the tougher the tissue, the bigger. It is the energy balance of dynamic fragmentation: a piece is as big as the
 * energy of its own motion against the mean can pay for its new surface, {@code s = (48 gamma / (rho e^2))^(1/3)} with
 * {@code gamma} the energy of each square metre of new surface, {@code rho} the density and {@code e} the rate at
 * which it is pulled apart (Kipp, Grady and Swegle, "Experimental and numerical studies of high-velocity impact
 * fragmentation", Sandia report SAND93-0773, 1993, eq. 20, for a liquid; soft tissue, which tears without the cracks
 * of a brittle solid, is taken as one). A tear opens two surfaces, so {@code 48 gamma} is {@code 24} times the
 * tissue's tearing energy, its fracture toughness as measured.
 *
 * <p>The toughness was measured on pig tissue torn slowly (a trouser tear at up to 10 mm/s), not on sheep and not at a
 * blast's speed; the pig's skin and fat were the same at every speed tried. No sheep figure was found.
 */
final class Fragmentation {
	/** The density of what is torn, kg/m3: the sheep's lean (the sheet's), for every soft tissue. */
	private static final double DENSITY = SheepSheet.LEAN.density(Condition.AMBIENT);
	/** The smallest and largest piece across, metres: a scrap the giblets can draw, and no more than a body is long. */
	private static final double SMALLEST = 1.0 / 32.0;
	private static final double LARGEST = 1.5;
	/**
	 * Skin's tearing energy, J/m2: 17 kJ/m2 for pig dermis, "independent of crack velocity" (Comley and Fleck, "The
	 * toughness of adipose tissue: measurements and physical basis", J. Biomech. 43 (2010) 1823-1826, eq. 1). Pig skin
	 * torn the other ways gave 20.6 and 30.4 kJ/m2 (Pissarenko et al., J. Mech. Behav. Biomed. Mater. 109 (2020)
	 * 103848, Table 1).
	 */
	static final double SKIN = 17.0E3;
	/** Fat's, J/m2: 4.1 kJ/m2 for pig subcutaneous fat, by the same test (Comley and Fleck 2010, eq. 1). */
	static final double FAT = 4.1E3;
	/**
	 * Muscle's, J/m2: 0.84 kJ/m2 for pig skeletal muscle (Aryeetey et al., J. Mech. Behav. Biomed. Mater. 135 (2022)
	 * 105429, abstract). Every other soft tissue is taken as muscle.
	 */
	static final double MUSCLE = 0.84E3;

	private Fragmentation() {
	}

	/** Metres across a piece of tissue as tough as {@code toughness} (J/m2) torn apart at {@code rate} per second. */
	static double size(double toughness, double rate) {
		if (rate <= 0.0) {
			return LARGEST;
		}

		double s = Math.cbrt(24.0 * toughness / (DENSITY * rate * rate));
		return Math.max(SMALLEST, Math.min(LARGEST, s));
	}

	/** The energy it takes to tear a square metre of tissue {@code kind}, J/m2. A fleece tears with the skin it grows on. */
	static double toughness(Anatomy.Kind kind) {
		return switch (kind) {
			case DERMIS, WOOL -> SKIN;
			case FAT, SUET, LARD -> FAT;
			default -> MUSCLE;
		};
	}
}
