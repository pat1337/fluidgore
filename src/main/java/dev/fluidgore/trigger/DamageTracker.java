package dev.fluidgore.trigger;

import dev.fluidgore.GoreSystems;
import dev.fluidgore.net.Evidence;
import dev.fluidgore.net.GoreSync;
import dev.fluidgore.net.HitReport;
import dev.fluidgore.blood.BloodEmitter;
import dev.fluidgore.blood.BloodSupply;
import dev.fluidgore.blood.BloodWorld;
import dev.fluidgore.config.GoreConfig;
import dev.fluidgore.event.Events;
import dev.fluidgore.demo.DemoPlayer;
import dev.fluidgore.dismember.BodyPart;
import dev.fluidgore.dismember.Dismemberment;
import dev.fluidgore.player.PlayerInjuries;
import dev.fluidgore.suffer.Deaths;
import dev.fluidgore.suffer.Suffering;
import dev.fluidgore.wound.HitFeedback;
import dev.fluidgore.wound.Weapon;
import dev.fluidgore.wound.Wounds;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Detects damage purely from what a vanilla server already sends to every client:
 * <ul>
 * <li>the damage event packet (who hit whom, see {@code LivingEntityMixin}), and</li>
 * <li>the synced health value of every living entity.</li>
 * </ul>
 * The health drop gives the amount; the damage event, if one arrived in the last few ticks, gives the attacker.
 * This works on vanilla servers with no server-side mod.
 */
public final class DamageTracker {
	/** Ticks to wait for a health update after a damage event before treating it as a light hit. */
	private static final int PENDING_TIMEOUT = 4;
	private static final double EFFECT_RANGE_SQ = 96.0 * 96.0;
	private static final RandomSource RANDOM = Fate.stream("tracker");

	/**
	 * @param explosion the hit was an explosion
	 * @param sourceAt  where the damage came from, if the packet says (often not for TNT: the TNT entity is gone)
	 * @param weapon    the weapon the server says it was (a {@link Weapon} ordinal), or -1 to work it out here
	 * @param rayFrom   a point the blow passed through, from the server (with {@code rayDir}), or null
	 * @param told      the server reported this hit: {@code seed} is its dice
	 * @param cause     which of the six physics systems the damage type belongs to (see {@link Cause})
	 */
	private record PendingHit(int attackerId, boolean melee, boolean explosion, boolean fire, boolean fall, Cause cause, @Nullable Vec3 sourceAt, int tick,
			int weapon, @Nullable Vec3 rayFrom, @Nullable Vec3 rayDir, boolean told, long seed) {
		PendingHit(int attackerId, boolean melee, boolean explosion, boolean fire, boolean fall, Cause cause, @Nullable Vec3 sourceAt, int tick) {
			this(attackerId, melee, explosion, fire, fall, cause, sourceAt, tick, -1, null, null, false, 0L);
		}
	}

	/** A hit the server reported, waiting for the body's health to arrive too. */
	private record Report(PendingHit hit, float damage, float healthAfter, boolean lethal) {
	}

	/** Ticks a reported hit waits for the health update (it comes at the end of the server's tick) before it is played anyway. */
	private static final int REPORT_WAIT = 3;

	/**
	 * An explosion the server told us about: where and how big (TNT is 4, a creeper 3, a charged one 6), and the
	 * pressure vessel it burst, if it was one of a vessel's TNT.
	 */
	/** An explosion seen here: where, its vanilla power, when, the vessel it was if any, and its real charge, kg of TNT. */
	private record Blast(Vec3 center, float radius, int tick, PressureVessel.@Nullable Vessel vessel, double tntKg, dev.fluidgore.physics.Underwater.@Nullable Site water) {
		/** The event id: the vessel's rupture, or this charge (see {@link Events}). */
		long event() {
			return vessel != null ? vessel.event : Events.id(Events.Source.CHARGE, center, tntKg);
		}

		Events.Source source() {
			return vessel != null ? Events.Source.COMPRESSED_GAS : Events.Source.CHARGE;
		}

		/** Radius of its cloud: a charge's fireball, a vessel's cold gas (see {@link BlastCloud}). */
		float cloud() {
			if (water != null) {
				// Under water: no fireball, no cold cloud (see Underwater).
				return 0.0F;
			}

			return vessel != null ? dev.fluidgore.physics.Blast.gasCloudRadius(tntKg) : dev.fluidgore.physics.Blast.fireballRadius(tntKg);
		}

