package dev.fluidgore.material;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a piece's surroundings do to it, sampled from the blocks it lies in, on and beside: the temperature of what
 * engulfs it (degrees C: the air, the flames of a fire, lava, the top of a magma block, water), whether there is an
 * open flame to light it, whether it is under water or out in the rain, and the radiant heat reaching it from fires
 * beside it ({@code beside}, watts a square metre), and the heat release of the fire it lies in ({@code kw}, kilowatts:
 * a fire block's or a campfire's, lava's as a fire block's; 0 for none). A block is a metre.
 */
public record Exposure(float heat, boolean flame, boolean submerged, boolean rained, float beside, float kw) {
	/**
	 * In the flames of a fire or a campfire: 900 C, the continuous flame region of a small fire, under about a metre
	 * across (NUREG-1805, Fire Dynamics Tools, US NRC 2004, p. 3-14).
	 */
	public static final float FIRE = 900.0F;
	/**
	 * Lava: 1120 C, measured by thermocouple in a breakout of a basalt flow on Kilauea (Carling et al. 2015, GeoResJ
	 * 5:47-56, p. 53).
	 */
	public static final float LAVA = 1120.0F;
	/** A magma block, which has no counterpart to measure: set by hand. */
	public static final float MAGMA = 250.0F;
	/** Water a piece is quenched in: set by hand. */
	public static final float WATER = 12.0F;
	public static final Exposure NONE = new Exposure(Condition.AMBIENT, false, false, false, 0.0F, 0.0F);
	/**
	 * A fire block's heat release, kilowatts: its flames stand 1.4 m (22.4 of a block's 16 pixels in the game's model)
	 * over a bed a metre square, and by Heskestad's flame height (NUREG-1805 eq. 3-6) that is a fire of about 390 kW.
	 */
	static final double FIRE_KW = heskestad(22.4 / 16.0, 1.0);
	/** A campfire's: flames a metre high (the game's model) over its bed of logs a metre square: about 250 kW. */
	static final double CAMPFIRE_KW = heskestad(1.0, 1.0);
	/**
	 * The share of a wood fire's heat it radiates: 0.29, the mean for burning Douglas fir (Sung et al. 2025, NIST TN
	 * 2314).
	 */
	static final double RADIATED = 0.29;
	/** How far round a piece a fire's radiant heat is counted, blocks. */
	private static final int REACH = 2;
	/** The radiant heat of the fires round each block this tick, worked out once for every piece in it. */
	private static final Long2FloatOpenHashMap BESIDE = new Long2FloatOpenHashMap();
	private static long besideTick = Long.MIN_VALUE;

	/**
	 * Heskestad's flame height solved for the fire: {@code H = 0.235 Q^(2/5) - 1.02 D}, with {@code D} the diameter of a
	 * circle of the bed's area (NUREG-1805 eqs. 3-6, 3-9). Kilowatts, for flames {@code height} metres over {@code area}
	 * square metres.
	 */
	static double heskestad(double height, double area) {
		double d = Math.sqrt(4.0 * area / Math.PI);
		return Math.pow((height + 1.02 * d) / 0.235, 2.5);
	}

	/** Samples the blocks round the point {@code x, y, z} of a piece whose bottom is {@code bottom} below it. */
	public static Exposure at(Level level, double x, double y, double z, double bottom) {
		BlockPos in = BlockPos.containing(x, y, z);
		BlockPos under = BlockPos.containing(x, y - bottom - 0.05, z);
		BlockState inState = level.getBlockState(in);
		boolean submerged = inState.getFluidState().is(FluidTags.WATER);
		float heat = Condition.AMBIENT;
		boolean flame = false;
		float kw = 0.0F;
		for (BlockPos pos : new BlockPos[]{in, under, BlockPos.containing(x, y - bottom + 0.02, z)}) {
			BlockState state = pos == in ? inState : level.getBlockState(pos);
			if (state.getFluidState().is(FluidTags.LAVA)) {
				return new Exposure(LAVA, true, false, false, 0.0F, (float) FIRE_KW);
			}

			if (state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state)) {
				heat = Math.max(heat, FIRE);
				flame = true;
				kw = Math.max(kw, kw(state));
			} else if (pos == under && state.is(Blocks.MAGMA_BLOCK)) {
				heat = Math.max(heat, MAGMA);
			}
		}

