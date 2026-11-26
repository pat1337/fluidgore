package dev.fluidgore.material;

/**
 * How soft a tissue is: the stress, pascals, that squeezes a piece of it shorter by a strain (the share of its height
 * lost), as each tissue was measured within hours or days of slaughter, nearly all of it pig, by compression, shear,
 * elastography or indentation (each method below). A loose scrap lying still sags under its own weight and what lies
 * on it ({@code dismember/PieceContacts}). The measurements of one tissue spread ten to a thousand times with the method
 * (McKee et al. 2011, Tissue Eng. B, PMC3099446, Table 2). Bone, horn, wool and the tissues no one has measured do not
 * sag.
 */
public final class Stiffness {
	/**
	 * Liver: 2.04 kPa, pig liver's instantaneous elastic modulus at small strain in unconfined compression (Mattei et al.
	 * 2014, J. Biomech. 47:2641, abstract), stiffening as it is squeezed: its stiffness in shear (the coefficient of the
	 * fractional model fitted) rose by 0.12 of itself for each percent it was compressed first (Mishra and Cleveland 2024,
	 * Front. Bioeng. Biotechnol., doi:10.3389/fbioe.2024.1386955, Eq. 6 and Table 4, b), so {@code E = E0 (1 + 12 e)}.
	 */
	private static final double LIVER = 2040.0;
	private static final double LIVER_STIFFENS = 12.0;
	/**
	 * Kidney: 44 kPa, the Young's modulus of 15 pig kidneys in uniaxial compression, the slope of their mean stress-strain
	 * curve up to 2 % strain (Mishra and Cleveland 2024, section 3.2); its stiffness rose 0.23 a percent (Table 4, b).
	 */
	private static final double KIDNEY = 44.0E3;
	private static final double KIDNEY_STIFFENS = 23.0;
	/**
	 * Heart: three times its shear modulus, as for any solid that keeps its volume: 0.97 kPa across the fibres by MR
	 * elastography of ten pig hearts within an hour of death, the isotropic fit (Tous et al. 2025, Acta Biomater.
	 * 202:276, Table 2, mu_tra; the fits along the fibres give 1.17 and 1.37); 0.10 a percent stiffer (Mishra and
	 * Cleveland 2024, Table 4, b).
	 */
	private static final double HEART = 3.0 * 970.0;
	private static final double HEART_STIFFENS = 10.0;
	/**
	 * Muscle across its fibres, the stress it settles to: 1.293 e + 0.911 e^2 + 10.869 e^3 kPa (Van Loocke, Simms and
	 * Lyons 2009, J. Biomech. 42:1038, Table 2).
	 */
	private static final double[] MUSCLE = {1293.0, 911.0, 10869.0};
	/**
	 * Fat under the skin: a one-term Ogden solid of mu = E/3 = 0.3 kPa and alpha 20, pig jowl fat within four hours of
	 * slaughter (Comley and Fleck 2011, J. Mech. Mater. Struct. 6:127, p. 129 eq. 1 and p. 133).
	 */
	private static final double FAT_MU = 300.0;
	private static final double FAT_ALPHA = 20.0;
	/**
	 * Lung, deflated: 1.4 kPa, the Young's modulus of pig lung by micro-indentation within 3-4 hours of slaughter (Polio
	 * et al. 2018, PLoS One 13:e0204765, abstract and Results).
	 */
	private static final double LUNG = 1400.0;
	/** Skin: 1.74 MPa, full-thickness pig skin under a flat punch (Ranamukhaarachchi et al. 2016, Sci. Rep., PMC4997349, Table 1). */
	private static final double SKIN = 1.74E6;
	/** The most a piece is squeezed: a sheet of tissue, no flatter. Set by hand. */
	private static final double MOST = 0.6;

	private Stiffness() {
	}

	/** True if pieces of {@code m} sag under weight at all. */
	public static boolean soft(Material m) {
		return m == Material.LIVER || m == Material.SPLEEN || m == Material.KIDNEY || m == Material.HEART || m == Material.MUSCLE || m == Material.FAT
				|| m == Material.LUNG || m == Material.SKIN;
	}

	/**
	 * The stress, Pa, that squeezes {@code m} by strain {@code e}. The spleen, of which no slow squeeze was found, is
	 * taken as the liver.
	 */
	public static double stress(Material m, double e) {
		if (m == Material.LIVER || m == Material.SPLEEN) {
			return LIVER * (e + LIVER_STIFFENS / 2.0 * e * e);
		} else if (m == Material.KIDNEY) {
			return KIDNEY * (e + KIDNEY_STIFFENS / 2.0 * e * e);
		} else if (m == Material.HEART) {
			return HEART * (e + HEART_STIFFENS / 2.0 * e * e);
		} else if (m == Material.MUSCLE) {
			return MUSCLE[0] * e + MUSCLE[1] * e * e + MUSCLE[2] * e * e * e;
		} else if (m == Material.FAT) {
			// Nominal stress of an incompressible Ogden solid squeezed to a stretch of 1 - e.
			double stretch = 1.0 - e;
			return 2.0 * FAT_MU / FAT_ALPHA * (Math.pow(stretch, -FAT_ALPHA / 2.0 - 1.0) - Math.pow(stretch, FAT_ALPHA - 1.0));
		} else if (m == Material.LUNG) {
			return LUNG * e;
		} else if (m == Material.SKIN) {
			return SKIN * e;
		}

		return Double.POSITIVE_INFINITY;
	}

	/** The strain {@code stress} Pa squeezes {@code m} by, 0 for a tissue that does not sag. */
	public static float strain(Material m, double stress) {
		if (!soft(m) || stress <= 0.0) {
			return 0.0F;
		}

		double low = 0.0;
		double high = MOST;
		if (stress(m, high) <= stress) {
			return (float) high;
		}

		for (int k = 0; k < 30; k++) {
			double mid = (low + high) / 2.0;
			if (stress(m, mid) < stress) {
				low = mid;
			} else {
				high = mid;
			}
		}

		return (float) low;
	}
}
