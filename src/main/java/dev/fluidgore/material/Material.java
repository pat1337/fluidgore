package dev.fluidgore.material;

import dev.fluidgore.anatomy.Anatomy;
import dev.fluidgore.anatomy.SheepSheet;

/**
 * What a piece of a body is made of, the same for every system that owns one (a body, a severed limb, a butchered
 * joint, a blast fragment, an organ): how much water fresh tissue holds, how much of it will burn, how hard it is to
 * heat through, what heat makes of its colour, and how it lands. Separate from {@link Condition}, which is what has
 * happened to one piece of it.
 *
 * <p>A tissue the sheep's data sheet analyses ({@code sheets/sheep.sheet}, {@link SheepSheet}) reads it: its water and
 * fat are the sheet's, and how dense it is and how fast heat gets into it are worked out from what it is made of
 * ({@link Composition}). Every animal's tissue reads the sheep's until it has a sheet of its own. Bone and lung take only
 * their water and fat from the sheet: the model's ash is a food's, lighter than the mineral of bone, and a lung is full
 * of air, which the model does not hold for. How a tissue ignites, its colour cooked, how it bounces and how brittle it
 * chars, and every number of the tissues the sheet does not analyse (gut, cud, keratin, wool, other organs), are set by
 * hand so the changes are seen at Minecraft's pace.
 *
 * @param water       water share of fresh tissue, 0..1: how long it holds at the boil before it can dry and char
 * @param fuel        share that burns with a flame of its own once dry and hot, 0..1: its fat (for cud, horn and wool,
 *                    which the sheet does not analyse, what of them burns, set by hand)
 * @param ignites     surface temperature (degrees C) from which a dry piece catches on its own
 * @param catches     surface temperature from which a flame put to a dry piece lights it
 * @param diffusivity how fast heat gets in, relative to lean meat (fat is slower, bone slower still)
 * @param cooked      colour multiplier of the tissue cooked through, before it chars
 * @param restitution how much of its speed a fresh piece keeps bouncing
 * @param brittle     how brittle it gets charred: char at which a hard landing crumbles it
 * @param density     how heavy it is for its size against water: under 1 it floats (fat, a lung full of air), over 1 it
 *                    sinks, the more the faster (bone)
 * @param made        what it is made of, which heat works through ({@link Slab}): the sheet's analysis, or for a tissue
 *                    the sheet does not analyse, set by hand: its water, its fat as its fuel (organ, gut) and the rest
 *                    protein (cud: the rest carbohydrate)
 */
