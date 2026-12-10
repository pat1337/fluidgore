import dev.fluidgore.physics.solver.Fluids;
import dev.fluidgore.physics.solver.Material;
import dev.fluidgore.physics.solver.Particles;
import dev.fluidgore.physics.solver.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Checks the particle solver ({@code dev.fluidgore.physics.solver}) with no game running: it has no Minecraft types, so
 * plain {@code javac} builds it. From the project root:
 * <pre>
 * javac -d build/solver-check src/main/java/dev/fluidgore/physics/solver/*.java tools/SolverCheck.java
 * java -cp build/solver-check SolverCheck
 * </pre>
 * Every check prints what it measured; the last line says how many passed. Exits 1 if any failed.
 */
public final class SolverCheck {
	private static final List<String> FAILED = new ArrayList<>();
	private static int passed;

	public static void main(String[] args) {
		run("free fall", SolverCheck::freeFall);
		run("lands and sleeps", SolverCheck::landsAndSleeps);
		run("no tunnelling", SolverCheck::noTunnelling);
		run("bone bounces, flesh thuds", SolverCheck::bounce);
		run("a heap of giblets", SolverCheck::heap);
		run("floating and sinking", SolverCheck::buoyancy);
		run("a gut hangs from the body", SolverCheck::gut);
		run("a blast throws a heap", SolverCheck::blast);
		run("deterministic", SolverCheck::deterministic);
		run("speed", SolverCheck::speed);
		System.out.println();
		System.out.println(passed + " passed, " + FAILED.size() + " failed" + (FAILED.isEmpty() ? "" : ": " + FAILED));
		System.exit(FAILED.isEmpty() ? 0 : 1);
	}

	// ---- the checks ------------------------------------------------------------------------------------------------

	/** One second of fall with no air: half g t squared, within the error small steps allow. */
	static void freeFall(List<String> out) {
		Particles p = new Particles();
		p.add(0.5F, 100.0F, 0.5F, 0, 0, 0, 0.1F, new Material(1.0F, 0.0F, 0.5F, 0.0F, false));
		for (int t = 0; t < 20; t++) {
			p.tick(Terrain.EMPTY);
		}

		float fell = 100.0F - p.y(0);
		out.add(f("fell %.3f blocks in 1 s (exact %.1f), speed %.2f (exact %.1f)", fell, 16.0, -p.vy(0), 32.0));
		check(Math.abs(fell - 16.0F) < 0.15F, "fell " + fell);
		check(Math.abs(-p.vy(0) - 32.0F) < 0.1F, "speed " + p.vy(0));
	}

	/** Dropped on a floor: it ends on it, still, and asleep. */
	static void landsAndSleeps(List<String> out) {
		Particles p = new Particles();
		p.add(0.5F, 5.0F, 0.5F, 2.0F, 0, 0, 0.1F, Material.FLESH);
		Terrain floor = (x, y, z) -> y < 0;
		int ticks = ticksUntil(p, floor, 200, () -> p.asleep(0));
		out.add(f("asleep after %d ticks at y %.4f (floor + radius = 0.1000), slid %.2f blocks", ticks, p.y(0), p.x(0) - 0.5F));
		check(ticks < 200, "never slept");
		check(Math.abs(p.y(0) - 0.1F) < 0.005F, "rests at " + p.y(0));
	}

	/** Thrown at the fastest speed at a floor and a wall one block thick: it stops on the near side of both. */
	static void noTunnelling(List<String> out) {
		Terrain slab = (x, y, z) -> y == 0 || x == 3 && y >= 1 && y <= 3;
		Particles p = new Particles();
		// No bounce, so where it ends a tick is where it stopped (a bone would be on its way back up).
		Material dead = new Material(1.9F, 0.0F, 0.5F, 0.0F, false);
		p.add(0.5F, 3.0F, 0.5F, 0, -Particles.MAX_SPEED, 0, 0.05F, dead);
		p.add(0.5F, 2.5F, 2.5F, Particles.MAX_SPEED, 0, 0, 0.05F, dead);
		float lowest = Float.MAX_VALUE, furthest = -Float.MAX_VALUE;
		for (int t = 0; t < 40; t++) {
			p.tick(slab);
			lowest = Math.min(lowest, p.y(0));
			furthest = Math.max(furthest, p.x(1));
		}

		out.add(f("down at %.0f b/s: lowest y %.4f (floor top 1.0); sideways: furthest x %.4f (wall face 3.0)", Particles.MAX_SPEED, lowest, furthest));
		check(lowest >= 1.0F && lowest < 1.1F, "went into the floor or stopped short of it: " + lowest);
		check(furthest <= 3.0F && furthest > 2.9F, "went into the wall or stopped short of it: " + furthest);
	}

