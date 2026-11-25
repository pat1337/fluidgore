package dev.fluidgore.material;

/**
 * What a tissue is made of: grams of water, protein, fat and ash in 100 g of it fresh, as an animal's data sheet gives
 * them. Whatever the four leave of the 100 g is taken as carbohydrate (in a food analysis it is "carbohydrate by
 * difference").
 *
 * <p>How dense the tissue is and how fast heat spreads through it follow from the four, by the models Choi and Okos
 * fitted to each component of foods from -40 to 150 C: Choi, Y. and Okos, M. R. (1986), Effects of temperature and
 * composition on the thermal properties of foods, in Food Engineering and Process Applications, vol. 1, Transport
 * Phenomena, 93-101, Elsevier Applied Science, as printed in Muramatsu, Y., Sakaguchi, E., Nagashima, T. and Tagawa,
 * A. (2008), Measurement of thermophysical property and selection of prediction model for ground pork, Nippon
 * Shokuhin Hozo Kagaku Kaishi 34(5):255-260, doi:10.5891/jafps.34.255, Table 2. The components' volumes add, and the
 * tissue's thermal diffusivity is the mean of theirs weighted by their volumes, as Choi and Okos took it (Carson, J. K.
 * (2018), The influence of porosity on the thermal diffusivity of foods, Proceedings of the International Conference on
 * Food Properties 2018, Eq. 1). Carson found that mean unsuited to porous foods, so it holds for tissue with no air in
 * it, and a lung's density is not taken from here.
 *
 * <p>Its specific heat is the mean of its components' by mass: Choi and Okos's models for protein, fat, carbohydrate
 * and ash as printed in Zhu, X. (2015), Prediction of specific heat capacity of food lipids and foods, MS thesis, The
 * Ohio State University, Table 2.1, and water's from the NIST Chemistry WebBook (IAPWS-95, at 0.101325 MPa: 4.18405
 * kJ/kg K at 20 C, 4.18495 at 60 C, 4.21564 at 99.97 C), as Zhu's water line runs about 1 % under it. Its thermal
 * conductivity is its diffusivity times its density times its specific heat: lean lamb comes to 0.49 W/m K at 20 C,
 * against 0.40-0.46 measured (Hill et al. 1967), and the fat cut off a carcase to 0.25, against 0.19-0.23 for beef fat.
 *
 * @param water   grams of water in 100 g
 * @param protein grams of protein in 100 g
 * @param fat     grams of fat in 100 g
 * @param ash     grams of ash (the minerals) in 100 g
 */
public record Composition(float water, float protein, float fat, float ash) {
	// Each component's density, kg/m3, as a + b t + c t^2 at t degrees C (Muramatsu et al. 2008, Table 2).
	private static final double[] WATER_DENSITY = {9.9718E2, 3.1439E-3, -3.7574E-3};
	private static final double[] PROTEIN_DENSITY = {1.3299E3, -5.1840E-1, 0.0};
	private static final double[] FAT_DENSITY = {9.2559E2, -4.1757E-1, 0.0};
	private static final double[] CARBOHYDRATE_DENSITY = {1.5991E3, -3.1046E-1, 0.0};
	private static final double[] ASH_DENSITY = {2.4238E3, -2.8063E-1, 0.0};
	// Each component's specific heat, kJ/kg K, the same way (Zhu 2015, Table 2.1).
	private static final double[] PROTEIN_HEAT = {2.0082, 1.2089E-3, -1.3129E-6};
	private static final double[] FAT_HEAT = {1.9842, 1.4733E-3, -4.8008E-6};
	private static final double[] CARBOHYDRATE_HEAT = {1.5488, 1.9625E-3, -5.9399E-6};
	private static final double[] ASH_HEAT = {1.0926, 1.8896E-3, -3.6817E-6};
	/** Water's specific heat, kJ/kg K, at {@link #WATER_HEAT_C} degrees C (NIST). */
	private static final double[] WATER_HEAT = {4.18405, 4.18495, 4.21564};
	private static final double[] WATER_HEAT_C = {20.0, 60.0, 99.9743};
	// Each component's thermal diffusivity, 10^-6 m2/s, the same way (the same table).
	private static final double[] WATER_DIFFUSIVITY = {1.3168E-1, 6.2477E-4, -2.4022E-6};
	private static final double[] PROTEIN_DIFFUSIVITY = {6.8714E-2, 4.7578E-4, -1.4646E-6};
	private static final double[] FAT_DIFFUSIVITY = {9.8777E-2, -1.2569E-4, -3.8286E-8};
	private static final double[] CARBOHYDRATE_DIFFUSIVITY = {8.0842E-2, 5.3052E-4, -2.3218E-6};
	private static final double[] ASH_DIFFUSIVITY = {1.2461E-1, 3.7321E-4, -1.2244E-6};

