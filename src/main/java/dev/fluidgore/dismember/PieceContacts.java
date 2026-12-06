package dev.fluidgore.dismember;

import dev.fluidgore.material.Material;
import dev.fluidgore.material.Stiffness;
import dev.fluidgore.material.Thermal;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Loose pieces touch each other. An organ thrown onto another stops on it, slides off it or settles into the heap, and
 * no two pieces pass through each other. Each piece is the box it is drawn in, turned to the world's axes; where two
 * overlap they are pushed apart along the axis they overlap least, each by the other's share of their weight (its
 * volume times its tissue's density), the speed they meet at is taken out of them but for what the softer of the two
 * gives back (by hand: no one has measured a loose piece of tissue bounce), and they rub as they slide, wet tissue on
 * wet hardly at all. A piece that came down onto another during the tick is set on top of it, however far into it or
 * through it the tick carried it: a falling scrap goes further in a tick than it is thick. A piece lying still is a
 * floor to the others: what lands on it stops on it and is at rest there, and only a piece that meets it hard knocks
 * it on.
 *
 * <p>Soft tissue sags as it lies: a scrap or a whole organ lying still is squeezed by its own weight and what lies on
 * it, over the ground it covers, as far as its tissue gives under that stress ({@link Stiffness}), lower and wider, its
 * bottom where it lay. Weight passes down the heap a piece a tick. A piece weighs what its animal's data sheet gives it
 * ({@link GorePart#kilograms}, {@link Giblets#kilograms}), or its box full of its tissue where no sheet does; under water
 * it bears down with that less the water it displaces.
 *
 * <p>In water and lava nothing rides on a piece that is afloat or sinking: one that came down on it would tip off, so
 * the two part sideways instead ({@link #aside}), and what sinks goes on down past what floats. Pieces that float
 * spread out side by side on the surface. A piece lying still on the bottom is a floor there as on land.
 *
 * <p>Pieces are found by a grid of half-block cells, each pair once, in the cell where their overlap begins. Run after
 * the pieces have moved, once a tick: what it finds lying on another piece rests there on the pieces' next tick.
 */
public final class PieceContacts {
	/** The grid's cell, blocks. */
	private static final double CELL = 0.5;
	/** At most this far a tick a pair is pushed apart, blocks: pieces made inside each other come apart, not fly apart. */
	private static final double MOST = 0.05;
	/** A piece this close above another, blocks, lies on it. */
	private static final double TOUCH = 0.01;
	/** A piece lying still that another meets this fast, blocks a tick, is knocked on. */
	private static final double KNOCK = 0.1;
	/**
	 * Slower than this, blocks a tick, two pieces meet without bouncing: one only pulled down onto another by a tick's
	 * fall (0.06) comes to rest on it instead of hopping. Set by hand.
	 */
	private static final double SETTLE = 0.1;
	/** At most this many pieces a cell, so a heap of thousands of scraps in one place stays cheap. */
	private static final int PER_CELL = 24;
	/** The share of the way to the sag its load gives that a piece goes each tick: set by hand. */
	private static final float CREEP = 0.1F;
	private static final double GRAVITY = 9.80665;
	/**
	 * Tissue sliding on tissue: wet, 0.024-0.028, and blotted dry, 0.179-0.200, the middle of each (rabbit pleura on
	 * pleura at 1.9 cm/s, Bodega et al. 2013, Table 1). A piece's surface is between the two as its water is.
	 */
	private static final double WET = (0.024 + 0.028) / 2.0;
	private static final double DRY = (0.179 + 0.200) / 2.0;

	private int n;
	private double[] x = new double[0];
	private double[] y = new double[0];
	private double[] z = new double[0];
	/** Its height as the tick began, so a piece that fell onto another and on into it or through it in one tick is caught. */
	private double[] oy = new double[0];
	/** The low corner of the room it took up this tick, and its top: where it was put in the grid. */
	private double[] lowX = new double[0];
	private double[] lowY = new double[0];
	private double[] lowZ = new double[0];
	private double[] highY = new double[0];
	private double[] vx = new double[0];
	private double[] vy = new double[0];
	private double[] vz = new double[0];
	/** Half its box along each world axis, blocks. */
	private double[] ex = new double[0];
	private double[] ey = new double[0];
	private double[] ez = new double[0];
	/** How far its box's middle is below the piece's own, blocks: a sagging organ's box is lower, its bottom where it lay. */
	private double[] lower = new double[0];
	/** One over its weight; 0 for a piece lying still or held, which only others move against. */
	private float[] inv = new float[0];
	private float[] bounce = new float[0];
	/** How wet it is, 0..1: its water all through, standing for its surface's. */
	private float[] wet = new float[0];
	/** Its weight, kg, and what of it bears down (less under water); what lay on it last tick, and what is found lying on it this one. */
	private float[] kg = new float[0];
	private float[] heft = new float[0];
	private float[] carried = new float[0];
	private float[] carry = new float[0];
	private Material[] made = new Material[0];
	private boolean[] lying = new boolean[0];
	/** In water or lava as it last moved. */
	private boolean[] liquid = new boolean[0];
	private GorePart[] part = new GorePart[0];
	private int[] gib = new int[0];
	/** The scraps found lying on a piece this tick, and those knocked on. */
	private boolean[] gibSupported = new boolean[0];
	private boolean[] woken = new boolean[0];
	/** Lying still, moved this tick out of another it lay inside; and stuck to a wall, so it is not. */
	private boolean[] shoved = new boolean[0];
	private boolean[] stuck = new boolean[0];
	/** How far it was pushed sideways this tick, all the pushes added up as they point, and their sizes added up. */
	private double[] sideX = new double[0];
	private double[] sideZ = new double[0];
	private double[] sideAll = new double[0];
	/** Lying on another piece this tick; and how far it is left above the nearest it lies over, if it lies on none. */
	private boolean[] touching = new boolean[0];
	private double[] drop = new double[0];
	private final Long2ObjectOpenHashMap<IntArrayList> cells = new Long2ObjectOpenHashMap<>();
	private final Vector3f axis = new Vector3f();

	void tick(List<GorePart> parts, Giblets giblets) {
		gather(parts, giblets, true);
		if (n < 2) {
			return;
		}

		for (IntArrayList list : cells.values()) {
			list.clear();
		}

		for (int i = 0; i < n; i++) {
			// Over its whole fall this tick.
			lowX[i] = x[i] - ex[i];
			// One lying still, as far below as it may have been left over another that sagged under it.
			lowY[i] = Math.min(y[i], oy[i]) - ey[i] - (lying[i] ? MOST : TOUCH);
			lowZ[i] = z[i] - ez[i];
			highY[i] = Math.max(y[i], oy[i]) + ey[i];
			int x0 = Mth.floor(lowX[i] / CELL);
			int x1 = Mth.floor((x[i] + ex[i]) / CELL);
			int y0 = Mth.floor(lowY[i] / CELL);
			int y1 = Mth.floor(highY[i] / CELL);
			int z0 = Mth.floor(lowZ[i] / CELL);
			int z1 = Mth.floor((z[i] + ez[i]) / CELL);
			for (int cx = x0; cx <= x1; cx++) {
				for (int cy = y0; cy <= y1; cy++) {
					for (int cz = z0; cz <= z1; cz++) {
						IntArrayList list = cells.computeIfAbsent(key(cx, cy, cz), k -> new IntArrayList());
						if (list.size() < PER_CELL) {
							list.add(i);
						}
					}
				}
			}
		}

		for (Long2ObjectMap.Entry<IntArrayList> e : cells.long2ObjectEntrySet()) {
			IntArrayList list = e.getValue();
			for (int s = 0; s < list.size(); s++) {
				for (int t = s + 1; t < list.size(); t++) {
					meet(list.getInt(s), list.getInt(t), e.getLongKey());
				}
			}
		}

		// One pushed sideways from both sides, the pushes undoing each other, is wedged between its neighbours: it comes
		// up out from between them instead, onto them.
		for (int i = 0; i < n; i++) {
			if (sideAll[i] > 1.0E-3 && !stuck[i] && Math.hypot(sideX[i], sideZ[i]) < 0.5 * sideAll[i]) {
				y[i] += MOST;
				vy[i] = Math.max(vy[i], 0.0);
				shoved[i] = true;
				wake(i);
			}
		}

		// What lay on a piece that has sagged away under it comes down onto it, unless something else holds it up.
		for (int i = 0; i < n; i++) {
			if (drop[i] < Double.MAX_VALUE && !touching[i]) {
				y[i] -= drop[i] - TOUCH / 2.0;
				shoved[i] = true;
				if (part[i] != null) {
					part[i].onPiece = true;
				} else {
					gibSupported[i] = true;
				}
			}
		}

		scatter(giblets);
		cells.long2ObjectEntrySet().removeIf(e -> e.getValue().isEmpty());
	}

	/**
	 * How deep the two loose pieces that overlap most go into each other, blocks, along the axis they overlap least (0 if
	 * none do): for the game test. Uses the boxes of the last tick. Two pieces both still moving in water or lava are left
	 * out: they part as they pass.
	 */
	public static double deepest(List<GorePart> parts, Giblets giblets) {
		return deepest(parts, giblets, null);
	}

	/** As {@link #deepest(List, Giblets)}, and what the two pieces are and how they lie, in {@code what[0]}. */
	public static double deepest(List<GorePart> parts, Giblets giblets, String @org.jspecify.annotations.Nullable [] what) {
		PieceContacts c = new PieceContacts();
		c.gather(parts, giblets, false);
		double worst = 0.0;
		for (int a = 0; a < c.n; a++) {
			for (int b = a + 1; b < c.n; b++) {
				if (c.liquid[a] && c.liquid[b] && !c.lying[a] && !c.lying[b]) {
					// Two pieces still sinking or drifting in water or lava pass and part sideways (see step): neither lies
					// in the other yet.
					continue;
				}

				double px = c.ex[a] + c.ex[b] - Math.abs(c.x[b] - c.x[a]);
				double py = c.ey[a] + c.ey[b] - Math.abs(c.y[b] - c.y[a]);
				double pz = c.ez[a] + c.ez[b] - Math.abs(c.z[b] - c.z[a]);
				if (px > 0.0 && py > 0.0 && pz > 0.0 && Math.min(px, Math.min(py, pz)) > worst) {
					worst = Math.min(px, Math.min(py, pz));
					if (what != null) {
						what[0] = String.format(java.util.Locale.ROOT, "%s and %s, overlapping %.3f across, %.3f up, %.3f along", c.name(a), c.name(b), px, py, pz);
					}
				}
			}
		}

		return worst;
	}

	/** Piece {@code i} for a test's report: what it is made of, its weight, where its box is and how it lies. */
	private String name(int i) {
		return String.format(java.util.Locale.ROOT, "%s %s %.3f kg at (%.2f, %.3f, %.2f) half (%.3f, %.3f, %.3f)%s%s%s%s", part[i] != null ? "part" : "scrap",
				made[i].name(), kg[i], x[i], y[i], z[i], ex[i], ey[i], ez[i], lying[i] ? " lying" : " moving", stuck[i] ? " stuck" : "", liquid[i] ? " in liquid" : "",
				part[i] != null && part[i].onPiece || part[i] == null && gibSupported[i] ? " on a piece" : "")
				+ (part[i] == null ? "" : String.format(java.util.Locale.ROOT, " [v (%.3f, %.3f, %.3f) resting %s for %d, landed %s, sag %.3f, spin %.3f, age %d, prevY %.3f]",
						part[i].vx, part[i].vy, part[i].vz, part[i].resting, part[i].restTicks, part[i].landed, part[i].sag, part[i].spinSpeed, part[i].age, part[i].prevY));
	}

	/** Pieces {@code a} and {@code b}, if they touch, in the cell where their overlap begins ({@code cell}). */
	private void meet(int a, int b, long cell) {
		if (inv[a] == 0.0F && inv[b] == 0.0F && !(lying[a] || lying[b])) {
			return;
		}

		double dx = x[b] - x[a];
		double dy = y[b] - y[a];
		double dz = z[b] - z[a];
		double px = ex[a] + ex[b] - Math.abs(dx);
		double py = ey[a] + ey[b] - Math.abs(dy);
		double pz = ez[a] + ez[b] - Math.abs(dz);
		// The heights each passed through this tick.
		if (px <= 0.0 || pz <= 0.0 || highY[a] < lowY[b] || highY[b] < lowY[a]) {
			return;
		}

		// Each pair once: in the cell where their boxes' overlap begins, as they were put in the grid (a push earlier in
		// this pass does not move the pair to another cell).
		double ox = Math.max(lowX[a], lowX[b]);
		double oy0 = Math.max(lowY[a], lowY[b]);
		double oz = Math.max(lowZ[a], lowZ[b]);
		if (key(Mth.floor(ox / CELL), Mth.floor(oy0 / CELL), Mth.floor(oz / CELL)) != cell) {
			return;
		}

		if ((liquid[a] || liquid[b]) && !lying[y[a] <= y[b] ? a : b]) {
			// In water or lava, and the lower of the two is not lying on the bottom: nothing rides on it.
			aside(a, b, px, py, pz, dx, dz);
			return;
		}

		if (lying[a] && lying[b]) {
			hover(a, b);
			hover(b, a);
		}

		// One that was above the other as the tick began and has come down onto it lands on it, however far into it or
		// through it the tick carried it, and lies on it.
		int top = landed(a, b) ? a : landed(b, a) ? b : -1;
		double nx = 0.0;
		double ny = 0.0;
		double nz = 0.0;
		double depth;
		if (top >= 0) {
			int under = top == a ? b : a;
			support(top, under);
			ny = top == b ? 1.0 : -1.0;
			// All the way out: it stops on it.
			depth = Math.max(0.0, y[under] + ey[under] - (y[top] - ey[top]));
		} else {
			if (py <= -TOUCH) {
				return;
			}

			// The one on top lies on the other, and weighs on it.
			if (py < Math.min(px, pz) + TOUCH) {
				if (dy > 0.0) {
					support(b, a);
				} else {
					support(a, b);
				}
			}

			if (py <= 0.0) {
				return;
			}

			// Apart along the axis they overlap least.
			if (py <= px && py <= pz) {
				ny = dy >= 0.0 ? 1.0 : -1.0;
				depth = py;
			} else if (px <= pz) {
				nx = dx >= 0.0 ? 1.0 : -1.0;
				depth = px;
			} else {
				nz = dz >= 0.0 ? 1.0 : -1.0;
				depth = pz;
			}

			depth = Math.min(depth, MOST);
		}

		// What lands on a piece stops on it: the one under is held by what it lies on, so the landing one takes all of the
		// push and the stop (unless it is the one lying still, and the one under it came up into it).
		float ia = top >= 0 && top != a && inv[top] > 0.0F ? 0.0F : inv[a];
		float ib = top >= 0 && top != b && inv[top] > 0.0F ? 0.0F : inv[b];
		float w = ia + ib;
		double vn = (vx[b] - vx[a]) * nx + (vy[b] - vy[a]) * ny + (vz[b] - vz[a]) * nz;
		if (w == 0.0F) {
			if (top < 0) {
				shove(a, b, nx, ny, nz, depth);
			}

			return;
		}

		// One lying still is knocked on by a piece that meets it hard; otherwise it stands as a floor.
		if (vn < -KNOCK) {
			wake(inv[a] == 0.0F ? a : -1);
			wake(inv[b] == 0.0F ? b : -1);
		}

		if (top < 0 && ny != 0.0) {
			// One over the other: the lower lies on what holds it (the ground, or the heap), so only the upper is lifted.
			shove(a, b, nx, ny, nz, depth);
		} else {
			double push = depth / w;
			x[a] -= nx * push * ia;
			y[a] -= ny * push * ia;
			z[a] -= nz * push * ia;
			x[b] += nx * push * ib;
			y[b] += ny * push * ib;
			z[b] += nz * push * ib;
			sideways(a, -nx * push * ia, -nz * push * ia);
			sideways(b, nx * push * ib, nz * push * ib);
		}

		if (vn >= 0.0) {
			return;
		}

		// The speed they meet at, but for what the softer gives back.
		double j = -(1.0 + (-vn > SETTLE ? Math.min(bounce[a], bounce[b]) : 0.0F)) * vn / w;
		vx[a] -= nx * j * ia;
		vy[a] -= ny * j * ia;
		vz[a] -= nz * j * ia;
		vx[b] += nx * j * ib;
		vy[b] += ny * j * ib;
		vz[b] += nz * j * ib;
		// They rub: the sliding between them is held back by friction, at most stopped.
		double rx = vx[b] - vx[a];
		double ry = vy[b] - vy[a];
		double rz = vz[b] - vz[a];
		double along = rx * nx + ry * ny + rz * nz;
		rx -= along * nx;
		ry -= along * ny;
		rz -= along * nz;
		double slide = Math.sqrt(rx * rx + ry * ry + rz * rz);
		if (slide > 1.0E-9) {
			double friction = DRY + (WET - DRY) * Math.min(wet[a], wet[b]);
			double jt = Math.min(friction * j, slide / w) / slide;
			vx[a] += rx * jt * ia;
			vy[a] += ry * jt * ia;
			vz[a] += rz * jt * ia;
			vx[b] -= rx * jt * ib;
			vy[b] -= ry * jt * ib;
			vz[b] -= rz * jt * ib;
		}
	}

	/**
	 * Two pieces inside each other in water or lava, the lower afloat or sinking: they part sideways, along the level
	 * axis they overlap least, each by the other's share of their weight, at most {@link #MOST} a tick, and the speed
	 * they close at along it is taken out of them. Neither holds the other up or down.
	 */
	private void aside(int a, int b, double px, double py, double pz, double dx, double dz) {
		float w = inv[a] + inv[b];
		if (py <= 0.0 || w == 0.0F) {
			return;
		}

		double nx = px <= pz ? dx >= 0.0 ? 1.0 : -1.0 : 0.0;
		double nz = px <= pz ? 0.0 : dz >= 0.0 ? 1.0 : -1.0;
		double push = Math.min(Math.min(px, pz), MOST) / w;
		x[a] -= nx * push * inv[a];
		z[a] -= nz * push * inv[a];
		x[b] += nx * push * inv[b];
		z[b] += nz * push * inv[b];
		double vn = (vx[b] - vx[a]) * nx + (vz[b] - vz[a]) * nz;
		if (vn < 0.0) {
			double j = -vn / w;
			vx[a] -= nx * j * inv[a];
			vz[a] -= nz * j * inv[a];
			vx[b] += nx * j * inv[b];
			vz[b] += nz * j * inv[b];
		}
	}

	/**
	 * Two pieces inside each other come apart a little each tick: one over the other, the upper is lifted out onto it,
	 * never the lower pushed down into what it lies on. Two lying still side by side (they came down together, or one
	 * turned into the other as it settled) slide apart, each by the other's share of their weight. One stuck to a wall
	 * stays.
	 */
	private void shove(int a, int b, double nx, double ny, double nz, double depth) {
		boolean holdA = stuck[a];
		boolean holdB = stuck[b];
		if (holdA && holdB) {
			return;
		}

		double shareA = ny != 0.0 ? (ny > 0.0 ? 0.0 : 1.0) : holdA ? 0.0 : holdB ? 1.0 : kg[b] / (kg[a] + kg[b]);
		double shareB = ny != 0.0 ? (ny > 0.0 ? 1.0 : 0.0) : 1.0 - shareA;
		if (holdA && shareA > 0.0 || holdB && shareB > 0.0) {
			return;
		}

		x[a] -= nx * depth * shareA;
		y[a] -= ny * depth * shareA;
		z[a] -= nz * depth * shareA;
		x[b] += nx * depth * shareB;
		y[b] += ny * depth * shareB;
		z[b] += nz * depth * shareB;
		shoved[a] |= shareA > 0.0;
		shoved[b] |= shareB > 0.0;
		sideways(a, -nx * depth * shareA, -nz * depth * shareA);
		sideways(b, nx * depth * shareB, nz * depth * shareB);
	}

	/** Notes that piece {@code i} was pushed ({@code dx}, {@code dz}) sideways this tick (see {@link #tick}). */
	private void sideways(int i, double dx, double dz) {
		sideX[i] += dx;
		sideZ[i] += dz;
		sideAll[i] += Math.abs(dx) + Math.abs(dz);
	}

	/** Lying still, {@code top} is a little above {@code under}, over it: it comes down onto it (see {@link #tick}). */
	private void hover(int top, int under) {
		double gap = y[top] - ey[top] - (y[under] + ey[under]);
		if (gap > TOUCH && gap <= MOST) {
			drop[top] = Math.min(drop[top], gap);
		}
	}

	/** True if piece {@code top}'s bottom was at or over {@code under}'s top as the tick began and is now down on it or below. */
	private boolean landed(int top, int under) {
		return oy[top] - ey[top] >= oy[under] + ey[under] - TOUCH && y[top] - ey[top] < y[under] + ey[under] + TOUCH;
	}

	/** Piece {@code top} lies on piece {@code under}: it may rest there, and its weight and its load bear on it. */
	private void support(int top, int under) {
		touching[top] = true;
		if (part[top] != null) {
			part[top].onPiece = true;
		} else {
			gibSupported[top] = true;
		}

		carry[under] += heft[top] + carried[top];
	}

	private void wake(int i) {
		if (i < 0 || !lying[i]) {
			return;
		}

		if (part[i] != null) {
			part[i].resting = false;
			part[i].restTicks = 0;
		} else {
			woken[i] = true;
		}
	}

	/** Every loose piece as a box, with its speed and weight; with {@code fresh}, the flags of the last tick cleared. */
	private void gather(List<GorePart> parts, Giblets g, boolean fresh) {
		int count = parts.size() + g.count();
		if (x.length < count) {
			int size = Math.max(count, x.length * 2);
			x = new double[size];
			y = new double[size];
			z = new double[size];
			oy = new double[size];
			lowX = new double[size];
			lowY = new double[size];
			lowZ = new double[size];
			highY = new double[size];
			vx = new double[size];
			vy = new double[size];
			vz = new double[size];
			ex = new double[size];
			ey = new double[size];
			ez = new double[size];
			lower = new double[size];
			inv = new float[size];
			bounce = new float[size];
			wet = new float[size];
			kg = new float[size];
			heft = new float[size];
			carried = new float[size];
			carry = new float[size];
			made = new Material[size];
			lying = new boolean[size];
			liquid = new boolean[size];
			part = new GorePart[size];
			gib = new int[size];
			gibSupported = new boolean[size];
			woken = new boolean[size];
			shoved = new boolean[size];
			stuck = new boolean[size];
			touching = new boolean[size];
			drop = new double[size];
			sideX = new double[size];
			sideZ = new double[size];
			sideAll = new double[size];
		}

		n = 0;
		for (GorePart p : parts) {
			if (fresh) {
				p.onPiece = false;
			}

			if (p.held) {
				if (fresh) {
					// Picked up, it is its own shape again.
					p.sag = 0.0F;
					p.carried = 0.0F;
				}

				continue;
			}

			int i = n++;
			part[i] = p;
			gib[i] = -1;
			ex[i] = ey[i] = ez[i] = 0.0;
			for (int k = 0; k < 3; k++) {
				axis.set(k == 0 ? p.halfExtents.x : 0.0F, k == 1 ? p.halfExtents.y : 0.0F, k == 2 ? p.halfExtents.z : 0.0F);
				p.rotation.transform(axis);
				ex[i] += Math.abs(axis.x);
				ey[i] += Math.abs(axis.y);
				ez[i] += Math.abs(axis.z);
			}

			// Sagging, lower and wider, its bottom where it lay.
			double spread = 1.0 / Math.sqrt(1.0 - p.sag);
			lower[i] = ey[i] * p.sag;
			ey[i] *= 1.0 - p.sag;
			ex[i] *= spread;
			ez[i] *= spread;
			x[i] = p.x;
			y[i] = p.y - lower[i];
			z[i] = p.z;
			oy[i] = p.prevY - lower[i];
			vx[i] = p.vx;
			vy[i] = p.vy;
			vz[i] = p.vz;
			// One that came to rest only this tick, landing, can still be moved: it may have come down through another.
			lying[i] = p.resting && p.y == p.prevY;
			liquid[i] = p.inLiquid;
			kg[i] = p.kilograms();
			heft[i] = kg[i] * (liquid[i] ? p.material().inWater() : 1.0F);
			inv[i] = lying[i] ? 0.0F : 1.0F / kg[i];
			carried[i] = p.carried;
			carry[i] = 0.0F;
			made[i] = p.material();
			bounce[i] = Thermal.restitution(p.material(), p.condition);
			wet[i] = p.condition.moisture;
			gibSupported[i] = false;
			woken[i] = false;
			shoved[i] = false;
			stuck[i] = false;
			touching[i] = false;
			drop[i] = Double.MAX_VALUE;
			sideX[i] = sideZ[i] = sideAll[i] = 0.0;
		}

		for (int k = 0; k < g.count(); k++) {
			if (fresh) {
				g.onPiece[k] = false;
			}

			if (g.age[k] >= g.life[k]) {
				continue;
			}

			int i = n++;
			part[i] = null;
			gib[i] = k;
			lower[i] = 0.0;
			x[i] = g.x[k];
			y[i] = g.y[k];
			z[i] = g.z[k];
			oy[i] = g.py[k];
			vx[i] = g.vx[k];
			vy[i] = g.vy[k];
			vz[i] = g.vz[k];
			// Tipped over by rx, then turned by ry.
			double tilt = Math.abs(Mth.sin(g.rx[k])) * g.hy[k] + Math.abs(Mth.cos(g.rx[k])) * g.hz[k];
			// Sagging, lower and wider.
			double spread = 1.0 / Math.sqrt(1.0 - g.sag[k]);
			ey[i] = g.bottom(k);
			ex[i] = (Math.abs(Mth.cos(g.ry[k])) * g.hx[k] + Math.abs(Mth.sin(g.ry[k])) * tilt) * spread;
			ez[i] = (Math.abs(Mth.sin(g.ry[k])) * g.hx[k] + Math.abs(Mth.cos(g.ry[k])) * tilt) * spread;
			boolean still = g.resting[k] && g.y[k] == g.py[k] || g.stuck[k] > 0;
			lying[i] = still;
			liquid[i] = g.inLiquid[k];
			kg[i] = g.kilograms(k);
			heft[i] = kg[i] * (liquid[i] ? g.material(k).inWater() : 1.0F);
			inv[i] = still ? 0.0F : 1.0F / kg[i];
			carried[i] = g.carried[k];
			carry[i] = 0.0F;
			made[i] = g.material(k);
			bounce[i] = Thermal.restitution(g.material(k), g.condition(k));
			wet[i] = g.condition(k).moisture;
			gibSupported[i] = false;
			woken[i] = false;
			shoved[i] = false;
			stuck[i] = g.stuck[k] > 0;
			touching[i] = false;
			drop[i] = Double.MAX_VALUE;
			sideX[i] = sideZ[i] = sideAll[i] = 0.0;
		}
	}

	/** The pieces' new places and speeds back to them, and the scraps found lying on a piece or knocked on. */
	private void scatter(Giblets g) {
		for (int i = 0; i < n; i++) {
			GorePart p = part[i];
			if (p != null) {
				if (inv[i] > 0.0F || shoved[i]) {
					p.x = x[i];
					p.y = y[i] + lower[i];
					p.z = z[i];
				}

				if (inv[i] > 0.0F) {
					p.vx = vx[i];
					p.vy = vy[i];
					p.vz = vz[i];
				}

				// A whole organ of soft tissue sags as a scrap does (below); a limb, with its bones in it, keeps its shape.
				p.carried = carry[i];
				float to = 0.0F;
				if ((p.resting || p.onPiece) && p.organ != null && Stiffness.soft(made[i])) {
					to = Stiffness.strain(made[i], (heft[i] / 2.0 + carry[i]) * GRAVITY / (4.0 * ex[i] * ez[i]));
				}

				p.sag += (to - p.sag) * CREEP;
				if (p.sag < 1.0E-5F) {
					p.sag = 0.0F;
				}

				continue;
			}

			int k = gib[i];
			if (inv[i] > 0.0F || shoved[i]) {
				g.x[k] = x[i];
				g.y[k] = y[i];
				g.z[k] = z[i];
			}

			if (inv[i] > 0.0F) {
				g.vx[k] = vx[i];
				g.vy[k] = vy[i];
				g.vz[k] = vz[i];
			}

			g.onPiece[k] = gibSupported[i];
			if (woken[i]) {
				g.resting[k] = false;
				g.stuck[k] = 0;
			}

			// It sags towards what its tissue gives under its own weight, about half of it bearing on its middle, and what
			// lies on it, over the ground it covers; it springs back once that is gone or it is moving.
			g.carried[k] = carry[i];
			float target = 0.0F;
			if ((g.resting[k] || g.onPiece[k]) && g.stuck[k] == 0 && Stiffness.soft(made[i])) {
				double stress = (heft[i] / 2.0 + carry[i]) * GRAVITY / (4.0 * ex[i] * ez[i]);
				target = Stiffness.strain(made[i], stress);
			}

			float was = g.sag[k];
			float now = was + (target - was) * CREEP;
			if (Math.abs(now - was) > 1.0E-5F) {
				// Its bottom stays where it lies.
				double full = g.bottom(k) / (1.0 - was);
				g.sag[k] = now;
				g.y[k] -= full * (now - was);
				g.py[k] -= full * (now - was);
			}
		}
	}

	private static long key(int x, int y, int z) {
		return ((long) x & 0x1FFFFF) << 42 | ((long) y & 0x1FFFFF) << 21 | (long) z & 0x1FFFFF;
	}
}
