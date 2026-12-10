package dev.fluidgore.suffer;

import dev.fluidgore.GoreSystems;
import dev.fluidgore.physics.Blast;
import dev.fluidgore.physics.BodyMass;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A body blown up from the inside by gas ({@code /gore pressurize}). Gas is driven into it and the pressure inside
 * climbs, faster and faster, over a few seconds. The trunk swells, the left flank first and most (a ruminant's rumen lies
 * on its left, which is where bloat shows), the legs are pushed out stiff, and it quivers and creaks as the hide comes
 * tight. On the way up the pressure on the belly forces out urine and dung. Then the wall gives at the left flank and
 * the gas comes out all at once.
 *
 * <p>The burst is the expansion of that gas: the energy of {@link Blast#energy} for the gas the body holds at the
 * pressure it reached, taken as a charge of TNT, set off just inside the body on the side away from the tear, so what
 * it throws goes out through the tear. Everything after that is the blast physics the mod already has
 * ({@code Dismemberment#vaporize}): each part takes the overpressure at its own distance, so a low pressure only rips
 * the flank open and throws the gut out, and a high one takes the body apart down to its organs and bones.
 *
 * <p>How much gas a body holds at the end (half its live weight in litres, about 30 L in a ewe) and how fast the pressure
 * climbs are the game's choice, not measured. The pressure it bursts at is the command's to set.
 */
public final class Pressure {
	/** How swollen a body is, 0 to 1, and how hard it quivers, for the renderer. */
	public record Swell(float swell, float quiver) {
	}

	public static final RenderStateDataKey<Swell> KEY = RenderStateDataKey.create(() -> "fluidgore:pressure");
	/** Litres of gas a body holds at the end, per kilogram it weighs. Not measured. */
	private static final float GAS_LITRES_PER_KG = 0.5F;
	private static final RandomSource RANDOM = dev.fluidgore.trigger.Fate.stream("pressure");
	private static final Int2ObjectOpenHashMap<Filling> FILLING = new Int2ObjectOpenHashMap<>();
	private static int tick;

	private static final class Filling {
		final int start;
		final int ticks;
		final float psi;
		boolean wet;
		boolean soiled;
		/** How swollen it was last tick and this, for a smooth swell between ticks. */
		float before;
		float now;

		Filling(int start, int ticks, float psi) {
			this.start = start;
			this.ticks = ticks;
			this.psi = psi;
		}

		float done(int at) {
			return Mth.clamp((at - start) / (float) ticks, 0.0F, 1.0F);
		}
	}

	private Pressure() {
	}

	/** Starts filling {@code entity} with gas, to burst at {@code psi} after a short wait {@code delay} ticks. */
	public static void fill(LivingEntity entity, float psi, int delay) {
		// Three to five seconds, never two bodies the same.
		FILLING.put(entity.getId(), new Filling(tick + delay + RANDOM.nextInt(12), 60 + RANDOM.nextInt(41), psi));
	}

	public static boolean filling(int entityId) {
		return FILLING.containsKey(entityId);
	}

	/** How swollen {@code entityId} is drawn this frame, or null if it is not being filled. */
	public static @Nullable Swell of(int entityId, float partialTick) {
		Filling f = FILLING.get(entityId);
		if (f == null || f.now <= 0.0F) {
			return null;
		}

		float swell = Mth.lerp(partialTick, f.before, f.now);
		return new Swell(swell, swell * swell);
	}

	public static void tick(ClientLevel level) {
		tick++;
		if (FILLING.isEmpty()) {
			return;
		}

		var it = FILLING.int2ObjectEntrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			Filling f = entry.getValue();
			Entity e = level.getEntity(entry.getIntKey());
			if (!(e instanceof LivingEntity body) || body.isRemoved() || !body.isAlive()) {
				it.remove();
				continue;
			}

			float done = f.done(tick);
			f.before = f.now;
			// The hide stretches easily at first and then hardly at all: it swells fast early, the pressure climbs late.
			f.now = 1.0F - (1.0F - done) * (1.0F - done);
			if (tick < f.start) {
				continue;
			}

			Vec3 centre = body.position().add(0.0, body.getBbHeight() * 0.5, 0.0);
			float pressure = done * done;
			// Gas in the gut, then the hide creaking tight, quicker as it goes.
			int every = Math.max(3, Math.round(14 - 11 * done));
			if ((tick - f.start) % every == 0) {
				level.playLocalSound(centre.x, centre.y, centre.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.4F + 0.5F * done,
						0.5F + 0.3F * (1.0F - done) + RANDOM.nextFloat() * 0.1F, false);
				if (done > 0.6F) {
					level.playLocalSound(centre.x, centre.y, centre.z, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.5F * done,
							0.5F + RANDOM.nextFloat() * 0.2F, false);
				}
			}

			// The pressure on the belly empties the bladder, then the bowel.
			if (!f.wet && pressure > 0.25F) {
				f.wet = true;
				Excreta.urinate(body, 0.3F + RANDOM.nextFloat() * 0.3F, Math.max(10, Math.round(f.ticks * (1.0F - done))));
			}

			if (!f.soiled && pressure > 0.45F) {
				f.soiled = true;
				Excreta.defecate(level, body, 6 + RANDOM.nextInt(10), 0.05F, Excreta.LOOSE_STIFF);
			}

			if (done >= 1.0F) {
				it.remove();
				burst(level, body, f.psi);
			}
		}
	}

	/** The flank gives: the gas the body held at {@code psi} expands all at once, out through the tear. */
	private static void burst(ClientLevel level, LivingEntity body, float psi) {
		float yaw = body.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		// The animal's left, as it faces forward.
		Vec3 left = new Vec3(forward.z, 0.0, -forward.x);
		Vec3 centre = body.position().add(0.0, body.getBbHeight() * 0.5, 0.0);
		float width = body.getBbWidth();
		// Where it tears: the left flank, low, a little behind the middle, never twice the same spot.
		Vec3 tear = centre.add(left.scale(width * 0.5)).add(forward.scale(-0.1 + RANDOM.nextGaussian() * 0.12))
				.add(0.0, -body.getBbHeight() * 0.1 + RANDOM.nextGaussian() * 0.05, 0.0);
		// The gas pushes from inside, on the far side from the tear: what it throws goes out through the tear.
		Vec3 from = centre.add(left.scale(-width * 0.2));
		double litres = BodyMass.kilograms(body) * GAS_LITRES_PER_KG;
		double tntKg = Blast.tntKg(litres, psi);

		var blood = GoreSystems.blood();
		GoreSystems.dismemberment().vaporize(blood, level, body, from, tntKg, 1.0F);

		// The gas itself, out of the tear.
		Vec3 out = tear.subtract(from).normalize();
		double speed = Math.min(2.0, 0.3 + Math.sqrt(psi) * 0.08);
		for (int i = 0; i < 40; i++) {
			level.addParticle(ParticleTypes.POOF, tear.x, tear.y, tear.z, out.x * speed * RANDOM.nextDouble() + RANDOM.nextGaussian() * 0.1,
					out.y * speed * RANDOM.nextDouble() + RANDOM.nextGaussian() * 0.1 + 0.05, out.z * speed * RANDOM.nextDouble() + RANDOM.nextGaussian() * 0.1);
		}

		// A wet tearing rip, and the bang of the gas, louder the more energy there was.
		float loud = (float) Mth.clamp(Math.cbrt(tntKg * 1000.0) * 0.35, 0.3, 2.0);
		level.playLocalSound(tear.x, tear.y, tear.z, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.NEUTRAL, 1.0F, 0.5F, false);
		level.playLocalSound(tear.x, tear.y, tear.z, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.4F, false);
		level.playLocalSound(tear.x, tear.y, tear.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, loud, 1.6F - loud * 0.3F, false);
		dev.fluidgore.event.Events.record(dev.fluidgore.event.Events.Channel.PRESSURE, -1, dev.fluidgore.event.Events.Effect.WOUND,
				dev.fluidgore.event.Events.body(body), String.format(java.util.Locale.ROOT, "burst from inside: %.0f L at %.0f psi, %.4f kg TNT", litres, psi, tntKg));

		// The body is dead: the server is told, as a command, so it needs cheats or operator rights like the demos.
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.connection.sendCommand("kill " + body.getStringUUID());
		}
	}

	public static void clear() {
		FILLING.clear();
	}
}