	/** From four blocks up, bone comes back up off the floor, and higher than flesh does. */
	static void bounce(List<String> out) {
		Terrain floor = (x, y, z) -> y < 0;
		float[] peak = new float[2];
		Material[] kinds = {Material.BONE, Material.FLESH};
		for (int k = 0; k < 2; k++) {
			Particles p = new Particles();
			p.add(0.5F, 4.0F, 0.5F, 0, 0, 0, 0.1F, kinds[k]);
			boolean landed = false;
			for (int t = 0; t < 60; t++) {
				p.tick(floor);
				landed |= p.y(0) < 0.15F;
				if (landed) {
					peak[k] = Math.max(peak[k], p.y(0) - 0.1F);
				}
			}
		}

		out.add(f("rebound height: bone %.3f, flesh %.3f blocks", peak[0], peak[1]));
		check(peak[0] > 0.2F, "bone barely bounced: " + peak[0]);
		check(peak[1] < peak[0] * 0.5F, "flesh bounced like bone: " + peak[1]);
	}

	/** 400 giblets poured into a two-by-two pit pile up, hardly overlap, and all go to sleep within five seconds. */
	static void heap(List<String> out) {
		Particles p = pouredHeap(400);
		Terrain pit = pit(2);
		int ticks = ticksUntil(p, pit, 600, () -> asleepCount(p) == p.count());
		float worst = worstOverlap(p), top = 0.0F;
		for (int i = 0; i < p.count(); i++) {
			top = Math.max(top, p.y(i));
		}

		out.add(f("%d of %d asleep after %d ticks; heap %.2f blocks high; worst overlap %.1f%% of a radius", asleepCount(p), p.count(), ticks,
				top, worst * 100));
		check(ticks <= 100, "took " + ticks + " ticks to settle");
		check(worst < 0.15F, "overlap " + worst);
		check(top > 0.5F && top < 3.0F, "heap height " + top);
	}

	/** In a water pool three blocks deep fat floats up and bone sinks; in lava, flesh floats about half under. */
	static void buoyancy(List<String> out) {
		Terrain water = pool(Fluids.WATER), lava = pool(Fluids.LAVA);
		Particles p = new Particles();
		int fat = p.add(0.5F, 0.2F, 0.5F, 0, 0, 0, 0.1F, Material.FAT);
		int bone = p.add(1.5F, 2.5F, 1.5F, 0, 0, 0, 0.1F, Material.BONE);
		int flesh = p.add(2.5F, 2.5F, 2.5F, 0, 0, 0, 0.1F, Material.FLESH);
		for (int t = 0; t < 400; t++) {
			p.tick(water);
		}

		Particles q = new Particles();
		int inLava = q.add(0.5F, 4.0F, 0.5F, 0, 0, 0, 0.1F, Material.FLESH);
		for (int t = 0; t < 400; t++) {
			q.tick(lava);
		}

		out.add(f("water (surface y 3): fat at %.3f, bone at %.3f, flesh at %.3f; lava: flesh at %.3f", p.y(fat), p.y(bone), p.y(flesh), q.y(inLava)));
		check(Math.abs(p.y(fat) - 3.0F) < 0.12F, "fat did not float: " + p.y(fat));
		check(p.y(bone) < 0.11F, "bone did not sink: " + p.y(bone));
		check(p.y(flesh) < 0.11F, "flesh did not sink: " + p.y(flesh));
		check(Math.abs(q.y(inLava) - 3.0F) < 0.12F, "flesh did not float on lava: " + q.y(inLava));
	}

