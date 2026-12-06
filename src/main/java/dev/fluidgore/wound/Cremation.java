package dev.fluidgore.wound;

import dev.fluidgore.GoreSystems;
import dev.fluidgore.blood.BloodTextures;
import dev.fluidgore.blood.BloodWorld;
import dev.fluidgore.blood.BoneEmitter;
import dev.fluidgore.blood.SurfaceProbe;
import dev.fluidgore.config.GoreConfig;
import dev.fluidgore.dismember.BodyPart;
import dev.fluidgore.dismember.Giblets;
import dev.fluidgore.net.Evidence;
import dev.fluidgore.net.GoreAction;
import dev.fluidgore.net.GoreSync;
import dev.fluidgore.material.Carcass;
import dev.fluidgore.material.Condition;
import dev.fluidgore.material.Exposure;
import dev.fluidgore.physics.BodyMass;
import dev.fluidgore.suffer.Corpse;
import dev.fluidgore.suffer.CorpseStrike;
import dev.fluidgore.trigger.EntityFilter;
import dev.fluidgore.trigger.Fate;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Burning a body where it lies. Put fire to a dead animal (a flint and steel or a fire charge on it, or lay it in fire,
 * on a lit campfire or in lava) and it burns the way a carcass really does on an open fire:
 * <ol>
 * <li>The hair, wool or feathers go up first in a flash of flame and white, stinking smoke, and the skin sears and
 *     blackens.</li>
 * <li>Once the fat under the skin melts it feeds the fire itself and the body burns on its own, even with the fire
 *     under it gone: thick, black, greasy smoke, fat dripping and spitting, the skin splitting over glowing cracks. The
 *     heat shortens the muscles and draws the limbs in (the pugilistic, boxer's pose of every burnt body).</li>
 * <li>The flesh burns away and the bones come through, scorched brown and charred black, and the body shrinks to a
 *     charred skeleton: ribs, skull and long bones. The fire burns down to embers and ash. Only a fire that goes on
 *     under the bare bones (a campfire, a pyre, lava) burns them on to grey and at last calcined white
 *     ({@link BurntBone}).</li>
 * </ol>
 * It burns in real time ({@link Carcass}): the fleece and the hide take the fire's heat layer by layer, the hide splits
 * once it has charred through (minutes in the flames of a fire, longer under a fleece), and then the body burns on its
 * own fat for hours until about half of it is gone, or on to the bone if a fire goes on under it. The Burning Speed
 * setting runs it faster. How big the fire and its smoke are goes with the body's weight ({@link #kilograms}).
 *
 * <p>Water or rain puts it out, and so does taking it away from the fire before the fat has caught. Whatever was left
 * stays as it was: charred, cracked, half-burnt meat on blackened bone. Blows knock the char off it in black crumbs
 * and flakes, down to the bone ({@link #strike}). Once only bone is left, each blow breaks a bone (the legs first,
 * then the skull, last the ribs and spine) until the skeleton falls in on itself and is gone, leaving ash: a burnt
 * body can be cleared away like that, and bones and char do not drag at the legs as a carcass does.
 *
 * <p>Lighting a body goes through {@link GoreSync} ({@link GoreAction#IGNITE}), so with the server half everyone sees
 * the same fire; the burning itself follows from the fire it lies in and the time, the same on every screen.
 */
public final class Cremation {
	public static final RenderStateDataKey<Charred> KEY = RenderStateDataKey.create(() -> "fluidgore:cremation");

	/**
	 * What a burnt body looks like, for the renderer.
	 *
	 * @param bare how much of the flesh is gone, burnt or knocked off, 0..1
	 * @param burn how roasted its meat is, 0..1 (see {@link #roast})
	 * @param bone how burnt its bones are, 0..1 (see {@link BurntBone})
	 * @param glow the embers in its cracks, 0..1
	 * @param seed the body's own dice for where the char splits, from its UUID
	 * @param fleece how much of its fleece has burnt away, 0..1 (0 for a body that had none, see {@link Carcass})
	 */
	public record Charred(float bare, float burn, float bone, float glow, long seed, float fleece) {
		/**
		 * The share of a fleece burnt away by which its outside is drawn charred black: set by hand. The outside of a
		 * fleece in a fire chars while the skin under it may be untouched (Agriculture Victoria, see {@link Carcass}).
		 */
		private static final float FLEECE_BLACK = 0.1F;

		/**
		 * How far the heat has drawn the limbs in, 0..1. It is the muscle shortening as it cooks, so it comes once the fire
		 * is through the hide, not while only the hair singes (see {@code Melt.flex}).
		 */
		public float flex() {
			return ramp(bare, 0.15F, 0.5F);
		}

		/** How far the body has shrunk to its bones, 0..1. */
		public float wasted() {
			return ramp(bare, 0.25F, 1.0F);
		}

		/**
		 * The wool has burnt off: the whole depth of the fleece has burnt away from the outside in ({@link Carcass}), or
		 * the body under it is burning away.
		 */
		public boolean shorn() {
			return fleece >= 1.0F || bare > 0.2F;
		}

		/**
		 * How charred the fleece left on it looks, on the scale of {@link Burns#tint}: black on the outside once it burns,
		 * 0 for a fleece the fire has not taken.
		 */
		public float woolChar() {
			return fleece <= 0.0F ? 0.0F : 0.4F + 0.6F * Math.min(1.0F, fleece / FLEECE_BLACK);
		}
	}

	/**
	 * Seconds a flame put to it (a flint and steel; a fire charge twice as long) burns on it, in the fire's own time:
	 * vanilla's eight seconds of a mob on fire, and two. Too short to split a hide: a carcass needs minutes in a fire.
	 */
	private static final float KINDLE = 10.0F;
	/**
	 * How fast a hide drying gives off the most steam, the share of its water a second: about how fast a shorn ewe's
	 * dries in lava (see {@link Carcass}). Set by hand.
	 */
	private static final float STEAMS = 0.04F;
	/** Ticks a body that went out smokes on. */
	private static final int SMOULDER = 900;
	/** Ticks the embers in a body take to go cold after the flames are gone. */
	private static final int COOLING = 1200;
	/** Flesh this far gone counts as burnt: blows knock the char off rather than open wounds. */
	private static final float CHARRED = 0.25F;
	/** Flesh this far gone leaves only bone: blows break it. */
	private static final float BONE = 0.97F;
	/** Flesh this far gone has laid the bones bare to a fire under them. */
	private static final float BONE_SHOWS = 0.5F;
	/**
	 * Seconds a fire under the bare bones takes to give them its colour, set by hand: the two and a half hours sheep bone
	 * was held at each heat for the sheet's colours (Nicholson 1991, Tables 4:11 and 4:12); the source gives no rate.
	 */
	private static final float SOAK = 2.5F * 3600.0F;
	private static final double RANGE_SQ = 64.0 * 64.0;
	private static final double SOUND_SQ = 24.0 * 24.0;
	/** The bones break in this order; the trunk (ribs and spine) is last, and then the skeleton is gone. */
	private static final BodyPart[] BONES = {BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM, BodyPart.HEAD};
	private static final BlockParticleOption CHAR = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COAL_BLOCK.defaultBlockState());
	private static final BlockParticleOption CINDER = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.BLACKSTONE.defaultBlockState());
	private static final DustParticleOptions SOOT = new DustParticleOptions(0x1A1410, 0.5F);
	/** The grey ash a pyre leaves on the ground. */
	private static final int ASH = 0x5E5A55;
	/** Where the char splits and how the bits fly: the same on every screen (see {@link Fate}). */
	private static final RandomSource RANDOM = Fate.stream("cremation");
	/** Smoke and flames: this screen's own. */
	private static final RandomSource FX = RandomSource.create();
	private static final class Fire {
		final float kg;
		/** Cube root of the kilograms: how big the fire and its smoke are. */
		final float size;
		/** Its fleece, hide and fat, in the heat: what burns and how far (see {@link Carcass}). */
		final Carcass carcass;
		/**
		 * What its fleece and the outside of its hide look like: {@link #carcass} itself, but for a body that burnt alive,
		 * whose carcass takes its fleece and hide as burnt through when it dies, a carcass of its own that goes on from its
		 * fresh fleece and skin in the same fire, so the picture goes on from where its living burn left it.
		 */
		Carcass shown;
		final long seed;
		final boolean wool;
		float burn;
		/** Char knocked off by blows, 0..1 like {@link #burn}. */
		float crumble;
		float glow;
		/** Seconds left of a flame put to it, in the fire's own time. */
		float kindle;
		boolean lit;
		/** Burnt to the bone: nothing left to feed the flames, they die. */
		boolean spent;
		/** How burnt the bones are, 0..1 (see {@link BurntBone}): not how much flesh is gone. */
		float bone;
		boolean flared;
		/** Put out with water or rain: wet through, it does not catch again on its own, only from a fire or a flame put to it. */
		boolean doused;
		/** It was burning before it died (it came here from Melting): its burns have the redness of a living body's. */
		boolean alive;
		/** How deep it was burnt when it died, 0 if it was not burning alive: where the drawn burn goes on from. */
		float handed;
		/** Ticks since it went out. */
		int out = SMOULDER;
		/** Blows on the bare bones. */
		int blows;
		float flames;
		float smoke;
		float steam;
		int crackle;

		Fire(LivingEntity entity) {
			this.kg = kilograms(entity);
			this.size = (float) Math.cbrt(kg);
			this.seed = entity.getUUID().getMostSignificantBits() ^ entity.getUUID().getLeastSignificantBits() ^ 0x5DEECE66DL;
			this.wool = BodyMass.fleeced(entity);
			this.carcass = new Carcass(kg, wool, Condition.AMBIENT);
			this.shown = carcass;
		}

		float bare() {
			return Math.max(burn, crumble);
		}
	}

	private final Int2ObjectOpenHashMap<Fire> fires = new Int2ObjectOpenHashMap<>();
	private int tick;
	private int lastUse = -100;

	/** What a body weighs, in kilograms (see {@link BodyMass}). */
	public static float kilograms(LivingEntity entity) {
		return BodyMass.kilograms(entity);
	}


	/** How much of a body's flesh is gone, burnt or knocked off: 0 for one that never burnt. */
	public float bare(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : fire.bare();
	}

	/** True if the body was burning while it was still alive (see {@code Melt.vital}). */
	public boolean burntAlive(int entityId) {
		Fire fire = fires.get(entityId);
		return fire != null && fire.alive;
	}

	/** How deep the body was burnt when it died, 0 if it was not burning alive (see {@code GoreLevel.drawnBurn}). */
	public float handed(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : fire.handed;
	}

	/** How far it has burnt, 0..1: the share of what can burn that is gone (1: to the bone). */
	public float burn(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : fire.burn;
	}

	/**
	 * How roasted its meat is, 0..1: cooked through and charred by the time its own fire has burnt out (hours in the
	 * fire), with half of it still there. Set by hand, for the picture.
	 */
	public float roast(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : roast(fire);
	}

	private static float roast(Fire fire) {
		return Math.min(1.0F, fire.burn / Carcass.OWN_END);
	}

	/** How much of its fleece has burnt away in its own fire, 0..1 ({@link Carcass}): 0 for a body that had none. */
	public float fleece(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : fire.shown.fleeceBurnt();
	}

	/**
	 * How charred the outside of its skin is in its own fire, on {@code MeltRenderer}'s scale for skin (roasted brown at
	 * 0.55, a black crust from 0.9): {@link Carcass#surface}, which is on {@link Burns#tint}'s (brown at 0.4, black at 1),
	 * taken across.
	 */
	public float seared(int entityId) {
		Fire fire = fires.get(entityId);
		if (fire == null) {
			return 0.0F;
		}

		float s = fire.shown.surface();
		return s <= 0.4F ? s / 0.4F * 0.55F : 0.55F + (s - 0.4F) / 0.6F * 0.45F;
	}

	/** How burnt its bones are, 0..1 (see {@link BurntBone}). */
	public float bone(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0.0F : fire.bone;
	}

	/** True if this body has a fire here (alight, out or burnt down): then {@link #flames} alone says how it burns. */
	public boolean tracks(int entityId) {
		return fires.containsKey(entityId);
	}

	/** True while the body is burning: its own flames, smoke and sounds are drawn here, not {@link Burns}'. */
	public boolean burning(int entityId) {
		Fire fire = fires.get(entityId);
		return fire != null && fire.lit;
	}

	/**
	 * How big the flames on a burning body are, 0 (out) to 1: small as it catches, fiercest while its fat burns, dying
	 * down on the bare bones.
	 */
	public float flames(int entityId) {
		Fire fire = fires.get(entityId);
		if (fire == null || !fire.lit) {
			return 0.0F;
		}

		return Mth.clamp(fire.glow * (0.45F + 0.75F * Mth.sin(Mth.PI * fire.burn)), 0.0F, 1.0F);
	}

	/** Bone broken off a burnt skeleton so far. */
	public int blows(int entityId) {
		Fire fire = fires.get(entityId);
		return fire == null ? 0 : fire.blows;
	}

	/** Render state for the body, or null if it never burnt. */
	public @Nullable Charred look(int entityId) {
		Fire fire = fires.get(entityId);
		if (fire == null) {
			return null;
		}

		float fleece = fire.shown.fleeceBurnt();
		return fire.bare() <= 0.01F && fleece <= 0.0F ? null : new Charred(fire.bare(), roast(fire), fire.bone, fire.glow, fire.seed, fleece);
	}

	/** Use key with a flint and steel or a fire charge on a body: sets it alight. Returns true if it did. */
	public boolean onUse(Minecraft mc) {
		LocalPlayer player = mc.player;
		GoreConfig config = GoreConfig.get();
		if (!config.cremation || !config.goreLevel.enabled() || player == null || !(mc.level instanceof ClientLevel)) {
			return false;
		}

		ItemStack held = player.getMainHandItem();
		boolean charge = held.is(Items.FIRE_CHARGE);
		if (!charge && !held.is(Items.FLINT_AND_STEEL)) {
			return false;
		}

		Corpse corpse = CorpseStrike.aimed(mc, player);
		if (corpse == null || EntityFilter.isBone(corpse.entity)) {
			return false;
		}

		Fire fire = fires.get(corpse.entity.getId());
		if (fire != null && fire.spent) {
			// Nothing left to burn: the flint lights the ground as it would.
			return false;
		}

		if (tick - lastUse >= 10) {
			lastUse = tick;
			player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			GoreSync.act(GoreAction.of(GoreAction.IGNITE, corpse.entity.getId(), 0L, player.getEyePosition(), player.getViewVector(1.0F), charge ? 1 : 0,
					0.0F));
		}

		return true;
	}

	/** A flame put to a body (by this player or another): it is alight, and catches if it burns long enough. */
	public boolean ignite(ClientLevel level, Corpse corpse, boolean charge) {
		LivingEntity entity = corpse.entity;
		if (!GoreConfig.get().cremation || EntityFilter.isBone(entity)) {
			return false;
		}

		Fire fire = fires.computeIfAbsent(entity.getId(), id -> new Fire(entity));
		if (fire.spent) {
			return false;
		}

		fire.kindle = Math.max(fire.kindle, charge ? KINDLE * 2.0F : KINDLE);
		fire.doused = false;
		corpse.keepFor(Math.round(fire.kindle * 20.0F / GoreConfig.get().burningSpeed) + 40);
		Vec3 at = CorpseStrike.centre(corpse);
		level.playLocalSound(at.x, at.y, at.z, charge ? SoundEvents.FIRECHARGE_USE : SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 1.0F,
				0.9F + RANDOM.nextFloat() * 0.2F, false);
		for (int i = 0; i < (charge ? 12 : 5); i++) {
			level.addParticle(ParticleTypes.FLAME, at.x + RANDOM.nextGaussian() * 0.15, at.y, at.z + RANDOM.nextGaussian() * 0.15,
					RANDOM.nextGaussian() * 0.02, 0.03, RANDOM.nextGaussian() * 0.02);
		}

		return true;
	}

	public void tick(ClientLevel level, BloodWorld blood) {
		GoreConfig config = GoreConfig.get();
		if (!config.cremation) {
			clear();
			return;
		}

		tick++;
		Entity camera = Minecraft.getInstance().getCameraEntity();
		for (Corpse corpse : GoreSystems.suffering().corpses()) {
			LivingEntity entity = corpse.entity;
			int id = entity.getId();
			if (EntityFilter.isBone(entity) || GoreSystems.dismemberment().vaporized(id)) {
				continue;
			}

			AABB box = CorpseStrike.box(corpse);
			Exposure around = exposure(level, corpse, box);
			boolean hot = around.flame() || around.heat() >= Exposure.MAGMA || around.beside() > 0.0F;
			Fire fire = fires.get(id);
			if (fire == null) {
				// A person who burnt alive (see Melting) burns on from how far it got; on their own fat if they died on fire.
				float melted = GoreSystems.dismemberment().melting().handOver(id);
				if (!hot && melted <= 0.0F) {
					continue;
				}

				fire = new Fire(entity);
				// Burnt through in life: it catches as it dies (the server takes it so too, see BurningBodies).
				fire.burn = melted > 0.0F ? Math.max(melted, Carcass.CATCHES) : 0.0F;
				fire.carcass.burnt(fire.burn);
				fire.bone = BurntBone.ownFire(melted);
				fire.alive = melted > 0.0F;
				if (fire.alive) {
					fire.shown = new Carcass(fire.kg, fire.wool, Condition.AMBIENT);
				}
				fire.handed = melted;
				fire.doused = melted > 0.0F && !around.flame();
				fires.put(id, fire);
			}

			burn(level, blood, corpse, fire, box, around, config, camera);
		}

		fires.int2ObjectEntrySet().removeIf(e -> GoreSystems.suffering().corpse(e.getIntKey()) == null && level.getEntity(e.getIntKey()) == null);
	}

	/**
	 * What the body lies in (see {@link Exposure#around}), and the vanilla flames on the body itself (a kept body the
	 * server has alight) as flames round it with no fire under it.
	 */
	private static Exposure exposure(ClientLevel level, Corpse corpse, AABB box) {
		Exposure around = Exposure.around(level, box);
		return !corpse.unloaded && corpse.entity.isOnFire() && !around.flame() && !around.submerged() ? flamed(around) : around;
	}

	/** {@code around} with flames on the body: a flame put to it, or the vanilla fire on it. */
	private static Exposure flamed(Exposure around) {
		return new Exposure(Math.max(around.heat(), Exposure.FIRE), true, false, around.rained(), 0.0F, around.kw());
	}

	private void burn(ClientLevel level, BloodWorld blood, Corpse corpse, Fire fire, AABB box, Exposure around, GoreConfig config, @Nullable Entity camera) {
		int id = corpse.entity.getId();
		Vec3 centre = box.getCenter();
		boolean drenched = around.submerged();
		boolean rain = around.rained();
		boolean lava = around.heat() >= Exposure.LAVA;
		// In flames (a fire, a campfire, lava, or alight itself): they keep it lit; out of them, a flame put to it lasts a while.
		boolean fed = around.flame();
		float seconds = config.burningSpeed / 20.0F;
		if (fed) {
			fire.doused = false;
		}

		boolean was = fire.lit;
		boolean wasSplit = fire.carcass.split;
		float wasWet = fire.shown.hideWater();
		// A flame put to it burns on it for its own seconds, however fast the fire runs: the rest of the step without it.
		float flamed = !fed && !drenched && !rain ? Math.min(fire.kindle, seconds) : 0.0F;
		fire.kindle = drenched ? 0.0F : Math.max(0.0F, fire.kindle - seconds);
		// Lava burns through anything; the rain puts out a body burning on its own, and water puts out everything.
		boolean own = !drenched && !fire.doused && (lava || !rain);
		if (flamed > 0.0F) {
			fire.carcass.step(flamed(around), own, flamed);
			if (fire.shown != fire.carcass) {
				fire.shown.step(flamed(around), own, flamed);
			}
		}

		if (seconds > flamed) {
			fire.carcass.step(around, own, seconds - flamed);
			if (fire.shown != fire.carcass) {
				fire.shown.step(around, own, seconds - flamed);
			}
		}

		fire.burn = Math.max(fire.burn, fire.carcass.burn());
		// Its hide boiling dry: it hisses and steams (where it lies in lava, along the line the lava meets it), the more
		// the faster it dries.
		float dried = wasWet - fire.shown.hideWater();
		float steaming = drenched || dried <= 0.0F ? 0.0F : Math.min(1.0F, dried / seconds / STEAMS);
		boolean splits = fire.carcass.split && !wasSplit;
		if (splits) {
			// Caught: other players coming by later see it from here.
			Evidence.touched(id);
		}
		fire.lit = !fire.spent && !drenched && (lava || !rain && (fed || fire.kindle > 0.0F || own && fire.carcass.ownFire()));
		if (fire.lit) {
			fire.out = 0;
			float fat = Mth.sin(Mth.PI * fire.burn);
			fire.glow += (0.55F + 0.45F * fat - fire.glow) * 0.05F;
			// As dark as the outside of its hide has charred, and darker as the flesh burns away under it.
			GoreSystems.dismemberment().burns().restore(id, Math.max(Math.min(1.0F, 0.05F + fire.burn * 5.0F), fire.shown.surface()));
			if (fire.carcass.spent()) {
				fire.burn = 1.0F;
				fire.spent = true;
				fire.lit = false;
				burntOut(level, blood, corpse, fire, box);
			}
		} else {
			fire.out++;
			fire.glow = Math.max(0.0F, fire.glow - (drenched || rain ? 0.02F : 1.0F / COOLING));
		}

		// The flesh burning off the bones heats them under it to 500 C at most (see BurntBone): black, dark grey at the
		// most exposed.
		fire.bone = Math.max(fire.bone, BurntBone.ownFire(fire.burn));
		if (fed && !drenched && fire.burn > BONE_SHOWS) {
			// A fire that goes on under the bare bones heats them towards its bed of embers in the air, and lava past the
			// hottest the sheet's bone was heated to: the carbon burns out of them, grey, then white.
			boolean white = fire.bone >= BurntBone.CALCINED;
			float bed = lava ? 1.0F : BurntBone.EMBERS;
			fire.bone = Math.max(fire.bone, Math.min(bed, fire.bone + ramp(fire.burn, BONE_SHOWS, 1.0F) * seconds / SOAK));
			if (!white && fire.bone >= BurntBone.CALCINED) {
				Evidence.touched(id);
			}
		}

		if (fire.lit && !was) {
			caught(level, fire, box);
		} else if (was && !fire.lit && !fire.spent) {
			fire.doused = drenched || rain;
			fire.kindle = 0.0F;
			wentOut(level, fire, box, drenched || rain);
			Evidence.touched(id);
		}

		if (fire.lit || fire.bare() > 0.01F) {
			// The remains stay until they are broken up (or for as long as loose pieces, without the server half).
			corpse.keepFor(fire.lit ? 400 : config.partLifetimeSeconds * 20);
		}

		if (camera != null && camera.distanceToSqr(centre) < RANGE_SQ) {
			boolean near = camera.distanceToSqr(centre) < SOUND_SQ;
			if (splits && fire.lit) {
				split(level, fire, box, near && config.goreSounds);
			}

			if (steaming > 0.0F) {
				steam(level, fire, box, lava, config, near, steaming);
			}

			effects(level, fire, box, config, near);
		}
	}

	/**
	 * The hide has charred through and split: the fat under it runs out into the fire and flares (DeHaan and Nurbakhsh
	 * 2001, see {@link Carcass}), with a gout of black smoke and spitting fat.
	 */
	private static void split(ClientLevel level, Fire fire, AABB box, boolean sounds) {
		Vec3 c = box.getCenter();
		int n = Math.round(12.0F * fire.size);
		for (int i = 0; i < n; i++) {
			Vec3 p = inside(box, 0.9F);
			level.addParticle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, p.x, p.y, p.z, FX.nextGaussian() * 0.02, 0.04 + FX.nextDouble() * 0.06,
					FX.nextGaussian() * 0.02);
			if (i % 4 == 0) {
				level.addParticle(ParticleTypes.LAVA, p.x, p.y, p.z, 0.0, 0.0, 0.0);
			}
		}

		if (sounds) {
			level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_AMBIENT, SoundSource.NEUTRAL, Math.min(1.5F, 0.7F + 0.1F * fire.size), 0.7F, false);
			level.playLocalSound(c.x, c.y, c.z, SoundEvents.LAVA_POP, SoundSource.NEUTRAL, 0.6F, 0.8F + FX.nextFloat() * 0.2F, false);
		}
	}

	/**
	 * Water boiling out of its hide: steam, and a hiss and sizzle, as a tree heats and dries where lava has engulfed it
	 * before it flames (Biren et al. 2020, Front. Earth Sci. 8:233, p. 3: "heated and dried (hissing and sizzling...)").
	 * In lava the steam comes off along the line where the lava meets the body; in a fire, off the body itself.
	 */
	private static void steam(ClientLevel level, Fire fire, AABB box, boolean lava, GoreConfig config, boolean near, float steaming) {
		// About a puff a tick off a ewe at the most, more off a bigger body.
		fire.steam += 0.25F * fire.size * config.goreLevel.particles * steaming;
		while (fire.steam >= 1.0F) {
			fire.steam -= 1.0F;
			// A point round the body's edge, and the top of the lava there.
			double x;
			double z;
			if (FX.nextBoolean()) {
				x = FX.nextBoolean() ? box.minX : box.maxX;
				z = box.minZ + FX.nextDouble() * box.getZsize();
			} else {
				x = box.minX + FX.nextDouble() * box.getXsize();
				z = FX.nextBoolean() ? box.minZ : box.maxZ;
			}

			double y = lava ? dev.fluidgore.physics.Buoyancy.lavaSurface(level, x, box.minY - 0.5, box.maxY, z) : Double.NaN;
			if (Double.isNaN(y)) {
				Vec3 p = inside(box, 0.9F);
				x = p.x;
				z = p.z;
				y = box.maxY - 0.1;
			}

			level.addParticle(ParticleTypes.WHITE_SMOKE, x, y + 0.05, z, FX.nextGaussian() * 0.004, 0.03 + FX.nextDouble() * 0.03, FX.nextGaussian() * 0.004);
		}

		if (near && config.goreSounds && FX.nextFloat() < 0.08F * steaming) {
			Vec3 c = box.getCenter();
			level.playLocalSound(c.x, box.minY, c.z, lava ? SoundEvents.LAVA_EXTINGUISH : SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.15F + 0.03F * fire.size,
					1.4F + FX.nextFloat() * 0.4F, false);
		}
	}

	/**
	 * Flames take hold. A fleece does not flash up: wool is slow to light and puts itself out, so it scorches and
	 * smoulders, a thick cloud of white, stinking smoke with a hiss, before the fire gets through it to the skin.
	 */
	private static void caught(ClientLevel level, Fire fire, AABB box) {
		Vec3 c = box.getCenter();
		level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_AMBIENT, SoundSource.NEUTRAL, Math.min(1.5F, 0.6F + 0.1F * fire.size), 0.9F, false);
		if (fire.wool && !fire.flared && fire.burn < 0.05F) {
			fire.flared = true;
			level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.5F, 0.6F, false);
			for (int i = 0; i < 30; i++) {
				Vec3 p = inside(box, 0.8F);
				level.addParticle(i % 3 == 0 ? ParticleTypes.SMOKE : ParticleTypes.WHITE_SMOKE, p.x, box.maxY - 0.1, p.z, FX.nextGaussian() * 0.01,
						0.03 + FX.nextDouble() * 0.03, FX.nextGaussian() * 0.01);
				if (i % 6 == 0) {
					level.addParticle(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 0.0, 0.01, 0.0);
				}
			}
		}
	}

	/** Put out: a hiss and a cloud of steam if it was water, the flames dying if not. */
	private static void wentOut(ClientLevel level, Fire fire, AABB box, boolean doused) {
		Vec3 c = box.getCenter();
		if (doused) {
			level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.7F, 0.8F + FX.nextFloat() * 0.3F, false);
			int n = Math.round(6 + 4 * fire.size);
			for (int i = 0; i < n; i++) {
				Vec3 p = inside(box, 0.9F);
				level.addParticle(FX.nextBoolean() ? ParticleTypes.CLOUD : ParticleTypes.WHITE_SMOKE, p.x, box.maxY, p.z, FX.nextGaussian() * 0.02, 0.06,
						FX.nextGaussian() * 0.02);
			}
		} else {
			level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.2F, 1.4F, false);
		}
	}

	/** Burnt to the bone: the flames die down on a charred skeleton, and grey ash lies under it. */
	private static void burntOut(ClientLevel level, BloodWorld blood, Corpse corpse, Fire fire, AABB box) {
		Vec3 c = box.getCenter();
		level.playLocalSound(c.x, c.y, c.z, SoundEvents.BONE_BLOCK_HIT, SoundSource.NEUTRAL, 0.5F, 0.7F, false);
		ash(level, blood, box, 0.75F);
		Evidence.touched(corpse.entity.getId());
	}

	/** Grey ash on the ground under {@code box}, over the black scorch {@link Burns} leaves. */
	private static void ash(ClientLevel level, BloodWorld blood, AABB box, float spread) {
		Vec3 c = box.getCenter();
		double surface = SurfaceProbe.surfaceBelow(level, c.x, box.minY + 0.5, box.minY - 1.5, c.z);
		if (Double.isNaN(surface)) {
			return;
		}

		float half = (float) Math.max(0.3, Math.max(box.getXsize(), box.getZsize()) * 0.5 * spread);
		blood.decals().addFloor(level, c.x, surface, c.z, half, BloodTextures.splat(FX), FX.nextInt(8), ASH, false, blood.decalLifetime());
	}

	/**
	 * Flames, smoke, fat and sounds, all as big as the body: a burning chicken is a small fire under a wisp of smoke,
	 * a burning cow a roaring one under a tall black column.
	 */
	private static void effects(ClientLevel level, Fire fire, AABB box, GoreConfig config, boolean near) {
		float particles = config.goreLevel.particles;
		float s = fire.size;
		if (fire.lit) {
			// Fiercest while the fat burns, in the middle of it; small at the start and on the bare bones at the end.
			float fat = Mth.sin(Mth.PI * fire.burn);
			float fierce = fire.glow * (0.45F + 0.75F * fat);
			fire.flames += 0.35F * s * fierce * particles;
			while (fire.flames >= 1.0F) {
				fire.flames -= 1.0F;
				Vec3 p = inside(box, 0.85F);
				level.addParticle(FX.nextFloat() < 0.8F ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, FX.nextGaussian() * 0.008,
						0.015 + FX.nextDouble() * 0.03 * Mth.sqrt(s), FX.nextGaussian() * 0.008);
			}

			// Steam and singed hair first, white; then the fat, thick and black; thin and pale once only bone is left.
			// The heat carries it straight up in a plume off the top of the body, so the body itself stays in sight.
			fire.smoke += 0.045F * s * Mth.sqrt(s) * (0.4F + fierce) * particles;
			while (fire.smoke >= 1.0F) {
				fire.smoke -= 1.0F;
				ParticleOptions smoke = fire.burn < 0.1F ? ParticleTypes.WHITE_SMOKE : ParticleTypes.SMOKE;
				Vec3 p = inside(box, 0.45F);
				level.addParticle(smoke, p.x, box.maxY + 0.2, p.z, FX.nextGaussian() * 0.005, 0.1 + FX.nextDouble() * 0.06, FX.nextGaussian() * 0.005);
			}

			// A big body sends up a column of smoke that can be seen from far off.
			if (FX.nextFloat() < s * 0.02F * fierce * particles) {
				Vec3 p = inside(box, 0.5F);
				level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, p.x, box.maxY, p.z, 0.0, 0.07, 0.0);
			}

			if (fire.burn > 0.12F && fire.burn < 0.75F && FX.nextFloat() < 0.04F * s * fat) {
				// Fat running out of it, dripping into the fire.
				Vec3 p = inside(box, 0.8F);
				level.addParticle(ParticleTypes.FALLING_LAVA, p.x, box.minY + 0.15, p.z, 0.0, 0.0, 0.0);
			}

			if (FX.nextFloat() < 0.015F * s * fierce) {
				Vec3 p = inside(box, 0.6F);
				level.addParticle(ParticleTypes.LAVA, p.x, p.y, p.z, 0.0, 0.0, 0.0);
			}

			if (FX.nextFloat() < 0.15F * fire.burn * Mth.sqrt(s) * particles) {
				Vec3 p = inside(box, 0.9F);
				level.addParticle(fire.burn > 0.7F ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, p.x, box.maxY, p.z, 0.0, 0.0, 0.0);
			}

			if (near && config.goreSounds) {
				Vec3 c = box.getCenter();
				if (--fire.crackle <= 0) {
					// A bigger fire roars lower and louder.
					fire.crackle = 20 + FX.nextInt(30) - Math.min(15, Math.round(s * 1.5F));
					level.playLocalSound(c.x, c.y, c.z, FX.nextBoolean() ? SoundEvents.FIRE_AMBIENT : SoundEvents.CAMPFIRE_CRACKLE, SoundSource.NEUTRAL,
							Math.min(1.4F, 0.3F + 0.12F * s) * (0.4F + fierce), 1.15F - Math.min(0.4F, 0.03F * s) + FX.nextFloat() * 0.15F, false);
				}

				if (FX.nextFloat() < 0.006F * s * fat) {
					level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.08F + 0.02F * s, 1.2F + FX.nextFloat() * 0.3F, false);
				}

				if (FX.nextFloat() < 0.01F * s * fat) {
					level.playLocalSound(c.x, c.y, c.z, SoundEvents.LAVA_POP, SoundSource.NEUTRAL, 0.3F, 0.9F + FX.nextFloat() * 0.3F, false);
				}

				if (fire.burn > 0.6F && FX.nextFloat() < 0.004F * s) {
					// Bones splitting in the heat.
					level.playLocalSound(c.x, c.y, c.z, SoundEvents.BONE_BLOCK_HIT, SoundSource.NEUTRAL, 0.25F, 1.3F + FX.nextFloat() * 0.3F, false);
				}
			}
		} else if (fire.out < SMOULDER && fire.burn > 0.0F) {
			// Put out or burnt down: it smokes on, less and less.
			float left = 1.0F - fire.out / (float) SMOULDER;
			if (FX.nextFloat() < 0.25F * Mth.sqrt(s) * left * particles) {
				Vec3 p = inside(box, 0.8F);
				level.addParticle(ParticleTypes.SMOKE, p.x, box.maxY - 0.1, p.z, 0.0, 0.03, 0.0);
			}

			if (fire.glow > 0.2F && FX.nextFloat() < 0.03F * fire.glow * Mth.sqrt(s)) {
				Vec3 p = inside(box, 0.8F);
				level.addParticle(ParticleTypes.WHITE_ASH, p.x, box.maxY, p.z, 0.0, 0.0, 0.0);
			}
		}
	}

	/**
	 * A blow on a burnt body. Returns false if it is not burnt enough for that (then it is an ordinary blow). Charred
	 * flesh comes off the bone in black crumbs, flakes and soot; poking one still alight throws sparks and makes it flare.
	 * Bare bone breaks: the limbs, then the skull, then the ribs and spine, and the skeleton is gone.
	 */
	public boolean strike(ClientLevel level, BloodWorld blood, Corpse corpse, Vec3 eye, Vec3 look, Weapon weapon, float damage) {
		LivingEntity entity = corpse.entity;
		Fire fire = fires.get(entity.getId());
		if (fire == null || fire.bare() < CHARRED) {
			return false;
		}

		AABB box = CorpseStrike.box(corpse);
		Vec3 at = box.clip(eye, eye.add(look.scale(8.0))).orElse(box.getCenter());
		boolean blunt = !weapon.cuts();
		if (fire.bare() < BONE) {
			// A big body takes more blows to clear than a small one.
			float step = (0.25F + 0.04F * Math.min(damage, 10.0F)) * (blunt ? 1.3F : 0.9F) / Mth.sqrt(fire.size);
			fire.crumble = Math.min(1.0F, Math.max(fire.crumble, fire.burn) + step);
			crumble(level, entity, fire, at, look);
		} else {
			fire.blows++;
			int per = Math.max(1, Math.round(Mth.sqrt(fire.size) / 1.5F));
			if (fire.blows % per == 0) {
				breakBone(level, blood, corpse, fire, box, at, look);
			} else {
				BoneEmitter.burnt(level, at, look, 3, 4, 0.12, fire.bone);
				level.playLocalSound(at.x, at.y, at.z, SoundEvents.BONE_BLOCK_HIT, SoundSource.PLAYERS, 0.7F, 0.9F + RANDOM.nextFloat() * 0.2F, false);
			}
		}

		corpse.keepFor(60);
		Evidence.touched(entity.getId());
		return true;
	}

	/** Charred flesh knocked off the bone. */
	private static void crumble(ClientLevel level, LivingEntity entity, Fire fire, Vec3 at, Vec3 look) {
		float particles = GoreConfig.get().goreLevel.particles;
		Vec3 away = new Vec3(-look.x, 0.3, -look.z).normalize();
		int n = Math.round((10 + 3 * fire.size) * particles);
		for (int i = 0; i < n; i++) {
			level.addParticle(RANDOM.nextFloat() < 0.6F ? CHAR : CINDER, at.x, at.y, at.z, away.x * 0.1 + RANDOM.nextGaussian() * 0.08,
					0.05 + RANDOM.nextDouble() * 0.15, away.z * 0.1 + RANDOM.nextGaussian() * 0.08);
			if (i % 3 == 0) {
				level.addParticle(SOOT, at.x + RANDOM.nextGaussian() * 0.2, at.y + RANDOM.nextDouble() * 0.3, at.z + RANDOM.nextGaussian() * 0.2, 0.0, 0.0, 0.0);
			}
		}

		for (int i = 0; i < 4; i++) {
			level.addParticle(ParticleTypes.ASH, at.x, at.y, at.z, 0.0, 0.0, 0.0);
		}

		// Lumps of it: burnt meat, black right through.
		Giblets giblets = GoreSystems.dismemberment().giblets();
		int before = giblets.count();
		giblets.chips(level, entity, at, away, Math.round(2 + fire.size * 0.5F), 0.6F);
		giblets.searFrom(before, 1.0F);
		if (fire.lit) {
			// Raking a fire: sparks fly and it flares up.
			for (int i = 0; i < 8; i++) {
				level.addParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0.0, 0.0, 0.0);
				level.addParticle(ParticleTypes.FLAME, at.x, at.y, at.z, RANDOM.nextGaussian() * 0.04, 0.05 + RANDOM.nextDouble() * 0.05, RANDOM.nextGaussian() * 0.04);
			}

			level.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.2, at.z, 0.0, 0.08, 0.0);
		}

		if (GoreConfig.get().goreSounds) {
			SoundEvent crunch = RANDOM.nextBoolean() ? SoundEvents.BASALT_BREAK : SoundEvents.GRAVEL_HIT;
			level.playLocalSound(at.x, at.y, at.z, crunch, SoundSource.PLAYERS, 0.8F, 0.7F + RANDOM.nextFloat() * 0.3F, false);
		}
	}

	/** A bone breaks off a burnt skeleton; the last blow brings what is left down in a heap of bone and ash. */
	private static void breakBone(ClientLevel level, BloodWorld blood, Corpse corpse, Fire fire, AABB box, Vec3 at, Vec3 look) {
		int id = corpse.entity.getId();
		int missing = GoreSystems.dismemberment().missingMask(id);
		for (BodyPart part : BONES) {
			if ((missing & part.bit()) == 0) {
				GoreSystems.dismemberment().restoreMissing(id, part.bit());
				BoneEmitter.burnt(level, at, look, Math.round(10 + fire.size * 2), Math.round(6 + fire.size * 2), 0.18, fire.bone);

				level.playLocalSound(at.x, at.y, at.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F + RANDOM.nextFloat() * 0.3F, false);
				return;
			}
		}

		// The ribs and spine: the skeleton falls in on itself, and it is gone.
		Vec3 c = box.getCenter();
		float size = Math.min(3.0F, 0.6F + fire.size * 0.3F);
		BoneEmitter.burnt(level, c, null, Math.round(14 * size), Math.round(24 * size), 0.3, fire.bone);
		level.playLocalSound(c.x, c.y, c.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.55F, false);
		// Ash the colour of the bones it came from: black and grey off a charred skeleton, pale only off a calcined one.
		DustParticleOptions boneAsh = new DustParticleOptions(BurntBone.color(fire.bone), 0.5F);
		ParticleOptions flakes = fire.bone >= BurntBone.GREY ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH;
		int n = Math.round(20 + fire.size * 6);
		for (int i = 0; i < n; i++) {
			Vec3 p = inside(box, 0.9F);
			level.addParticle(i % 2 == 0 ? flakes : boneAsh, p.x, p.y, p.z, RANDOM.nextGaussian() * 0.03, 0.02 + RANDOM.nextDouble() * 0.04,
					RANDOM.nextGaussian() * 0.03);
		}

		level.addParticle(ParticleTypes.POOF, c.x, c.y, c.z, 0.0, 0.02, 0.0);
		level.playLocalSound(c.x, c.y, c.z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F, false);
		if (!fire.spent) {
			ash(level, blood, box, 0.6F);
		}

		// Nothing left: not drawn any more, and the server is asked to take the body (see GoreSync.tick).
		GoreSystems.dismemberment().hide(id);
	}

	/** A random point in the lower part of {@code box}, {@code spread} of the way out from the middle. */
	private static Vec3 inside(AABB box, float spread) {
		Vec3 c = box.getCenter();
		return new Vec3(c.x + (FX.nextDouble() - 0.5) * box.getXsize() * spread, box.minY + FX.nextDouble() * box.getYsize() * 0.7,
				c.z + (FX.nextDouble() - 0.5) * box.getZsize() * spread);
	}

	/** Writes how burnt a body is, for evidence (see {@code net/Evidence}). */
	public void write(int entityId, ByteBuf buf) {
		Fire fire = fires.get(entityId);
		buf.writeFloat(fire == null ? 0.0F : fire.burn);
		buf.writeFloat(fire == null ? 0.0F : fire.crumble);
		buf.writeShort(fire == null ? 0 : Math.min(fire.blows, Short.MAX_VALUE));
		buf.writeFloat(fire == null ? 0.0F : fire.bone);
	}

	/** Reads what {@link #write} wrote and puts it on a body this client did not see burn. */
	public void read(LivingEntity entity, ByteBuf buf) {
		float burn = buf.readFloat();
		float crumble = buf.readFloat();
		int blows = buf.readShort();
		// A game from before bone heat sent none: the flesh burning off charred them, no more.
		float bone = buf.readableBytes() >= 4 ? buf.readFloat() : BurntBone.ownFire(burn);
		if (!(bone >= 0.0F && bone <= 1.0F)) {
			bone = BurntBone.ownFire(burn);
		}

		if (!(burn >= 0.0F && burn <= 1.0F) || !(crumble >= 0.0F && crumble <= 1.0F) || blows < 0 || burn + crumble <= 0.0F
				|| fires.containsKey(entity.getId())) {
			return;
		}

		Fire fire = new Fire(entity);
		fire.burn = burn;
		fire.carcass.burnt(burn);
		fire.crumble = crumble;
		fire.blows = blows;
		fire.bone = Math.max(bone, BurntBone.ownFire(burn));
		fire.spent = burn >= 1.0F;
		// Out when it was pictured: it stays out until fire is put to it again.
		fire.doused = true;
		fires.put(entity.getId(), fire);
		GoreSystems.dismemberment().burns().restore(entity.getId(), Math.min(1.0F, 0.05F + burn * 5.0F));
	}

	/** The body has a new id (it lies on after its player respawned under the old one). */
	public void rekey(int from, int to) {
		Fire fire = fires.remove(from);
		if (fire != null) {
			fires.put(to, fire);
		}
	}

	public void forget(int entityId) {
		fires.remove(entityId);
	}

	public void clear() {
		fires.clear();
	}

	static float ramp(float x, float from, float to) {
		float t = Mth.clamp((x - from) / (to - from), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}
}
