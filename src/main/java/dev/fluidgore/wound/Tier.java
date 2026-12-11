package dev.fluidgore.wound;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * What a tool's material does to its edge, on top of the extra damage the game already gives it. Wood cannot hold an
 * edge: it bruises and tears, shallow and wide, and almost never takes a part off. Stone and copper chip and drag.
 * Gold takes a keen edge but is soft, so it cuts clean but not deep. Iron is the measure every {@link Weapon} is
 * tuned to. Diamond and netherite part flesh clean and narrow, go deeper and take a limb through a finished wound
 * every time. Anything that is not one of the game's tool materials (a fist, a flint, a modded item) is {@link #NONE}
 * and changes nothing.
 *
 * <p>Every multiplier applies to the {@link Weapon}'s own value; a blunt weapon stays blunt whatever it is made of.
 *
 * @param depth  wound severity per blow, times the weapon's
 * @param cap    how deep a wound from it can get, times the weapon's (never past bone)
 * @param radius starting wound size, times the weapon's: a dull edge drags open a wider wound
 * @param spread how much the wound widens with further blows, times the weapon's: ragged wounds tear wider
 * @param bleed  blood per unit of damage, times the weapon's: a clean cut opens vessels a bruise only crushes
 * @param sever  chance a cutting blow through a wound already as deep as it goes takes the part off
 * @param crush  added to the weapon's force on the bone: a dull edge hammers instead of cutting
 * @param clean  a blade of it leaves a clean, incised cut rather than a ragged slash
 */
public enum Tier {
	NONE(1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, true),
	WOOD(0.55F, 0.55F, 1.3F, 1.7F, 0.45F, 0.0F, 0.45F, false),
	STONE(0.8F, 0.75F, 1.2F, 1.4F, 0.7F, 0.2F, 0.3F, false),
	GOLD(0.85F, 0.7F, 1.05F, 1.15F, 0.95F, 0.35F, 0.05F, true),
	COPPER(0.9F, 0.85F, 1.12F, 1.2F, 0.85F, 0.5F, 0.15F, false),
	IRON(1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.8F, 0.0F, true),
	DIAMOND(1.15F, 1.0F, 0.9F, 0.85F, 1.1F, 0.95F, 0.0F, true),
	NETHERITE(1.3F, 1.0F, 0.82F, 0.7F, 1.2F, 1.0F, 0.0F, true);

	public final float depth;
	public final float cap;
	public final float radius;
	public final float spread;
	public final float bleed;
	public final float sever;
	public final float crush;
	public final boolean clean;

	Tier(float depth, float cap, float radius, float spread, float bleed, float sever, float crush, boolean clean) {
		this.depth = depth;
		this.cap = cap;
		this.radius = radius;
		this.spread = spread;
		this.bleed = bleed;
		this.sever = sever;
		this.crush = crush;
		this.clean = clean;
	}

	/** The material of the held tool, read from its item id ({@code wooden_sword}, {@code netherite_axe}, ...). */
	public static Tier of(ItemStack held) {
		if (held.isEmpty()) {
			return NONE;
		}

		String path = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
		if (path.startsWith("wooden_")) {
			return WOOD;
		} else if (path.startsWith("stone_")) {
			return STONE;
		} else if (path.startsWith("golden_")) {
			return GOLD;
		} else if (path.startsWith("copper_")) {
			return COPPER;
		} else if (path.startsWith("iron_")) {
			return IRON;
		} else if (path.startsWith("diamond_")) {
			return DIAMOND;
		} else if (path.startsWith("netherite_")) {
			return NETHERITE;
		}

		return NONE;
	}

	/**
	 * A weapon and tier packed in one byte for the wire: the weapon's ordinal in the low four bits, the tier's above.
	 * A byte from a server that sends only the weapon decodes as {@link #NONE}.
	 */
	public static int pack(Weapon weapon, Tier tier) {
		return weapon.ordinal() | tier.ordinal() << 4;
	}

	/** The weapon in a packed byte, or null if it names none (a negative byte means no weapon). */
	public static Weapon weapon(int packed) {
		if (packed < 0) {
			return null;
		}

		int w = packed & 0x0F;
		return w < Weapon.values().length ? Weapon.values()[w] : null;
	}

	/** The tier in a packed byte. */
	public static Tier tier(int packed) {
		int t = packed < 0 ? 0 : packed >> 4 & 0x07;
		return t < values().length ? values()[t] : NONE;
	}
}