		/** What caps its pressure close in: the vessel's own, psi (none for a charge). */
		double psi() {
			return vessel != null ? vessel.psi : 1.0E7;
		}
	}

	/** Blast radius assumed when no explosion packet matches (TNT). */
	private static final float DEFAULT_BLAST_RADIUS = 4.0F;
	/** Blast impact (0..1, vanilla's measure) at which a body is shredded outright, and at which it is torn open. */
	private static final float SHRED_IMPACT = 0.72F;
	public static final float TEAR_IMPACT = 0.45F;
	/** With brutal PvP on: how much more one player's blade bleeds another, and how much deeper it cuts. */
	private static final float PVP_BLEED = 1.6F;
	private static final float PVP_DEPTH = 1.5F;

	private final Int2FloatOpenHashMap lastHealth = new Int2FloatOpenHashMap();
	private final Int2ObjectOpenHashMap<PendingHit> pending = new Int2ObjectOpenHashMap<>();
	private final Int2ObjectOpenHashMap<Report> reports = new Int2ObjectOpenHashMap<>();
	private final List<Blast> blasts = new ArrayList<>();
	private final PressureVessel vessels = new PressureVessel();
	private int tick;

	public DamageTracker() {
		lastHealth.defaultReturnValue(Float.NaN);
	}

	/** Called on the client thread when a damage event packet arrives for {@code victim}. */
	public void onDamageEvent(LivingEntity victim, DamageSource source) {
		if (source.is(dev.fluidgore.physics.GasJet.JET) || source.is(dev.fluidgore.physics.GasJet.EMBOLISM)) {
			// A tank's escaping gas: its own channel, named by the tank it came out of.
			Entity tank = source.getDirectEntity();
			Vec3 at = tank != null ? tank.position() : source.getSourcePosition() != null ? source.getSourcePosition() : victim.position();
			Events.record(Events.id(Events.Source.COMPRESSED_GAS, at, 0.0), Events.Source.COMPRESSED_GAS, Events.Channel.JET, -1, Events.Effect.WOUND,
					Events.body(victim), source.is(dev.fluidgore.physics.GasJet.EMBOLISM) ? "gas embolism" : "jet");
		}

		if (GoreSync.serverReportsHits()) {
			// The server's own report of this hit follows it (see onReport).
			return;
		}

		Entity attacker = source.getEntity();
		boolean melee = attacker != null && source.getDirectEntity() == attacker;
		Cause cause = Cause.of(source);
		// Something that fell on it (an anvil, a stalactite): straight down onto the spot it landed, not a guess.
		Vec3 above = Overhead.from(source, victim);
		pending.put(victim.getId(), new PendingHit(attacker == null ? -1 : attacker.getId(), melee, source.is(DamageTypeTags.IS_EXPLOSION), source.is(DamageTypeTags.IS_FIRE),
				source.is(DamageTypeTags.IS_FALL), cause, source.getSourcePosition(), tick, above != null ? Overhead.weapon(cause).ordinal() : -1,
				above, above != null ? Overhead.DOWN : null, false, 0L));
	}

	/** Called on the client thread when the server reports a hit it dealt (only a server running Fluid Gore does). */
	public void onReport(HitReport report) {
		PendingHit hit = new PendingHit(report.attacker(), report.is(HitReport.MELEE), report.is(HitReport.EXPLOSION), report.is(HitReport.FIRE),
				report.is(HitReport.FALL), Cause.byOrdinal(report.cause()), report.sourceAt(), tick, report.weapon(), report.rayFrom(), report.rayDir(), true, report.seed());
		Report earlier = reports.get(report.victim());
		// Two hits before the first was played (lava and a sword in one tick): one hit of both together, told as the last.
		float damage = report.damage() + (earlier != null ? earlier.damage() : 0.0F);
		reports.put(report.victim(), new Report(hit, damage, report.healthAfter(), report.is(HitReport.LETHAL)));
	}

