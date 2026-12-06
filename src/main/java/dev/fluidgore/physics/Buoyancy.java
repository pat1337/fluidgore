package dev.fluidgore.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * A dead body in water. A fresh carcass is a little denser than water: the lungs empty, and it sinks slowly to the
 * bottom. As it rots, gas from the gut swells it (see {@code rot/Rot.swell}) until it is lighter than the water it
 * displaces, and it comes up and floats, low in the water. When the bloat bursts it goes down again. One rule for the
 * server (which moves a kept body) and the client (its ragdolls).
 *
 * <p>Lava is twice as dense as flesh, so a body or a piece floats in it, about half under, burning; but it is very
 * thick, so it does not bob or splash: what falls onto it stops within a few centimetres and settles to that depth at
 * the slow speed a ball sinks through syrup ({@link #settling}, {@link #lavaDrag}), and stays where it lies, moving only
 * as the lava under it flows. Where the lava is shallower than that depth, it lies on the bottom.
 */
public final class Buoyancy {
	/** Weight of a fresh body against the water it displaces: just under 1, so it sinks. */
	private static final float FRESH = 0.95F;
	/** What the height of the bloat adds. */
	private static final float BLOATED = 0.45F;
	/** Blocks per tick of a current at full flow, carrying what floats or drifts in it. */
	private static final double CURRENT = 0.014;
	/**
	 * Lava's density against water's: a pahoehoe flow's bulk density, 2000 kg/m3 with its bubbles (Biren et al. 2020,
	 * Front. Earth Sci. 8:233, p. 20, from their samples' 1550-2230, p. 9), over water's 998.
	 */
	public static final float LAVA = 2000.0F / 998.0F;
	/**
	 * Lava's viscosity, Pa s: smooth pahoehoe, 600 to 1,500 Pa s, by olivine crystals settling through Kilauea's flows
	 * (Cashman and Mangan 2014, USGS Professional Paper 1801, ch. 9, p. 365); the middle of that.
	 */
	public static final double LAVA_VISCOSITY = (600.0 + 1500.0) / 2.0;
	/** Blocks per tick lava at full flow pushes what lies in it: the game's own push for lava in the overworld. */
	private static final double LAVA_CURRENT = 0.0023333333333333335;
	private static final double GRAVITY = 9.80665;
	private static final double WATER_DENSITY = 998.0;

	/** Water set moving by something other than its flow (a charge's gas bubble, on the client), blocks per tick. */
	@FunctionalInterface
	public interface Disturbance {
		Vec3 at(BlockGetter level, double x, double y, double z);
	}

	private static volatile Disturbance disturbance = (level, x, y, z) -> Vec3.ZERO;

	private Buoyancy() {
	}

	/** How fast the water at {@code (x, y, z)} is being moved by something other than its flow, blocks per tick. */
	public static Vec3 disturbance(BlockGetter level, double x, double y, double z) {
		return disturbance.at(level, x, y, z);
	}

	/** Sets what else moves the water (the client's gas bubbles). It must answer zero for a level it does not know. */
	public static void disturb(Disturbance d) {
		disturbance = d;
	}

	/** Lift against the body's weight when it is under water entirely, from how swollen it is (below 1: it sinks). */
	public static float lift(float swell) {
		return FRESH + BLOATED * Math.max(0.0F, swell);
	}

	/** The share, 0..1, of the span from {@code bottom} to {@code top} at {@code (x, z)} that is under water. */
	public static float submerged(BlockGetter level, double x, double bottom, double top, double z) {
		return submerged(level, x, bottom, top, z, FluidTags.WATER);
	}

	/** The share, 0..1, of the span from {@code bottom} to {@code top} at {@code (x, z)} that is in lava. */
	public static float inLava(BlockGetter level, double x, double bottom, double top, double z) {
		return submerged(level, x, bottom, top, z, FluidTags.LAVA);
	}

	/**
	 * The speed, metres a second, at which something {@code across} metres through and {@code density} times as dense as
	 * water, {@code under} (0..1) of it in lava, settles through it (down if positive): Stokes' law,
	 * {@code v = (rho - under rho_lava) g d^2 / (18 mu)}, its weight against the lava's lift held back by the lava's
	 * viscosity.
	 */
	public static double settling(float density, float under, double across) {
		return (density - under * LAVA) * WATER_DENSITY * GRAVITY * across * across / (18.0 * LAVA_VISCOSITY);
	}

	/**
	 * The top of the lava in the column at {@code (x, z)}, the highest from {@code top} down to {@code bottom}, or NaN if
	 * there is none in that span. A source stands 8/9 of its block, flowing lava less; lava with lava over it fills its
	 * block.
	 */
	public static double lavaSurface(BlockGetter level, double x, double bottom, double top, double z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(top), Mth.floor(z));
		int lowest = Mth.floor(bottom);
		for (; pos.getY() >= lowest; pos.setY(pos.getY() - 1)) {
			FluidState fluid = level.getFluidState(pos);
			if (fluid.is(FluidTags.LAVA)) {
				return pos.getY() + fluid.getHeight(level, pos);
			}
		}

		return Double.NaN;
	}

	/**
	 * Stokes' drag on something {@code across} metres through (a sphere of its volume) weighing {@code kg}, all of it in
	 * lava: how fast, per second, the lava takes up its motion through it, {@code 3 pi mu d / m}. Taken at
	 * {@code gravity} (the game's, blocks a second squared) against the real 9.81 m/s2, so what the game's gravity pulls
	 * through the lava goes at the speed the real one would ({@link #settling}).
	 */
	public static double lavaDrag(double across, double kg, double gravity) {
		return 3.0 * Math.PI * LAVA_VISCOSITY * across / Math.max(1.0E-3, kg) * gravity / GRAVITY;
	}

	/**
	 * Stokes' drag on the turning of something {@code across} metres through (a sphere of its volume), all of it in lava:
	 * the torque for each radian a second it turns at, {@code pi mu d^3}, at the game's {@code gravity} as
	 * {@link #lavaDrag} is.
	 */
	public static double lavaTurnDrag(double across, double gravity) {
		return Math.PI * LAVA_VISCOSITY * across * across * across * gravity / GRAVITY;
	}

	/** The push of the lava at {@code (x, y, z)}, blocks per tick: its flow, nothing in still lava. */
	public static Vec3 lavaCurrent(BlockGetter level, double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		FluidState fluid = level.getFluidState(pos);
		if (!fluid.is(FluidTags.LAVA)) {
			return Vec3.ZERO;
		}

		Vec3 flow = fluid.getFlow(level, pos);
		return flow.lengthSqr() < 1.0E-8 ? Vec3.ZERO : flow.normalize().scale(LAVA_CURRENT);
	}

	/** The share, 0..1, of the span from {@code bottom} to {@code top} at {@code (x, z)} that is in fluid {@code tag}. */
	private static float submerged(BlockGetter level, double x, double bottom, double top, double z, TagKey<Fluid> tag) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(bottom), Mth.floor(z));
		FluidState fluid = level.getFluidState(pos);
		if (!fluid.is(tag)) {
			// Its lowest point may be in the block under the fluid (a slab, a wall): try where its middle is.
			pos.setY(Mth.floor((bottom + top) * 0.5));
			fluid = level.getFluidState(pos);
			if (!fluid.is(tag)) {
				return 0.0F;
			}
		}

		double surface = pos.getY() + fluid.getHeight(level, pos);
		// Up through the fluid to the surface, no further than the body reaches.
		while (surface >= pos.getY() + 1.0 - 1.0E-3 && surface < top) {
			pos.setY(pos.getY() + 1);
			fluid = level.getFluidState(pos);
			if (!fluid.is(tag)) {
				break;
			}

			surface = pos.getY() + fluid.getHeight(level, pos);
		}

		double span = Math.max(1.0E-3, top - bottom);
		return (float) Mth.clamp((surface - bottom) / span, 0.0, 1.0);
	}

	/**
	 * The pull of the water at {@code (x, y, z)}, in blocks per tick: its flow, and anything else moving it (a charge's
	 * gas bubble growing and collapsing). Nothing in still water.
	 */
	public static Vec3 current(BlockGetter level, double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		FluidState fluid = level.getFluidState(pos);
		if (!fluid.is(FluidTags.WATER)) {
			return Vec3.ZERO;
		}

		Vec3 flow = fluid.getFlow(level, pos);
		Vec3 own = flow.lengthSqr() < 1.0E-8 ? Vec3.ZERO : flow.normalize().scale(CURRENT);
		return own.add(disturbance.at(level, x, y, z));
	}
}
