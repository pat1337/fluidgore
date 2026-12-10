package dev.fluidgore.physics.solver;

/**
 * The world as the solver needs it, with no Minecraft types: which blocks are solid and what liquid stands where. The
 * game implements it over a level (with a cache per tick); tests implement it over a few arrays. Every block is a
 * full cube to the solver for now: slabs and stairs come later, as a box list per block.
 */
public interface Terrain {
	/** True if block {@code x, y, z} stops things. */
	boolean solid(int x, int y, int z);

	/** The liquid in block {@code x, y, z}: {@link Fluids#NONE}, {@link Fluids#WATER} or {@link Fluids#LAVA}. */
	default int fluid(int x, int y, int z) {
		return Fluids.NONE;
	}

	/** How high the liquid in block {@code x, y, z} stands, as a share of the block (1 for a full one). */
	default float fluidHeight(int x, int y, int z) {
		return 1.0F;
	}

	/** Nothing at all: free fall. */
	Terrain EMPTY = (x, y, z) -> false;
}