	/** Called on the client thread when an explosion packet arrives. */
	public void onExplosion(Vec3 center, float radius) {
		boolean[] burst = {false};
		PressureVessel.Vessel vessel = vessels.explosion(center, burst);
		// The rest of a vessel's TNT is the same burst: every body is graded from the vessel's centre.
		double tntKg = vessel != null ? vessel.tntKg : dev.fluidgore.physics.Blast.charge(radius);
		ClientLevel level = Minecraft.getInstance().level;
		// A charge under water plays out by the water's rules (see Underwater). A vessel's burst keeps the open-air ones.
		dev.fluidgore.physics.Underwater.Site water = vessel == null && level != null ? dev.fluidgore.physics.Underwater.at(level, center) : null;
		Blast blast = new Blast(vessel != null ? vessel.centre : center, radius, tick, vessel, tntKg, water);
		blasts.add(blast);
		if (level != null && GoreConfig.get().goreLevel.enabled() && (vessel == null || burst[0])) {
			// Once per event (a vessel's other TNT is the same burst): its cloud, and the wave on the pieces already lying about.
			Events.begin(blast.event(), blast.source(), blast.center(), blast.cloud(), water);
			try {
				BlastCloud.burst(level, GoreSystems.blood(), GoreSystems.dismemberment(), blast.center(), blast.cloud(), tntKg, blast.psi());
			} finally {
				Events.end();
			}
		}

		if (burst[0] && level != null && GoreConfig.get().goreLevel.enabled()) {
			PressureVessel.burst(level, GoreSystems.blood(), GoreSystems.dismemberment(), vessel);
		} else if (vessel == null && level != null && GoreConfig.get().goreLevel.enabled()) {
			// Any other explosion is a charge of its own size: the same primary blast injuries on every body it reaches.
			PressureVessel.shockwave(level, GoreSystems.blood(), GoreSystems.dismemberment(), center, tntKg, water);
		}
	}

	public PressureVessel vessels() {
		return vessels;
	}

