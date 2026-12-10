package dev.fluidgore.suffer;

import dev.fluidgore.GoreSystems;
import dev.fluidgore.blood.BloodTextures;
import dev.fluidgore.blood.BloodWorld;
import dev.fluidgore.blood.SurfaceProbe;
import dev.fluidgore.physics.BodyMass;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lightning into a flock ({@code /gore shock}). A strike puts its current into the ground, and it spreads out from the
 * point it struck through the soil. The ground round it rises in voltage, most near the strike and less further out:
 * for a hemisphere of soil of resistivity {@code rho}, {@code V(r) = rho I / (2 pi r)}. An animal standing in it has its
 * fore and hind hooves at different distances from the strike, so the difference between them, the step voltage, drives
 * a current in at one pair and out at the other, through its body. Four-legged animals with a long stride are why one
 * strike can kill a whole flock standing round a tree: a person standing with feet together takes far less.
 *
 * <ul>
 * <li>Step voltage across a stride {@code s} at distance {@code r}: {@code rho I s / (2 pi r (r + s))}. Only the stride
 * along the line from the strike counts, so an animal side-on to it takes little and one facing it takes it all.</li>
 * <li>Current through the body: that voltage over the body's own resistance and its hooves' contact with the ground,
 * each pair of hooves in parallel and the two pairs in series. The contact goes with the soil (IEEE 80 takes a foot on
 * the ground as {@code 3 rho}; a hoof is smaller, {@code 4 rho} here).</li>
 * <li>What kills: Dalziel's threshold for fibrillation, {@code k / sqrt(t)} amperes, {@code k} 0.116 for a 50 kg body and
 * growing with its weight (IEEE 80). A lamb's short stride takes less voltage, but a little current kills it.</li>
 * <li>Within a metre the bolt strikes the body itself: it is killed and scorched.</li>
 * </ul>
 *
 * <p>Set by hand, not measured: the bolt's peak current from the voltage asked for (over 1 kilohm of channel, so 30 MV
 * is 30 kA, a typical stroke), the soils' resistivities, a sheep's body resistance (650 ohms), and the time {@code t}
 * the threshold is read at (30 ms).
 */
public final class Shock {
	private static final RandomSource RANDOM = dev.fluidgore.trigger.Fate.stream("shock");
	/** Ohms of channel: peak current, amperes, is the voltage over this. */
	private static final double CHANNEL_OHMS = 1000.0;
	private static final double BODY_OHMS = 650.0;
	/** Seconds the Dalziel threshold is read at. */
	private static final double SHOCK_SECONDS = 0.03;
	/** Dalziel's constant for a 50 kg body, amperes root-seconds (IEEE 80). */
	private static final double DALZIEL_50KG = 0.116;
	private static final List<Strike> STRIKES = new ArrayList<>();
	private static int tick;

	private record Strike(int at, Vec3 where, double megavolts, double reach) {
	}

	private Shock() {
	}

	/**
	 * Calls down {@code strikes} bolts of {@code megavolts} on the sheep within {@code radius} of the player, one after
	 * another over a few seconds: each at a sheep picked at random, a couple of metres off it. Returns how many bolts.
	 */
	public static int storm(ClientLevel level, Vec3 around, double radius, double megavolts, int strikes) {
		List<Sheep> flock = level.getEntitiesOfClass(Sheep.class, new AABB(around, around).inflate(radius), LivingEntity::isAlive);
		int at = tick + 5;
		for (int k = 0; k < strikes; k++) {
			Vec3 where;
			if (flock.isEmpty()) {
				double a = RANDOM.nextDouble() * Math.PI * 2.0;
				double d = 3.0 + RANDOM.nextDouble() * radius;
				where = around.add(Math.cos(a) * d, 0.0, Math.sin(a) * d);
			} else {
				Sheep target = flock.get(RANDOM.nextInt(flock.size()));
				where = target.position().add(RANDOM.nextGaussian() * 2.0, 0.0, RANDOM.nextGaussian() * 2.0);
			}

			STRIKES.add(new Strike(at, where, megavolts, radius + 40.0));
			at += 8 + RANDOM.nextInt(30);
		}

		return strikes;
	}

