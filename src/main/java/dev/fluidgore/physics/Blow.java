package dev.fluidgore.physics;

import net.minecraft.world.phys.Vec3;

/**
 * What a killing blow from a hand-held weapon does to the body it kills: it gives the body the blow's momentum, and no
 * more. A swung tool carries a fixed momentum (its head's mass times its speed), so the speed it leaves a body with is
 * that momentum over the body's weight: a ewe is shoved a block under an axe, a chicken is knocked away.
 *
 * <p>The game's own knockback is a fixed speed whatever the weight (0.4 blocks a tick, about 8 m/s, with a hop of about
 * the same up), and a body that keeps it at death sails off ten blocks. A dead body does not take it: its speed is set
 * from this instead, on the server and on every client alike.
 */
public final class Blow {
	/**
	 * The momentum a swung hand tool drives into what it kills, in kg m/s: the head (about 1.5 kg at 17 m/s) and the arm
	 * and shoulders following through behind it, about 60 in all. A ewe struck dead is shoved about a metre a second and
	 * slides a block; a chicken is knocked away. Set by hand, not measured: a lighter, faster sword lands with about the same.
	 */
	public static final double MOMENTUM = 60.0;
	/** Blocks per tick in a metre per second. */
	private static final double PER_TICK = 1.0 / 20.0;
	/** The fastest a blow throws anything, in blocks per tick: the game's own knockback, for the lightest bodies. */
	public static final double MAX_SPEED = 0.4;

	private Blow() {
	}

	/** The speed a blow leaves a body of {@code kg} with, in blocks per tick, scaled by {@code percent} (100 = as is). */
	public static double speed(float kg, int percent) {
		double speed = MOMENTUM / Math.max(0.1F, kg) * PER_TICK;
		return Math.min(MAX_SPEED, speed) * percent / 100.0;
	}

	/**
	 * A body's motion just after it is killed by a blow along {@code strike}: the blow's speed along the strike's level
	 * direction, nothing upward (a blow on level ground does not lift a body off it), and whatever fall it already had.
	 */
	public static Vec3 motion(Vec3 strike, float kg, int percent, double fallingY) {
		Vec3 flat = new Vec3(strike.x, 0.0, strike.z);
		double speed = speed(kg, percent);
		Vec3 along = flat.lengthSqr() < 1.0E-8 ? Vec3.ZERO : flat.normalize().scale(speed);
		return new Vec3(along.x, Math.min(0.0, fallingY), along.z);
	}
}
