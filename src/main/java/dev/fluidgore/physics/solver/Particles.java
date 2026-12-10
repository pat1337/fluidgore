package dev.fluidgore.physics.solver;

import java.util.Arrays;

/**
 * One solver for everything loose that is not a jointed body: giblets, bits of bone, feathers and wool, drops of
 * blood, and chains of them (a gut torn out stays a gut). It replaces the separate loops each of those had, each with
 * its own gravity and its own units, with one set of rules: the same units and method as the ragdoll ({@code Rig}).
 *
 * <p>Extended position-based dynamics in small steps (Macklin et al. 2019, "Small Steps in Physics Simulation"): each
 * tick is {@link #SUBSTEPS} steps, and each step moves every particle under gravity, its liquid and the air, then
 * moves it back out of the blocks and out of the others, and holds its links. Position-based because it is stable at
 * any step without tuning springs, and small steps because one pass each is then as stiff as many passes of a big
 * step, at a fraction of the work.
 *
 * <ul>
 * <li>Nothing tunnels: a particle's centre that crosses into a block in one step is put back on the face it crossed,
 * whatever its speed (up to {@link #MAX_SPEED}).
 * <li>Particles touch each other, through a spatial hash rebuilt every step (a counting sort, no allocation), so a heap
 * of giblets is a heap, not one point of overlapping meat.
 * <li>Liquids hold up and slow what is in them by how much of it is under: fat floats in water, flesh sinks slowly,
 * a whole carcass floats in lava.
 * <li>A particle that has stopped sleeps and costs nothing until something hits it hard or a blast reaches it.
 * <li>Deterministic: the same particles and the same terrain give the same result bit for bit on every machine, so
 * every screen sees one heap (as the shared dice already make the wounds the same).
 * </ul>
 *
 * <p>World units: blocks, seconds, gravity {@value #GRAVITY} (vanilla's 0.08 blocks per tick per tick), as in the ragdoll.
 * Particles are spheres of radius up to {@value #MAX_RADIUS} blocks.
 */
public final class Particles {
	public static final int SUBSTEPS = 8;
	public static final float TICK = 0.05F;
	public static final float H = TICK / SUBSTEPS;
	/** Vanilla's gravity for mobs: 0.08 blocks per tick per tick. */
	public static final float GRAVITY = 32.0F;
	/** Fastest anything moves, blocks per second: a blast cannot throw a giblet through a wall. */
	public static final float MAX_SPEED = 100.0F;
	/** Biggest particle: smaller than half a block, so it touches at most eight blocks. */
	public static final float MAX_RADIUS = 0.45F;
	/** Slower than this into a surface (blocks per second) and it does not bounce: it lands. */
	private static final float BOUNCE_SPEED = 3.0F;
	/**
	 * Slower than this, blocks per second, and touching something: it is coming to rest. Above what one step of gravity
	 * gives ({@code GRAVITY * H}, 0.2), or something resting on another could never count as still.
	 */
	private static final float SLEEP_SPEED = 0.3F;
	/** Steps at rest before it sleeps: a quarter of a second. */
	private static final int SLEEP_STEPS = 40;
	/** A sleeping particle hit faster than this wakes; slower, it holds like the ground. */
	private static final float WAKE_SPEED = 1.0F;
	/**
	 * Passes over the links in each step, sweeping one way then back: a chain of thirty links (a gut) needs them to hang
	 * at its length; loose particles have no links and pay nothing for this.
	 */
	private static final int LINK_PASSES = 4;
	/**
	 * How much heavier the lower of two touching particles counts, per block it is lower (Macklin et al. 2014's mass
	 * scaling): the one on top gives way, so the weight of a heap goes down through it to the floor in one pass instead
	 * of squashing its bottom layer. Only in contacts: links and falling are by true mass.
	 */
	private static final float STACKING = 10.0F;
	private static final float EPSILON = 1.0E-4F;