	/**
	 * The same tissue with only {@code share} (0..1) of its water left, in grams in 100 g of what remains: the rest keeps
	 * its grams, so it makes up more of the whole.
	 */
	public Composition dried(float share) {
		if (share >= 1.0F) {
			return this;
		}

		float left = water * Math.max(0.0F, share);
		float whole = 100.0F - (water - left);
		float scale = 100.0F / whole;
		return new Composition(left * scale, protein * scale, fat * scale, ash * scale);
	}

	/** Grams of carbohydrate in 100 g: what water, protein, fat and ash leave. */
	public float carbohydrate() {
		return Math.max(0.0F, 100.0F - water - protein - fat - ash);
	}

	/** Kilograms a cubic metre at {@code t} degrees C. */
	public double density(double t) {
		return 1.0 / volume(t);
	}

	/** How heavy it is for its size against water, both at {@code t} degrees C: under 1 it floats. */
	public double relativeDensity(double t) {
		return density(t) / at(WATER_DENSITY, t);
	}

	/** Thermal diffusivity, square metres a second, at {@code t} degrees C. */
	public double diffusivity(double t) {
		double sum = grams(water) / at(WATER_DENSITY, t) * at(WATER_DIFFUSIVITY, t) + grams(protein) / at(PROTEIN_DENSITY, t) * at(PROTEIN_DIFFUSIVITY, t)
				+ grams(fat) / at(FAT_DENSITY, t) * at(FAT_DIFFUSIVITY, t) + grams(carbohydrate()) / at(CARBOHYDRATE_DENSITY, t) * at(CARBOHYDRATE_DIFFUSIVITY, t)
				+ grams(ash) / at(ASH_DENSITY, t) * at(ASH_DIFFUSIVITY, t);
		return sum / volume(t) * 1.0E-6;
	}

	/** Specific heat, joules a kilogram and kelvin, at {@code t} degrees C: the components' by mass. */
	public double specificHeat(double t) {
		return 1000.0 * (grams(water) * waterHeat(t) + grams(protein) * at(PROTEIN_HEAT, t) + grams(fat) * at(FAT_HEAT, t)
				+ grams(carbohydrate()) * at(CARBOHYDRATE_HEAT, t) + grams(ash) * at(ASH_HEAT, t));
	}

	/** Thermal conductivity, watts a metre and kelvin, at {@code t} degrees C: diffusivity times density times specific heat. */
	public double conductivity(double t) {
		return diffusivity(t) * density(t) * specificHeat(t);
	}

	/** Water's specific heat at {@code t}, straight across between NIST's values, held at the ends. */
	private static double waterHeat(double t) {
		if (t <= WATER_HEAT_C[0]) {
			return WATER_HEAT[0];
		}

		for (int i = 1; i < WATER_HEAT_C.length; i++) {
			if (t <= WATER_HEAT_C[i]) {
				return WATER_HEAT[i - 1] + (WATER_HEAT[i] - WATER_HEAT[i - 1]) * (t - WATER_HEAT_C[i - 1]) / (WATER_HEAT_C[i] - WATER_HEAT_C[i - 1]);
			}
		}

		return WATER_HEAT[WATER_HEAT.length - 1];
	}

	/** Cubic metres a kilogram: the components' volumes added. */
	private double volume(double t) {
		return grams(water) / at(WATER_DENSITY, t) + grams(protein) / at(PROTEIN_DENSITY, t) + grams(fat) / at(FAT_DENSITY, t)
				+ grams(carbohydrate()) / at(CARBOHYDRATE_DENSITY, t) + grams(ash) / at(ASH_DENSITY, t);
	}

	/** A share of the whole from grams in 100 g, the four taken as the whole when rounding puts them over 100. */
	private double grams(float g) {
		return g / Math.max(100.0, (double) water + protein + fat + ash);
	}

	private static double at(double[] model, double t) {
		return model[0] + model[1] * t + model[2] * t * t;
	}
}
