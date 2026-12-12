// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * Reads GTOCore's structure files, named as GTOLib's reader, which GTOCore's machines use. The files are in the core's
 * jar at {@code /gtoceum_core/pattern/<name>.mbs}, under GTOCore's license (see NOTICE-GTO.md).
 * <p>
 * GTOLib is not available, so the format is read from the files: a gzip stream holding the int -1, the version 15, a
 * byte 1, the char, string and aisle directions as ordinals of UP, DOWN, LEFT, RIGHT, FRONT and BACK, a varint aisle
 * count, and per aisle a varint string count and its strings in modified UTF-8.
 */
public final class MultiBlockFileReader {

    private static final String[] DIRECTIONS = { "UP", "DOWN", "LEFT", "RIGHT", "FRONT", "BACK" };

    private MultiBlockFileReader() {}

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
