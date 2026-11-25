package dev.fluidgore.material;

/**
 * Heat through a piece of tissue as a real slab of it, heated on its faces: {@link #CELLS} layers from the surface to
 * the middle, each with its own temperature and its own water, and the tissue's density, specific heat and
 * conductivity at that temperature from what it is made of ({@link Composition}), less the water it has lost (a dried
 * layer keeps its depth and conducts as the solid tissue left, with no pores where the water was). Heat
 * comes in at the surface by convection and radiation from what lies round it and goes from layer to layer by
 * conduction; a layer that reaches 100 C holds there while its water boils off, each kilogram of it taking water's
 * latent heat. The middle takes no heat across it: both faces are heated alike. The component models are fitted from -40
 * to 150 C, so tissue hotter than that keeps the properties it has at 150 C.
 *
 * <p>Each layer is twice as deep as the one outside it, so the surface's is a sixty-third of the half thickness and
 * the front where it dries is followed closely. The step is implicit (backward Euler), so it holds for any length of
 * time; radiation is taken linearly about the surface's temperature at the start of the step.
 */
public final class Slab {
	/** Layers from the surface to the middle. */
	public static final int CELLS = 6;
	/** How much deeper each layer is than the one outside it. */
	private static final double GROWTH = 2.0;
	/** The Stefan-Boltzmann constant, W m^-2 K^-4 (NIST, CODATA: exact). */
	private static final double SIGMA = 5.670374419E-8;
	/**
	 * Water's latent heat of evaporation at 100 C, joules a kilogram: the enthalpy of saturated vapour less that of the
	 * liquid, 2675.57 - 419.166 kJ/kg (NIST Chemistry WebBook, IAPWS-95).
	 */
	private static final double LATENT = 2256.40E3;
	private static final double BOIL = 100.0;
	private static final double KELVIN = 273.15;

	private Slab() {
	}

	/** The share of the half thickness layer {@code i} takes, from the surface in. */
	public static float share(int i) {
		return (float) ((GROWTH - 1.0) * Math.pow(GROWTH, i) / (Math.pow(GROWTH, CELLS) - 1.0));
	}

	/**
	 * What lies round a piece: the gas at its surface ({@code gas} degrees C, carrying heat in at {@code convection}
	 * W/m2K) and what it sees ({@code radiant} degrees C, with {@code emissivity} for the exchange between them, the
	 * surface's and the source's together).
	 */
	public record Surround(double gas, double convection, double radiant, double emissivity) {
	}

	/**
	 * Advances a piece of {@code made} with half its thickness {@code half} metres by {@code seconds}: {@code temp} and
	 * {@code water} (the share of its fresh water each layer still holds) change in place. Returns the temperature of
	 * its surface.
	 */
	public static double step(Composition made, float[] temp, float[] water, double half, Surround around, double seconds) {
		int n = CELLS;
		double[] dx = layers(half);
		double[] capacity = new double[n];
		double[] conductivity = new double[n];
		double[] waterKg = new double[n];
		tissue(made, temp, water, dx, 0, n, capacity, conductivity, waterKg);
		return solve(dx, capacity, conductivity, waterKg, temp, water, around, seconds);
	}

	/** The depths of the {@link #CELLS} layers of {@code half} metres, each twice the one outside it. */
	public static double[] layers(double half) {
		double[] dx = new double[CELLS];
		double first = half * (GROWTH - 1.0) / (Math.pow(GROWTH, CELLS) - 1.0);
		for (int i = 0; i < CELLS; i++) {
			dx[i] = first * Math.pow(GROWTH, i);
		}

		return dx;
	}

	/**
	 * The heat capacity, conductivity and water of layers {@code from} to {@code to} of tissue {@code made}, a square
	 * metre of each, from their temperatures and the water they still hold.
	 */
	static void tissue(Composition made, float[] temp, float[] water, double[] dx, int from, int to, double[] capacity, double[] conductivity, double[] waterKg) {
		for (int i = from; i < to; i++) {
			Composition here = made.dried(water[i]);
			// The component models are fitted from -40 to 150 C: hotter tissue keeps its properties at 150.
			double t = Math.max(-40.0, Math.min(150.0, temp[i]));
			// What the layer weighs, a square metre of it: the fresh tissue's, less the water it has lost.
			double fresh = made.density(Condition.AMBIENT) * dx[i];
			capacity[i] = fresh * (1.0 - made.water() / 100.0 * (1.0 - water[i])) * here.specificHeat(t);
			conductivity[i] = here.conductivity(t);
			// The water left in this layer: the fresh tissue's, times the share still there.
			waterKg[i] = fresh * made.water() / 100.0 * water[i];
		}
	}

