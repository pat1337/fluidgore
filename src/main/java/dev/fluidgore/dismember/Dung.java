package dev.fluidgore.dismember;

import net.minecraft.util.RandomSource;

/**
 * The shape of a piece of dung, as the boxes it is drawn with. Every box is six floats, x0 y0 z0 x1 y1 z1, as
 * fractions (-1 to 1) of the piece's half sides, so the piece flies, lands and sags as its one box and only looks lumpy.
 *
 * <p>A sheep's dung comes as pellets: about a centimetre across and half as long again, rounded, one end blunt with a
 * little dimple and the other drawn to a point like an acorn's. On rich grass they come out stuck together in a clump of
 * three to eight, or as a soft lump with the pellets only half formed. A cow's (or any animal that does not pass
 * pellets) comes as soft clots that slump flat and spread. No two come out alike.
 */
public final class Dung {
	/** A single pellet, firm and rounded: it bounces a little and rolls. */
	public static final byte PELLET = 1;
	/** Pellets stuck together: heavier and knobbly, it hardly bounces and tumbles to a stop. */
	public static final byte CLUMP = 2;
	/** A soft clot: it does not bounce at all, it lands with a slap and slumps. */
	public static final byte CLOT = 3;

	/** What kind of piece, its half sides, blocks, and its boxes: what {@link #make} gives. */
	public record Form(byte kind, float hx, float hy, float hz, float[] boxes) {
	}

	private Dung() {
	}

	/** A piece of dung, {@code pellets} for a sheep's, a soft clot otherwise. */
	public static Form make(RandomSource random, boolean pellets) {
		if (!pellets) {
			return clot(random, 0.03F + random.nextFloat() * 0.025F);
		}

		float roll = random.nextFloat();
		if (roll < 0.6F) {
			return pellet(random);
		}

		if (roll < 0.88F) {
			return clump(random);
		}

		return clot(random, 0.022F + random.nextFloat() * 0.012F);
	}

	/** One pellet, its long axis along z. */
	private static Form pellet(RandomSource random) {
		float r = 0.009F + random.nextFloat() * 0.004F;
		float[] boxes = new float[6 * 5];
		int n = ovoid(boxes, 0, random, -1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F);
		return new Form(PELLET, r * (0.9F + random.nextFloat() * 0.2F), r * (0.8F + random.nextFloat() * 0.2F), r * (1.25F + random.nextFloat() * 0.4F),
				trim(boxes, n));
	}

	/** Pellets stuck together: packed side by side, some on top, each a little turned. */
	private static Form clump(RandomSource random) {
		int count = 3 + random.nextInt(6);
		float side = 0.016F + count * 0.003F + random.nextFloat() * 0.006F;
		float tall = 0.011F + random.nextFloat() * 0.005F;
		float[] boxes = new float[6 * 5 * count];
		int n = 0;
		// A pellet is about this share of the clump across, and of its height.
		float pa = Math.min(0.75F, 0.013F / side * 1.25F);
		float pb = 0.8F;
		for (int k = 0; k < count; k++) {
			float cx = (random.nextFloat() * 2.0F - 1.0F) * (1.0F - pa);
			float cz = (random.nextFloat() * 2.0F - 1.0F) * (1.0F - pa);
			// Most sit on the floor of the clump; now and then one rides on the others.
			float cy = random.nextFloat() < 0.25F ? 1.0F - pb : -1.0F + pb * (0.95F + random.nextFloat() * 0.1F);
			boolean alongX = random.nextBoolean();
			float ax = alongX ? pa * 1.3F : pa * 0.85F;
			float az = alongX ? pa * 0.85F : pa * 1.3F;
			n = ovoid(boxes, n, random, clampEdge(cx - ax), Math.max(-1.0F, cy - pb), clampEdge(cz - az), clampEdge(cx + ax), Math.min(1.0F, cy + pb),
					clampEdge(cz + az));
		}

		return new Form(CLUMP, side, tall, side * (0.8F + random.nextFloat() * 0.4F), trim(boxes, n));
	}

