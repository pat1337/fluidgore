package dev.fluidgore.trigger;

import dev.fluidgore.wound.Weapon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import org.jspecify.annotations.Nullable;

/**
 * Which of the six physics systems a hit belongs to. Every way a body can die goes through one of them, so a new kind
 * of death is a new entry in a damage-type tag, not new code.
 *
 * <p>The tags are {@code fluidgore:cause/<name>} ({@code data/fluidgore/tags/damage_type/cause/}). Another mod (a gun
 * mod, say) puts its own damage types into them and Fluid Gore treats its hits by the same rules, with no dependency
 * either way. A damage type in no tag falls back on vanilla's own tags, then on whether anything struck the body.
 *
 * <p>The ordinal is sent in {@code HitReport}: only add new constants at the end.
 */
public enum Cause {
	/** Force: a fall, an anvil or falling block, a stalactite, being crushed or squeezed, a blunt blow. */
	IMPACT("impact"),
	/** An edge or a point: blades, arrows, tridents, bites, stings, thorns, cactus and berry bushes. */
	CUT("cut"),
	/** Heat: fire, lava, magma, fireballs. */
	HEAT("heat"),
	/** Electric current: lightning, and a channelling trident's strike. */
	CURRENT("current"),
	/** No air: drowning, suffocating in a block, powder snow. */
	BREATH("breath"),
	/** Overpressure: explosions, fireworks, the warden's sonic boom. */
	BLAST("blast"),
	/** None of the six (magic, the void, /kill): no physical cause to draw. */
	OTHER("other");

	private static final Cause[] VALUES = values();

	/** The tag that names this cause's damage types. {@link #OTHER} has one too, to keep a type out of the fallbacks. */
	public final TagKey<DamageType> tag;

	Cause(String name) {
		this.tag = TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("fluidgore", "cause/" + name));
	}

	/**
	 * What {@code source} was. The tags decide first; then vanilla's tags; then whether something struck it. Never
	 * {@link #OTHER} unless a tag says so.
	 */
	public static Cause of(DamageSource source) {
		for (Cause cause : VALUES) {
			if (source.is(cause.tag)) {
				return cause;
			}
		}

		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return BLAST;
		}

		if (source.is(DamageTypeTags.IS_FIRE)) {
			return HEAT;
		}

		if (source.is(DamageTypeTags.IS_LIGHTNING)) {
			return CURRENT;
		}

		if (source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FREEZING)) {
			return BREATH;
		}

		if (source.is(DamageTypeTags.IS_FALL)) {
			return IMPACT;
		}

		if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			return CUT;
		}

		// Another mod's damage type in no tag. With something behind it, a blow (refined by the weapon); with nothing,
		// a knock: either way it bleeds as every untagged hit did before. Only the tags can say a hit draws nothing.
		return source.getEntity() != null || source.getDirectEntity() != null ? CUT : IMPACT;
	}

	/**
	 * A blow's cause once the weapon is known: a blunt weapon (a fist, a club, a mace) is force, not an edge. Every other
	 * cause stands as it was.
	 */
	public Cause with(@Nullable Weapon weapon) {
		return this == CUT && weapon == Weapon.BLUNT ? IMPACT : this;
	}

	/** Whether a hit of this kind opens the body and bleeds: force, an edge or a blast. Heat and current burn instead. */
	public boolean bleeds() {
		return this == IMPACT || this == CUT || this == BLAST;
	}

	/** The cause sent as {@code ordinal}, or {@link #OTHER} for one this build does not know. */
	public static Cause byOrdinal(int ordinal) {
		return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : OTHER;
	}
}
