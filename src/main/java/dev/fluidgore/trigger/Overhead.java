package dev.fluidgore.trigger;

import dev.fluidgore.wound.Weapon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Something that fell on a body from above: an anvil, a falling block, a stalactite. The blow comes straight down onto
 * the spot it landed, so the wound is where the thing struck (the back, the head) and not a guess.
 *
 * <p>A falling block is its own damage source's "attacker", so without this it was taken for a blow from the side and
 * guessed as a stab. Which damage types fall is the tag {@code fluidgore:from_above}.
 */
public final class Overhead {
	public static final TagKey<DamageType> TAG = TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("fluidgore", "from_above"));
	/** The way it came: straight down. */
	public static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);
	/** How far in from the edge of the body's box the blow is kept, as a share of its width: a corner hit still lands. */
	private static final double INSET = 0.2;
	/** How far over the body's top the ray starts, blocks. */
	private static final double ABOVE = 0.5;

	private Overhead() {
	}

	/**
	 * Where the blow starts if {@code source} fell on {@code body}: over the body's top, above the point where the thing
	 * came down (the middle of the body if it is no longer known). Null if it did not fall on it.
	 */
	public static @Nullable Vec3 from(DamageSource source, LivingEntity body) {
		if (!source.is(TAG)) {
			return null;
		}

		AABB box = body.getBoundingBox();
		double insetX = box.getXsize() * INSET;
		double insetZ = box.getZsize() * INSET;
		Entity fell = source.getDirectEntity();
		double x = fell != null ? Math.clamp(fell.getX(), box.minX + insetX, box.maxX - insetX) : box.getCenter().x;
		double z = fell != null ? Math.clamp(fell.getZ(), box.minZ + insetZ, box.maxZ - insetZ) : box.getCenter().z;
		return new Vec3(x, box.maxY + ABOVE, z);
	}

	/** What the falling thing strikes as: a point (a stalactite) pierces, anything else (an anvil, sand) is blunt. */
	public static Weapon weapon(Cause cause) {
		return cause == Cause.CUT ? Weapon.PIERCE : Weapon.BLUNT;
	}
}
