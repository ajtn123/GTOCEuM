// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.UnaryOperator;
import java.util.zip.GZIPInputStream;

/**
 * Reads GTOCore's structure files, named as GTOLib's reader, which GTOCore's machines use. The files are in the core's
 * jar at {@code /gtoceum_core/pattern/<name>.mbs}, under GTOCore's license (see NOTICE-GTO.md).
 * <p>
 * GTOLib is not available, so the format is read from the files: a gzip stream holding the int -1, the version 15, a
 * byte 1, the char, string and aisle directions as ordinals of UP, DOWN, LEFT, RIGHT, FRONT and BACK, a varint aisle
 * count, and per aisle a varint string count and its strings in modified UTF-8.
 * <p>
 * The piece transformations are written from GTOCore's use of them. {@link #portBehind} marks the cell where the
 * block a piece attaches to sits; a port on a symbol the piece does not hold goes on the cell behind it. {@link
 * #remapAll} gives a piece's characters the keys of a namespace, so that pieces of one structure can use the same
 * characters for different blocks.
 */
public final class MultiBlockFileReader {

    /** The key a remapped piece's anchor character stands for. */
    public static final String REMAPPED_ANCHOR = "remapped_anchor";

    private static final String[] DIRECTIONS = { "UP", "DOWN", "LEFT", "RIGHT", "FRONT", "BACK" };

    private MultiBlockFileReader() {}

    /** The key a character of a piece remapped to a namespace stands for. */
    public static String namespace(int namespace, char symbol) {
        return namespace + ":" + symbol;
    }

    /** The piece of a structure file, changed by {@code change}. */
    public static Piece.Builder piece(String name, UnaryOperator<Piece.Builder> change) {
        return change.apply(piece(name));
    }

    /** Replaces each character of {@code from} with the character at the same place in {@code to}. */
    public static UnaryOperator<Piece.Builder> replace(String from, String to) {
        return builder -> builder.replace(from, to);
    }

    /**
     * Marks the cell with this symbol as the place of the block the piece attaches to. A port declared afterwards
     * for a symbol the piece does not hold goes on the cell behind it.
     */
    public static UnaryOperator<Piece.Builder> portBehind(char symbol) {
        return builder -> builder.portBehind(symbol);
    }

    /** Gives every character of the piece the key of a namespace, and {@code anchor} the remapped anchor key. */
    public static UnaryOperator<Piece.Builder> remapAll(int namespace, char anchor) {
        return builder -> builder.remap(namespace, anchor, new int[0][]);
    }

    /**
     * Gives every character of the piece the key of a namespace, and {@code anchor} the remapped anchor key. The
     * cells of {@code erased}, as aisle, row and column, are left out of the piece.
     */
    public static UnaryOperator<Piece.Builder> remapAll(int namespace, char anchor, int[][] erased) {
        return builder -> builder.remap(namespace, anchor, erased);
    }

    /** Deployment layouts use the same format with one row per vertical layer. */
    public static java.util.List<String[]> platform(String name) {
        return piece("platforms/" + name).build().aisles;
    }

    public static Piece.Builder piece(String name) {
        String path = "/gtoceum_core/pattern/" + name + ".mbs";
        try (InputStream raw = MultiBlockFileReader.class.getResourceAsStream(path)) {
            if (raw == null) throw new IllegalArgumentException("Missing structure file " + path);
            var in = new DataInputStream(new GZIPInputStream(raw));
            if (in.readInt() != -1 || in.readUnsignedByte() != 15 || in.readUnsignedByte() != 1) {
                throw new IllegalArgumentException("Unknown structure file format in " + path);
            }
            var builder = Piece.start(direction(in), direction(in), direction(in));
            int aisles = varint(in);
            for (int a = 0; a < aisles; a++) {
                String[] rows = new String[varint(in)];
                for (int r = 0; r < rows.length; r++) {
                    byte[] bytes = new byte[in.readUnsignedShort()];
                    in.readFully(bytes);
                    rows[r] = new String(bytes, StandardCharsets.UTF_8);
                }
                builder.aisle(rows);
            }
            return builder;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read structure file " + path, e);
        }
    }

    private static RelativeDirection direction(DataInputStream in) throws IOException {
        return RelativeDirection.valueOf(DIRECTIONS[in.readUnsignedByte()]);
    }

    private static int varint(DataInputStream in) throws IOException {
        int value = 0;
        for (int shift = 0;; shift += 7) {
            int b = in.readUnsignedByte();
            value |= (b & 0x7f) << shift;
            if ((b & 0x80) == 0) return value;
        }
    }
}
