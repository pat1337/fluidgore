package dev.fluidgore.physics.solver;

/** The liquids the solver knows, and how each one holds up and slows what is in it. */
public final class Fluids {
	public static final int NONE = 0;
	public static final int WATER = 1;
	public static final int LAVA = 2;

	/** Water's density: the unit {@link Material#density} is measured in. */
	public static final float WATER_DENSITY = 1.0F;
	/** Lava is twice as dense as flesh: a body floats in it, about half under. */
	public static final float LAVA_DENSITY = 2.1F;
	/** Share of its speed something fully in water loses per second. */
	public static final float WATER_DRAG = 4.5F;
	/** Lava is very thick: what falls on it stops within a few centimetres and settles slowly. */
	public static final float LAVA_DRAG = 40.0F;

	private Fluids() {
	}

	static float density(int fluid) {
		return fluid == LAVA ? LAVA_DENSITY : fluid == WATER ? WATER_DENSITY : 0.0F;
	}

	static float drag(int fluid) {
		return fluid == LAVA ? LAVA_DRAG : fluid == WATER ? WATER_DRAG : 0.0F;
	}
}
