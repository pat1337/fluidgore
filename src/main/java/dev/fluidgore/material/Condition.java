package dev.fluidgore.material;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.Mth;

/**
 * What has happened to one piece of a body: how much of its water is left, how hot it is now, how far it is cooked and
 * charred (both for good: cooling does not undo them), how much of what burns in it is left, whether it is alight,
 * how much loose fluid it still has to leave where it lands, and how whole it still is. It goes with the piece from
 * owner to owner: from the body to the limb cut off it, from the limb to the joints butchered out of it, from the body
 * to the scraps a blast makes of it, so a burnt piece never comes out fresh because another system now holds it.
 *
 * <p>For bone, {@link #charred} is the heat of the bone on {@code BurntBone}'s scale (scorched, charred, grey,
 * calcined), the same number cremation keeps for a whole skeleton.
 */
public final class Condition {
	/** The air, in degrees C. */
	public static final float AMBIENT = 20.0F;
	/** Bytes {@link #write} puts down. */
	public static final int BYTES = 7 * 4 + 1;
	/** Marks the layers {@link #writeLayers} puts down: "LAYR". */
	private static final int LAYERS = 0x4C415952;
	/** Frost on a frozen surface. */
	private static final int FROST = 0xDCEAF8;

	/** Water left, as a share of what fresh tissue of its material holds, 0..1. */
	public float moisture = 1.0F;
	/** Degrees C. */
	public float temperature = AMBIENT;
	/** Protein set by heat, 0..1, for good. */
	public float cooked;
	/** Carbonised, 0..1, for good. */
	public float charred;
	/** What will still burn of what could, 0..1. */
	public float fuel = 1.0F;
	/** Loose blood (or cud) it still has to leave on the ground, in the units of a landing splat. */
	public float fluid;
	/** How whole it is, 0..1: char and calcining crack it, and a crumbled piece has lost what fell off. */
	public float integrity = 1.0F;
	public boolean burning;
	/**
	 * Its layers from the surface to the middle ({@link Slab}): their temperatures, degrees C, and the share of their
	 * water each still holds. {@link #temperature} is its surface's and {@link #moisture} their mean.
	 */
	final float[] cells = new float[Slab.CELLS];
	final float[] wet = new float[Slab.CELLS];
	/** The surface temperature and water the layers were last left at: set from outside since, they are laid anew. */
	private float laidTemperature = Float.NaN;
	private float laidMoisture = Float.NaN;

	/** A fresh piece holding {@code fluid} to leave where it lands. */
	public static Condition fresh(float fluid) {
		Condition c = new Condition();
		c.fluid = fluid;
		return c;
	}

	public Condition copy() {
		Condition c = new Condition();
		c.set(this);
		return c;
	}

	public void set(Condition o) {
		moisture = o.moisture;
		temperature = o.temperature;
		cooked = o.cooked;
		charred = o.charred;
		fuel = o.fuel;
		fluid = o.fluid;
		integrity = o.integrity;
		burning = o.burning;
		System.arraycopy(o.cells, 0, cells, 0, cells.length);
		System.arraycopy(o.wet, 0, wet, 0, wet.length);
		laidTemperature = o.laidTemperature;
		laidMoisture = o.laidMoisture;
	}

	/**
	 * Its layers, ready to step. Never laid, they are laid evenly at its temperature and water. Set from outside since
	 * they were last left (a flash of heat, a body's heat handed to a scrap, water a flash dried off), the heat reaches
	 * the surface's layer and the water is taken or given from the surface in.
	 */
	void layers() {
		if (Float.isNaN(laidTemperature)) {
			java.util.Arrays.fill(cells, temperature);
			java.util.Arrays.fill(wet, Mth.clamp(moisture, 0.0F, 1.0F));
		} else {
			if (temperature != laidTemperature) {
				cells[0] = temperature;
			}

			if (moisture != laidMoisture) {
				water(Mth.clamp(moisture, 0.0F, 1.0F));
			}
		}

		laidTemperature = temperature;
		laidMoisture = moisture;
	}

	/** Takes water out of the layers, or puts it back, from the surface in, until they hold {@code share} of it. */
	private void water(float share) {
		float change = share - held();
		for (int i = 0; i < wet.length && Math.abs(change) > 1.0E-6F; i++) {
			float layer = Slab.share(i);
			float to = Mth.clamp(wet[i] + change / layer, 0.0F, 1.0F);
			change -= (to - wet[i]) * layer;
			wet[i] = to;
		}
	}

	/** The share of its water the layers hold, each by its depth. */
	private float held() {
		float sum = 0.0F;
		for (int i = 0; i < wet.length; i++) {
			sum += wet[i] * Slab.share(i);
		}

		return sum;
	}

	/** The layers have been stepped: their surface and what they hold are now its temperature and water. */
	void laid(float surface) {
		temperature = surface;
		moisture = held();
		laidTemperature = temperature;
		laidMoisture = moisture;
	}

	/** True if a layer of it is at the boil with some of its water gone and some left: it is drying there now. */
	public boolean boiling() {
		layers();
		for (int i = 0; i < cells.length; i++) {
			if (Math.abs(cells[i] - 100.0F) < 1.0F && wet[i] > 0.02F && wet[i] < 0.98F) {
				return true;
			}
		}

		return false;
	}

	/** The hottest of its layers, degrees C. */
	public float hottest() {
		layers();
		float most = temperature;
		for (float t : cells) {
			most = Math.max(most, t);
		}

		return most;
	}