	private int count;
	private float[] px = new float[0], py = new float[0], pz = new float[0];
	private float[] ox = new float[0], oy = new float[0], oz = new float[0];
	private float[] vx = new float[0], vy = new float[0], vz = new float[0];
	private float[] w = new float[0], r = new float[0];
	private Material[] material = new Material[0];
	/** Steps it has been at rest; {@code >= SLEEP_STEPS} is asleep. */
	private int[] still = new int[0];
	private boolean[] touching = new boolean[0];
	/** The surface it touched this step, for its bounce: the sum of the push-out normals, and its speed into them. */
	private float[] nx = new float[0], ny = new float[0], nz = new float[0], into = new float[0];

	private int links;
	private int[] la = new int[0], lb = new int[0];
	private float[] rest = new float[0], compliance = new float[0];

	/**
	 * Long-range tethers (Kim et al. 2012): the pinned particle each linked one hangs from, and how far it is from it
	 * along the links. Rebuilt when links or pins change.
	 */
	private int[] anchor = new int[0];
	private float[] reach = new float[0];
	private boolean tethersStale;

	private int[] cellStart = new int[0];
	private int[] cellOf = new int[0];
	/** The grid cell each particle is in this step. */
	private int[] gx = new int[0], gy = new int[0], gz = new int[0];
	private float inverseCell = 1.0F / (2.0F * MAX_RADIUS);
	private int[] sorted = new int[0];
	private float cell = 2.0F * MAX_RADIUS;
	private int mask;

	/** The number of particles, awake or asleep. */
	public int count() {
		return count;
	}

	/**
	 * Adds a particle at {@code x, y, z} moving at {@code vx, vy, vz} (blocks per second), of radius {@code radius}
	 * blocks. Returns its index, which stays its own until {@link #clear}.
	 */
	public int add(float x, float y, float z, float vx, float vy, float vz, float radius, Material material) {
		if (!(radius > 0.0F) || radius > MAX_RADIUS) {
			throw new IllegalArgumentException("radius " + radius + " is outside (0, " + MAX_RADIUS + "]");
		}

		grow(count + 1);
		int i = count++;
		px[i] = ox[i] = x;
		py[i] = oy[i] = y;
		pz[i] = oz[i] = z;
		this.vx[i] = vx;
		this.vy[i] = vy;
		this.vz[i] = vz;
		r[i] = radius;
		// Mass in proportion only: the solver compares masses, never weighs anything.
		w[i] = 1.0F / (material.density() * radius * radius * radius);
		this.material[i] = material;
		still[i] = 0;
		return i;
	}

	/** Holds particle {@code i} where it is: a gut still attached to the body, a giblet pinned under an anvil. */
	public void pin(int i) {
		tethersStale = true;
		w[i] = 0.0F;
		vx[i] = vy[i] = vz[i] = 0.0F;
	}

	/**
	 * Links {@code a} and {@code b} at the distance they are now apart. {@code compliance} 0 is a rod; above it, it
	 * stretches (blocks per unit of force, so a gut is soft and a tendon is not).
	 */
	public int link(int a, int b, float compliance) {
		if (a == b || compliance < 0.0F) {
			throw new IllegalArgumentException("bad link " + a + "-" + b + " " + compliance);
		}

		if (links == la.length) {
			int n = Math.max(16, links * 2);
			la = Arrays.copyOf(la, n);
			lb = Arrays.copyOf(lb, n);
			rest = Arrays.copyOf(rest, n);
			this.compliance = Arrays.copyOf(this.compliance, n);
		}

		la[links] = a;
		lb[links] = b;
		rest[links] = distance(a, b);
		this.compliance[links] = compliance;
		tethersStale = true;
		return links++;
	}