public record Material(String name, float water, float fuel, float ignites, float catches, float diffusivity, int cooked, float restitution, float brittle,
		float density, Composition made) {
	/** How fast heat gets into the sheep's lean at the air's temperature, square metres a second: {@link #diffusivity} 1. */
	private static final double LEAN = SheepSheet.LEAN.diffusivity(Condition.AMBIENT);

	public static final Material MUSCLE = tissue("muscle", SheepSheet.LEAN, 390.0F, 0x9C8070, 0.1F, 0.55F);
	/**
	 * The fat dissected off a carcase, from under the skin and between the muscles: what a loose piece of fat is. It
	 * catches on its own at 445 C, the autoignition temperature of lard (US Coast Guard CHRIS manual, "Oils, edible:
	 * lard", 1999, item 4.7), and a flame lights it from 360 C, the fire point of tallow (Institute of Shortening and
	 * Edible Oils, "Typical smoke, flash and fire points", Cleveland open cup): no figure for mutton fat was found.
	 */
	public static final Material FAT = tissue("fat", SheepSheet.SEPARABLE_FAT, 445.0F, 360.0F, 0xE6C27A, 0.15F, 0.7F);
	public static final Material BONE = new Material("bone", SheepSheet.BONE.water() / 100.0F, SheepSheet.BONE.fat() / 100.0F, 600.0F, 360.0F, 0.45F, 0xE8D8B8,
			0.4F, 0.85F, 1.5F, SheepSheet.BONE);
	public static final Material SKIN = tissue("skin", SheepSheet.SKIN, 370.0F, 0xB89070, 0.12F, 0.5F);
	/** An organ the sheet does not analyse. */
	public static final Material ORGAN = new Material("organ", 0.78F, 0.1F, 400.0F, 240.0F, 1.05F, 0x8A6A60, 0.08F, 0.5F, 1.05F, new Composition(78.0F, 12.0F, 10.0F, 0.0F));
	public static final Material LIVER = tissue("liver", SheepSheet.LIVER, 400.0F, 0x8A6A60, 0.08F, 0.5F);
	public static final Material KIDNEY = tissue("kidney", SheepSheet.KIDNEYS, 400.0F, 0x8A6A60, 0.08F, 0.5F);
	public static final Material HEART = tissue("heart", SheepSheet.HEART, 400.0F, 0x8A6A60, 0.08F, 0.5F);
	public static final Material SPLEEN = tissue("spleen", SheepSheet.SPLEEN, 400.0F, 0x8A6A60, 0.08F, 0.5F);
	public static final Material BRAIN = tissue("brain", SheepSheet.BRAIN, 400.0F, 0x8A6A60, 0.08F, 0.5F);
	/** A lung: an organ, but full of air, so it floats (the hydrostatic test of a carcass inspector). */
	public static final Material LUNG = new Material("lung", SheepSheet.LUNGS.water() / 100.0F, SheepSheet.LUNGS.fat() / 100.0F, 400.0F, 240.0F, 1.05F,
			0x8A6A60, 0.08F, 0.5F, 0.45F, SheepSheet.LUNGS);
	public static final Material GUT = new Material("gut", 0.82F, 0.12F, 400.0F, 240.0F, 1.1F, 0xC4A08A, 0.05F, 0.5F, 1.02F, new Composition(82.0F, 6.0F, 12.0F, 0.0F));
	/** Half-digested grass from a rumen: wet through, it steams a long time before it smoulders. */
	public static final Material CUD = new Material("cud", 0.85F, 0.3F, 330.0F, 198.0F, 0.8F, 0x6A5A30, 0.0F, 0.4F, 1.05F, new Composition(85.0F, 0.0F, 0.0F, 0.0F));
	/** Dung: digested grass, wetter in a soft clot, dense pellets from a sheep; it dries and burns once dry. */
	public static final Material DUNG = new Material("dung", 0.7F, 0.35F, 330.0F, 198.0F, 0.8F, 0x2E2010, 0.05F, 0.6F, 1.1F, new Composition(70.0F, 0.0F, 0.0F, 0.0F));
	/** Hoof, horn, claws: little water, slow to heat, chars rather than burns. */
	public static final Material KERATIN = new Material("keratin", 0.12F, 0.35F, 450.0F, 270.0F, 0.6F, 0xC8B090, 0.3F, 0.9F, 1.3F, new Composition(12.0F, 88.0F, 0.0F, 0.0F));
	/**
	 * Wool: keratin fibre full of air, so a tuft of it is light and floats; slow to catch, and it chars rather than flames.
	 * It ignites at 570-600 C (The Woolmark Company 2022, "Wool is resistant to fire", GD2405, Table 1, from CSIRO, which
	 * does not say whether with a flame or without): 570 C both ways here.
	 */
	public static final Material WOOL = new Material("wool", 0.15F, 0.4F, 570.0F, 570.0F, 0.4F, 0x6A5848, 0.05F, 0.5F, 0.3F, new Composition(15.0F, 85.0F, 0.0F, 0.0F));

	/**
	 * A tissue of the sheet: its water and fat as the sheet gives them, its density and how fast heat gets in worked out
	 * from all it is made of, and the rest set by hand.
	 */
	private static Material tissue(String name, Composition made, float ignites, int cooked, float restitution, float brittle) {
		return tissue(name, made, ignites, ignites * 0.6F, cooked, restitution, brittle);
	}

	private static Material tissue(String name, Composition made, float ignites, float catches, int cooked, float restitution, float brittle) {
		return new Material(name, made.water() / 100.0F, made.fat() / 100.0F, ignites, catches, (float) (made.diffusivity(Condition.AMBIENT) / LEAN), cooked,
				restitution, brittle, (float) made.relativeDensity(Condition.AMBIENT), made);
	}

	/** What an anatomical piece is made of. */
	public static Material of(Anatomy.Kind kind) {
		return switch (kind) {
			case BONE, BONE_END, SKULL, TEETH, VERTEBRA, PHALANGES, CARTILAGE -> BONE;
			case HOOF, HORN -> KERATIN;
			case WOOL -> WOOL;
			case STOMACH, INTESTINE, COLON, RUMEN, RETICULUM, BLADDER, GALLBLADDER, TRACHEA, AORTA, VEIN -> GUT;
			case FAT, SUET, LARD -> FAT;
			case MUSCLE, MUTTON, PORK, BEEF, TONGUE -> MUSCLE;
			case LUNG, CUT_LUNG -> LUNG;
			case DERMIS -> SKIN;
			case LIVER, CUT_LIVER -> LIVER;
			case KIDNEY, CUT_KIDNEY -> KIDNEY;
			case HEART, CUT_HEART -> HEART;
			case SPLEEN -> SPLEEN;
			case BRAIN, CUT_BRAIN -> BRAIN;
			default -> ORGAN;
		};
	}

	public boolean bone() {
		return this == BONE;
	}

	/**
	 * What a box of it weighs, kilograms, from its half sides in blocks (a block is a metre): its volume times its
	 * density. What a loose piece weighs when no data sheet weighs it.
	 */
	public float boxKg(float hx, float hy, float hz) {
		return Math.max(1.0E-3F, density * 1000.0F * 8.0F * hx * hy * hz);
	}

	/** How much of its weight it still bears down with under water, 0..1: its weight less the water's it displaces. */
	public float inWater() {
		return Math.max(0.0F, 1.0F - 1.0F / density);
	}

	/**
	 * Half its thickness in metres for heat to work through, from {@code pixels} of the model (a block is a metre, a
	 * pixel a sixteenth of it); a piece of skin is the ewe's skin, however thick it is drawn (the sheep's sheet).
	 */
	public double half(float pixels) {
		if (this == SKIN) {
			return SheepSheet.SKIN_MM / 2000.0;
		}

		return Math.max(0.5F, pixels) / 16.0 / 2.0;
	}
}
