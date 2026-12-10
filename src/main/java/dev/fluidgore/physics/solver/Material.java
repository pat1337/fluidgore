package dev.fluidgore.physics.solver;

/**
 * What a particle is made of, as the solver sees it: one row of numbers in place of each system's own constants. A
 * giblet, a feather, a drop of blood and a bit of bone differ only here.
 *
 * @param density     against water (1.0): under 1 floats in water. Lava is {@link Fluids#LAVA_DENSITY}.
 * @param bounce      share of its speed into a surface it comes back off with (0 a dead thud, 1 a perfect ball)
 * @param friction    Coulomb friction against blocks and other particles
 * @param airDrag     share of its speed lost to the air per second (a feather loses most of it, a bone almost none)
 * @param stick       true for a drop of a liquid: it stops dead on whatever it hits instead of bouncing or sliding
 */
public record Material(float density, float bounce, float friction, float airDrag, boolean stick) {
	/** Flesh, organ and muscle: a little denser than water, lands with a dead thud. */
	public static final Material FLESH = new Material(1.05F, 0.1F, 0.6F, 0.05F, false);
	/** Fat: lighter than water, so suet and blubber float. */
	public static final Material FAT = new Material(0.92F, 0.05F, 0.4F, 0.05F, false);
	/** Bone and teeth: heavy, hard, and they rattle. */
	public static final Material BONE = new Material(1.9F, 0.35F, 0.5F, 0.02F, false);
	/** Wool and feathers: hardly any weight for their size, so the air holds them back. */
	public static final Material FIBRE = new Material(0.3F, 0.05F, 0.8F, 2.5F, false);
	/** A drop of blood: sticks where it lands. */
	public static final Material BLOOD = new Material(1.06F, 0.0F, 1.0F, 0.1F, true);

	public Material {
		if (!(density > 0.0F) || bounce < 0.0F || bounce > 1.0F || friction < 0.0F || airDrag < 0.0F) {
			throw new IllegalArgumentException("not a material: " + density + ", " + bounce + ", " + friction + ", " + airDrag);
		}
	}
}
