import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Packs a generated anatomy table into the compact resource the mod reads ({@code dev.fluidgore.anatomy.AnatomyData}).
 * The generators still write their tables as Java text (the {@code p(Kind.X, x0, y0, z0, x1, y1, z1, ...)} lines), and
 * this turns that text into {@code assets/fluidgore/anatomy/<name>.bin} instead of compiling 20,000 lines of it.
 *
 * <pre>java tools/AnatomyPack.java Generated.java src/main/resources/assets/fluidgore/anatomy/sheep_trunk.bin</pre>
 *
 * <p>Every float is parsed with {@link Float#parseFloat} from the same literal javac would have read, so the tables are
 * bit for bit what the generated classes built. Output is deterministic.
 *
 * <p>Format (big-endian, uncompressed: the jar compresses it): int magic {@code FGA1}; int n, n UTF strings; int
 * sets, and per set a UTF name, an int count n, then by column: n u16 kinds (a string: the {@code Kind} constant's name),
 * n u16 names, n u16 owners (0xFFFF for none), 6n floats (x0 y0 z0 x1 y1 z1 per cube), n floats texels, n jaw bytes.
 */
public final class AnatomyPack {
	public static final int MAGIC = 0x46474131;
	private static final Pattern METHOD = Pattern.compile("^\\s*(private\\s+)?static\\s+Piece\\[\\]\\s+(\\w+)\\(\\)\\s*\\{");
	private static final Pattern CALL = Pattern.compile("(\\w+)\\(\\)");

	private AnatomyPack() {
	}

	public static void main(String[] args) throws IOException {
		if (args.length != 2) {
			System.err.println("usage: java tools/AnatomyPack.java <Generated.java> <out.bin>");
			System.exit(2);
		}

		write(Files.readString(Path.of(args[0]), StandardCharsets.UTF_8), Path.of(args[1]));
	}

	/** One cube as the generated text gave it. */
	record Cube(String kind, float[] box, boolean jaw, float texels, String name, String owner) {
	}

	/** Packs the generated Java {@code source} into {@code out}. */
	public static void write(String source, Path out) throws IOException {
		Map<String, List<Cube>> sets = parse(source);
		Files.createDirectories(out.toAbsolutePath().getParent());
		Files.write(out, pack(sets));
		int cubes = sets.values().stream().mapToInt(List::size).sum();
		System.out.println("Packed " + sets.keySet() + " (" + cubes + " cubes) into " + out.toAbsolutePath());
	}

	/** The public tables of a generated class, by method name, in source order; chunked tables are joined back up. */
	static Map<String, List<Cube>> parse(String source) {
		Map<String, List<Cube>> all = new LinkedHashMap<>();
		Map<String, List<String>> joins = new LinkedHashMap<>();
		List<String> exported = new ArrayList<>();
		String current = null;
		StringBuilder join = null;
		for (String line : source.split("\n")) {
			Matcher m = METHOD.matcher(line);
			if (m.find()) {
				current = m.group(2);
				if (!current.equals("join") && !current.equals("p")) {
					all.put(current, new ArrayList<>());
					if (m.group(1) == null) {
						exported.add(current);
					}
				}
				continue;
			}

			if (current == null) {
				continue;
			}

			String t = line.strip();
			if (join != null || t.startsWith("return join(")) {
				join = join == null ? new StringBuilder() : join;
				join.append(t);
				if (t.endsWith(");")) {
					List<String> parts = new ArrayList<>();
					Matcher c = CALL.matcher(join.substring(join.indexOf("(") + 1));
					while (c.find()) {
						parts.add(c.group(1));
					}
					joins.put(current, parts);
					join = null;
				}
				continue;
			}

			if (t.startsWith("p(Kind.")) {
				all.get(current).add(cube(t));
			}
		}

		Map<String, List<Cube>> out = new LinkedHashMap<>();
		for (String name : exported) {
			List<String> parts = joins.get(name);
			if (parts == null) {
				out.put(name, all.get(name));
			} else {
				List<Cube> joined = new ArrayList<>();
				for (String part : parts) {
					joined.addAll(all.get(part));
				}
				out.put(name, joined);
			}
		}

		return out;
	}

	/** One {@code p(...)} line: kind, the box, then either name[, owner] or jaw, texels, name[, owner]. */
	static Cube cube(String line) {
		List<String> args = args(line.substring(line.indexOf('(') + 1, line.lastIndexOf(')')));
		String kind = args.get(0).substring("Kind.".length());
		float[] box = new float[6];
		for (int i = 0; i < 6; i++) {
			box[i] = Float.parseFloat(args.get(1 + i));
		}

		int k = 7;
		boolean jaw = false;
		float texels = 1.0F;
		if (args.get(k).equals("true") || args.get(k).equals("false")) {
			jaw = Boolean.parseBoolean(args.get(k));
			texels = Float.parseFloat(args.get(k + 1));
			k += 2;
		}

		String name = string(args.get(k));
		String owner = args.size() > k + 1 ? string(args.get(k + 1)) : null;
		return new Cube(kind, box, jaw, texels, name, owner);
	}

	private static List<String> args(String text) {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char ch = text.charAt(i);
			if (ch == '\\' && quoted) {
				cur.append(ch).append(text.charAt(++i));
			} else if (ch == '"') {
				quoted = !quoted;
				cur.append(ch);
			} else if (ch == ',' && !quoted) {
				out.add(cur.toString().strip());
				cur.setLength(0);
			} else {
				cur.append(ch);
			}
		}
		if (!cur.toString().isBlank()) {
			out.add(cur.toString().strip());
		}
		return out;
	}

	private static String string(String literal) {
		if (literal.equals("null")) {
			return null;
		}
		if (!literal.startsWith("\"") || !literal.endsWith("\"")) {
			throw new IllegalArgumentException("not a string literal: " + literal);
		}
		String body = literal.substring(1, literal.length() - 1);
		if (body.indexOf('\\') >= 0) {
			throw new IllegalArgumentException("escapes are not supported: " + literal);
		}
		return body;
	}

	static byte[] pack(Map<String, List<Cube>> sets) throws IOException {
		Map<String, Integer> strings = new LinkedHashMap<>();
		for (List<Cube> cubes : sets.values()) {
			for (Cube c : cubes) {
				strings.putIfAbsent(c.kind(), strings.size());
				strings.putIfAbsent(c.name(), strings.size());
				if (c.owner() != null) {
					strings.putIfAbsent(c.owner(), strings.size());
				}
			}
		}
		for (String s : strings.keySet()) {
			if (!s.chars().allMatch(ch -> ch > 0 && ch < 0x80)) {
				throw new IllegalArgumentException("the reader takes plain ASCII names: " + s);
			}
		}
		if (strings.size() > 0xFFFF) {
			throw new IllegalStateException("too many strings: " + strings.size());
		}

		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		// Not compressed here: the mod's jar deflates it, and inflating twice only costs load time.
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.writeInt(MAGIC);
			out.writeInt(strings.size());
			for (String s : strings.keySet()) {
				out.writeUTF(s);
			}

			out.writeInt(sets.size());
			for (Map.Entry<String, List<Cube>> set : sets.entrySet()) {
				// By column, so the reader takes each one in a single bulk copy.
				List<Cube> cubes = set.getValue();
				out.writeUTF(set.getKey());
				out.writeInt(cubes.size());
				for (Cube c : cubes) {
					out.writeShort(strings.get(c.kind()));
				}
				for (Cube c : cubes) {
					out.writeShort(strings.get(c.name()));
				}
				for (Cube c : cubes) {
					out.writeShort(c.owner() != null ? strings.get(c.owner()) : 0xFFFF);
				}
				for (Cube c : cubes) {
					for (float f : c.box()) {
						out.writeFloat(f);
					}
				}
				for (Cube c : cubes) {
					out.writeFloat(c.texels());
				}
				for (Cube c : cubes) {
					out.writeByte(c.jaw() ? 1 : 0);
				}
			}
		}

		return bytes.toByteArray();
	}
}
