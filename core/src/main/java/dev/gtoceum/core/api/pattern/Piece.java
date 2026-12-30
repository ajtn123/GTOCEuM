// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A block of a multiblock structure, named as in GTOCore's GregTech fork, which GTOCore's machines use. Aisles of
 * strings of characters, laid out from the controller: each character steps in {@code charDir}, each string in
 * {@code stringDir} and each aisle in {@code aisleDir}. {@link Structure} turns it into a GregTech Modern 8 pattern.
 * <p>
 * A character normally stands for itself. {@link Builder#remap} gives the characters of a piece other keys, so that
 * several pieces of one structure can use the same characters for different blocks.
 */
public final class Piece {

    final RelativeDirection charDir;
    final RelativeDirection stringDir;
    final RelativeDirection aisleDir;
    final List<String[]> aisles;
    final Map<PortKey, Port> ports;
    /** The key each character stands for, where it is not the character itself. */
    final Map<Character, String> aliases;
    record Port(String symbol, RelativeDirection facing) {}

    private Piece(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir,
                  List<String[]> aisles, Map<PortKey, Port> ports, Map<Character, String> aliases) {
        this.charDir = charDir;
        this.stringDir = stringDir;
        this.aisleDir = aisleDir;
        this.aisles = aisles.stream().map(String[]::clone).toList();
        this.ports = Map.copyOf(ports);
        this.aliases = Map.copyOf(aliases);
    }

    public static Builder start(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir) {
        return new Builder(charDir, stringDir, aisleDir);
    }

    /** The key a character stands for: its alias, or the character itself. */
    String keyOf(char symbol) {
        return aliases.getOrDefault(symbol, String.valueOf(symbol));
    }

    /** The character a port's symbol stands for in this piece, or 0 when the piece has no cell for it. */
    char charOf(String symbol) {
        for (Map.Entry<Character, String> alias : aliases.entrySet()) {
            if (alias.getValue().equals(symbol)) return alias.getKey();
        }
        return symbol.length() == 1 ? symbol.charAt(0) : 0;
    }

    public static final class Builder {

        private final RelativeDirection charDir;
        private final RelativeDirection stringDir;
        private final RelativeDirection aisleDir;
        private final List<String[]> aisles = new ArrayList<>();
        private final Map<PortKey, Port> ports = new HashMap<>();
        private final Map<Character, String> aliases = new HashMap<>();
        /** The cell a port declared for a symbol the piece does not hold goes behind: aisle, row and column. */
        private int[] behind;

        private Builder(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir) {
            this.charDir = charDir;
            this.stringDir = stringDir;
            this.aisleDir = aisleDir;
        }

        public Builder aisle(String... aisle) {
            aisles.add(aisle.clone());
            return this;
        }

        /** Put a controller one cell in front of an existing fitting, retaining the old shell's coordinates. */
        public Builder controllerInFrontOf(char fitting, char controller) {
            int[] cell = find(String.valueOf(fitting));
            if (cell == null || find(String.valueOf(controller)) != null) {
                throw new IllegalArgumentException("Expected one fitting and a free controller symbol");
            }
            cell[0] += switch (aisleDir) {
                case FRONT -> 1;
                case BACK -> -1;
                default -> throw new IllegalArgumentException("The fitting must face along the aisle axis");
            };
            if (cell[0] < 0 || cell[0] == aisles.size()) {
                String[] plane = new String[aisles.getFirst().length];
                java.util.Arrays.fill(plane, " ".repeat(aisles.getFirst()[0].length()));
                cell[0] = Math.max(0, cell[0]);
                aisles.add(cell[0], plane);
            }
            write(cell, controller);
            return this;
        }

        /** The attachment point retains its original block in the root pattern. */
        public Builder port(char symbol, PortKey key, RelativeDirection facing) {
            return port(String.valueOf(symbol), key, facing);
        }

        /**
         * A port on a symbol the piece does not hold yet goes on the cell behind {@link #portBehind}'s symbol, on
         * the side away from where the port faces. GTOCore's extension pieces mark the cell that meets the block
         * they attach to, and leave that cell out of the piece.
         */
        public Builder port(String symbol, PortKey key, RelativeDirection facing) {
            if (behind != null && symbol.length() == 1 && find(symbol) == null) {
                write(behindCell(facing), symbol.charAt(0));
                behind = null;
            }
            ports.put(key, new Port(symbol, facing));
            return this;
        }

        /** Marks the piece's first aisle as joining the piece before it. Towers are the only joins ported. */
        public Builder portBefore(PortKey key) {
            return this;
        }

        /** Marks the piece's last aisle as continued by the next piece, in the aisle direction. */
        public Builder portAfter(PortKey key) {
            return this;
        }

        /**
         * The cell with this symbol is where the block this piece attaches to sits; a port declared for a symbol
         * the piece does not hold goes on the cell behind it.
         */
        public Builder portBehind(char symbol) {
            int[] cell = find(String.valueOf(symbol));
            if (cell == null) throw new IllegalArgumentException("The piece has no " + symbol + " to put a port behind");
            behind = cell;
            return this;
        }

        /** Replaces each character of {@code from} with the character at the same place in {@code to}. */
        public Builder replace(String from, String to) {
            if (from.length() != to.length()) {
                throw new IllegalArgumentException("replace needs two strings of the same length");
            }
            for (String[] aisle : aisles) {
                for (int y = 0; y < aisle.length; y++) {
                    StringBuilder row = new StringBuilder(aisle[y]);
                    for (int x = 0; x < row.length(); x++) {
                        int i = from.indexOf(row.charAt(x));
                        if (i >= 0) row.setCharAt(x, to.charAt(i));
                    }
                    aisle[y] = row.toString();
                }
            }
            return this;
        }

        /**
         * Gives every character of the piece the key of a namespace, and {@code anchor} the remapped anchor key.
         * The cells of {@code erased}, as aisle, row and column, are left out of the piece.
         */
        public Builder remap(int namespace, char anchor, int[][] erased) {
            for (String[] aisle : aisles) {
                for (String row : aisle) {
                    for (char symbol : row.toCharArray()) {
                        if (symbol == ' ') continue;
                        aliases.put(symbol, symbol == anchor ? MultiBlockFileReader.REMAPPED_ANCHOR
                                : MultiBlockFileReader.namespace(namespace, symbol));
                    }
                }
            }
            for (int[] cell : erased) set(cell, ' ');
            if (find(MultiBlockFileReader.REMAPPED_ANCHOR) == null) {
                throw new IllegalArgumentException("The piece has no " + anchor + " to anchor on");
            }
            return this;
        }

        /** A character stands for a key other than itself. */
        Builder alias(char symbol, String key) {
            aliases.put(symbol, key);
            return this;
        }

        public Piece build() {
            if (aisles.isEmpty()) throw new IllegalStateException("A piece needs at least one aisle");
            return new Piece(charDir, stringDir, aisleDir, aisles, ports, aliases);
        }

        /** The cell a port facing {@code facing} goes on: the marked cell, one step away from where it faces. */
        private int[] behindCell(RelativeDirection facing) {
            int[] cell = behind.clone();
            if (facing == aisleDir) cell[0] -= 1;
            else if (facing == aisleDir.getOpposite()) cell[0] += 1;
            else if (facing == stringDir) cell[1] -= 1;
            else if (facing == stringDir.getOpposite()) cell[1] += 1;
            else if (facing == charDir) cell[2] -= 1;
            else if (facing == charDir.getOpposite()) cell[2] += 1;
            else throw new IllegalArgumentException("A port cannot face " + facing + " in this piece");
            return cell;
        }

        /** The one cell whose key is this symbol, as aisle, row and column, or null. */
        private int[] find(String symbol) {
            int[] found = null;
            for (int z = 0; z < aisles.size(); z++) {
                String[] rows = aisles.get(z);
                for (int y = 0; y < rows.length; y++) {
                    for (int x = 0; x < rows[y].length(); x++) {
                        char cell = rows[y].charAt(x);
                        if (cell == ' ' || !keyOf(cell).equals(symbol)) continue;
                        if (found != null) throw new IllegalArgumentException("The piece holds " + symbol + " twice");
                        found = new int[] { z, y, x };
                    }
                }
            }
            return found;
        }

        private String keyOf(char symbol) {
            return aliases.getOrDefault(symbol, String.valueOf(symbol));
        }

        private void write(int[] cell, char symbol) {
            check(cell);
            if (aisles.get(cell[0])[cell[1]].charAt(cell[2]) != ' ') {
                throw new IllegalArgumentException("The cell at aisle " + cell[0] + ", row " + cell[1] + ", column " +
                        cell[2] + " is not free");
            }
            set(cell, symbol);
        }

        private void set(int[] cell, char symbol) {
            check(cell);
            String row = aisles.get(cell[0])[cell[1]];
            aisles.get(cell[0])[cell[1]] = row.substring(0, cell[2]) + symbol + row.substring(cell[2] + 1);
        }

        private void check(int[] cell) {
            if (cell[0] < 0 || cell[0] >= aisles.size() || cell[1] < 0 || cell[1] >= aisles.get(cell[0]).length ||
                    cell[2] < 0 || cell[2] >= aisles.get(cell[0])[cell[1]].length()) {
                throw new IllegalArgumentException("The piece has no cell at aisle " + cell[0] + ", row " + cell[1] +
                        ", column " + cell[2]);
            }
        }
    }
}