	public static void tick(ClientLevel level) {
		tick++;
		for (int i = STRIKES.size() - 1; i >= 0; i--) {
			Strike s = STRIKES.get(i);
			if (tick >= s.at()) {
				STRIKES.remove(i);
				strike(level, s);
			}
		}
	}

	public static void clear() {
		STRIKES.clear();
	}

	private static void strike(ClientLevel level, Strike s) {
		// Down to the ground (or the top of whatever stands there).
		BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(s.where()));
		Vec3 at = new Vec3(s.where().x, top.getY(), s.where().z);

		// The bolt itself, drawn and heard on this screen only: no fire, no damage of its own.
		LightningBolt bolt = new LightningBolt(net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT, level);
		bolt.setVisualOnly(true);
		bolt.setId(-1_000_000 - RANDOM.nextInt(1_000_000));
		bolt.snapTo(at.x, at.y, at.z);
		level.addEntity(bolt);

		double amps = s.megavolts() * 1.0E6 / CHANNEL_OHMS;
		double rho = resistivity(level.getBlockState(top.below()));
		scorch(level, GoreSystems.blood(), at, amps);

		int killed = 0;
		List<String> dead = new ArrayList<>();
		for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(s.reach()), e -> e.isAlive() && !(e instanceof net.minecraft.world.entity.player.Player))) {
			Vec3 flat = new Vec3(body.getX() - at.x, 0.0, body.getZ() - at.z);
			double r = flat.length();
			boolean quadruped = body.getBbWidth() >= body.getBbHeight() * 0.6;
			// Stride: fore to hind hooves for a four-legged animal, about its length; a pace for anything else.
			double stride = quadruped ? body.getBbWidth() * 0.8 : 0.3;
			// Only the part of it along the line from the strike counts.
			float yaw = body.yBodyRot * Mth.DEG_TO_RAD;
			Vec3 facing = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
			double along = r > 1.0E-3 ? Math.abs(facing.dot(flat.scale(1.0 / r))) : 1.0;
			double s0 = Math.max(0.05, stride * along);
			double near = Math.max(0.3, r - s0 * 0.5);
			double stepVolts = rho * amps * s0 / (2.0 * Math.PI * near * (near + s0));
			double bodyAmps = stepVolts / (BODY_OHMS + 4.0 * rho);
			double kg = Math.max(1.0, BodyMass.kilograms(body));
			double fatal = DALZIEL_50KG * (kg / 50.0) / Math.sqrt(SHOCK_SECONDS);
			boolean direct = r < 1.0;
			if (direct || bodyAmps > fatal) {
				killed++;
				die(level, body, direct, Math.min(1.0, bodyAmps / fatal / 20.0));
				dead.add(body.getStringUUID());
			} else if (bodyAmps > fatal * 0.2) {
				// It lived: knocked about by it, and it may wet or soil itself.
				Excreta.hurt(level, body, (float) (bodyAmps / fatal * 6.0), true);
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getY() + 0.1, body.getZ(), 0.0, 0.1, 0.0);
			}
		}

		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			for (String uuid : dead) {
				mc.player.connection.sendCommand("kill " + uuid);
			}
		}
	}

	/** Killed by it: it stiffens, the wool smokes from where the current went in and out; struck itself, it is scorched. */
	private static void die(ClientLevel level, LivingEntity body, boolean direct, double how) {
		if (direct) {
			GoreSystems.dismemberment().burns().restore(body.getId(), 0.35F + RANDOM.nextFloat() * 0.25F);
			level.playLocalSound(body.getX(), body.getY(), body.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8F, 0.6F, false);
		} else if (how > 0.3) {
			GoreSystems.dismemberment().burns().restore(body.getId(), (float) (0.05 + 0.1 * how));
		}

		int smoke = direct ? 25 : 4 + (int) (how * 10);
		for (int i = 0; i < smoke; i++) {
			level.addParticle(direct ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, body.getX() + (RANDOM.nextDouble() - 0.5) * body.getBbWidth(),
					body.getY() + RANDOM.nextDouble() * body.getBbHeight(), body.getZ() + (RANDOM.nextDouble() - 0.5) * body.getBbWidth(), 0.0, 0.04, 0.0);
		}

		for (int i = 0; i < 6; i++) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, body.getX() + (RANDOM.nextDouble() - 0.5) * body.getBbWidth(), body.getY() + 0.05,
					body.getZ() + (RANDOM.nextDouble() - 0.5) * body.getBbWidth(), (RANDOM.nextDouble() - 0.5) * 0.3, 0.2, (RANDOM.nextDouble() - 0.5) * 0.3);
		}
	}

	/**
	 * Where it went into the ground: a burnt patch, and burnt tracks running out from it every way, branching, as the
	 * current arcs over the surface (the fern-like marks lightning leaves on a lawn). Longer the bigger the stroke.
	 */
	private static void scorch(ClientLevel level, BloodWorld blood, Vec3 at, double amps) {
		int lifetime = blood.decalLifetime();
		double surface = SurfaceProbe.surfaceBelow(level, at.x, at.y + 0.5, at.y - 1.5, at.z);
		if (Double.isNaN(surface)) {
			return;
		}

		blood.decals().addFloor(level, at.x, surface, at.z, 0.45F, BloodTextures.splat(RANDOM), RANDOM.nextInt(8), 0x1A1512, false, lifetime);
		double length = Mth.clamp(Math.sqrt(amps / 1000.0) * 0.9, 1.5, 12.0);
		int rays = 5 + RANDOM.nextInt(4);
		for (int k = 0; k < rays; k++) {
			track(level, blood, at.x, at.z, surface, RANDOM.nextDouble() * Math.PI * 2.0, length * (0.6 + RANDOM.nextDouble() * 0.6), 0.14F, 2, lifetime);
		}
	}

	private static void track(ClientLevel level, BloodWorld blood, double x, double z, double y, double angle, double length, float width, int branches,
			int lifetime) {
		double step = 0.18;
		for (double d = 0.0; d < length; d += step) {
			angle += RANDOM.nextGaussian() * 0.35;
			x += Math.cos(angle) * step;
			z += Math.sin(angle) * step;
			double surface = SurfaceProbe.surfaceBelow(level, x, y + 0.6, y - 0.6, z);
			if (Double.isNaN(surface)) {
				return;
			}

			y = surface;
			float w = (float) (width * (1.0 - d / length * 0.7));
			blood.decals().addFloor(level, x, y, z, Math.max(0.04F, w), BloodTextures.SMALL_SPLAT, RANDOM.nextInt(8), 0x221A14, false, lifetime);
			if (branches > 0 && RANDOM.nextFloat() < 0.08F) {
				track(level, blood, x, z, y, angle + (RANDOM.nextBoolean() ? 0.7 : -0.7), (length - d) * 0.5, w * 0.7F, branches - 1, lifetime);
			}
		}
	}

	/** Ohm metres, roughly, of what lies under the strike: wet ground carries it far, rock and sand hold it close. */
	private static double resistivity(BlockState state) {
		if (state.is(Blocks.WATER) || state.is(Blocks.MUD) || state.is(Blocks.CLAY)) {
			return 30.0;
		}

		if (state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)) {
			return 100.0;
		}

		if (state.is(BlockTags.SAND)) {
			return 1000.0;
		}

		if (state.is(BlockTags.SNOW) || state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE)) {
			return 10000.0;
		}

		return 3000.0;
	}
}