	/** Thirty links of gut, one end held at the body: it swings down and hangs at its own length, unstretched. */
	static void gut(List<String> out) {
		Particles p = new Particles();
		int n = 30;
		float spacing = 0.08F;
		for (int i = 0; i < n; i++) {
			p.add(0.5F + i * spacing, 10.0F, 0.5F, 0, 0, 0, 0.04F, Material.FLESH);
			if (i > 0) {
				p.link(i - 1, i, 0.0F);
			}
		}

		p.pin(0);
		for (int t = 0; t < 200; t++) {
			p.tick(Terrain.EMPTY);
		}

		float stretch = 0.0F;
		for (int i = 1; i < n; i++) {
			stretch = Math.max(stretch, Math.abs(p.distance(i - 1, i) - spacing) / spacing);
		}

		float drop = 10.0F - p.y(n - 1);
		out.add(f("end hangs %.3f below the hold (length %.3f), worst stretch %.2f%%", drop, (n - 1) * spacing, stretch * 100));
		check(stretch < 0.01F, "stretched " + stretch);
		check(drop > (n - 1) * spacing * 0.97F, "does not hang straight: " + drop);
	}

	/** A blast under a sleeping heap wakes it and throws it out of the pit; it settles again. */
	static void blast(List<String> out) {
		Particles p = pouredHeap(200);
		Terrain open = pit(2);
		ticksUntil(p, open, 600, () -> asleepCount(p) == p.count());
		p.blast(1.0F, 0.0F, 1.0F, 3.0F, 25.0F);
		float highest = 0.0F;
		for (int t = 0; t < 10; t++) {
			p.tick(open);
			for (int i = 0; i < p.count(); i++) {
				highest = Math.max(highest, p.y(i));
			}
		}

		int ticks = ticksUntil(p, open, 800, () -> asleepCount(p) == p.count());
		out.add(f("thrown up to y %.2f, all asleep again after %d more ticks", highest, ticks));
		check(highest > 2.0F, "barely moved: " + highest);
		check(ticks < 800, "never settled again");
	}

	/** The same heap poured twice comes out the same, bit for bit. */
	static void deterministic(List<String> out) {
		Particles a = pouredHeap(300), b = pouredHeap(300);
		Terrain pit = pit(2);
		for (int t = 0; t < 150; t++) {
			a.tick(pit);
			b.tick(pit);
		}

		int differ = 0;
		for (int i = 0; i < a.count(); i++) {
			if (Float.floatToIntBits(a.x(i)) != Float.floatToIntBits(b.x(i)) || Float.floatToIntBits(a.y(i)) != Float.floatToIntBits(b.y(i))
					|| Float.floatToIntBits(a.z(i)) != Float.floatToIntBits(b.z(i))) {
				differ++;
			}
		}

		out.add(f("%d of %d particles differ after 150 ticks", differ, a.count()));
		check(differ == 0, differ + " differ");
	}

	/**
	 * Five thousand giblets dropped into a ten-by-ten pit: what a tick costs while they all fall and pile up (the worst
	 * of it), and once they have settled.
	 */
	static void speed(List<String> out) {
		Terrain pit = pit(10);
		Particles warm = scattered(5000, 1);
		for (int t = 0; t < 60; t++) {
			warm.tick(pit); // Lets the JIT compile the solver first, as it will be in a running game.
		}

		Particles p = scattered(5000, 7);
		long start = System.nanoTime();
		int moving = 40;
		for (int t = 0; t < moving; t++) {
			p.tick(pit);
		}

		double busy = (System.nanoTime() - start) / 1.0E6 / moving;
		ticksUntil(p, pit, 600, () -> asleepCount(p) == p.count());
		start = System.nanoTime();
		for (int t = 0; t < 100; t++) {
			p.tick(pit);
		}

		double settled = (System.nanoTime() - start) / 1.0E6 / 100;
		out.add(f("5000 particles: %.2f ms a tick while falling and piling up (%.0f%% of a tick's 50 ms), %.3f ms once settled", busy, busy / 50 * 100,
				settled));
		check(busy < 10.0, "too slow while moving: " + busy + " ms");
		check(settled < 0.5, "too slow at rest: " + settled + " ms");
	}

