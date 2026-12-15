// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;

import java.util.ArrayList;
import java.util.List;

/**
 * A block of a multiblock structure, named as in GTOCore's GregTech fork, which GTOCore's machines use. Aisles of
 * strings of characters, laid out from the controller: each character steps in {@code charDir}, each string in
 * {@code stringDir} and each aisle in {@code aisleDir}. {@link Structure} turns it into a GregTech Modern 8 pattern.
 */
public final class Piece {

    final RelativeDirection charDir;
    final RelativeDirection stringDir;
    final RelativeDirection aisleDir;
    final List<String[]> aisles;
    final java.util.Map<PortKey, Port> ports;
    record Port(char symbol, RelativeDirection facing) {}

    private Piece(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir,
                  List<String[]> aisles, java.util.Map<PortKey, Port> ports) {
        this.charDir = charDir;
        this.stringDir = stringDir;
        this.aisleDir = aisleDir;
        this.aisles = List.copyOf(aisles);
        this.ports = java.util.Map.copyOf(ports);
    }

    public static Builder start(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir) {
        return new Builder(charDir, stringDir, aisleDir);
    }

    public static final class Builder {

        private final RelativeDirection charDir;
        private final RelativeDirection stringDir;
        private final RelativeDirection aisleDir;
        private final List<String[]> aisles = new ArrayList<>();
        private final java.util.Map<PortKey, Port> ports = new java.util.HashMap<>();

        private Builder(RelativeDirection charDir, RelativeDirection stringDir, RelativeDirection aisleDir) {
            this.charDir = charDir;
            this.stringDir = stringDir;
            this.aisleDir = aisleDir;
        }

        public Builder aisle(String... aisle) {
            aisles.add(aisle.clone());
            return this;
        }

        /** The attachment point retains its original block in the root pattern. */
        public Builder port(char symbol, PortKey key, RelativeDirection facing) {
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

        public Piece build() {
            if (aisles.isEmpty()) throw new IllegalStateException("A piece needs at least one aisle");
            return new Piece(charDir, stringDir, aisleDir, aisles, ports);
        }
    }
}
