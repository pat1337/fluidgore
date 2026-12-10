package dev.fluidgore.anatomy;

import dev.fluidgore.anatomy.Anatomy.Kind;
import dev.fluidgore.anatomy.Anatomy.Piece;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The generated anatomy tables (the sheep's trunk and head, the cow's trunk), read from
 * {@code assets/fluidgore/anatomy/<file>.bin}. They used to be some 22,000 lines of generated Java; they are packed by
 * {@code tools/AnatomyPack.java} from what the generators write, bit for bit the same cubes. See that tool for the
 * format.
 */
final class AnatomyData {
	private static final int MAGIC = 0x46474131;
	/** Bytes each cube takes: kind, name and owner shorts, six floats, texels, a jaw byte. */
	private static final int CUBE_BYTES = 2 + 2 + 2 + 24 + 4 + 1;
	private static final Map<String, File> FILES = new HashMap<>();
	private static final Map<String, Piece[]> TABLES = new HashMap<>();

	/** A file read but not decoded: its strings, and where each table starts and how many cubes it has. */
	private record File(String path, ByteBuffer bytes, String[] strings, Kind[] kinds, Map<String, int[]> tables) {
	}

	private AnatomyData() {
	}

	/**
	 * Table {@code set} of {@code file} (sheep_trunk's "pieces", say). The file is read on first use, and each table in
	 * it decoded only when it is first asked for: the detail tables no one compares are never built.
	 */
	static synchronized Piece[] load(String file, String set) {
		return TABLES.computeIfAbsent(file + '/' + set, key -> decode(FILES.computeIfAbsent(file, AnatomyData::read), set));
	}

	private static File read(String file) {
		String path = "/assets/fluidgore/anatomy/" + file + ".bin";
		byte[] bytes;
		try (InputStream raw = AnatomyData.class.getResourceAsStream(path)) {
			if (raw == null) {
				throw new IllegalStateException("anatomy table " + path + " is missing from the jar");
			}

			bytes = raw.readAllBytes();
		} catch (IOException e) {
			throw new UncheckedIOException("could not read anatomy table " + path, e);
		}

		ByteBuffer in = ByteBuffer.wrap(bytes);
		if (in.getInt() != MAGIC) {
			throw new IllegalStateException(path + " is not an anatomy table");
		}

		String[] strings = new String[in.getInt()];
		for (int i = 0; i < strings.length; i++) {
			strings[i] = utf(in);
		}

		Map<String, int[]> tables = new HashMap<>();
		for (int s = in.getInt(); s > 0; s--) {
			String name = utf(in);
			int n = in.getInt();
			tables.put(name, new int[] {in.position(), n});
			in.position(in.position() + n * CUBE_BYTES);
		}

		return new File(path, in, strings, new Kind[strings.length], tables);
	}

	private static Piece[] decode(File file, String set) {
		int[] table = file.tables().get(set);
		if (table == null) {
			throw new IllegalStateException("anatomy table " + file.path() + " has no " + set);
		}

		// Each column in one bulk copy: reading cube by cube was twice as slow as the generated classes it replaces.
		ByteBuffer in = file.bytes().duplicate().position(table[0]);
		int n = table[1];
		short[] kind = new short[n];
		short[] names = new short[n];
		short[] owners = new short[n];
		float[] box = new float[n * 6];
		float[] texels = new float[n];
		byte[] jaw = new byte[n];
		in.asShortBuffer().get(kind);
		in.position(in.position() + n * 2);
		in.asShortBuffer().get(names);
		in.position(in.position() + n * 2);
		in.asShortBuffer().get(owners);
		in.position(in.position() + n * 2);
		in.asFloatBuffer().get(box);
		in.position(in.position() + n * 24);
		in.asFloatBuffer().get(texels);
		in.position(in.position() + n * 4);
		in.get(jaw);
		String[] strings = file.strings();
		Kind[] kinds = file.kinds();
		Piece[] pieces = new Piece[n];
		for (int i = 0, b = 0; i < n; i++, b += 6) {
			int k = kind[i] & 0xFFFF;
			Kind tissue = kinds[k] != null ? kinds[k] : (kinds[k] = Kind.valueOf(strings[k]));
			int owner = owners[i] & 0xFFFF;
			pieces[i] = new Piece(tissue, box[b], box[b + 1], box[b + 2], box[b + 3], box[b + 4], box[b + 5], jaw[i] != 0, texels[i],
					strings[names[i] & 0xFFFF], owner == 0xFFFF ? null : strings[owner]);
		}

		return pieces;
	}

	/** A {@code writeUTF} string: plain UTF-8 for these names (no NULs, nothing past the BMP; the packer checks). */
	private static String utf(ByteBuffer in) {
		int length = Short.toUnsignedInt(in.getShort());
		String s = new String(in.array(), in.position(), length, StandardCharsets.UTF_8);
		in.position(in.position() + length);
		return s;
	}
}