		if (submerged) {
			return new Exposure(WATER, false, true, false, 0.0F, 0.0F);
		}

		return new Exposure(heat, flame, false, level.isRainingAt(in), heat < FIRE ? beside(level, in) : 0.0F, kw);
	}

	/** The heat release of a fire block or a lit campfire, kilowatts. */
	private static float kw(BlockState state) {
		return (float) (state.is(BlockTags.FIRE) ? FIRE_KW : CAMPFIRE_KW);
	}

	/**
	 * What a body lying in {@code box} lies in: the hottest of the blocks it fills and the blocks under it (lava, the
	 * flames of a fire or a campfire, the top of a magma block), whether it lies in water, and the radiant heat of fires
	 * beside it at its middle when it is not in one.
	 */
	public static Exposure around(Level level, net.minecraft.world.phys.AABB box) {
		float heat = Condition.AMBIENT;
		boolean flame = false;
		boolean submerged = false;
		float kw = 0.0F;
		BlockPos from = BlockPos.containing(box.minX, box.minY - 0.2, box.minZ);
		BlockPos to = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
		for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
			BlockState state = level.getBlockState(pos);
			if (state.getFluidState().is(FluidTags.LAVA)) {
				return new Exposure(LAVA, true, false, false, 0.0F, (float) FIRE_KW);
			}

			if (state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state)) {
				heat = Math.max(heat, FIRE);
				flame = true;
				kw = Math.max(kw, kw(state));
			} else if (pos.getY() < box.minY && state.is(Blocks.MAGMA_BLOCK)) {
				heat = Math.max(heat, MAGMA);
			} else if (pos.getY() <= box.minY + 0.1 && state.getFluidState().is(FluidTags.WATER)) {
				submerged = true;
			}
		}

		if (submerged && heat < FIRE) {
			return new Exposure(WATER, false, true, false, 0.0F, 0.0F);
		}

		BlockPos middle = BlockPos.containing(box.getCenter());
		return new Exposure(heat, flame, false, level.isRainingAt(middle) || level.isRainingAt(middle.above()),
				heat < FIRE ? beside(level, middle) : 0.0F, kw);
	}

	/**
	 * Beside a fire, not in it: each fire's radiant heat over a sphere as far out as the middle of block {@code in} is
	 * from the middle of its flames (NUREG-1805 eq. 5-1), never nearer than half a metre, lava taken as a fire block;
	 * fires within {@link #REACH} blocks across and one up or down. Worked out once a tick for each block.
	 */
	private static float beside(Level level, BlockPos in) {
		long tick = level.getGameTime();
		if (tick != besideTick) {
			BESIDE.clear();
			besideTick = tick;
		}

		long key = in.asLong();
		if (BESIDE.containsKey(key)) {
			return BESIDE.get(key);
		}

		float beside = 0.0F;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -REACH; dz <= REACH; dz++) {
					pos.set(in.getX() + dx, in.getY() + dy, in.getZ() + dz);
					BlockState state = level.getBlockState(pos);
					double kw;
					double height;
					if (state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA)) {
						kw = FIRE_KW;
						height = 22.4 / 16.0;
					} else if (CampfireBlock.isLitCampfire(state)) {
						kw = CAMPFIRE_KW;
						height = 1.0;
					} else {
						continue;
					}

					double rx = dx;
					double ry = in.getY() + 0.5 - (pos.getY() + height / 2.0);
					double rz = dz;
					double r2 = Math.max(0.25, rx * rx + ry * ry + rz * rz);
					beside += (float) (RADIATED * kw * 1000.0 / (4.0 * Math.PI * r2));
				}
			}
		}

		BESIDE.put(key, beside);
		return beside;
	}
}
