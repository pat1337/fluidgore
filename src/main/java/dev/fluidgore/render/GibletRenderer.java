package dev.fluidgore.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.fluidgore.anatomy.Anatomy;
import dev.fluidgore.dismember.Giblets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Draws giblets as small tumbling boxes, one batch per texture: the shared flesh texture tinted per tissue, and each
 * animal's own skin for pieces of hide. Camera-relative coordinates, like the rest of the gore.
 */
final class GibletRenderer {
	static final Identifier FLESH = Identifier.fromNamespaceAndPath("fluidgore", "textures/misc/flesh.png");
	private static final double MAX_DISTANCE_SQ = 64.0 * 64.0;
	/** Within this, a torn-out organ is drawn as the cubes it is made of; beyond, as its box. */
	private static final double SHAPE_DISTANCE_SQ = 32.0 * 32.0;
	/** Most organ cubes drawn in a frame (about four sheep's worth); the rest are drawn as their boxes. */
	private static final int SHAPE_CUBES_PER_FRAME = 1500;
	private static final int OVERLAY = OverlayTexture.NO_OVERLAY;
	/** Corner signs of a box, and the four corners of each face (outward winding) with the face normal axis. */
	private static final int[][] FACES = {
			{0, 1, 3, 2, 0, -1}, {4, 6, 7, 5, 0, 1},
			{0, 4, 5, 1, 1, -1}, {2, 3, 7, 6, 1, 1},
			{0, 2, 6, 4, 2, -1}, {1, 5, 7, 3, 2, 1}};
	private static final float[][] FACE_UV = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};

	private static final Quaternionf ROTATION = new Quaternionf();
	/** The piece being drawn sags to this share of its height, and spreads by this much each way. */
	private static float sagHeight = 1.0F;
	private static float sagWidth = 1.0F;
	private static final Vector3f[] CORNERS = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(),
			new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
	private static final Vector3f NORMAL = new Vector3f();
	private static final float[] HALF = new float[3];
	private static final Vector3f[] QUAD = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
	/** Organ cubes left to draw this frame. */
	private static int shapeBudget;

	private GibletRenderer() {
	}

	static void submit(Giblets g, SubmitNodeCollector collector, PoseStack poseStack, Vec3 cam, Frustum frustum, float partialTick) {
		int n = g.count();
		if (n == 0) {
			return;
		}

		List<@Nullable Identifier> textures = new ArrayList<>();
		textures.add(null);
		for (int i = 0; i < n; i++) {
			if (g.texture[i] != null && !textures.contains(g.texture[i])) {
				textures.add(g.texture[i]);
			}
		}

		shapeBudget = SHAPE_CUBES_PER_FRAME;
		for (Identifier texture : textures) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture == null ? FLESH : texture), (pose, buffer) -> {
				for (int i = 0; i < g.count(); i++) {
					if (Objects.equals(g.texture[i], texture)) {
						emit(g, i, pose, buffer, cam, frustum, partialTick);
					}
				}
			});
		}
	}

	private static void emit(Giblets g, int i, PoseStack.Pose pose, VertexConsumer buffer, Vec3 cam, Frustum frustum, float t) {
		double x = Mth.lerp(t, g.px[i], g.x[i]);
		double y = Mth.lerp(t, g.py[i], g.y[i]);
		double z = Mth.lerp(t, g.pz[i], g.z[i]);
		double reach = Math.max(0.2, Math.max(g.hx[i], Math.max(g.hy[i], g.hz[i])) * 1.75);
		double distanceSq = cam.distanceToSqr(x, y, z);
		if (distanceSq > MAX_DISTANCE_SQ || !frustum.isVisible(new AABB(x - reach, y - reach, z - reach, x + reach, y + reach, z + reach))) {
			return;
		}

		float scale = g.scale(i);
		if (scale <= 0.0F) {
			return;
		}

		ROTATION.rotationYXZ(Mth.lerp(t, g.pry[i], g.ry[i]), Mth.lerp(t, g.prx[i], g.rx[i]), 0.0F);
		// Sagging under its weight: lower and wider, the same volume (see PieceContacts).
		sagHeight = 1.0F - g.sag[i];
		sagWidth = 1.0F / (float) Math.sqrt(sagHeight);
		float sx = g.hx[i] * scale;
		float sy = g.hy[i] * scale;
		float sz = g.hz[i] * scale;
		float rx = (float) (x - cam.x);
		float ry = (float) (y - cam.y);
		float rz = (float) (z - cam.z);
		int color = 0xFF000000 | g.color[i];
		int light = g.light[i];
		float[] lumps = g.lumps[i];
		if (lumps != null) {
			lumps(g, i, lumps, sx, sy, sz, rx, ry, rz, light, pose, buffer);
			return;
		}

		Anatomy.Shape shape = g.shape[i];
		if (shape != null && distanceSq < SHAPE_DISTANCE_SQ && shapeBudget >= shape.cubes()) {
			shapeBudget -= shape.cubes();
			shaped(shape, sx, sy, sz, rx, ry, rz, color, light, pose, buffer);
			return;
		}

		for (int c = 0; c < 8; c++) {
			CORNERS[c].set((c & 4) != 0 ? sx : -sx, (c & 2) != 0 ? sy : -sy, (c & 1) != 0 ? sz : -sz);
			sagged(ROTATION.transform(CORNERS[c]));
		}

		for (int[] face : FACES) {
			NORMAL.set(0.0F).setComponent(face[4], face[5]);
			ROTATION.transform(NORMAL);
			for (int k = 0; k < 4; k++) {
				Vector3f p = CORNERS[face[k]];
				buffer.addVertex(pose, rx + p.x, ry + p.y, rz + p.z)
						.setColor(color)
						.setUv(g.u[i] + FACE_UV[k][0] * g.du[i], g.v[i] + FACE_UV[k][1] * g.dv[i])
						.setOverlay(OVERLAY)
						.setLight(light)
						.setNormal(pose, NORMAL.x, NORMAL.y, NORMAL.z);
			}
		}
	}

	/**
	 * A piece of dung as its lumps (see {@code Dung}), each box on the same window of the flesh texture. Fresh it is dark
	 * and wet; over a few minutes it dries to a paler, greyer crust.
	 */
	private static void lumps(Giblets g, int i, float[] boxes, float sx, float sy, float sz, float rx, float ry, float rz, int light, PoseStack.Pose pose,
			VertexConsumer buffer) {
		// Over a few minutes of game time, or half its time on the ground if that is shorter.
		float dry = Math.min(1.0F, g.age[i] / Math.max(1.0F, Math.min(g.life[i] * 0.5F, 3600.0F)));
		float wet = 1.0F - dry;
		int rgb = g.color[i];
		float r = rgb >> 16 & 0xFF;
		float gg = rgb >> 8 & 0xFF;
		float b = rgb & 0xFF;
		float grey = r * 0.3F + gg * 0.59F + b * 0.11F;
		// Wet: near black-brown. Dry: half its colour gone, towards a light grey-brown crust.
		// (The texture under it is pink flesh, so the blue is held down to keep it brown, not mauve.)
		float fr = r * 0.82F;
		float fg = gg * 0.74F;
		float fb = b * 0.42F;
		r = fr + ((grey + (r - grey) * 0.5F) * 1.3F + 10.0F - fr) * dry;
		gg = fg + ((grey + (gg - grey) * 0.5F) * 1.25F + 8.0F - fg) * dry;
		b = fb + ((grey + (b - grey) * 0.5F) * 1.15F + 4.0F - fb) * dry;
		int color = 0xFF000000 | Math.clamp((int) r, 0, 255) << 16 | Math.clamp((int) gg, 0, 255) << 8 | Math.clamp((int) b, 0, 255);
		// Wet, the faces that look up catch the sky: a small, cool glint, gone as it dries.
		float glint = 0.22F * wet * wet;
		int sheen = 0xFF000000 | Math.clamp((int) (r + (190.0F - r) * glint), 0, 255) << 16 | Math.clamp((int) (gg + (200.0F - gg) * glint), 0, 255) << 8
				| Math.clamp((int) (b + (215.0F - b) * glint), 0, 255);
		for (int o = 0; o + 5 < boxes.length; o += 6) {
			for (int c = 0; c < 8; c++) {
				float px = ((c & 4) != 0 ? boxes[o + 3] : boxes[o]) * sx;
				float py = ((c & 2) != 0 ? boxes[o + 4] : boxes[o + 1]) * sy;
				float pz = ((c & 1) != 0 ? boxes[o + 5] : boxes[o + 2]) * sz;
				sagged(ROTATION.transform(CORNERS[c].set(px, py, pz)));
			}

			for (int[] face : FACES) {
				NORMAL.set(0.0F).setComponent(face[4], face[5]);
				ROTATION.transform(NORMAL);
				int c = NORMAL.y > 0.5F ? sheen : color;
				for (int k = 0; k < 4; k++) {
					Vector3f p = CORNERS[face[k]];
					buffer.addVertex(pose, rx + p.x, ry + p.y, rz + p.z)
							.setColor(c)
							.setUv(g.u[i] + FACE_UV[k][0] * g.du[i], g.v[i] + FACE_UV[k][1] * g.dv[i])
							.setOverlay(OVERLAY)
							.setLight(light)
							.setNormal(pose, NORMAL.x, NORMAL.y, NORMAL.z);
				}
			}
		}
	}

	/** {@code v}, a point of the turned piece about its middle, lowered and spread as the piece sags. */
	private static Vector3f sagged(Vector3f v) {
		return v.mul(sagWidth, sagHeight, sagWidth);
	}

	/**
	 * A torn-out organ as the cubes it is made of, each on its own tissue's tile, in {@link #ROTATION} about its centre
	 * ({@code rx, ry, rz} from the camera), its box's half sides {@code sx, sy, sz}. Only the faces that show.
	 */
	private static void shaped(Anatomy.Shape shape, float sx, float sy, float sz, float rx, float ry, float rz, int color, int light, PoseStack.Pose pose,
			VertexConsumer buffer) {
		float[] half = HALF;
		half[0] = sx;
		half[1] = sy;
		half[2] = sz;
		for (int cube = 0; cube < shape.cubes(); cube++) {
			for (int a = 0; a < 3; a++) {
				for (int s = 0; s < 2; s++) {
					boolean max = s == 1;
					if (!shape.shows(cube, a, max)) {
						continue;
					}

					int b = (a + 1) % 3;
					int c = (a + 2) % 3;
					float d = shape.side(cube, a, max) * half[a];
					float b0 = shape.side(cube, b, false) * half[b];
					float b1 = shape.side(cube, b, true) * half[b];
					float c0 = shape.side(cube, c, false) * half[c];
					float c1 = shape.side(cube, c, true) * half[c];
					// Counter-clockwise seen from outside: b then c on the high side, c then b on the low.
					corner(QUAD[0], a, b, c, d, b0, c0);
					corner(QUAD[1], a, b, c, d, max ? b1 : b0, max ? c0 : c1);
					corner(QUAD[2], a, b, c, d, b1, c1);
					corner(QUAD[3], a, b, c, d, max ? b0 : b1, max ? c1 : c0);
					NORMAL.set(0.0F).setComponent(a, max ? 1.0F : -1.0F);
					ROTATION.transform(NORMAL);
					float u0 = shape.uv(cube, a, max, 0);
					float v0 = shape.uv(cube, a, max, 1);
					float u1 = shape.uv(cube, a, max, 2);
					float v1 = shape.uv(cube, a, max, 3);
					boolean along = shape.vAlongB(cube, a, max);
					for (int k = 0; k < 4; k++) {
						Vector3f p = sagged(ROTATION.transform(QUAD[k]));
						// Where the corner lies along b and c picks its texel corner: u along c and v along b, or the other way.
						boolean atB1 = k == 2 || k == (max ? 1 : 3);
						boolean atC1 = k == 2 || k == (max ? 3 : 1);
						float u = along ? (atC1 ? u1 : u0) : (atB1 ? u1 : u0);
						float v = along ? (atB1 ? v1 : v0) : (atC1 ? v1 : v0);
						buffer.addVertex(pose, rx + p.x, ry + p.y, rz + p.z)
								.setColor(color)
								.setUv(u, v)
								.setOverlay(OVERLAY)
								.setLight(light)
								.setNormal(pose, NORMAL.x, NORMAL.y, NORMAL.z);
					}
				}
			}
		}
	}

	private static void corner(Vector3f out, int a, int b, int c, float d, float pb, float pc) {
		out.setComponent(a, d).setComponent(b, pb).setComponent(c, pc);
	}
}