	/**
	 * Advances a stack of layers, {@code dx} metres deep from the surface in, by {@code seconds}: each with its heat
	 * capacity (J/K) and the water it holds (kg), a square metre of it, and its conductivity (W/m K). The innermost
	 * layer's inner face takes no heat. Returns the temperature of the surface.
	 */
	static double solve(double[] dx, double[] capacity, double[] conductivity, double[] waterKg, float[] temp, float[] water, Surround around, double seconds) {
		int n = dx.length;
		// The surface lies half a layer out from the first layer's middle.
		double surface0 = surface(temp[0], conductivity[0], dx[0], around);
		double ts = surface0 + KELVIN;
		double tr = around.radiant() + KELVIN;
		double radiative = around.emissivity() * SIGMA * (tr * tr + ts * ts) * (tr + ts);
		double film = around.convection() + radiative;
		double outside = film <= 0.0 ? temp[0] : (around.convection() * around.gas() + radiative * around.radiant()) / film;
		double skin = film <= 0.0 ? 0.0 : 1.0 / (1.0 / film + dx[0] / (2.0 * conductivity[0]));

		// Backward Euler: (C/dt + the conductances round it) T' - the neighbours' share = C/dt T (+ the outside's share).
		double[] a = new double[n];
		double[] b = new double[n];
		double[] c = new double[n];
		double[] d = new double[n];
		for (int i = 0; i < n; i++) {
			double left = i == 0 ? skin : between(conductivity[i - 1], dx[i - 1], conductivity[i], dx[i]);
			double right = i == n - 1 ? 0.0 : between(conductivity[i], dx[i], conductivity[i + 1], dx[i + 1]);
			a[i] = i == 0 ? 0.0 : -left;
			c[i] = -right;
			b[i] = capacity[i] / seconds + left + right;
			d[i] = capacity[i] / seconds * temp[i] + (i == 0 ? skin * outside : 0.0);
		}

		double[] next = thomas(a, b, c, d);
		for (int i = 0; i < n; i++) {
			double t = next[i];
			if (t > BOIL && waterKg[i] > 0.0) {
				// Past the boil with water left: the heat over 100 C goes into boiling it off first.
				double over = capacity[i] * (t - BOIL);
				double boiled = Math.min(over, waterKg[i] * LATENT);
				water[i] = (float) Math.max(0.0, water[i] * (1.0 - boiled / (waterKg[i] * LATENT)));
				t = BOIL + (over - boiled) / capacity[i];
			}

			temp[i] = (float) t;
		}

		return surface(temp[0], conductivity[0], dx[0], around);
	}

	/** The surface's temperature: the first layer's, moved towards what is outside by the film's share of the way. */
	private static double surface(double first, double conductivity, double dx, Surround around) {
		double ts = first + KELVIN;
		double tr = around.radiant() + KELVIN;
		double radiative = around.emissivity() * SIGMA * (tr * tr + ts * ts) * (tr + ts);
		double film = around.convection() + radiative;
		if (film <= 0.0) {
			return first;
		}

		double outside = (around.convection() * around.gas() + radiative * around.radiant()) / film;
		double inner = 2.0 * conductivity / dx;
		return (film * outside + inner * first) / (film + inner);
	}

	/** The conductance between the middles of two layers, {@code dx1} and {@code dx2} deep, W/m2K. */
	private static double between(double k1, double dx1, double k2, double dx2) {
		return 1.0 / (dx1 / (2.0 * k1) + dx2 / (2.0 * k2));
	}

	/** Solves a tridiagonal system: below {@code a}, on {@code b}, above {@code c}, right-hand side {@code d}. */
	private static double[] thomas(double[] a, double[] b, double[] c, double[] d) {
		int n = d.length;
		double[] cp = new double[n];
		double[] dp = new double[n];
		cp[0] = c[0] / b[0];
		dp[0] = d[0] / b[0];
		for (int i = 1; i < n; i++) {
			double m = b[i] - a[i] * cp[i - 1];
			cp[i] = c[i] / m;
			dp[i] = (d[i] - a[i] * dp[i - 1]) / m;
		}

		double[] x = new double[n];
		x[n - 1] = dp[n - 1];
		for (int i = n - 2; i >= 0; i--) {
			x[i] = dp[i] - cp[i] * x[i + 1];
		}

		return x;
	}
}
