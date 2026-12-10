package dev.fluidgore.blood;

import dev.fluidgore.config.GoreConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ballistic blood droplets. They fly under gravity and drag, ray-cast against block collision shapes each tick,
 * and turn into blood on the floor or a stain on a wall when they hit something.
 */
public final class DropletSystem {
	private static final double GRAVITY = 0.045;
	private static final double DRAG = 0.98;
	private static final int MAX_AGE = 160;

	public static final class Droplet {
		public double x, y, z;
		public double prevX, prevY, prevZ;
		double vx, vy, vz;
		float volume;
		public final int rgb;
		public final float size;
		public int light;
		int age;
		boolean slid;
		/** Share of it that is urine or dung (see {@link BloodCell#waste}). */
		public float waste;

		Droplet(double x, double y, double z, double vx, double vy, double vz, float volume, int rgb, float size) {
			this.x = this.prevX = x;
			this.y = this.prevY = y;
			this.z = this.prevZ = z;
			this.vx = vx;
			this.vy = vy;
			this.vz = vz;
			this.volume = volume;
			this.rgb = rgb;
			this.size = size;
		}
	}

	private final BloodWorld world;
	private final List<Droplet> droplets = new ArrayList<>();

	DropletSystem(BloodWorld world) {
		this.world = world;
	}

	public List<Droplet> droplets() {
		return droplets;
	}

	public boolean hasRoom() {
		return droplets.size() < GoreConfig.get().maxDroplets;
	}

	public void spawn(double x, double y, double z, double vx, double vy, double vz, float volume, int rgb, float size) {
		if (!hasRoom()) {
			return;
		}

		// Out of the body being bled, if any: as much as it really has left to give, at the pressure it has left.
		float real = BloodSupply.draw(volume);
		if (volume > 0.0F && real < volume * 0.02F) {
			return;
		}

		// A thinner flow throws smaller drops.
		float shrink = volume > 0.0F ? (float) Math.sqrt(real / volume) : 1.0F;
		droplets.add(new Droplet(x, y, z, vx, vy, vz, real, rgb, size * Math.max(0.4F, shrink)));
	}

	/** A drop of some other liquid out of a body (urine), drawn from no one's blood. */
	public boolean loose(double x, double y, double z, double vx, double vy, double vz, float volume, int rgb, float size) {
		if (!hasRoom() || !(volume > 0.0F)) {
			return false;
		}

		Droplet d = new Droplet(x, y, z, vx, vy, vz, volume, rgb, size);
		d.waste = 1.0F;
		droplets.add(d);
		return true;
	}

	/** Blood already out of a body running on (off a rail it landed on): drawn from no one. */
	Droplet runoff(double x, double y, double z, double vx, double vz, float volume, int rgb) {
		// Of whatever is being laid down now (see BloodWorld#waste); the caller may say otherwise.
		Droplet d = new Droplet(x, y, z, vx, 0.0, vz, volume, rgb, 0.035F);
		d.waste = world.waste;
		if (hasRoom() && volume > 0.0F) {
			droplets.add(d);
		}

		return d;
	}

	void tick(Level level) {
		int write = 0;
		for (int i = 0; i < droplets.size(); i++) {
			Droplet d = droplets.get(i);
			// Whatever it lays down where it lands is what it is.
			world.waste = d.waste;
			try {
				if (step(level, d)) {
					droplets.set(write++, d);
				}
			} finally {
				world.waste = 0.0F;
			}
		}

		droplets.subList(write, droplets.size()).clear();
	}

	/** Advances one droplet; returns false once it has landed or expired. */
	private boolean step(Level level, Droplet d) {
		d.prevX = d.x;
		d.prevY = d.y;
		d.prevZ = d.z;
		if (++d.age > MAX_AGE || !level.isLoaded(BlockPos.containing(d.x, d.y, d.z))) {
			return false;
		}

		if (level.getFluidState(BlockPos.containing(d.x, d.y, d.z)).is(net.minecraft.tags.FluidTags.WATER)) {
			// Blood let out under water does not fly: the water stops it within a few centimetres and it clouds out
			// where it left the body, a little way along the way it was going.
			world.clouds().add(level, d.x + Math.clamp(d.vx, -0.15, 0.15), d.y + Math.clamp(d.vy, -0.15, 0.15), d.z + Math.clamp(d.vz, -0.15, 0.15),
					d.volume, d.rgb);
			return false;
		}

		d.vy -= GRAVITY;
		d.vx *= DRAG;
		d.vy *= DRAG;
		d.vz *= DRAG;

		Vec3 from = new Vec3(d.x, d.y, d.z);
		Vec3 to = new Vec3(d.x + d.vx, d.y + d.vy, d.z + d.vz);
		BlockHitResult hit = SurfaceProbe.clip(level, from, to);

		if (hit.getType() != HitResult.Type.BLOCK) {
			d.x = to.x;
			d.y = to.y;
			d.z = to.z;
			if ((d.age & 3) == 1) {
				d.light = DecalManager.light(level, BlockPos.containing(d.x, d.y, d.z));
			}

			// Blood entering water clouds out in it; in lava it just burns off.
			net.minecraft.world.level.material.FluidState fluid = level.getFluidState(BlockPos.containing(d.x, d.y, d.z));
			if (fluid.isEmpty()) {
				return true;
			}

			if (fluid.is(net.minecraft.tags.FluidTags.WATER)) {
				world.clouds().add(level, d.x, d.y, d.z, d.volume, d.rgb);
			}

			return false;
		}

		Vec3 at = hit.getLocation();
		d.x = at.x;
		d.y = at.y;
		d.z = at.z;
		Direction face = hit.getDirection();
		GoreConfig config = GoreConfig.get();
		int lifetime = world.decalLifetime();

		if (face == Direction.UP) {
			world.landOnFloor(level, at.x, at.y, at.z, d.vx, d.vy, d.vz, d.volume, d.rgb, lifetime);
			return false;
		}

		if (face == Direction.DOWN) {
			// Hit a ceiling: lose upward speed and fall back down.
			d.vy = 0.0;
			d.y -= 0.02;
			return true;
		}

		// Side face.
		if (d.slid) {
			return false;
		}

		if (config.wallSplatter) {
			// A stain where it hit, and perhaps a run down from it: what they hold stays on the wall.
			d.volume -= world.landOnWall(level, hit.getBlockPos(), face, at, d.vx, d.vy, d.vz, d.volume, d.rgb, lifetime);
			if (d.volume <= 1.0E-5F) {
				return false;
			}
		}

		// The rest of the drop falls down the wall.
		d.slid = true;
		d.vx = face.getStepX() * 0.01;
		d.vz = face.getStepZ() * 0.01;
		d.vy = -0.02;
		d.x += face.getStepX() * 0.02;
		d.z += face.getStepZ() * 0.02;
		return true;
	}

	/** Takes away every drop in flight inside {@code box}. */
	void removeIn(net.minecraft.world.phys.AABB box) {
		droplets.removeIf(d -> box.contains(d.x, d.y, d.z));
	}

	void clear() {
		droplets.clear();
	}
}