	public void tick(ClientLevel level, BloodWorld blood, Dismemberment dismemberment, Suffering suffering) {
		tick++;
		vessels.tick(level);
		Entity camera = Minecraft.getInstance().getCameraEntity();
		boolean told = GoreSync.serverReportsHits();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof LivingEntity living)) {
				continue;
			}

			int id = living.getId();
			float health = living.getHealth();
			float previous = lastHealth.put(id, health);
			if (Float.isNaN(previous)) {
				if (!told) {
					continue;
				}
			} else if (previous <= 0.0F && health > 0.0F) {
				// Respawned (or revived by a totem): the body is whole again.
				dismemberment.restore(id);
				BloodSupply.refill(id, 1.0F, true);
			} else if (previous > 0.0F && health > previous + 0.01F) {
				// Healing: the wounds close as the health comes back.
				float max = Math.max(1.0F, living.getMaxHealth());
				dismemberment.wounds().heal(id, (health - previous) / max, health >= max - 0.01F);
				BloodSupply.refill(id, (health - previous) / max, health >= max - 0.01F);
			}

			if (living instanceof net.minecraft.world.entity.player.Player player && player.isAlive() && PlayerInjuries.spared(player)
					&& dismemberment.wounds().get(id) != null) {
				// Gone into creative or spectator: nothing hurts them there, so their wounds close and stop bleeding, though
				// switching left their health where it was.
				dismemberment.wounds().forget(id);
				BloodSupply.refill(id, 1.0F, true);
			}

			PendingHit hit;
			float damage;
			boolean lethal;
			if (told) {
				// The server's word: played once the health has caught up, so the body is as dead here as it is there.
				Report report = reports.get(id);
				if (report == null || health > report.healthAfter() + 0.01F && tick - report.hit().tick() < REPORT_WAIT) {
					continue;
				}

				reports.remove(id);
				hit = report.hit();
				lethal = report.lethal();
				// Nothing off the health (absorption hearts, armour soaking it all): the blow still landed, a small bleed.
				damage = report.damage() > 0.01F ? report.damage() : lethal ? 0.0F : 1.0F;
			} else {
				hit = pending.get(id);
				if (health < previous - 0.01F) {
					damage = previous - health;
				} else if (hit != null && tick - hit.tick() > PENDING_TIMEOUT) {
					// A hit with no visible health change (absorption hearts, armour soaking it all): a small bleed.
					damage = health > 0.0F ? 1.0F : 0.0F;
				} else {
					continue;
				}

				pending.remove(id);
				lethal = health <= 0.0F;
			}

			if (damage <= 0.0F || camera == null || camera.distanceToSqr(living) > EFFECT_RANGE_SQ) {
				continue;
			}

			if (hit != null && hit.told()) {
				// The server's dice: the same on every screen, whatever each one's settings make of the rolls before.
				Fate.begin(hit.seed());
			} else {
				// Seeded from what every client is told the same way, so everyone with the mod sees the same outcome.
				Fate.begin(living, hit != null && hit.attackerId() >= 0 ? level.getEntity(hit.attackerId()) : null);
			}
			// This player's own hit: the parts it cuts off are this game's to move (see PieceSync).
			GoreSync.local(hit != null && Minecraft.getInstance().player != null && hit.attackerId() == Minecraft.getInstance().player.getId());
			// What comes out of it is its own blood: no more than the body really holds (see BloodSupply).
			BloodSupply.begin(living);
			try {
				hurt(level, blood, dismemberment, suffering, living, damage, lethal, hit);
			} finally {
				BloodSupply.end();
				GoreSync.local(false);
				Fate.end();
			}

			if (hit != null && Minecraft.getInstance().player != null && hit.attackerId() == Minecraft.getInstance().player.getId()) {
				// This player's own hit: the server keeps the picture of what it did (see Evidence).
				Evidence.touched(living.getId());
			}
		}

		pending.int2ObjectEntrySet().removeIf(e -> tick - e.getValue().tick() > 100);
		reports.int2ObjectEntrySet().removeIf(e -> tick - e.getValue().hit().tick() > 100);
		blasts.removeIf(b -> tick - b.tick() > 100);
	}

	private void hurt(ClientLevel level, BloodWorld blood, Dismemberment dismemberment, Suffering suffering, LivingEntity victim,
			float damage, boolean lethal, @Nullable PendingHit hit) {
		if (victim instanceof LocalPlayer self && self == Minecraft.getInstance().player) {
			// What the player feels of it themselves: blood on the screen from that side, the view knocked about.
			Entity source = hit != null && hit.attackerId() >= 0 ? level.getEntity(hit.attackerId()) : null;
			Vec3 from = hit != null && hit.sourceAt() != null ? hit.sourceAt() : source != null ? source.getEyePosition() : null;
			PlayerInjuries.Cause cause = hit == null || hit.fire() ? PlayerInjuries.Cause.OTHER
					: hit.explosion() ? PlayerInjuries.Cause.BLAST
					: hit.fall() ? PlayerInjuries.Cause.FALL
					: from != null ? PlayerInjuries.Cause.STRUCK : PlayerInjuries.Cause.OTHER;
			GoreSystems.injuries().onHurt(self, damage, from, cause);
		}

		boolean gore = EntityFilter.affects(victim);
		boolean suffers = suffering.applies(victim);
		if (!gore && !suffers) {
			return;
		}

		Entity attacker = hit != null && hit.attackerId() >= 0 ? level.getEntity(hit.attackerId()) : null;
		LivingEntity meleeAttacker = attacker instanceof LivingEntity living && hit.melee() ? living : null;
		// Where the blast went off, and how hard it hit this body, 0..1: vanilla's own measure (distance over twice
		// the radius, times how much of the body the blast could see). Null and 0 for anything but a blast.
		Vec3 blastAt = null;
		float impact = 0.0F;
		double tntKg = dev.fluidgore.physics.Blast.TNT_BLOCK_KG;
		float seen = 1.0F;
		// Which event the blast was, and what made it: a vessel's rupture has no heat to give (see Events).
		long blastEvent = 0L;
		Events.Source blastSource = Events.Source.UNKNOWN;
		// The blast's cloud (a charge's fireball, a vessel's cold gas): what a piece made inside it is seared or chilled by.
		float blastCloud = 0.0F;
		// Where it went off under water, if it did (see Underwater).
		dev.fluidgore.physics.Underwater.Site blastWater = null;
		if (hit != null && hit.explosion()) {
			Blast known = blastFor(victim, hit.sourceAt());
			if (known != null || hit.sourceAt() != null) {
				blastAt = known != null ? known.center() : hit.sourceAt();
				blastEvent = known != null ? known.event() : Events.id(Events.Source.UNKNOWN, blastAt, 0.0);
				blastSource = known != null ? known.source() : Events.Source.UNKNOWN;
				blastCloud = known != null ? known.cloud() : 0.0F;
				blastWater = known != null ? known.water() : null;
				float radius = known != null ? known.radius() : DEFAULT_BLAST_RADIUS;
				tntKg = known != null ? known.tntKg() : dev.fluidgore.physics.Blast.charge(radius);
				seen = ServerExplosion.getSeenPercent(blastAt, victim);
				if (known != null && known.vessel() != null) {
					// A pressure vessel: graded by the real overpressure on the body, not by vanilla's TNT.
					impact = PressureVessel.impact(PressureVessel.overpressure(known.vessel(), victim), TEAR_IMPACT, SHRED_IMPACT);
				} else {
					// Any other charge the same way, by the real overpressure of its TNT equivalent at the body's middle.
					double metres = victim.getBoundingBox().getCenter().distanceTo(blastAt);
					Vec3 middle = victim.getBoundingBox().getCenter();
					float open = blastWater != null
							? dev.fluidgore.physics.Underwater.overpressure(level, blastWater, middle, tntKg, 1.0E7, dev.fluidgore.physics.BodyMass.kilograms(victim))
							: dev.fluidgore.physics.Blast.overpressure(metres, tntKg, 1.0E7);
					float kPa = dev.fluidgore.physics.Blast.covered(open, seen);
					impact = PressureVessel.impact(kPa, TEAR_IMPACT, SHRED_IMPACT);
				}
			} else {
				// No idea where it went off (the explosion packet never came): a blast, but not a close one.
				blastAt = victim.position();
				blastEvent = Events.id(Events.Source.UNKNOWN, blastAt, 0.0);
				impact = 0.3F;
			}
		}

		Vec3 away = null;
		Vec3 strike = null;
		if (blastAt != null) {
			Vec3 out = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(blastAt);
			if (out.lengthSqr() > 1.0E-6) {
				// A blast throws up as well as out, even from level ground.
				strike = out.normalize().add(0.0, 0.5, 0.0).normalize();
				away = new Vec3(strike.x, 0.0, strike.z).lengthSqr() > 1.0E-6 ? new Vec3(strike.x, 0.0, strike.z).normalize() : null;
			}
		} else if (attacker != null) {
			Vec3 delta = new Vec3(victim.getX() - attacker.getX(), 0.0, victim.getZ() - attacker.getZ());
			if (delta.lengthSqr() > 1.0E-6) {
				away = delta.normalize();
			}

			// Where the blow was going: from the attacker's eyes to the middle of the victim.
			Vec3 aim = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(attacker.getEyePosition());
			if (aim.lengthSqr() > 1.0E-6) {
				strike = aim.normalize();
			}
		} else if (hit != null && hit.rayDir() != null) {
			// Shot from further off than this client can see: the arrow's flight, as the server tells it.
			strike = hit.rayDir();
			away = new Vec3(strike.x, 0.0, strike.z).lengthSqr() > 1.0E-6 ? new Vec3(strike.x, 0.0, strike.z).normalize() : null;
		}

		GoreConfig config = GoreConfig.get();
		boolean torn = false;
		// Players too: a creeper that kills you throws your limbs about for everyone watching.
		if (gore && blastAt != null && lethal && config.blastGore) {
			Events.begin(blastEvent, blastSource, blastAt, blastCloud, blastWater);
			try {
				if (impact >= SHRED_IMPACT) {
					// Right next to the charge: the body is torn to pieces and there is nothing left to die slowly, unless the far
					// side of it held (then what is left is torn open, its limbs off, and thrown like a doll).
					if (dismemberment.vaporize(blood, level, victim, blastAt, tntKg, seen)) {
						Events.record(Events.Channel.PRESSURE, -1, Events.Effect.WOUND, Events.body(victim), String.format(java.util.Locale.ROOT, "shredded, impact %.2f", impact));
						gore = false;
					} else {
						Events.record(Events.Channel.PRESSURE, -1, Events.Effect.WOUND, Events.body(victim), String.format(java.util.Locale.ROOT, "torn apart, impact %.2f", impact));
						torn = true;
					}
				} else if (impact >= TEAR_IMPACT) {
					// Close: limbs and head torn off and thrown, the belly opened. The rest is thrown like a doll.
					dismemberment.tear(blood, level, victim, blastAt, (impact - TEAR_IMPACT) / (SHRED_IMPACT - TEAR_IMPACT), tntKg, seen);
					Events.record(Events.Channel.PRESSURE, -1, Events.Effect.WOUND, Events.body(victim), String.format(java.util.Locale.ROOT, "torn open, impact %.2f", impact));
					torn = true;
				}
			} finally {
				Events.end();
			}
		}

		boolean told = blastAt == null && hit != null && dev.fluidgore.wound.Tier.weapon(hit.weapon()) != null
				// The server knows the stack that struck; a demo only pretends this player holds one (see DemoPlayer).
				&& !(meleeAttacker == Minecraft.getInstance().player && DemoPlayer.playing());
		Weapon weapon = told ? dev.fluidgore.wound.Tier.weapon(hit.weapon()) : weapon(attacker, meleeAttacker, blastAt);
		// What the tool is made of: from the server when it reports it, otherwise from what the attacker is seen holding.
		dev.fluidgore.wound.Tier tier = blastAt != null ? dev.fluidgore.wound.Tier.NONE : told ? dev.fluidgore.wound.Tier.tier(hit.weapon())
				: meleeAttacker != null ? dev.fluidgore.wound.Tier.of(DemoPlayer.held(meleeAttacker)) : dev.fluidgore.wound.Tier.NONE;
		// One player's blade on another: deeper cuts, harder bleeding, and a kill takes more than one limb.
		boolean pvp = config.brutalPvp && victim instanceof Player && meleeAttacker instanceof Player && weapon != null && weapon.cuts();
		// Which physics system this hit is, now the weapon is known (a blunt blow is force, not an edge). Null when no
		// damage event or report came with the health drop: nothing is known of what did it.
		Cause cause = hit != null ? hit.cause().with(weapon) : null;
		Deaths.Zone zone = Deaths.Zone.UNKNOWN;
		// Everything the blast does to this body (its wound, chips, a smashed bone) is the blast event's.
		if (blastAt != null) {
			Events.begin(blastEvent, blastSource, blastAt, blastCloud, blastWater);
		}

		try {
			if (gore) {
				// Force, an edge or a blast opens the body. Heat sears it shut (it chars, see Burns), current burns it,
				// and drowning, suffocation and magic leave no wound to bleed from. Unknown causes bleed as a blow would.
				if (cause == null || cause.bleeds()) {
					// What is in a walking corpse is old and thick: it oozes rather than sprays.
					float flow = (EntityFilter.isRotten(victim) ? 0.55F : 1.0F) * (pvp ? PVP_BLEED : 1.0F);
					BloodEmitter.bleed(blood, level, victim, damage, lethal, away, (weapon != null ? weapon.bleed * tier.bleed : 0.25F) * flow);
				}

				// Gas pressure has already acted on the anatomy in PressureVessel.shock. It does not make a second,
				// arbitrary surface slash through the body's later network pose; casing contacts supply their own wounds.
				Wounds.Strike wound = weapon == null || blastAt != null && blastSource == Events.Source.COMPRESSED_GAS ? null : blastAt != null
						? dismemberment.wounds().onBlast(victim, blastAt, damage)
						: dismemberment.wounds().onDamage(victim, attacker, meleeAttacker != null, weapon, tier, damage * (pvp ? PVP_DEPTH : 1.0F),
								hit != null ? hit.rayFrom() : null, hit != null ? hit.rayDir() : null);
				if (wound != null && blastAt != null) {
					Vec3 p = wound.hit().point();
					Events.record(blastEvent, blastSource, Events.Channel.PRESSURE, -1, Events.Effect.WOUND, Events.body(victim),
							String.format(java.util.Locale.ROOT, "blast wound, %s at %.2f %.2f %.2f", wound.hit().bodyPart() == null ? "trunk" : wound.hit().bodyPart(), p.x, p.y, p.z));
				}

				if (wound != null) {
					BodyPart part = wound.hit().bodyPart();
					zone = part == null ? Deaths.Zone.BODY : part == BodyPart.HEAD ? Deaths.Zone.HEAD : Deaths.Zone.LEG;
				}

				if (wound != null) {
					// The shooter may be too far away for this client to know of; the server said where the arrow came from.
					Vec3 from = blastAt != null ? blastAt : hit != null && hit.rayFrom() != null ? hit.rayFrom() : attacker.getEyePosition();
					Vec3 blow = wound.hit().point().subtract(from);
					if (blow.lengthSqr() > 1.0E-6) {
						HitFeedback.hit(level, blood, victim, wound, weapon, blow.normalize());
					}
				}

				if (wound != null && wound.fracture() != Wounds.INTACT) {
					HitFeedback.fracture(level, victim, wound);
					BodyPart broke = wound.hit().bodyPart();
					// Smashed: the head caves in, the limb is torn off. Players keep their parts until they die. A blast
					// tears limbs off only where its overpressure does (see Dismemberment.tear), not by a bone it broke.
					// No animal lives on without its head: a skull smashed by a blow that did not kill caves in, but stays on.
					if (wound.fracture() == Wounds.SMASHED && broke != null && blastAt == null && (lethal || !(victim instanceof Player) && broke != BodyPart.HEAD)) {
						dismemberment.smash(blood, level, victim, broke, victim::position, Float.NaN, 0.0F, away);
					}
				}

				if (wound != null && wound.aimed()) {
					// The player aimed this blow: only the part that was struck can come off.
					BodyPart struck = wound.hit().bodyPart();
					boolean heavy = damage >= config.heavyHitDamage && !(victim instanceof Player);
					// A blade that kills, or lands heavily, takes off the part it struck: a rule of thumb until blows are measured.
					boolean chop = weapon.cuts() && (lethal || heavy);
					// The head comes off only with the blow that kills: a living body keeps it.
					if (struck != null && (wound.cut() || chop) && (lethal || struck != BodyPart.HEAD)) {
						dismemberment.severPart(blood, level, victim, struck, victim::position, Float.NaN, 0.0F, away);
					}

					if (pvp && lethal) {
						// Hacked down: more of the body comes apart than the limb that took the blow.
						dismemberment.onBladedHit(blood, level, victim, true, away);
					}
				} else if (torn) {
					// Already torn apart above.
				} else if (weapon != Weapon.BLAST && EntityFilter.isBone(victim) && (meleeAttacker != null || lethal)
						|| meleeAttacker != null && EntityFilter.isBladed(DemoPlayer.held(meleeAttacker))) {
					// Spot unknown or guessed. Bone does not need a blade: any hard blow can snap a bone off. A blast that
					// did not tear the body (above) kills it whole: by blast lung, its limbs on.
					// Players only lose parts on death; mobs can also lose one to a heavy hit and keep walking.
					boolean heavy = damage >= config.heavyHitDamage && !(victim instanceof Player);
					if (lethal || heavy) {
						dismemberment.onBladedHit(blood, level, victim, lethal, away);
					}
				}
			}
		} finally {
			if (blastAt != null) {
				Events.end();
			}
		}

		// After dismemberment, so a beheading on this very hit is known to the death throes.
		if (suffers) {
			boolean bareHanded = meleeAttacker != null && DemoPlayer.held(meleeAttacker).isEmpty();
			suffering.onHurt(level, victim, damage, lethal, bareHanded, strike, impact, weapon, zone, hit != null && hit.fall());
		}
	}

	/**
	 * What the blow was: the held item for a melee hit (an empty-handed zombie or player punches; an animal bites), a
	 * projectile, or a blast. Null if nothing struck it (falling, burning, drowning).
	 */
	private static @Nullable Weapon weapon(@Nullable Entity attacker, @Nullable LivingEntity melee, @Nullable Vec3 blastAt) {
		if (blastAt != null) {
			return Weapon.BLAST;
		}

		if (melee != null) {
			if (DemoPlayer.held(melee).isEmpty() && !(melee instanceof Player) && !(melee instanceof Zombie)) {
				return Weapon.BITE;
			}

			return Weapon.of(DemoPlayer.held(melee));
		}

		return attacker != null ? Weapon.PIERCE : null;
	}

	/**
	 * The explosion from the last few ticks that hurt {@code victim}: the one nearest the damage source if the packet
	 * gave one, otherwise the nearest one whose reach (twice its radius) covers the victim. Null if none.
	 */
	private @Nullable Blast blastFor(LivingEntity victim, @Nullable Vec3 sourceAt) {
		Blast best = null;
		double bestSq = Double.MAX_VALUE;
		for (Blast b : blasts) {
			if (tick - b.tick() > 10) {
				continue;
			}

			double d = sourceAt != null ? b.center().distanceToSqr(sourceAt) : victim.distanceToSqr(b.center());
			// A vessel's blasts are centred on the vessel, up to a block and a half from the TNT that did the damage.
			double limit = sourceAt != null ? (b.vessel() != null ? 4.0 : 2.5) : b.radius() * 2.0;
			if (d < limit * limit && d < bestSq) {
				best = b;
				bestSq = d;
			}
		}

		return best;
	}

	public void forget(int entityId) {
		lastHealth.remove(entityId);
		pending.remove(entityId);
		reports.remove(entityId);
	}

	public void clear() {
		lastHealth.clear();
		pending.clear();
		reports.clear();
		blasts.clear();
		vessels.clear();
	}
}