	static Particles scattered(int n, long seed) {
		Particles p = new Particles();
		java.util.Random random = new java.util.Random(seed);
		for (int i = 0; i < n; i++) {
			p.add(random.nextFloat() * 10, 1 + random.nextFloat() * 8, random.nextFloat() * 10, 0, 0, 0, 0.05F + random.nextFloat() * 0.05F,
					random.nextInt(4) == 0 ? Material.BONE : Material.FLESH);
		}

		return p;
	}

	// ---- helpers ---------------------------------------------------------------------------------------------------

	/** A square pit {@code size} blocks across with walls, floor at y 0 (blocks below it solid). */
	static Terrain pit(int size) {
		return (x, y, z) -> y < 0 || (x < 0 || x >= size || z < 0 || z >= size) && y < 6;
	}

	/** A 3x3 pool three blocks deep (y 0 to 2) of {@code fluid}, walled, on a floor. */
	static Terrain pool(int fluid) {
		return new Terrain() {
			@Override
			public boolean solid(int x, int y, int z) {
				return y < 0 || (x < 0 || x > 2 || z < 0 || z > 2) && y < 6;
			}

			@Override
			public int fluid(int x, int y, int z) {
				return x >= 0 && x <= 2 && z >= 0 && z <= 2 && y >= 0 && y <= 2 ? fluid : Fluids.NONE;
			}
		};
	}

	/** {@code n} giblets in a loose column over a two-by-two pit, a little apart, as if tipped out of a body. */
	static Particles pouredHeap(int n) {
		Particles p = new Particles();
		java.util.Random random = new java.util.Random(42);
		for (int i = 0; i < n; i++) {
			// Eight across, eight deep, then the next layer up: 0.22 apart, so nothing starts inside anything.
			int layer = i / 64, cell = i % 64;
			p.add(0.13F + cell % 8 * 0.22F, 1.0F + layer * 0.22F, 0.13F + cell / 8 * 0.22F, (random.nextFloat() - 0.5F), 0, (random.nextFloat() - 0.5F),
					0.06F + random.nextFloat() * 0.04F, random.nextInt(5) == 0 ? Material.BONE : Material.FLESH);
		}

		return p;
	}

	static int ticksUntil(Particles p, Terrain terrain, int most, java.util.function.BooleanSupplier done) {
		for (int t = 0; t < most; t++) {
			p.tick(terrain);
			if (done.getAsBoolean()) {
				return t + 1;
			}
		}

		return most;
	}

	static int asleepCount(Particles p) {
		int n = 0;
		for (int i = 0; i < p.count(); i++) {
			n += p.asleep(i) ? 1 : 0;
		}
		return n;
	}

	/** The deepest overlap of any two particles, as a share of the smaller one's radius. */
	static float worstOverlap(Particles p) {
		float worst = 0.0F;
		for (int i = 0; i < p.count(); i++) {
			for (int j = i + 1; j < p.count(); j++) {
				float depth = p.radius(i) + p.radius(j) - p.distance(i, j);
				if (depth > 0.0F) {
					worst = Math.max(worst, depth / Math.min(p.radius(i), p.radius(j)));
				}
			}
		}
		return worst;
	}

	static void run(String name, Consumer<List<String>> check) {
		List<String> out = new ArrayList<>();
		try {
			check.accept(out);
			passed++;
			System.out.println("PASS  " + name);
		} catch (AssertionError e) {
			FAILED.add(name);
			System.out.println("FAIL  " + name + ": " + e.getMessage());
		}
		out.forEach(line -> System.out.println("      " + line));
	}

	static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	static String f(String format, Object... args) {
		return String.format(Locale.ROOT, format, args);
	}
}