	/** A soft clot: a low lump that has slumped and spread, thicker in the middle, its rim uneven. */
	private static Form clot(RandomSource random, float side) {
		int lobes = 3 + random.nextInt(4);
		float[] boxes = new float[6 * (lobes + 2)];
		int n = 0;
		// The body of it, low and wide.
		n = box(boxes, n, -0.75F + jitter(random), -1.0F, -0.75F + jitter(random), 0.75F + jitter(random), -0.2F + jitter(random), 0.75F + jitter(random));
		// A heap on top, off the middle.
		float hx = jitter(random) * 2.0F;
		float hz = jitter(random) * 2.0F;
		n = box(boxes, n, hx - 0.4F, -0.3F, hz - 0.4F, hx + 0.4F, 0.4F + random.nextFloat() * 0.6F, hz + 0.4F);
		// Lobes run out round the rim, thinner the further out.
		for (int k = 0; k < lobes; k++) {
			double a = (k + random.nextFloat() * 0.6F) / lobes * Math.PI * 2.0;
			float reach = 0.55F + random.nextFloat() * 0.4F;
			float cx = (float) Math.cos(a) * reach;
			float cz = (float) Math.sin(a) * reach;
			float w = 0.2F + random.nextFloat() * 0.25F;
			n = box(boxes, n, clampEdge(cx - w), -1.0F, clampEdge(cz - w), clampEdge(cx + w), -0.55F + random.nextFloat() * 0.3F, clampEdge(cz + w));
		}

		return new Form(CLOT, side, side * (0.3F + random.nextFloat() * 0.15F), side * (0.75F + random.nextFloat() * 0.5F), trim(boxes, n));
	}

	/**
	 * A rounded pellet filling x0..x1, y0..y1, z0..z1, long along whichever of x and z is longer: three crossed boxes
	 * round it off, one end runs to a point and the other is blunt. Returns where the next box goes.
	 */
	private static int ovoid(float[] b, int n, RandomSource random, float x0, float y0, float z0, float x1, float y1, float z1) {
		float mx = (x0 + x1) * 0.5F;
		float my = (y0 + y1) * 0.5F;
		float mz = (z0 + z1) * 0.5F;
		float ex = (x1 - x0) * 0.5F;
		float ey = (y1 - y0) * 0.5F;
		float ez = (z1 - z0) * 0.5F;
		boolean alongZ = ez >= ex;
		float in = 0.62F + random.nextFloat() * 0.1F;
		// The point is at one end or the other.
		float tipSide = random.nextBoolean() ? 1.0F : -1.0F;
		float longE = alongZ ? ez : ex;
		float bodyLo = tipSide > 0 ? -longE : -longE * 0.7F;
		float bodyHi = tipSide > 0 ? longE * 0.7F : longE;
		if (alongZ) {
			n = box(b, n, mx - ex, my - ey * in, mz + bodyLo * 0.85F, mx + ex, my + ey * in, mz + bodyHi * 0.85F);
			n = box(b, n, mx - ex * in, my - ey, mz + bodyLo * 0.85F, mx + ex * in, my + ey, mz + bodyHi * 0.85F);
			n = box(b, n, mx - ex * in, my - ey * in, mz + bodyLo, mx + ex * in, my + ey * in, mz + bodyHi);
			float t0 = tipSide > 0 ? mz + bodyHi : mz - longE;
			float t1 = tipSide > 0 ? mz + longE : mz + bodyLo;
			n = box(b, n, mx - ex * 0.38F, my - ey * 0.4F, t0, mx + ex * 0.38F, my + ey * 0.4F, t1);
		} else {
			n = box(b, n, mx + bodyLo * 0.85F, my - ey * in, mz - ez, mx + bodyHi * 0.85F, my + ey * in, mz + ez);
			n = box(b, n, mx + bodyLo * 0.85F, my - ey, mz - ez * in, mx + bodyHi * 0.85F, my + ey, mz + ez * in);
			n = box(b, n, mx + bodyLo, my - ey * in, mz - ez * in, mx + bodyHi, my + ey * in, mz + ez * in);
			float t0 = tipSide > 0 ? mx + bodyHi : mx - longE;
			float t1 = tipSide > 0 ? mx + longE : mx + bodyLo;
			n = box(b, n, t0, my - ey * 0.4F, mz - ez * 0.38F, t1, my + ey * 0.4F, mz + ez * 0.38F);
		}

		return n;
	}

	private static int box(float[] b, int n, float x0, float y0, float z0, float x1, float y1, float z1) {
		int o = n * 6;
		b[o] = Math.min(x0, x1);
		b[o + 1] = Math.min(y0, y1);
		b[o + 2] = Math.min(z0, z1);
		b[o + 3] = Math.max(x0, x1);
		b[o + 4] = Math.max(y0, y1);
		b[o + 5] = Math.max(z0, z1);
		return n + 1;
	}

	private static float jitter(RandomSource random) {
		return (random.nextFloat() - 0.5F) * 0.3F;
	}

	private static float clampEdge(float v) {
		return Math.max(-1.0F, Math.min(1.0F, v));
	}

	private static float[] trim(float[] boxes, int n) {
		return n * 6 == boxes.length ? boxes : java.util.Arrays.copyOf(boxes, n * 6);
	}
}
