import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * An animal's data sheet ({@code sheets/<animal>.sheet}): what it weighs, how much blood it holds and what each part of
 * it weighs, each number with the reference it was read from. Reads the file, works out every part's kilograms and
 * checks that the sheet holds together: every number names a source that is listed, every part has a place in the
 * source, the parts of a whole add up to it, and what the references leave unlisted stays inside the bound the sheet
 * gives. The anatomy tools read it ({@code tools/SheepAnatomyModels.java}) and write the Java constants the mod uses
 * and the sheet as a page for people. Run alone to check a sheet:
 * <pre>java tools/Sheet.java sheets/sheep.sheet</pre>
 */
public final class Sheet {
	/** One part of the live weight (see the rules at the head of a sheet's {@code [parts]}). */
	static final class Part {
		final String key;
		final String parent;
		final String rule;
		final String number;
		final String source;
		final String where;
		final List<Part> children = new ArrayList<>();
		/** Kilograms, worked out by {@link #weigh}; NaN for a part outside the live weight. */
		double kg = Double.NaN;

		Part(String key, String parent, String rule, String number, String source, String where) {
			this.key = key;
			this.parent = parent;
			this.rule = rule;
			this.number = number;
			this.source = source;
			this.where = where;
		}

		boolean outside() {
			return rule.equals("outside");
		}
	}

	/** The key of the whole animal, the parent of the top parts. */
	static final String LIVE = "live";
	/** How far the parts of a whole may miss it when none of them is its rest: a thousandth, for rounded percentages. */
	static final double SLACK = 0.001;
	/** How far over 100 g the four of a tissue may come, from rounding. */
	static final double OVER = 0.5;
	/** The most of 100 g of a tissue the four may leave unnamed: carbohydrate, and what the analysis did not find. */
	static final double UNNAMED = 5.0;

	final Path file;
	String id;
	String subject;
	final Map<String, String> sources = new LinkedHashMap<>();
	/** The {@code [body]} rows: key to {value, source, where}. */
	final Map<String, String[]> body = new LinkedHashMap<>();
	final Map<String, Part> parts = new LinkedHashMap<>();
	/** The {@code [objects]} rows: name (or {@code table/name}, {@code table/*}) to {part, note}. */
	final Map<String, String[]> objects = new LinkedHashMap<>();
	/** The {@code [tissues]} rows: key to {water, protein, fat, ash, source, where}, the four in grams in 100 g. */
	final Map<String, String[]> tissues = new LinkedHashMap<>();
	/** Each tissue's water, protein, fat and ash in grams in 100 g, worked out by {@link #check}. */
	final Map<String, double[]> grams = new LinkedHashMap<>();
	/** The {@code [bone_heat]} rows: degrees C to {Munsell code in the air, under cover, source, where}. */
	final Map<Integer, String[]> boneHeat = new LinkedHashMap<>();
	/** The {@code [munsell]} rows: a Munsell code to {R, G, B, source, where}, sR'G'B' from 0 to 1. */
	final Map<String, String[]> munsell = new LinkedHashMap<>();
	double liveKg;
	double bloodMlPerKg;

	private Sheet(Path file) {
		this.file = file;
	}

	public static void main(String[] args) throws IOException {
		Sheet sheet;
		try {
			sheet = read(Path.of(args.length > 0 ? args[0] : "sheets/sheep.sheet"));
		} catch (IllegalStateException e) {
			System.err.println(e.getMessage());
			System.exit(1);
			return;
		}

		System.out.printf(Locale.ROOT, "%s: %.1f kg, %.0f ml of blood a kilogram (%.2f L)%n", sheet.id, sheet.liveKg, sheet.bloodMlPerKg,
				sheet.bloodLitres());
		for (Part p : sheet.parts.values()) {
			if (p.parent.equals(LIVE) && !p.outside()) {
				System.out.printf(Locale.ROOT, "%-28s %8.3f kg%n", p.key, p.kg);
				for (Part child : p.children) {
					System.out.printf(Locale.ROOT, "  %-26s %8.3f kg%n", child.key, child.kg);
				}
			}
		}

		for (Map.Entry<String, double[]> e : sheet.grams.entrySet()) {
			double[] g = e.getValue();
			System.out.printf(Locale.ROOT, "%-28s water %6.2f, protein %6.2f, fat %6.2f, ash %5.2f g in 100 g%n", e.getKey(), g[0], g[1], g[2], g[3]);
		}

		for (Map.Entry<Integer, String[]> e : sheet.boneHeat.entrySet()) {
			System.out.printf(Locale.ROOT, "bone at %4d C: in the air %-10s #%06X, under cover %-9s #%06X%n", e.getKey(), e.getValue()[0],
					sheet.rgb(e.getValue()[0]), e.getValue()[1], sheet.rgb(e.getValue()[1]));
		}

		System.out.println(sheet.parts.size() + " parts, " + sheet.objects.size() + " object rows, " + sheet.tissues.size()
				+ " tissues, " + sheet.boneHeat.size() + " bone colours: the sheet holds together");
	}

