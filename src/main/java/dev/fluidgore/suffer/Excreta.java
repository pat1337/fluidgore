package dev.fluidgore.suffer;

import dev.fluidgore.GoreSystems;
import dev.fluidgore.config.GoreConfig;
import dev.fluidgore.dismember.Tissue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Urine and dung. A grazing animal passes both now and then, more often after it has eaten. A frightened or beaten one
 * may lose them under a blow, and a body that dies usually lets go its bladder as it goes slack, sometimes its bowel too.
 * A cut bladder or bowel spills what is in it, and a blast throws it out with the rest.
 *
 * <p>Urine runs out as a thin stream of drops and pools like blood does, only yellow and as thin as water. Dung lands as
 * pellets (a sheep's) or soft clots, each a small piece, with a pasty smear under it that hardly runs. All of it is the
 * same liquid on the ground as blood (see {@code BloodFluidSim}): poured onto blood it mixes into it by volume, colour
 * and thickness both, and a brush or sponge smears it, takes it up and spreads it like any other.
 */
public final class Excreta {
	/** Fresh urine, a pale straw yellow. */
	public static final int URINE = 0xD8BC4C;
	/** Soft dung, dark brown and pasty. */
	public static final int DUNG = 0x4A3218;
	/** How pasty soft dung is on the ground: next to no run at all. */
	public static final float DUNG_STIFF = 0.85F;
	/** A thin, loose dung, as a terrified or dying animal passes it. */
	public static final float LOOSE_STIFF = 0.55F;

	/** Out of sight of every player further than this, blocks, nothing is passed (no one would see it). */
	private static final double RANGE = 48.0;
	/** Ticks a grazing animal counts as fed after it has eaten. */
	private static final int FED_TICKS = 2400;

	/** Seeded per hit (see {@code Fate}), so every screen sees a blow wet or soil the same body. */
	private static final RandomSource RANDOM = dev.fluidgore.trigger.Fate.stream("excreta");
	/** For a grazing animal's own business: reseeded from the animal and the second, the same on every screen. */
	private static final RandomSource GRAZE = RandomSource.create();
	private static final List<Stream> STREAMS = new ArrayList<>();
	private static final List<Pending> PENDING = new ArrayList<>();
	private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap FED = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
	private static int tick;

	/** A stream of urine running out of a body: so many litres a tick for so many ticks. */
	private record Stream(int entityId, float perTick, int total, int[] left) {
	}

	/** Pellets still to come out of a body, one or a few at a time: how many are left, and the tick the next comes. */
	private record Dropping(int entityId, int[] left, int[] next) {
	}

	private static final List<Dropping> DROPPING = new ArrayList<>();

	/** Something a body will pass a moment from now: dying, it lets go once it lies slack. */
	private record Pending(int entityId, int at, float urine, int pellets, float paste) {
	}

	private Excreta() {
	}

	/** True if {@code type} is a grazing animal that passes dung and urine as it goes about. */
	public static boolean grazes(EntityType<?> type) {
		return Tissue.chewsCud(type) || type == EntityTypes.PIG || type == EntityTypes.HORSE || type == EntityTypes.DONKEY
				|| type == EntityTypes.MULE;
	}

	/** True if {@code type}'s dung comes as hard pellets (sheep, goats) rather than soft pats. */
	public static boolean pellets(EntityType<?> type) {
		return type == EntityTypes.SHEEP || type == EntityTypes.GOAT || type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA
				|| type == EntityTypes.CAMEL || type == EntityTypes.RABBIT;
	}

	/** How much bigger than a sheep the body is, for how much it holds: about its live weight over a ewe's 60 kg. */
	private static float scale(LivingEntity entity) {
		float size = entity.getBbWidth() * entity.getBbWidth() * entity.getBbHeight();
		// A sheep is 0.9 x 0.9 x 1.3 blocks.
		return Mth.clamp(size / 1.05F, 0.05F, 6.0F) * (entity.isBaby() ? 0.3F : 1.0F);
	}

	/** The Urine slider, 1 = as measured. */
	private static float pee() {
		return GoreConfig.get().urinePercent / 100.0F;
	}

	/** The Dung slider, 1 = as measured. */
	private static float dung() {
		return GoreConfig.get().dungPercent / 100.0F;
	}

	private static boolean on() {
		return GoreConfig.get().goreLevel.enabled() && GoreConfig.get().excreta;
	}

	/** The point under the tail, where both come out: behind the hips, a little under halfway up. */
	private static Vec3 rear(LivingEntity entity) {
		float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
		// A living mob faces (-sin yaw, cos yaw); its rear is the other way.
		Vec3 back = new Vec3(Mth.sin(yaw), 0.0, -Mth.cos(yaw));
		if (entity.isDeadOrDying()) {
			// Lying on its side: the rear is near the ground.
			return entity.position().add(back.scale(entity.getBbWidth() * 0.55)).add(0.0, entity.getBbHeight() * 0.2, 0.0);
		}

		return entity.position().add(back.scale(entity.getBbWidth() * 0.5)).add(0.0, entity.getBbHeight() * 0.5, 0.0);
	}

	private static Vec3 behind(LivingEntity entity) {
		float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
		return new Vec3(Mth.sin(yaw), 0.0, -Mth.cos(yaw));
	}

	/**
	 * Whether {@code entity} is a sheep that passes urine as a ram does, from under the belly. Every sheep has a sex,
	 * fixed by its UUID (see {@link dev.fluidgore.anatomy.Anatomy#male}), the same one its trunk opens as; a lamb
	 * squats whichever it is, and other animals keep the plain stream from under the tail.
	 */
	private static boolean ram(LivingEntity entity) {
		return entity.getType() == EntityTypes.SHEEP && !entity.isBaby() && dev.fluidgore.anatomy.Anatomy.male(entity.getUUID());
	}

	private static boolean ewe(LivingEntity entity) {
		return entity.getType() == EntityTypes.SHEEP && !ram(entity);
	}

	/** Where a stream of urine leaves the body. */
	private static Vec3 vent(LivingEntity entity) {
		if (!ram(entity)) {
			if (ewe(entity) && entity.isAlive()) {
				// A ewe squats: her rear drops, so the stream starts low behind the hind legs.
				float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
				Vec3 back = new Vec3(Mth.sin(yaw), 0.0, -Mth.cos(yaw));
				return entity.position().add(back.scale(entity.getBbWidth() * 0.45)).add(0.0, entity.getBbHeight() * 0.33, 0.0);
			}

			return rear(entity);
		}

		float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 ahead = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		if (entity.isDeadOrDying()) {
			// Lying on his side: the middle of the belly, low.
			return entity.position().add(ahead.scale(entity.getBbWidth() * 0.1)).add(0.0, entity.getBbHeight() * 0.18, 0.0);
		}

		// A ram stands: under the belly, a little forward of its middle, at the belly line.
		return entity.position().add(ahead.scale(entity.getBbWidth() * 0.12)).add(0.0, entity.getBbHeight() * 0.42, 0.0);
	}

	/**
	 * Which way a stream leaves the body, flat: a ram's down and forward under his belly, a ewe's (and every other
	 * animal's) down and back.
	 */
	private static Vec3 aim(LivingEntity entity) {
		return ram(entity) ? behind(entity).scale(-1.0) : behind(entity);
	}

	/** Lets {@code litres} of urine run out of {@code entity} over {@code ticks}, a stream of drops to the ground. */
	public static void urinate(LivingEntity entity, float litres, int ticks) {
		litres *= pee();
		if (!on() || !(litres > 0.0F)) {
			return;
		}

		if (ram(entity)) {
			// A ram is heavier than a ewe, about 1.3 times, and holds more; his narrow outlet lets it out slower and longer.
			litres *= 1.3F;
			ticks = Math.round(ticks * 1.6F);
		} else if (ewe(entity) && entity.isAlive()) {
			// A squatting ewe lets it out fast, a short, heavy gush.
			ticks = Math.round(ticks * 0.7F);
		}

		STREAMS.add(new Stream(entity.getId(), litres / Math.max(1, ticks), Math.max(1, ticks), new int[] {Math.max(1, ticks)}));
	}

	/**
	 * Passes dung: {@code pellets} pellets or clots out from under the tail, and {@code paste} litres of soft dung under
	 * them, {@code stiff} as pasty (see {@link #DUNG_STIFF}).
	 */
	public static void defecate(ClientLevel level, LivingEntity entity, int pellets, float paste, float stiff) {
		pellets = Math.round(pellets * dung());
		paste *= dung();
		if (!on() || pellets <= 0 && !(paste > 0.0F)) {
			return;
		}

		Vec3 at = rear(entity);
		Vec3 out = behind(entity).add(0.0, -0.6, 0.0);
		if (pellets > 0) {
			if (pellets(entity.getType()) && entity.isAlive()) {
				// A sheep's pellets come out one after another, now and then two or three together, over a few seconds.
				DROPPING.add(new Dropping(entity.getId(), new int[] {pellets}, new int[] {tick}));
			} else {
				GoreSystems.dismemberment().giblets().leak(level, entity, at, out, Tissue.DUNG, pellets);
			}
		}

		if (paste > 0.0F) {
			Vec3 ground = ground(level, at.add(behind(entity).scale(0.15)), entity);
			if (ground != null) {
				GoreSystems.blood().fluid().pour(level, ground.x, ground.y, ground.z, paste, DUNG, GoreSystems.blood().decalLifetime(), stiff);
			}
		}

		level.playLocalSound(at.x, at.y, at.z, SoundEvents.HONEY_BLOCK_STEP, SoundSource.NEUTRAL, 0.25F + paste * 2.0F,
				0.7F + RANDOM.nextFloat() * 0.2F, false);
	}

	/**
	 * A bladder or bowel cut or blown open at {@code at}: what it held comes out along {@code dir}. A bladder sprays its
	 * urine; a colon or gut throws clots of dung with a smear of it; {@code violent} for a blast, which throws it far.
	 */
	public static void spill(ClientLevel level, LivingEntity entity, Vec3 at, Vec3 dir, boolean bladder, boolean violent) {
		if (!on()) {
			return;
		}

		float s = scale(entity);
		if (bladder ? pee() <= 0.0F : dung() <= 0.0F) {
			return;
		}

		if (bladder) {
			// A sheep's bladder holds up to about half a litre.
			float litres = (0.15F * s + RANDOM.nextFloat() * 0.25F * s) * pee();
			int drops = violent ? 18 : 8;
			for (int k = 0; k < drops; k++) {
				double speed = violent ? 0.25 + RANDOM.nextDouble() * 0.35 : 0.05 + RANDOM.nextDouble() * 0.08;
				GoreSystems.blood().droplets().loose(at.x, at.y, at.z, dir.x * speed + RANDOM.nextGaussian() * 0.05,
						dir.y * speed + 0.05 + RANDOM.nextDouble() * 0.05, dir.z * speed + RANDOM.nextGaussian() * 0.05,
						litres / drops / dev.fluidgore.blood.BloodSupply.LITRES_PER_UNIT, URINE, 0.03F);
			}

			return;
		}

		int clots = Math.max(1, Math.round((violent ? 6 + RANDOM.nextInt(6) : 2 + RANDOM.nextInt(3)) * dung()));
		Vec3 push = violent ? dir.scale(2.5) : dir;
		GoreSystems.dismemberment().giblets().leak(level, entity, at, push, Tissue.DUNG, clots);
		Vec3 ground = ground(level, at, entity);
		if (ground != null) {
			GoreSystems.blood().fluid().pour(level, ground.x, ground.y, ground.z, (violent ? 0.2F : 0.08F) * s * dung(), DUNG,
					GoreSystems.blood().decalLifetime(), LOOSE_STIFF);
		}
	}

	/**
	 * A living animal hurt but not killed: beaten or badly frightened, it may wet itself, or pass loose dung. A heavier
	 * blow, and a beating, make it likelier.
	 */
	public static void hurt(ClientLevel level, LivingEntity entity, float damage, boolean beaten) {
		if (!on() || !grazes(entity.getType())) {
			return;
		}

		float hurt = damage / Math.max(1.0F, entity.getMaxHealth());
		float odds = Mth.clamp(0.04F + hurt * 0.3F + (beaten ? 0.06F : 0.0F), 0.0F, 0.4F);
		float s = scale(entity);
		if (RANDOM.nextFloat() < odds * Math.min(2.5F, pee())) {
			urinate(entity, (0.05F + RANDOM.nextFloat() * 0.1F) * s, 15 + RANDOM.nextInt(20));
		}

		if (RANDOM.nextFloat() < odds * 0.6F * Math.min(2.5F, dung())) {
			defecate(level, entity, pellets(entity.getType()) ? 3 + RANDOM.nextInt(5) : 1 + RANDOM.nextInt(2), 0.04F * s, LOOSE_STIFF);
		}
	}

	/**
	 * A body has died: as it goes slack it nearly always lets go its bladder, and often its bowel, a few seconds after it
	 * falls. {@code beaten} (a long, hard death) makes the bowel likelier.
	 */
	public static void died(LivingEntity entity, boolean beaten) {
		if (!on() || !grazes(entity.getType())) {
			return;
		}

		float s = scale(entity);
		float urine = RANDOM.nextFloat() < Math.min(1.0F, 0.8F * pee()) ? (0.1F + RANDOM.nextFloat() * 0.3F) * s : 0.0F;
		boolean bowel = RANDOM.nextFloat() < Math.min(1.0F, (beaten ? 0.6F : 0.35F) * dung());
		int pellets = bowel ? (pellets(entity.getType()) ? 6 + RANDOM.nextInt(10) : 2 + RANDOM.nextInt(3)) : 0;
		float paste = bowel ? (0.05F + RANDOM.nextFloat() * 0.1F) * s : 0.0F;
		if (urine > 0.0F || bowel) {
			PENDING.add(new Pending(entity.getId(), tick + 40 + RANDOM.nextInt(100), urine, pellets, paste));
		}
	}

	/** One client tick: streams run, the dead let go, and grazing animals near the player go about their business. */
	public static void tick(ClientLevel level) {
		tick++;
		if (!on()) {
			STREAMS.clear();
			PENDING.clear();
			DROPPING.clear();
			return;
		}

		for (int i = STREAMS.size() - 1; i >= 0; i--) {
			Stream s = STREAMS.get(i);
			Entity e = level.getEntity(s.entityId());
			if (!(e instanceof LivingEntity body) || --s.left()[0] < 0) {
				STREAMS.remove(i);
				continue;
			}

			stream(level, body, s);
		}

		for (int i = DROPPING.size() - 1; i >= 0; i--) {
			Dropping d = DROPPING.get(i);
			Entity e = level.getEntity(d.entityId());
			if (!(e instanceof LivingEntity body) || body.isRemoved() || d.left()[0] <= 0) {
				DROPPING.remove(i);
				continue;
			}

			if (tick < d.next()[0]) {
				continue;
			}

			// Mostly one at a time; now and then a little run of two or three.
			int n = Math.min(d.left()[0], RANDOM.nextFloat() < 0.2F ? 2 + RANDOM.nextInt(2) : 1);
			d.left()[0] -= n;
			d.next()[0] = tick + 2 + RANDOM.nextInt(6);
			Vec3 back = behind(body);
			// Out from under the tail and down, a little back, never twice the same way.
			Vec3 out = back.scale(0.25 + RANDOM.nextDouble() * 0.35).add(RANDOM.nextGaussian() * 0.15, -0.9, RANDOM.nextGaussian() * 0.15);
			GoreSystems.dismemberment().giblets().leak(level, body, rear(body).add(0.0, -0.05, 0.0), out, Tissue.DUNG, n);
		}

		for (int i = PENDING.size() - 1; i >= 0; i--) {
			Pending p = PENDING.get(i);
			if (tick < p.at()) {
				continue;
			}

			PENDING.remove(i);
			if (level.getEntity(p.entityId()) instanceof LivingEntity body && !body.isRemoved()) {
				if (p.urine() > 0.0F) {
					urinate(body, p.urine(), 40 + RANDOM.nextInt(60));
				}

				if (p.pellets() > 0 || p.paste() > 0.0F) {
					defecate(level, body, p.pellets(), p.paste(), LOOSE_STIFF);
				}
			}
		}

		if (tick % 20 == 0) {
			graze(level);
		}
	}

	/**
	 * Once a second, every grazing animal near a player: one that has just eaten is fed for a while, and now and then one
	 * passes dung or urine, a fed one about four times as often (about every couple of minutes then, else every eight).
	 */
	private static void graze(ClientLevel level) {
		var player = net.minecraft.client.Minecraft.getInstance().player;
		if (player == null) {
			return;
		}

		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity animal) || !animal.isAlive() || !grazes(animal.getType()) || animal.distanceToSqr(player) > RANGE * RANGE) {
				continue;
			}

			if (animal instanceof net.minecraft.world.entity.animal.sheep.Sheep sheep && sheep.getHeadEatPositionScale(0.0F) > 0.0F) {
				FED.put(animal.getId(), tick + FED_TICKS);
			}

			GRAZE.setSeed(animal.getUUID().getLeastSignificantBits() * 31L + level.getGameTime() / 20L);
			boolean fed = FED.get(animal.getId()) > tick;
			// Seconds between, on average.
			float every = fed ? 120.0F : 480.0F;
			float s = scale(animal);
			if (GRAZE.nextFloat() < dung() / every) {
				if (pellets(animal.getType())) {
					defecate(level, animal, 8 + GRAZE.nextInt(15), 0.0F, DUNG_STIFF);
				} else {
					defecate(level, animal, 2 + GRAZE.nextInt(3), 0.6F * s, DUNG_STIFF);
				}
			} else if (GRAZE.nextFloat() < pee() / every) {
				urinate(animal, (0.2F + GRAZE.nextFloat() * 0.3F) * s, 60 + GRAZE.nextInt(80));
			}
		}

		if (tick % 1200 == 0) {
			FED.int2IntEntrySet().removeIf(en -> en.getIntValue() < tick);
		}
	}

	/**
	 * One tick of a stream of urine. It comes out as drops that carry all of it, flying out from under the tail and
	 * falling: where they land (the floor, a wall behind the animal, its own legs' feet) is where the urine goes, splashed
	 * and pooled by the blood's own physics. A stream starts and ends weak and runs hardest in the middle, and it
	 * wavers. If there is no room for more drops in flight, the rest is poured straight down.
	 */
	private static void stream(ClientLevel level, LivingEntity body, Stream s) {
		Vec3 at = vent(body);
		Vec3 back = aim(body);
		boolean ram = ram(body);
		boolean squat = !ram && ewe(body) && body.isAlive();
		float done = 1.0F - s.left()[0] / (float) s.total();
		// Weak, strong, weak again.
		float force = 0.35F + 0.65F * Mth.sin(Mth.PI * Mth.clamp(done * 1.1F, 0.0F, 1.0F));
		// A ram's thin stream carries only a little way forward; a squatting ewe's is short and steep, the rest come out
		// from under the tail.
		double speed = (body.isDeadOrDying() ? 0.015 : ram ? 0.035 : squat ? 0.04 : 0.06) * force;
		// Down: a ram's, and a squatting ewe's most of all, fall more steeply than they fly.
		double down = ram ? 0.03 : squat ? 0.045 : 0.02;
		// The stream sways slowly from side to side.
		float sway = Mth.sin((tick + s.entityId() * 7) * 0.31F) * 0.012F;
		double sideX = -back.z;
		double sideZ = back.x;
		float units = s.perTick() / dev.fluidgore.blood.BloodSupply.LITRES_PER_UNIT;
		// A heavier flow as more drops, a thin one as fewer.
		int drops = ram ? 2 : squat ? 4 : 3;
		for (int k = 0; k < drops; k++) {
			double vx = back.x * speed + sideX * sway + RANDOM.nextGaussian() * 0.006;
			double vz = back.z * speed + sideZ * sway + RANDOM.nextGaussian() * 0.006;
			double vy = -down - RANDOM.nextDouble() * 0.02 * force;
			if (!GoreSystems.blood().droplets().loose(at.x, at.y, at.z, vx, vy, vz, units / drops, URINE, 0.02F + RANDOM.nextFloat() * 0.012F)) {
				Vec3 ground = ground(level, at.add(back.scale(speed * 6.0)), body);
				if (ground != null) {
					GoreSystems.blood().fluid().pour(level, ground.x, ground.y, ground.z, s.perTick() * (drops - k) / drops, URINE,
							GoreSystems.blood().decalLifetime(), 0.0F);
				}

				return;
			}
		}
	}

	/** Drops everything in hand: the level is gone. */
	public static void clear() {
		STREAMS.clear();
		PENDING.clear();
		DROPPING.clear();
		FED.clear();
	}

	/** The floor under {@code at}, up to three blocks down, or null. */
	private static @Nullable Vec3 ground(ClientLevel level, Vec3 at, Entity entity) {
		BlockHitResult hit = level.clip(new ClipContext(at, at.add(0.0, -3.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}
}
