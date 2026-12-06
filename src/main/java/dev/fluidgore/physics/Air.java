package dev.fluidgore.physics;

/**
 * Air holding back what flies through it: drag as the square of the speed, on the side a tumbling piece turns to its
 * flight on average, over its weight. A scrap thrown hard slows within metres; a haunch hardly at all. Plain numbers
 * only, for the client's pieces.
 */
public final class Air {
	/** Air's density at sea level, kg/m3: the ISO standard atmosphere's 1.225 at 15 C (ISO 2533:1975). */
	public static final double DENSITY = 1.225;
	/**
	 * Drag coefficient of a tumbling fragment, on its mean projected area: 0.82, McCleskey's average "for all the
	 * fragments that tumble" (F. McCleskey, "Drag coefficients for irregular fragments", NSWC TR 87-89, 1988, as given by
	 * Moxnes et al., "Fragment drag", Defence Technology 13 (2017) 269-280). McCleskey's wind-tunnel fragments run "from
	 * about 0.5 to 1.5" (Minutes of the 22nd DoD Explosives Safety Seminar, 1986, DTIC ADP005364, pp. 1550 and 1553).
	 */
	public static final double TUMBLING = 0.82;
	/** Water's density, kg/m3, against which a {@link dev.fluidgore.material.Material}'s density is given. */
	private static final double WATER = 1000.0;

	private Air() {
	}

	/**
	 * How hard air holds back a piece drawn as a box of half-sizes {@code hx, hy, hz} metres, weighing {@code kg} and
	 * {@code density} times as dense as water: {@code rho Cd A / 2m} per metre, so that its speed {@code v} falls by
	 * {@code k v^2} a second. {@code A} is the area it turns to its flight on average as it tumbles, a quarter of its
	 * surface (Cauchy's mean projected area of a convex body), of the box shrunk or grown to the room its weight takes:
	 * a piece is often drawn bigger than it weighs.
	 */
	public static double drag(double hx, double hy, double hz, double kg, double density) {
		double m = Math.max(1.0E-4, kg);
		double box = 8.0 * hx * hy * hz;
		double fit = box > 1.0E-12 ? Math.cbrt(m / (Math.max(0.05, density) * WATER) / box) : 1.0;
		double area = 2.0 * (hx * hy + hy * hz + hx * hz) * fit * fit;
		return DENSITY * TUMBLING * area / (2.0 * m);
	}

	/**
	 * What of its velocity a piece keeps over a tick of the game, flying at {@code speed} blocks a tick against a drag of
	 * {@code k} per metre (taken implicitly: {@code 1 / (1 + k v dt)}, a block a metre and a tick a twentieth of a second).
	 */
	public static double keep(double k, double speed) {
		return 1.0 / (1.0 + k * speed);
	}
}