	/** Reads and checks a sheet. Throws {@link IllegalStateException} naming what is wrong with it. */
	static Sheet read(Path file) throws IOException {
		Sheet sheet = new Sheet(file);
		String section = "";
		int n = 0;
		for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			n++;
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}

			if (line.startsWith("[") && line.endsWith("]")) {
				section = line.substring(1, line.length() - 1);
				continue;
			}

			String[] c = line.split("\\|", -1);
			for (int i = 0; i < c.length; i++) {
				c[i] = c[i].strip();
			}

			String at = file + ":" + n + ": ";
			switch (section) {
				case "animal" -> {
					need(c.length == 2, at + "an [animal] row is key | value");
					switch (c[0]) {
						case "id" -> sheet.id = c[1];
						case "subject" -> sheet.subject = c[1];
						default -> throw new IllegalStateException(at + "unknown [animal] key " + c[0]);
					}
				}
				case "sources" -> {
					need(c.length == 2 && !c[1].isEmpty(), at + "a [sources] row is key | reference");
					need(sheet.sources.put(c[0], c[1]) == null, at + "source " + c[0] + " is listed twice");
				}
				case "body" -> {
					need(c.length == 4, at + "a [body] row is key | value | source | where in the source");
					need(sheet.body.put(c[0], new String[] {c[1], c[2], c[3]}) == null, at + c[0] + " is given twice");
				}
				case "parts" -> {
					need(c.length == 6, at + "a [parts] row is key | parent | rule | number | source | where in the source");
					need(!c[0].equals(LIVE) && sheet.parts.put(c[0], new Part(c[0], c[1], c[2], c[3], c[4], c[5])) == null,
							at + "part " + c[0] + " is given twice");
				}
				case "objects" -> {
					need(c.length == 3, at + "an [objects] row is name | part | note");
					need(sheet.objects.put(c[0], new String[] {c[1], c[2]}) == null, at + "object " + c[0] + " is given twice");
				}
				case "tissues" -> {
					need(c.length == 7, at + "a [tissues] row is key | water | protein | fat | ash | source | where in the source");
					need(c[0].matches("[a-z][a-z_]*"), at + "a tissue's key is lower case letters and _: " + c[0]);
					need(sheet.tissues.put(c[0], new String[] {c[1], c[2], c[3], c[4], c[5], c[6]}) == null, at + "tissue " + c[0] + " is given twice");
				}
				case "bone_heat" -> {
					need(c.length == 5 && c[0].matches("[0-9]+"), at + "a [bone_heat] row is degrees C | in the air | under cover | source | where in the source");
					need(sheet.boneHeat.put(Integer.parseInt(c[0]), new String[] {c[1], c[2], c[3], c[4]}) == null, at + c[0] + " C is given twice");
				}
				case "munsell" -> {
					need(c.length == 6, at + "a [munsell] row is code | R | G | B | source | where in the source");
					need(sheet.munsell.put(c[0], new String[] {c[1], c[2], c[3], c[4], c[5]}) == null, at + "the colour " + c[0] + " is given twice");
				}
				default -> throw new IllegalStateException(at + "a row outside [animal], [sources], [body], [parts], [objects], [tissues], [bone_heat] or [munsell]");
			}
		}

		sheet.check();
		return sheet;
	}

	private static void need(boolean ok, String what) {
		if (!ok) {
			throw new IllegalStateException(what);
		}
	}

	/** Litres of blood in the whole animal. */
	double bloodLitres() {
		return liveKg * bloodMlPerKg / 1000.0;
	}

	private void check() {
		String at = file + ": ";
		need(id != null && id.matches("[a-z0-9_.-]+:[a-z0-9_]+"), at + "[animal] needs an id such as minecraft:sheep");
		need(subject != null && !subject.isEmpty(), at + "[animal] needs a subject: which animal was measured");
		for (String key : List.of("live_kg", "blood_ml_per_kg")) {
			need(body.containsKey(key), at + "[body] needs " + key);
		}

		for (Map.Entry<String, String[]> e : body.entrySet()) {
			sourced(e.getKey(), e.getValue()[1], e.getValue()[2]);
			need(number(e.getValue()[0]) > 0, at + e.getKey() + " must be more than nothing");
		}

		liveKg = number(body.get("live_kg")[0]);
		bloodMlPerKg = number(body.get("blood_ml_per_kg")[0]);
		for (Part p : parts.values()) {
			sourced(p.key, p.source, p.where);
			need(Set.of("kg", "percent", "share", "rest", "outside").contains(p.rule), at + p.key + " has an unknown rule: " + p.rule);
			need(p.parent.equals(LIVE) || parts.containsKey(p.parent), at + p.key + " is part of " + p.parent + ", which is not a part");
			need(p.outside() == p.number.isEmpty(), at + p.key + (p.outside() ? " lies outside the live weight and takes no number" : " needs a number"));
			if (!p.parent.equals(LIVE)) {
				Part parent = parts.get(p.parent);
				need(!p.outside() && !parent.outside(), at + p.key + ": a part outside the live weight has no parts and is no one's part");
				parent.children.add(p);
			}
		}

		weigh(LIVE, liveKg, parts.values().stream().filter(p -> p.parent.equals(LIVE) && !p.outside()).toList());
		for (Map.Entry<String, String[]> e : objects.entrySet()) {
			Part p = parts.get(e.getValue()[0]);
			need(p != null, at + "object " + e.getKey() + " belongs to " + e.getValue()[0] + ", which is not a part");
			need(p.children.isEmpty(), at + "object " + e.getKey() + " belongs to " + p.key + ", which is split into parts: name one of them");
		}

		for (Map.Entry<String, String[]> e : tissues.entrySet()) {
			String[] t = e.getValue();
			sourced(e.getKey(), t[4], t[5]);
			double[] g = new double[4];
			int rest = -1;
			double sum = 0;
			for (int i = 0; i < 4; i++) {
				if (t[i].equals("rest")) {
					need(rest < 0, at + "tissue " + e.getKey() + " has two rests");
					rest = i;
					continue;
				}

				g[i] = number(t[i]);
				need(g[i] >= 0 && g[i] <= 100, at + "tissue " + e.getKey() + ": " + t[i] + " is not grams in 100 g");
				sum += g[i];
			}

			if (rest >= 0) {
				g[rest] = 100 - sum;
				need(g[rest] >= 0, at + "tissue " + e.getKey() + ": the others come to more than 100 g, so nothing is left for its rest");
				sum = 100;
			}

			need(sum <= 100 + OVER && sum >= 100 - UNNAMED, String.format(Locale.ROOT,
					"%stissue %s: water, protein, fat and ash come to %.2f g in 100 g; they may leave at most %.0f g unnamed", at, e.getKey(), sum,
					UNNAMED));
			grams.put(e.getKey(), g);
		}

		for (Map.Entry<String, String[]> e : munsell.entrySet()) {
			sourced(e.getKey(), e.getValue()[3], e.getValue()[4]);
			for (int i = 0; i < 3; i++) {
				double v = number(e.getValue()[i]);
				need(v >= 0 && v <= 1, at + "the colour " + e.getKey() + ": " + e.getValue()[i] + " is not an sR'G'B' value from 0 to 1");
			}
		}

		int last = Integer.MIN_VALUE;
		for (Map.Entry<Integer, String[]> e : boneHeat.entrySet()) {
			need(e.getKey() > last, at + "[bone_heat] must run from cool to hot: " + e.getKey() + " C comes after " + last + " C");
			last = e.getKey();
			sourced(e.getKey() + " C", e.getValue()[2], e.getValue()[3]);
			rgb(e.getValue()[0]);
			rgb(e.getValue()[1]);
		}
	}

	/**
	 * A Munsell code as 0xRRGGBB on screen: a grey ({@code N 8}, or any code of chroma 0) from Judd's value function made
	 * sRGB, a code of chroma 2 or more from its {@code [munsell]} row, and one of chroma 1 halfway between its grey and its
	 * chroma 2, in linear light.
	 */
	int rgb(String code) {
		double[] c = munsellRgb(code);
		return (int) Math.round(c[0] * 255) << 16 | (int) Math.round(c[1] * 255) << 8 | (int) Math.round(c[2] * 255);
	}

	private double[] munsellRgb(String code) {
		String at = file + ": the Munsell colour " + code + ": ";
		java.util.regex.Matcher grey = java.util.regex.Pattern.compile("N ([0-9.]+)").matcher(code);
		if (grey.matches()) {
			return grey(Double.parseDouble(grey.group(1)));
		}

		java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9.]+[A-Z]+) ([0-9.]+)/([0-9.]+)").matcher(code);
		need(m.matches(), at + "write it as hue value/chroma (5YR 4/2) or N value");
		double value = Double.parseDouble(m.group(2));
		double chroma = Double.parseDouble(m.group(3));
		if (chroma == 0) {
			return grey(value);
		}

		if (chroma == 1) {
			double[] g = grey(value);
			double[] two = row(m.group(1) + " " + m.group(2) + "/2", at);
			double[] c = new double[3];
			for (int i = 0; i < 3; i++) {
				c[i] = encode((decode(g[i]) + decode(two[i])) / 2);
			}

			return c;
		}

		return row(code, at);
	}

	private double[] row(String code, String at) {
		String[] r = munsell.get(code);
		need(r != null, at + "it needs its own row in [munsell] (" + code + ")");
		return new double[] {number(r[0]), number(r[1]), number(r[2])};
	}

	/**
	 * A Munsell grey of {@code value}, sR'G'B' from 0 to 1: its luminance factor in percent (relative to magnesium
	 * oxide, as the renotation's) by Judd (1970), Eq. 6, made sRGB by the W3C's Eq. 1.2, as RIT made its table.
	 */
	private static double[] grey(double v) {
		double y = 1.2219 * v - 0.23111 * v * v + 0.23951 * v * v * v - 0.021009 * v * v * v * v + 0.0008404 * v * v * v * v * v;
		double c = encode(y / 100);
		return new double[] {c, c, c};
	}

	/** Linear light to sR'G'B' (W3C, Eq. 1.2). */
	private static double encode(double c) {
		return c <= 0.00304 ? 12.92 * c : 1.055 * Math.pow(c, 1 / 2.4) - 0.055;
	}

	/** sR'G'B' to linear light (W3C, Eq. 1.7). */
	private static double decode(double c) {
		return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}

	private void sourced(String key, String source, String where) {
		need(sources.containsKey(source), file + ": " + key + " names the source \"" + source + "\", which [sources] does not list");
		need(!where.isEmpty(), file + ": " + key + " does not say where in " + source + " its number stands");
	}

	/** Works out the kilograms of the {@code children} of a whole of {@code whole} kilograms, and theirs in turn. */
	private void weigh(String name, double whole, List<Part> children) {
		String at = file + ": ";
		Part rest = null;
		double sum = 0;
		for (Part p : children) {
			switch (p.rule) {
				case "kg" -> p.kg = number(p.number);
				case "percent" -> p.kg = whole * number(p.number) / 100.0;
				case "share" -> {
					need(p.number.contains("/") && !p.number.contains("*"), at + p.key + ": a share is a/b");
					p.kg = whole * number(p.number);
				}
				default -> {
					need(rest == null, at + name + " has two rests: " + (rest == null ? "" : rest.key) + " and " + p.key);
					rest = p;
					continue;
				}
			}

			need(p.kg > 0 && Double.isFinite(p.kg), at + p.key + " must weigh more than nothing");
			sum += p.kg;
		}

		if (rest != null) {
			rest.kg = whole - sum;
			double most = whole * number(rest.number) / 100.0;
			need(rest.kg >= 0, String.format(Locale.ROOT, "%sthe parts of %s weigh %.3f kg, more than its %.3f kg", at, name, sum, whole));
			need(rest.kg <= most, String.format(Locale.ROOT, "%s%s is %.3f kg, more than the %.3f kg (%s%% of %s) the sheet allows", at, rest.key,
					rest.kg, most, rest.number, name));
		} else {
			need(Math.abs(sum - whole) <= whole * SLACK,
					String.format(Locale.ROOT, "%sthe parts of %s weigh %.3f kg and it weighs %.3f kg: they must add up, or one must be its rest", at,
							name, sum, whole));
		}

		for (Part p : children) {
			if (!p.children.isEmpty()) {
				weigh(p.key, p.kg, p.children);
			}
		}
	}

	/**
	 * A sheet's number: a plain one, or the arithmetic that works it out from the numbers read, with {@code + - * /}
	 * and brackets ({@code a/b*c}, a mean such as {@code (a+b+c)/3}), so every number read stands in the sheet as it was
	 * read.
	 */
	double number(String text) {
		int[] at = {0};
		String plain = text.replace(" ", "");
		try {
			double value = sum(plain, at);
			need(at[0] == plain.length(), file + ": cannot read the number " + text);
			return value;
		} catch (NumberFormatException | StringIndexOutOfBoundsException e) {
			throw new IllegalStateException(file + ": cannot read the number " + text);
		}
	}

	private static double sum(String s, int[] at) {
		double value = product(s, at);
		while (at[0] < s.length() && (s.charAt(at[0]) == '+' || s.charAt(at[0]) == '-')) {
			value += s.charAt(at[0]++) == '+' ? product(s, at) : -product(s, at);
		}

		return value;
	}

	private static double product(String s, int[] at) {
		double value = factor(s, at);
		while (at[0] < s.length() && (s.charAt(at[0]) == '*' || s.charAt(at[0]) == '/')) {
			value = s.charAt(at[0]++) == '*' ? value * factor(s, at) : value / factor(s, at);
		}

		return value;
	}

	private static double factor(String s, int[] at) {
		if (s.charAt(at[0]) == '(') {
			at[0]++;
			double value = sum(s, at);
			if (s.charAt(at[0]++) != ')') {
				throw new NumberFormatException();
			}

			return value;
		}

		int start = at[0];
		while (at[0] < s.length() && (Character.isDigit(s.charAt(at[0])) || s.charAt(at[0]) == '.')) {
			at[0]++;
		}

		return Double.parseDouble(s.substring(start, at[0]));
	}

	/**
	 * The part a named piece of an anatomy table belongs to: the row for {@code table/name}, else for {@code table/*},
	 * else for {@code name}. Null if the sheet has none.
	 */
	Part partOf(String table, String name) {
		String[] row = objects.get(table + "/" + name);
		if (row == null) {
			row = objects.get(table + "/*");
		}

		if (row == null) {
			row = objects.get(name);
		}

		return row == null ? null : parts.get(row[0]);
	}

	/** Fails unless every one of a table's {@code names} belongs to a part. */
	void cover(String table, Set<String> names) {
		Set<String> missing = new TreeSet<>();
		for (String name : names) {
			if (partOf(table, name) == null) {
				missing.add(name);
			}
		}

		need(missing.isEmpty(), file + ": the " + table + " table names pieces the sheet's [objects] do not place: " + missing);
	}

	/** Fails if an [objects] row names a piece no table has: {@code named} holds every {@code name} and {@code table/name} there is. */
	void used(Set<String> named) {
		Set<String> unused = new TreeSet<>();
		for (String key : objects.keySet()) {
			if (!key.endsWith("/*") && !named.contains(key)) {
				unused.add(key);
			}
		}

		need(unused.isEmpty(), file + ": [objects] places pieces no anatomy table has: " + unused);
	}

	/** The entity type's path with a capital: "Sheep". */
	private String species() {
		String path = id.substring(id.indexOf(':') + 1);
		return Character.toUpperCase(path.charAt(0)) + path.substring(1);
	}

	/** {@code anatomy/<Species>Sheet.java}: the numbers of the sheet the mod reads. */
	String java(String tool, Map<String, Double> cubeKg, double drawnKg) {
		String[] live = body.get("live_kg");
		String[] blood = body.get("blood_ml_per_kg");
		StringBuilder made = new StringBuilder();
		for (Map.Entry<String, String[]> e : body.entrySet()) {
			if (!e.getKey().equals("live_kg") && !e.getKey().equals("blood_ml_per_kg")) {
				made.append("\t/**\n\t * ").append(e.getKey().replace('_', ' ')).append(".\n\t * ").append(cited(e.getValue())).append("\n\t */\n\tpublic static final float ")
						.append(e.getKey().toUpperCase(Locale.ROOT)).append(" = ").append((float) number(e.getValue()[0])).append("F;\n");
			}
		}

		for (Map.Entry<String, String[]> e : tissues.entrySet()) {
			String[] t = e.getValue();
			double[] g = grams.get(e.getKey());
			made.append("\t/**\n\t * ").append(e.getKey().replace('_', ' ')).append(": grams of water, protein, fat and ash in 100 g of the fresh tissue.\n\t * ")
					.append(author(t[4])).append(", ").append(t[5]).append("\n\t */\n\tpublic static final Composition ")
					.append(e.getKey().toUpperCase(Locale.ROOT)).append(" = new Composition(").append((float) g[0]).append("F, ").append((float) g[1])
					.append("F, ").append((float) g[2]).append("F, ").append((float) g[3]).append("F);\n");
		}

		made.append("\t/**\n\t * What a part of the animal weighs, kilograms, by its key in the sheet's [parts] (\"head\", \"m_triceps\");\n")
				.append("\t * NaN for a key the sheet does not weigh.\n\t */\n\tpublic static float kg(String part) {\n\t\treturn switch (part) {\n");
		for (Part p : parts.values()) {
			if (!p.outside()) {
				made.append("\t\t\tcase \"").append(p.key).append("\" -> ").append((float) p.kg).append("F;\n");
			}
		}

		made.append("\t\t\tdefault -> Float.NaN;\n\t\t};\n\t}\n\n");
		made.append("\t/**\n\t * What the parts the anatomy tables draw weigh together, kilograms: what the loose pieces of a whole grown animal add\n")
				.append("\t * up to. The rest of the live weight is in no piece (see the sheet's page for which parts).\n\t */\n")
				.append("\tpublic static final float DRAWN_KG = ").append((float) drawnKg).append("F;\n\n");
		made.append("\t/**\n\t * What one cubic unit of a named piece of an anatomy table weighs, kilograms, the table's own units (\"trunk\", \"leg\"\n")
				.append("\t * or \"head\", then the piece's name): the weight of the part of the sheet the piece belongs to, shared among all\n")
				.append("\t * the pieces of that part by the room each is drawn with. So a piece weighs its share of what the part was\n")
				.append("\t * weighed at, and the pieces of a part add up to it. NaN for a piece of a part outside the live weight.\n\t */\n")
				.append("\tpublic static float cubeKg(String table, String name) {\n\t\treturn switch (table + \"/\" + name) {\n");
		for (Map.Entry<String, Double> e : cubeKg.entrySet()) {
			made.append("\t\t\tcase \"").append(e.getKey()).append("\" -> ").append((float) (double) e.getValue()).append("F;\n");
		}

		made.append("\t\t\tdefault -> Float.NaN;\n\t\t};\n\t}\n\n");
		if (!boneHeat.isEmpty()) {
			String first = boneHeat.values().iterator().next()[2];
			made.append("\t/**\n\t * The temperatures of {@link #BONE_IN_AIR} and {@link #BONE_UNDER_COVER}, degrees C.\n\t * ").append(author(first))
					.append(", Tables 4:11 and 4:12: sheep bone heated for two and a half hours.\n\t */\n\tpublic static final int[] BONE_HEAT_C = {")
					.append(String.join(", ", boneHeat.keySet().stream().map(String::valueOf).toList())).append("};\n");
			made.append("\t/** The colour of sheep bone heated in the air to each of {@link #BONE_HEAT_C}, 0xRRGGBB (see the sheet's [bone_heat]). */\n")
					.append("\tpublic static final int[] BONE_IN_AIR = {").append(hexes(0)).append("};\n");
			made.append("\t/** The colour of sheep bone heated under cover, short of air, to each of {@link #BONE_HEAT_C}, 0xRRGGBB. */\n")
					.append("\tpublic static final int[] BONE_UNDER_COVER = {").append(hexes(1)).append("};\n");
		}

		return """
				package dev.fluidgore.anatomy;
				%s
				/**
				 * %s data sheet as the mod reads it, generated by {@code %s} from
				 * {@code %s}: do not edit, change the sheet and run the tool again.
				 * {@code docs/%s.md} is the same sheet for people, with every part of the animal and the reference
				 * each number was read from.
				 */
				public final class %sSheet {
					/**
					 * The grown animal's live weight, kilograms.
					 * %s
					 */
					public static final float LIVE_KG = %sF;
					/**
					 * The blood in its body, millilitres a kilogram of live weight.
					 * %s
					 */
					public static final float BLOOD_ML_PER_KG = %sF;
				%s
					private %sSheet() {
					}
				}
				""".formatted(tissues.isEmpty() ? "" : "\nimport dev.fluidgore.material.Composition;\n", article(species()), tool, unix(file), unix(file).replace(".sheet", ""), species(), cited(live), (float) liveKg, cited(blood),
				(float) bloodMlPerKg, made, species());
	}

	private String hexes(int column) {
		return String.join(", ", boneHeat.values().stream().map(r -> String.format(Locale.ROOT, "0x%06X", rgb(r[column]))).toList());
	}

	private static String article(String species) {
		return ("AEIOU".indexOf(species.charAt(0)) >= 0 ? "An " : "A ") + species.toLowerCase(Locale.ROOT) + "'s";
	}

	private static String unix(Path path) {
		return path.toString().replace('\\', '/');
	}

	/** "Hansard (1956), Table I: ..." from a [body] row, wrapped for a Javadoc line. */
	private String cited(String[] row) {
		return author(row[1]) + ", " + row[2];
	}

	/** The author and year a reference starts with: "Butterfield, R. M. (1988)" gives "Butterfield (1988)". */
	private String author(String source) {
		String reference = sources.get(source);
		int comma = reference.indexOf(',');
		int open = reference.indexOf('(');
		int close = reference.indexOf(')');
		need(comma > 0 && open > comma && close > open, file + ": the reference " + source + " must start with Author, initials (year)");
		return reference.substring(0, comma) + " " + reference.substring(open, close + 1);
	}

	/**
	 * The sheet as a page: the animal, every part with its kilograms, how the number was come by and where it stands in
	 * its source, and beside each the litres its pieces are drawn with ({@code drawn}: part key to litres, the grown
	 * animal's tables) so the picture can be held against the weight.
	 */
	String markdown(String tool, Map<String, Double> drawn, Map<String, Set<String>> names) {
		StringBuilder sb = new StringBuilder();
		String species = species().toLowerCase(Locale.ROOT);
		sb.append("# The ").append(species).append("'s data sheet\n\n");
		sb.append("Generated by `").append(tool).append("` from [`").append(unix(file)).append("`](../../").append(unix(file))
				.append("); do not edit this page, change the sheet and run the tool again. The tool fails if a number has no source,\n")
				.append("if the parts do not add up to the live weight, or if a named piece of the anatomy belongs to no part.\n\n");
		sb.append("## The animal\n\n").append(subject).append("\n\n");
		sb.append("| | Value | Source |\n|---|---|---|\n");
		sb.append("| Live weight | ").append(f(liveKg, 1)).append(" kg | ").append(cited(body.get("live_kg"))).append(" |\n");
		sb.append("| Blood | ").append(f(bloodMlPerKg, 0)).append(" ml a kilogram, ").append(f(bloodLitres(), 2)).append(" L in the body | ")
				.append(cited(body.get("blood_ml_per_kg"))).append(" |\n");
		for (Map.Entry<String, String[]> e : body.entrySet()) {
			if (!e.getKey().equals("live_kg") && !e.getKey().equals("blood_ml_per_kg")) {
				String[] key = e.getKey().split("_");
				String unit = key[key.length - 1];
				String what = e.getKey().substring(0, e.getKey().length() - unit.length() - 1).replace('_', ' ');
				sb.append("| ").append(Character.toUpperCase(what.charAt(0))).append(what.substring(1)).append(" | ").append(f(number(e.getValue()[0]), 2))
						.append(' ').append(unit).append(" | ").append(cited(e.getValue())).append(" |\n");
			}
		}

		sb.append('\n');

		sb.append("## What it weighs, part by part\n\n");
		sb.append("\"Drawn\" is the volume of the part's pieces in the grown animal's anatomy tables, at the scale each table is drawn to.\n")
				.append("The last column is the one over the other: the litres a part is drawn with for each kilogram it weighs. A lung is\n")
				.append("full of air and a stomach is hollow, so they take more room than their tissue weighs.\n\n");
		sb.append("| Part | kg | % of live weight | How | Where the number stands | Drawn, L | L a kg |\n|---|---:|---:|---|---|---:|---:|\n");
		double total = 0;
		for (Part p : parts.values()) {
			if (p.parent.equals(LIVE) && !p.outside()) {
				rows(sb, p, "", drawn);
			}
		}

		for (Part p : parts.values()) {
			if (!p.outside() && p.children.isEmpty()) {
				total += drawn.getOrDefault(p.key, 0.0);
			}
		}

		sb.append("| **Whole animal** | **").append(f(liveKg, 2)).append("** | **100** | | | **").append(f(total, 1)).append("** | **")
				.append(f(total / liveKg, 2)).append("** |\n\n");

		sb.append("## Outside the live weight\n\n");
		for (Part p : parts.values()) {
			if (p.outside()) {
				sb.append("- **").append(label(p)).append("**: ").append(p.where);
				Set<String> in = names.get(p.key);
				if (in != null) {
					sb.append(" Pieces: ").append(String.join(", ", in).replace('_', ' ')).append('.');
				}

				Double litres = drawn.get(p.key);
				if (litres != null) {
					sb.append(" Drawn: ").append(f(litres, 2)).append(" L.");
				}

				sb.append('\n');
			}
		}

		sb.append("\n## The pieces of each part\n\nThe names are those of the anatomy tables. Pieces listed together are weighed together: the references give no\n")
				.append("weight for each alone.\n\n| Part | Pieces |\n|---|---|\n");
		for (Part p : parts.values()) {
			Set<String> in = names.get(p.key);
			if (!p.outside() && in != null) {
				sb.append("| ").append(label(p)).append(" | ").append(String.join(", ", in).replace('_', ' ')).append(" |\n");
			}
		}

		List<String> none = new ArrayList<>();
		for (Part p : parts.values()) {
			if (!p.outside() && p.children.isEmpty() && !names.containsKey(p.key)) {
				// A group's own rest, "other" in the table under it, needs its group's name out here.
				none.add(label(p).equals("other") && parts.containsKey(p.parent) && !p.parent.equals("muscle") ? "the rest of " + label(parts.get(p.parent)) : label(p));
			}
		}

		sb.append("\nWeighed, but not drawn as pieces: ").append(String.join(", ", none)).append(".\n");
		if (!tissues.isEmpty()) {
			sb.append("\n## What its tissues are made of\n\nGrams in 100 g of the fresh, raw tissue. The rest of the 100 g is what the analysis does not name\n")
					.append("(carbohydrate, mostly).\n\n| Tissue | Water | Protein | Fat | Ash | Where the numbers stand |\n|---|---:|---:|---:|---:|---|\n");
			for (Map.Entry<String, String[]> e : tissues.entrySet()) {
				String[] t = e.getValue();
				double[] g = grams.get(e.getKey());
				sb.append("| ").append(e.getKey().replace('_', ' ')).append(" | ").append(f(g[0], 2)).append(" | ").append(f(g[1], 2)).append(" | ")
						.append(f(g[2], 2)).append(" | ").append(f(g[3], 2)).append(" | ").append(t[4]).append(": ").append(t[5]).append(" |\n");
			}
		}

		if (!boneHeat.isEmpty()) {
			sb.append("\n## How its bone looks heated\n\nThe predominant colour of sheep bone heated to each temperature, on the Munsell soil colour chart,\n")
					.append("in the air and under cover (buried in sand, short of air), and that colour on screen.\n\n")
					.append("| °C | In the air | | Under cover | | Where the colours stand |\n|---:|---|---|---|---|---|\n");
			for (Map.Entry<Integer, String[]> e : boneHeat.entrySet()) {
				String[] r = e.getValue();
				sb.append("| ").append(e.getKey()).append(" | ").append(r[0]).append(String.format(Locale.ROOT, " | `#%06X` | ", rgb(r[0]))).append(r[1])
						.append(String.format(Locale.ROOT, " | `#%06X` | ", rgb(r[1]))).append(r[2]).append(": ").append(r[3]).append(" |\n");
			}
		}

		sb.append("\n## Sources\n\n");
		sources.forEach((key, reference) -> sb.append("- **").append(key).append("**: ").append(reference).append('\n'));
		return sb.toString();
	}

	/** A part's row and its parts' rows under it, each level a dash further in. */
	private void rows(StringBuilder sb, Part p, String indent, Map<String, Double> drawn) {
		row(sb, p, indent, drawn);
		for (Part child : p.children) {
			rows(sb, child, indent + "– ", drawn);
		}
	}

	private void row(StringBuilder sb, Part p, String indent, Map<String, Double> drawn) {
		Double litres = p.children.isEmpty() ? drawn.get(p.key) : null;
		sb.append("| ").append(indent).append(label(p)).append(" | ").append(f(p.kg, 3)).append(" | ").append(f(100 * p.kg / liveKg, 2)).append(" | ")
				.append(how(p)).append(" | ").append(p.source).append(": ").append(p.where).append(" | ")
				.append(litres == null ? p.children.isEmpty() ? "not drawn" : "" : f(litres, 2)).append(" | ")
				.append(litres == null ? "" : f(litres / p.kg, 2)).append(" |\n");
	}

	/** A part's key as words: "m_biceps_femoris" under muscle is "biceps femoris", "fat_kidney" is "kidney fat". */
	private static String label(Part p) {
		String key = p.key;
		if (key.startsWith("m_")) {
			key = key.substring(2);
		} else if (key.startsWith(p.parent + "_")) {
			key = key.substring(p.parent.length() + 1);
		} else if (key.startsWith("fat_")) {
			key = key.substring(4) + " fat";
		} else if (key.startsWith("content_")) {
			key = "content of the " + key.substring(8);
		}

		return key.replace('_', ' ');
	}

	private String how(Part p) {
		String of = p.parent.equals(LIVE) ? "live weight" : p.parent.replace('_', ' ');
		return switch (p.rule) {
			case "kg" -> p.number.contains("/") ? "worked out: " + p.number.replace("*", " × ") : "as weighed";
			case "percent" -> p.number + "% of " + of;
			case "share" -> p.number + " of " + of;
			default -> "the rest of " + of;
		};
	}

	private static String f(double value, int places) {
		return String.format(Locale.ROOT, "%." + places + "f", value);
	}
}