	/** The coolest of its layers, degrees C. */
	public float coolest() {
		layers();
		float least = temperature;
		for (float t : cells) {
			least = Math.min(least, t);
		}

		return least;
	}

	public void reset(float fluid) {
		moisture = 1.0F;
		temperature = AMBIENT;
		cooked = 0.0F;
		charred = 0.0F;
		fuel = 1.0F;
		this.fluid = fluid;
		integrity = 1.0F;
		burning = false;
		laidTemperature = Float.NaN;
	}

	/**
	 * Takes on what a body (or a piece) it came from had been through, keeping whatever is worse of the two: a scrap
	 * of a burnt body is at least as burnt, as dry and as hot as the body, and alight if it was.
	 */
	public void inherit(Condition from) {
		moisture = Math.min(moisture, from.moisture);
		temperature = Math.max(temperature, from.temperature);
		cooked = Math.max(cooked, from.cooked);
		charred = Math.max(charred, from.charred);
		fuel = Math.min(fuel, from.fuel);
		// A dried body has little loose blood left to give its pieces.
		fluid *= Mth.clamp(from.moisture, 0.0F, 1.0F);
		integrity = Math.min(integrity, from.integrity);
		burning |= from.burning && fuel > 0.05F;
	}

	/** Seared by a flash of heat (a fireball, the fire it came out of): {@code amount} 0..1 of char, dried with it. */
	public void sear(float amount) {
		charred = Math.max(charred, amount);
		cooked = Math.max(cooked, Math.min(1.0F, amount * 1.5F));
		moisture = Math.min(moisture, 1.0F - 0.8F * amount);
		fuel = Math.min(fuel, 1.0F - 0.6F * amount);
		fluid *= 1.0F - amount;
		integrity = Math.min(integrity, 1.0F - 0.5F * amount);
	}

	/** Hot enough to hurt to touch. */
	public boolean hot() {
		return temperature > 60.0F;
	}

	/**
	 * The colour heat (or cold) has given it, as a multiplier on its own colour or texture: cooked tissue goes the dull colour of
	 * its material cooked through, char takes it to brown-black; bone goes through {@code BurntBone}'s stages.
	 */
	public int tint(Material material) {
		int heat;
		if (material.bone()) {
			heat = dev.fluidgore.wound.BurntBone.tintInAir(charred);
		} else {
			int cookedTint = lerp(0xFFFFFF, material.cooked(), cooked);
			heat = charred <= 0.0F ? cookedTint : lerp(cookedTint, 0x2A201B, Math.min(1.0F, charred * 1.1F));
		}

		// Below freezing a pale bloom of frost over it, gone again as it warms (it does nothing for good).
		return temperature < 0.0F ? lerp(heat, FROST, Math.min(0.65F, -temperature / 50.0F)) : heat;
	}

	public void write(ByteBuf buf) {
		buf.writeFloat(moisture);
		buf.writeFloat(temperature);
		buf.writeFloat(cooked);
		buf.writeFloat(charred);
		buf.writeFloat(fuel);
		buf.writeFloat(fluid);
		buf.writeFloat(integrity);
		buf.writeBoolean(burning);
	}

	/**
	 * Its layers ({@link #cells}, {@link #wet}) behind their marker: written last of all in a record, so a game from
	 * before them reads everything else and leaves these.
	 */
	public void writeLayers(ByteBuf buf) {
		layers();
		buf.writeInt(LAYERS);
		for (int i = 0; i < cells.length; i++) {
			buf.writeFloat(cells[i]);
			buf.writeFloat(wet[i]);
		}
	}

	/** Reads what {@link #writeLayers} put down, if its marker is next; else the layers are laid evenly from the surface. */
	public void readLayers(ByteBuf buf) {
		if (buf.readableBytes() < 4 + cells.length * 8 || buf.getInt(buf.readerIndex()) != LAYERS) {
			return;
		}

		buf.readInt();
		for (int i = 0; i < cells.length; i++) {
			float cell = buf.readFloat();
			cells[i] = Float.isFinite(cell) ? Mth.clamp(cell, -50.0F, 1500.0F) : temperature;
			wet[i] = unit(buf.readFloat());
		}

		laidTemperature = temperature;
		laidMoisture = moisture;
	}

	/** Reads what {@link #write} put down; numbers that are not, or out of range, are kept in range. */
	public void read(ByteBuf buf) {
		moisture = unit(buf.readFloat());
		float t = buf.readFloat();
		temperature = Float.isFinite(t) ? Mth.clamp(t, -50.0F, 1500.0F) : AMBIENT;
		cooked = unit(buf.readFloat());
		charred = unit(buf.readFloat());
		fuel = unit(buf.readFloat());
		float f = buf.readFloat();
		fluid = Float.isFinite(f) ? Mth.clamp(f, 0.0F, 1.0F) : 0.0F;
		integrity = unit(buf.readFloat());
		burning = buf.readBoolean();
		// Laid evenly from these until the layers are read ({@link #readLayers}).
		laidTemperature = Float.NaN;
	}

	private static float unit(float f) {
		return Float.isFinite(f) ? Mth.clamp(f, 0.0F, 1.0F) : 0.0F;
	}

	static int lerp(int from, int to, float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		int r = Math.round(Mth.lerp(t, from >> 16 & 0xFF, to >> 16 & 0xFF));
		int g = Math.round(Mth.lerp(t, from >> 8 & 0xFF, to >> 8 & 0xFF));
		int b = Math.round(Mth.lerp(t, from & 0xFF, to & 0xFF));
		return r << 16 | g << 8 | b;
	}
}
