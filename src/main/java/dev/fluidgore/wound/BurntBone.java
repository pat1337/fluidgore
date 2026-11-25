package dev.fluidgore.wound;

import dev.fluidgore.anatomy.SheepSheet;
import dev.fluidgore.material.Carcass;
import net.minecraft.util.Mth;

/**
 * What heat does to bone, for every renderer and for the debris of a burnt body, read from sheep bone heated in the
 * laboratory: the sheep's data sheet gives its colour at each temperature from 20 to 900 C (Nicholson 1991, two and a
 * half hours at each), heated in the air and under cover, short of air ({@link SheepSheet#BONE_IN_AIR},
 * {@link SheepSheet#BONE_UNDER_COVER}). In the air it goes strong brown by 200 C, black by 300, grey by 400 and white
 * from 700 (calcined: its carbon burnt out, cracked and shrunk); under cover it stays black to 400 and dark grey to 600,
 * and is white only from 800.
 *
 * <p>The heat is the hottest the bone has been, 0..1 from 20 C to 900 C ({@link #celsius}). A body's bones lie under
 * its burning flesh, so they take the colours under cover; the flesh burning off them brings them to 500 C at most
 * ({@link #OWN_FIRE}), so the remains of a body that burnt on its own fat are a dark, mottled skeleton. Bare bone in a
 * fire that goes on under it is in the air: past {@link #OWN_FIRE} it takes the colours in the air, and goes grey and
 * at last white as the fire's bed brings it towards {@link #EMBERS} (lava further). A loose bone is in the air from
 * the start. How long the heat takes is not read: Nicholson's colours are after hours at a temperature, and here the
 * bone takes its temperature's colour as it reaches it.
 */
public final class BurntBone {
	/** Degrees C of fresh bone, heat 0. */
	private static final float COLD = SheepSheet.BONE_HEAT_C[0];
	/** Degrees C of heat 1: the hottest the sheet's bone was heated to. */
	private static final float HOTTEST = SheepSheet.BONE_HEAT_C[SheepSheet.BONE_HEAT_C.length - 1];
	/** Scorched brown from here: strong brown in the air, dark reddish brown under cover (200 C). */
	public static final float SCORCH = heat(200.0F);
	/** Black from here, in the air and under cover (300 C). */
	public static final float CHAR = heat(300.0F);
	/** Grey from here, in the air and under cover (600 C). */
	public static final float GREY = heat(600.0F);
	/** White, calcined, from here in the air (700 C). */
	public static final float CALCINED = heat(700.0F);
	/**
	 * The most the flesh burning off them heats the bones: 500 C. Bones under a dog's carcass burning on a fire "smoked
	 * at 400-500 C" (Buikstra and Swegle, unpublished, as Shipman, Foster and Schoeninger 1984, J. Archaeol. Sci.
	 * 11:307-325, pp. 322-323, report it).
	 */
	public static final float OWN_FIRE = heat(500.0F);
	/**
	 * The bed of a fire under bare bone: 800 C, the middle of the 700-900 C that piles of glowing wood embers reached
	 * (Tlemsani 2022, MS thesis, University of Maryland).
	 */
	public static final float EMBERS = heat(800.0F);
	/**
	 * How far behind the body's heat a bone, or a patch of bone, in the shelter of the rest lags: 100 C, the width of the
	 * 400-500 C the bones under the burning dog smoked at (see {@link #OWN_FIRE}). The most exposed bone is at the body's
	 * heat. It is what keeps a skeleton mottled at every stage: under its own fire, black in the sheltered places and
	 * dark grey on the most exposed.
	 */
	private static final float LAG = heat(500.0F) - heat(400.0F);
	/** The most a calcined bone shrinks: about 15 % (Shipman, Foster and Schoeninger 1984, p. 322). */
	private static final float SHRINKS = 0.15F;
	/**
	 * The calcined bone tile of {@code anatomy.png}, its mean colour: what {@link #chalk} turns into the colour of
	 * calcined bone.
	 */
	private static final int CALCINED_TILE = 0xD9D4CB;

	private BurntBone() {
	}

	/** The heat of bone that has been at {@code celsius} degrees. */
	public static float heat(float celsius) {
		return Mth.clamp((celsius - COLD) / (HOTTEST - COLD), 0.0F, 1.0F);
	}