	/**
	 * A blast at {@code x, y, z}: everything within {@code radius} blocks is thrown away from it at up to {@code speed}
	 * blocks per second, less with distance, and wakes.
	 */
	public void blast(float x, float y, float z, float radius, float speed) {
		for (int i = 0; i < count; i++) {
			if (w[i] == 0.0F) {
				continue;
			}

			float dx = px[i] - x, dy = py[i] - y, dz = pz[i] - z;
			float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d >= radius) {
				continue;
			}

			float s = speed * (1.0F - d / radius) / Math.max(d, EPSILON);
			vx[i] += dx * s;
			vy[i] += dy * s;
			vz[i] += dz * s;
			still[i] = 0;
		}
	}

	/** One game tick: {@link #SUBSTEPS} small steps. */
	public void tick(Terrain terrain) {
		boolean anyAwake = false;
		for (int i = 0; i < count && !anyAwake; i++) {
			anyAwake = w[i] != 0.0F && !asleep(i);
		}

		if (!anyAwake) {
			return; // A settled heap costs one look per particle a tick.
		}

		if (tethersStale) {
			buildTethers();
		}

		for (int s = 0; s < SUBSTEPS; s++) {
			step(terrain);
		}
	}

	private void step(Terrain terrain) {
		for (int i = 0; i < count; i++) {
			ox[i] = px[i];
			oy[i] = py[i];
			oz[i] = pz[i];
			touching[i] = false;
			nx[i] = ny[i] = nz[i] = into[i] = 0.0F;
			if (w[i] != 0.0F && !asleep(i)) {
				integrate(i, terrain);
			}
		}

		buildGrid();
		// The blocks first, so the particles settle against where they really are, then each other, then the blocks
		// again, so they win: a heap's weight can press a particle into another, never into the floor.
		for (int i = 0; i < count; i++) {
			if (w[i] != 0.0F && !asleep(i)) {
				collide(i, terrain);
			}
		}

		touchEachOther();
		for (int pass = 0; pass < LINK_PASSES && links > 0; pass++) {
			holdLinks((pass & 1) == 0);
		}

		if (links > 0) {
			tether();
		}

		for (int i = 0; i < count; i++) {
			if (w[i] != 0.0F && !asleep(i)) {
				collide(i, terrain);
			}
		}
		for (int i = 0; i < count; i++) {
			if (w[i] != 0.0F && !asleep(i)) {
				settle(i);
			}
		}
	}

	/** Forces: gravity, what the liquid holds up, the drag of the liquid and the air. Then it moves. */
	private void integrate(int i, Terrain terrain) {
		Material m = material[i];
		float under = 0.0F;
		int fluid = Fluids.NONE;
		int bx = floor(px[i]), by = floor(py[i]), bz = floor(pz[i]);
		int here = terrain.fluid(bx, by, bz);
		int below = here == Fluids.NONE ? terrain.fluid(bx, by - 1, bz) : Fluids.NONE;
		if (here != Fluids.NONE || below != Fluids.NONE) {
			fluid = here != Fluids.NONE ? here : below;
			int sy = here != Fluids.NONE ? by : by - 1;
			// Under a liquid block, the surface is higher than this block: all under.
			float surface = terrain.fluid(bx, sy + 1, bz) == fluid ? sy + 2.0F : sy + terrain.fluidHeight(bx, sy, bz);
			under = clamp((surface - (py[i] - r[i])) / (2.0F * r[i]), 0.0F, 1.0F);
		}

		float lift = under * Fluids.density(fluid) / m.density();
		vy[i] -= GRAVITY * (1.0F - lift) * H;
		// Implicit drag: stable however thick the liquid.
		float drag = 1.0F / (1.0F + (m.airDrag() * (1.0F - under) + Fluids.drag(fluid) * under) * H);
		vx[i] *= drag;
		vy[i] *= drag;
		vz[i] *= drag;
		float speed = (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i]);
		if (speed > MAX_SPEED) {
			float k = MAX_SPEED / speed;
			vx[i] *= k;
			vy[i] *= k;
			vz[i] *= k;
		}

		px[i] += vx[i] * H;
		py[i] += vy[i] * H;
		pz[i] += vz[i] * H;
	}

	/**
	 * Out of the blocks, after everything else in the step. A centre that went into a block is put back on the face it went in by (so a fast giblet stops
	 * on a floor and does not come out under it); then the sphere is pushed off every block it overlaps. Friction is
	 * taken here too, as movement along the surface the push allows (Müller et al.'s position-based friction).
	 */
	private void collide(int i, Terrain terrain) {
		int cx = floor(px[i]), cy = floor(py[i]), cz = floor(pz[i]);
		if (terrain.solid(cx, cy, cz)) {
			unbury(i, cx, cy, cz, terrain);
		}

		float radius = r[i];
		int x0 = floor(px[i] - radius), x1 = floor(px[i] + radius);
		int y0 = floor(py[i] - radius), y1 = floor(py[i] + radius);
		int z0 = floor(pz[i] - radius), z1 = floor(pz[i] + radius);
		for (int y = y0; y <= y1; y++) {
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					if (!terrain.solid(x, y, z)) {
						continue;
					}

					float qx = clamp(px[i], x, x + 1.0F), qy = clamp(py[i], y, y + 1.0F), qz = clamp(pz[i], z, z + 1.0F);
					float dx = px[i] - qx, dy = py[i] - qy, dz = pz[i] - qz;
					float d2 = dx * dx + dy * dy + dz * dz;
					// Zero only with the centre on the block's face or in it, which unbury has already dealt with.
					if (d2 >= radius * radius || d2 == 0.0F) {
						continue;
					}

					float d = (float) Math.sqrt(d2);
					push(i, dx / d, dy / d, dz / d, radius - d);
				}
			}
		}
	}

	/** The centre is inside block {@code x, y, z}: back out through the face it came in by, or the nearest open one. */
	private void unbury(int i, int x, int y, int z, Terrain terrain) {
		float dx = px[i] - ox[i], dy = py[i] - oy[i], dz = pz[i] - oz[i];
		// Where along this step's path it entered the block, per axis (slab test); the latest entry is the face.
		float best = -1.0F;
		int axis = -1;
		float[] d = {dx, dy, dz};
		float[] o = {ox[i], oy[i], oz[i]};
		int[] b = {x, y, z};
		for (int a = 0; a < 3; a++) {
			if (Math.abs(d[a]) < EPSILON) {
				continue;
			}

			float face = d[a] > 0.0F ? b[a] : b[a] + 1.0F;
			float t = (face - o[a]) / d[a];
			if (t >= 0.0F && t <= 1.0F && t > best && !solidBeside(terrain, x, y, z, a, d[a] > 0.0F ? -1 : 1)) {
				best = t;
				axis = a;
			}
		}

		if (axis < 0) {
			// Started inside (spawned in a wall, or the block appeared): out by the nearest face with air beyond it.
			float least = Float.MAX_VALUE;
			int sign = 1;
			float[] p = {px[i], py[i], pz[i]};
			for (int a = 0; a < 3; a++) {
				for (int side = -1; side <= 1; side += 2) {
					float depth = side < 0 ? p[a] - b[a] : b[a] + 1.0F - p[a];
					if (depth < least && !solidBeside(terrain, x, y, z, a, side)) {
						least = depth;
						axis = a;
						sign = side;
					}
				}
			}

			if (axis < 0) {
				return; // Walled in on all six sides: leave it, the blocks will draw over it.
			}

			float face = sign < 0 ? b[axis] - EPSILON : b[axis] + 1.0F + EPSILON;
			set(i, axis, face);
			return;
		}

		set(i, axis, d[axis] > 0.0F ? b[axis] - EPSILON : b[axis] + 1.0F + EPSILON);
	}

	private static boolean solidBeside(Terrain terrain, int x, int y, int z, int axis, int side) {
		return terrain.solid(x + (axis == 0 ? side : 0), y + (axis == 1 ? side : 0), z + (axis == 2 ? side : 0));
	}

	private void set(int i, int axis, float value) {
		if (axis == 0) {
			px[i] = value;
		} else if (axis == 1) {
			py[i] = value;
		} else {
			pz[i] = value;
		}
	}

	/** Pushes {@code i} {@code depth} along the unit normal, with friction against the surface, and notes the contact. */
	private void push(int i, float nx, float ny, float nz, float depth) {
		if (!touching[i] || into[i] == 0.0F) {
			// Its speed into the surface before anything stopped it: what it bounces with.
			this.into[i] = Math.min(0.0F, vx[i] * nx + vy[i] * ny + vz[i] * nz);
		}

		px[i] += nx * depth;
		py[i] += ny * depth;
		pz[i] += nz * depth;
		this.nx[i] += nx;
		this.ny[i] += ny;
		this.nz[i] += nz;
		touching[i] = true;
		friction(i, nx, ny, nz, depth);
	}

	/**
	 * Takes away movement along a block's surface of normal {@code n} this step: all of it when it is small against how
	 * hard it is pressed ({@code depth}, static friction), otherwise that much of it.
	 */
	private void friction(int i, float nx, float ny, float nz, float depth) {
		float mu = material[i].friction();
		float mx = px[i] - ox[i], my = py[i] - oy[i], mz = pz[i] - oz[i];
		float along = mx * nx + my * ny + mz * nz;
		float tx = mx - along * nx, ty = my - along * ny, tz = mz - along * nz;
		float slide = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
		if (slide < EPSILON) {
			return;
		}

		float take = material[i].stick() ? 1.0F : Math.min(1.0F, mu * depth / slide);
		px[i] -= tx * take;
		py[i] -= ty * take;
		pz[i] -= tz * take;
	}

	/** Spatial hash over the particles' positions this step: a counting sort into cells of two of the biggest diameters. */
	private void buildGrid() {
		int size = Integer.highestOneBit(Math.max(16, count * 2) - 1) << 1;
		if (cellStart.length != size + 1) {
			cellStart = new int[size + 1];
		} else {
			Arrays.fill(cellStart, 0);
		}

		mask = size - 1;
		float biggest = 0.0F;
		for (int i = 0; i < count; i++) {
			biggest = Math.max(biggest, r[i]);
		}

		// Two diameters a cell: a neighbour is then in one of 8 cells, not 27 (see touchEachOther).
		cell = Math.max(4.0F * biggest, 0.1F);
		inverseCell = 1.0F / cell;
		for (int i = 0; i < count; i++) {
			gx[i] = floor(px[i] * inverseCell);
			gy[i] = floor(py[i] * inverseCell);
			gz[i] = floor(pz[i] * inverseCell);
			int h = hash(gx[i], gy[i], gz[i]);
			cellOf[i] = h;
			cellStart[h + 1]++;
		}

		for (int c = 0; c < size; c++) {
			cellStart[c + 1] += cellStart[c];
		}

		int[] fill = Arrays.copyOf(cellStart, size);
		for (int i = 0; i < count; i++) {
			sorted[fill[cellOf[i]]++] = i;
		}
	}

	private int hash(int x, int y, int z) {
		return (x * 73856093 ^ y * 19349663 ^ z * 83492791) & mask;
	}

	/**
	 * Every pair closer than their radii is pushed apart by their masses, with friction between them. A cell is two
	 * diameters across, so anything touching a particle lies in its own cell or the next one on the side of each axis
	 * it is nearer: 8 cells to look in, not 27 (which cost three times as long, nearly all of it in the looking).
	 *
	 * <p>Looked for from the moving particles only, so a sleeping heap costs nothing here: a pair of two moving ones
	 * once ({@code j > i}), a moving one and a sleeper from the moving side. Only from the cell {@code j} really lies in,
	 * as two cells can share a hash bucket.
	 */
	private void touchEachOther() {
		for (int i = 0; i < count; i++) {
			if (w[i] == 0.0F || asleep(i)) {
				continue;
			}

			int sx = px[i] * inverseCell - gx[i] < 0.5F ? -1 : 1;
			int sy = py[i] * inverseCell - gy[i] < 0.5F ? -1 : 1;
			int sz = pz[i] * inverseCell - gz[i] < 0.5F ? -1 : 1;
			for (int n = 0; n < 8; n++) {
				int cx = gx[i] + ((n & 1) != 0 ? sx : 0);
				int cy = gy[i] + ((n & 2) != 0 ? sy : 0);
				int cz = gz[i] + ((n & 4) != 0 ? sz : 0);
				int h = hash(cx, cy, cz);
				for (int k = cellStart[h], end = cellStart[h + 1]; k < end; k++) {
					int j = sorted[k];
					if (j != i && (j > i || w[j] == 0.0F || asleep(j)) && gx[j] == cx && gy[j] == cy && gz[j] == cz) {
						pair(i, j);
					}
				}
			}
		}
	}

	private void pair(int i, int j) {
		float dx = px[i] - px[j], dy = py[i] - py[j], dz = pz[i] - pz[j];
		float reach = r[i] + r[j];
		float d2 = dx * dx + dy * dy + dz * dz;
		if (d2 >= reach * reach || d2 < EPSILON * EPSILON) {
			return;
		}

		boolean sleepsI = asleep(i), sleepsJ = asleep(j);
		if (sleepsI && sleepsJ) {
			return;
		}

		// A sleeper holds like the ground unless it is hit hard: by how fast the other is really moving, not by how far
		// the heap's settling pushed it this step (that kept a pressed heap waking itself forever).
		if (sleepsI && speed(j) > WAKE_SPEED) {
			still[i] = 0;
			sleepsI = false;
		}
		if (sleepsJ && speed(i) > WAKE_SPEED) {
			still[j] = 0;
			sleepsJ = false;
		}

		float wi = sleepsI ? 0.0F : w[i], wj = sleepsJ ? 0.0F : w[j];
		float lower = (float) Math.exp(-STACKING * Math.abs(py[i] - py[j]));
		if (py[i] < py[j]) {
			wi *= lower;
		} else {
			wj *= lower;
		}

		float sum = wi + wj;
		if (sum == 0.0F) {
			return;
		}

		float d = (float) Math.sqrt(d2);
		float ux = dx / d, uy = dy / d, uz = dz / d;
		float depth = reach - d;
		float ki = depth * wi / sum, kj = depth * wj / sum;
		px[i] += ux * ki;
		py[i] += uy * ki;
		pz[i] += uz * ki;
		px[j] -= ux * kj;
		py[j] -= uy * kj;
		pz[j] -= uz * kj;
		touching[i] = touching[j] = true;
		pairFriction(i, j, ux, uy, uz, depth, wi / sum, wj / sum);
		if (wi != 0.0F) {
			// Resting on another particle counts as ground for its bounce when it is underneath.
			if (uy > 0.5F) {
				nx[i] += ux;
				ny[i] += uy;
				nz[i] += uz;
			}
		}
		if (wj != 0.0F) {
			if (uy < -0.5F) {
				nx[j] -= ux;
				ny[j] -= uy;
				nz[j] -= uz;
			}
		}
	}

	/**
	 * Friction between two particles: what they slid past each other this step along their contact, taken away (all of
	 * it if small against how hard they press, static friction), shared by their masses. Their own motion together, a
	 * heap falling as one or a gut swinging, is not touched.
	 */
	private void pairFriction(int i, int j, float ux, float uy, float uz, float depth, float shareI, float shareJ) {
		float rx = px[i] - ox[i] - (px[j] - ox[j]), ry = py[i] - oy[i] - (py[j] - oy[j]), rz = pz[i] - oz[i] - (pz[j] - oz[j]);
		float along = rx * ux + ry * uy + rz * uz;
		float tx = rx - along * ux, ty = ry - along * uy, tz = rz - along * uz;
		float slide = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
		if (slide < EPSILON) {
			return;
		}

		float mu = 0.5F * (material[i].friction() + material[j].friction());
		float take = material[i].stick() || material[j].stick() ? 1.0F : Math.min(1.0F, mu * depth / slide);
		px[i] -= tx * take * shareI;
		py[i] -= ty * take * shareI;
		pz[i] -= tz * take * shareI;
		px[j] += tx * take * shareJ;
		py[j] += ty * take * shareJ;
		pz[j] += tz * take * shareJ;
	}

	/** How fast {@code i} is moving, blocks per second: the velocity it came into this step with. */
	private float speed(int i) {
		return (float) Math.sqrt(vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i]);
	}

	/**
	 * Each link back to its length, softened by its compliance: one XPBD pass, {@code forward} through the links or back
	 * (sweeping both ways carries a correction down a chain in one pair of passes, not thirty).
	 */
	private void holdLinks(boolean forward) {
		float soften = 1.0F / (H * H);
		for (int n = 0; n < links; n++) {
			int k = forward ? n : links - 1 - n;
			int a = la[k], b = lb[k];
			float wa = asleep(a) ? 0.0F : w[a], wb = asleep(b) ? 0.0F : w[b];
			float dx = px[a] - px[b], dy = py[a] - py[b], dz = pz[a] - pz[b];
			float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			float sum = wa + wb + compliance[k] * soften;
			if (d < EPSILON || sum == 0.0F) {
				continue;
			}

			float lambda = -(d - rest[k]) / sum;
			float ux = dx / d, uy = dy / d, uz = dz / d;
			px[a] += ux * lambda * wa;
			py[a] += uy * lambda * wa;
			pz[a] += uz * lambda * wa;
			px[b] -= ux * lambda * wb;
			py[b] -= uy * lambda * wb;
			pz[b] -= uz * lambda * wb;
			// A pull from a moving neighbour wakes a sleeper.
			if (Math.abs(d - rest[k]) > 0.01F * rest[k] + EPSILON) {
				still[a] = 0;
				still[b] = 0;
			}
		}
	}

	/**
	 * For every particle linked (however far down a chain) to a pinned one: the nearest such pin along the links, and
	 * the length of the links to it. A gut torn loose has none and moves freely; one still attached hangs from it.
	 */
	private void buildTethers() {
		Arrays.fill(anchor, 0, count, -1);
		Arrays.fill(reach, 0, count, Float.MAX_VALUE);
		for (int i = 0; i < count; i++) {
			if (w[i] == 0.0F) {
				anchor[i] = i;
				reach[i] = 0.0F;
			}
		}

		// Relax along the links until nothing gets nearer (Bellman-Ford): a few passes for a chain, in link order, so
		// the same links always give the same tethers.
		for (boolean changed = true; changed; ) {
			changed = false;
			for (int k = 0; k < links; k++) {
				int a = la[k], b = lb[k];
				if (anchor[a] >= 0 && reach[a] + rest[k] < reach[b]) {
					anchor[b] = anchor[a];
					reach[b] = reach[a] + rest[k];
					changed = true;
				}
				if (anchor[b] >= 0 && reach[b] + rest[k] < reach[a]) {
					anchor[a] = anchor[b];
					reach[a] = reach[b] + rest[k];
					changed = true;
				}
			}
		}

		tethersStale = false;
	}

	/**
	 * No particle further from the pin it hangs from than its links reach: pulled straight back to that distance. This
	 * alone holds a long chain at its length under its own weight, which passes over the links cannot do in a step
	 * (they leave a thirty-link gut a fifth longer).
	 */
	private void tether() {
		for (int i = 0; i < count; i++) {
			int a = anchor[i];
			if (a < 0 || a == i || w[i] == 0.0F || asleep(i)) {
				continue;
			}

			float dx = px[i] - px[a], dy = py[i] - py[a], dz = pz[i] - pz[a];
			float d2 = dx * dx + dy * dy + dz * dz;
			float most = reach[i];
			if (d2 > most * most) {
				float k = most / (float) Math.sqrt(d2);
				px[i] = px[a] + dx * k;
				py[i] = py[a] + dy * k;
				pz[i] = pz[a] + dz * k;
			}
		}
	}

	/** Velocity from where the step put it; then the bounce off what it hit, and whether it is coming to rest. */
	private void settle(int i) {
		vx[i] = (px[i] - ox[i]) / H;
		vy[i] = (py[i] - oy[i]) / H;
		vz[i] = (pz[i] - oz[i]) / H;
		float n2 = nx[i] * nx[i] + ny[i] * ny[i] + nz[i] * nz[i];
		if (touching[i] && n2 > EPSILON) {
			float n = (float) Math.sqrt(n2);
			float ux = nx[i] / n, uy = ny[i] / n, uz = nz[i] / n;
			Material m = material[i];
			if (m.stick()) {
				vx[i] = vy[i] = vz[i] = 0.0F;
			} else {
				float vn = vx[i] * ux + vy[i] * uy + vz[i] * uz;
				// Off the surface at the share of its speed into it its material keeps, if it hit hard enough to bounce;
				// otherwise not at all. Never at the speed being pushed out of the block gave it (a position fix is not
				// a kick: that would send a dead giblet flying back off a wall).
				float out = -into[i] > BOUNCE_SPEED ? -into[i] * m.bounce() : 0.0F;
				float change = out - vn;
				vx[i] += ux * change;
				vy[i] += uy * change;
				vz[i] += uz * change;
			}
		}

		float speed2 = vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i];
		still[i] = touching[i] && speed2 < SLEEP_SPEED * SLEEP_SPEED ? still[i] + 1 : 0;
		if (asleep(i)) {
			vx[i] = vy[i] = vz[i] = 0.0F;
		}
	}

	public boolean asleep(int i) {
		return still[i] >= SLEEP_STEPS;
	}

	/** Wakes everything: the blocks changed (one was broken under a heap). */
	public void wakeAll() {
		Arrays.fill(still, 0, count, 0);
	}

	public float x(int i) {
		return px[i];
	}

	public float y(int i) {
		return py[i];
	}

	public float z(int i) {
		return pz[i];
	}

	public float vx(int i) {
		return vx[i];
	}

	public float vy(int i) {
		return vy[i];
	}

	public float vz(int i) {
		return vz[i];
	}

	public float radius(int i) {
		return r[i];
	}

	public Material material(int i) {
		return material[i];
	}

	public float distance(int a, int b) {
		float dx = px[a] - px[b], dy = py[a] - py[b], dz = pz[a] - pz[b];
		return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Drops every particle and link, keeping the arrays for the next. */
	public void clear() {
		count = 0;
		links = 0;
		tethersStale = true;
	}

	private void grow(int n) {
		if (n <= px.length) {
			return;
		}

		int c = Math.max(64, Integer.highestOneBit(n - 1) << 1);
		px = Arrays.copyOf(px, c);
		py = Arrays.copyOf(py, c);
		pz = Arrays.copyOf(pz, c);
		ox = Arrays.copyOf(ox, c);
		oy = Arrays.copyOf(oy, c);
		oz = Arrays.copyOf(oz, c);
		vx = Arrays.copyOf(vx, c);
		vy = Arrays.copyOf(vy, c);
		vz = Arrays.copyOf(vz, c);
		w = Arrays.copyOf(w, c);
		r = Arrays.copyOf(r, c);
		material = Arrays.copyOf(material, c);
		still = Arrays.copyOf(still, c);
		touching = Arrays.copyOf(touching, c);
		nx = Arrays.copyOf(nx, c);
		ny = Arrays.copyOf(ny, c);
		nz = Arrays.copyOf(nz, c);
		into = Arrays.copyOf(into, c);
		cellOf = Arrays.copyOf(cellOf, c);
		anchor = Arrays.copyOf(anchor, c);
		reach = Arrays.copyOf(reach, c);
		gx = Arrays.copyOf(gx, c);
		gy = Arrays.copyOf(gy, c);
		gz = Arrays.copyOf(gz, c);
		sorted = Arrays.copyOf(sorted, c);
	}

	private static int floor(float v) {
		int i = (int) v;
		return v < i ? i - 1 : i;
	}

	private static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : v > hi ? hi : v;
	}
}