	/** The temperature a heat stands for, degrees C. */
	public static float celsius(float heat) {
		return COLD + heat * (HOTTEST - COLD);
	}

	/**
	 * How burnt the bones are from the flesh burning off them alone, {@code burn} 0..1 of the flesh gone: {@link #OWN_FIRE}
	 * by the time the body's own fire has burnt out ({@link Carcass#OWN_END}).
	 */
	public static float ownFire(float burn) {
		return OWN_FIRE * ramp(burn, 0.25F, Carcass.OWN_END);
	}

	/**
	 * One bone's (or one patch's) own heat: the body's {@code heat}, less as it lies sheltered, {@code exposure} in [0, 1]
	 * (from the body's dice, or how thin the bone is), 1 the most exposed.
	 */
	public static float local(float heat, float exposure) {
		return Mth.clamp(heat - (1.0F - Mth.clamp(exposure, 0.0F, 1.0F)) * LAG, 0.0F, 1.0F);
	}

	/**
	 * The colour of a body's bone at {@code heat}, 0xRRGGBB: under cover up to {@link #OWN_FIRE}, in the air from
	 * {@link #GREY}, and the one going over into the other between, as the flesh is gone and the air reaches the bone.
	 */
	public static int color(float heat) {
		int covered = at(SheepSheet.BONE_UNDER_COVER, heat);
		return heat <= OWN_FIRE ? covered : lerp(covered, at(SheepSheet.BONE_IN_AIR, heat), (heat - OWN_FIRE) / (GREY - OWN_FIRE));
	}

	/** The colour of a loose bone, in the air, at {@code heat}. */
	public static int inAir(float heat) {
		return at(SheepSheet.BONE_IN_AIR, heat);
	}

	/**
	 * {@link #color} as a multiplier on a bone texture drawn as fresh bone; past {@link #CALCINED} draw the calcined
	 * tile with {@link #chalk}.
	 */
	public static int tint(float heat) {
		return over(color(heat), SheepSheet.BONE_IN_AIR[0]);
	}

	/** {@link #inAir} as a multiplier on a bone texture drawn as fresh bone. */
	public static int tintInAir(float heat) {
		return over(inAir(heat), SheepSheet.BONE_IN_AIR[0]);
	}

	/** The multiplier on the calcined tile that makes it the colour of bone calcined at {@code heat}. */
	public static int chalk(float heat) {
		return over(color(heat), CALCINED_TILE);
	}

	/**
	 * A colour as the multiplier that gives it on a texture of the colour {@code under} (its mean), each channel at most
	 * 1: for a grey tile such as the wound tiles' bone, {@code under} is that grey.
	 */
	public static int over(int color, int under) {
		int r = Math.min(255, Math.round(255.0F * (color >> 16 & 0xFF) / Math.max(1, under >> 16 & 0xFF)));
		int g = Math.min(255, Math.round(255.0F * (color >> 8 & 0xFF) / Math.max(1, under >> 8 & 0xFF)));
		int b = Math.min(255, Math.round(255.0F * (color & 0xFF) / Math.max(1, under & 0xFF)));
		return r << 16 | g << 8 | b;
	}

	/** How much a calcined bone has shrunk, 0..{@link #SHRINKS}: it has lost its water and collagen. */
	public static float shrink(float heat) {
		return SHRINKS * ramp(heat, CALCINED, 1.0F);
	}

	/** The colour of a table of the sheet at {@code heat}, between its temperatures straight across in sRGB. */
	private static int at(int[] colors, float heat) {
		float c = celsius(heat);
		int[] at = SheepSheet.BONE_HEAT_C;
		for (int i = 1; i < at.length; i++) {
			if (c <= at[i]) {
				return lerp(colors[i - 1], colors[i], (c - at[i - 1]) / (at[i] - at[i - 1]));
			}
		}

		return colors[colors.length - 1];
	}

	static float ramp(float x, float from, float to) {
		float t = Mth.clamp((x - from) / (to - from), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	static int lerp(int from, int to, float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		int r = Math.round(Mth.lerp(t, from >> 16 & 0xFF, to >> 16 & 0xFF));
		int g = Math.round(Mth.lerp(t, from >> 8 & 0xFF, to >> 8 & 0xFF));
		int b = Math.round(Mth.lerp(t, from & 0xFF, to & 0xFF));
		return r << 16 | g << 8 | b;
	}
}
