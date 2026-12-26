// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

/**
 * A fixed work envelope. The origin is the centre of the first layer, never the controller.
 * Addresses increase from the surface down, then by row. They remain stable when a cut is
 * interrupted, including at the edge of a terrace or in the middle of an access gallery.
 */
public record MinePlan(int x, int y, int z, int radius, int depth, Method method) {
    public enum Method { SHAFT, PIT, RAISE }

    public static final int BENCH = 4;
    public static final int SETBACK = 2;
    public static final int MAX_RADIUS = 128;
    public static final int MAX_DEPTH = 512;

    public MinePlan {
        if (radius < 1 || radius > MAX_RADIUS || depth < 1 || depth > MAX_DEPTH || method == null ||
                method == Method.PIT && depth > pitDepth(radius)) {
            throw new IllegalArgumentException("Invalid mining envelope");
        }
    }

    public static int pitDepth(int radius) {
        return (1 + radius / SETBACK) * BENCH;
    }

    public int width() {
        return radius * 2 + 1;
    }

    public int layerSize() {
        return width() * width();
    }

    public int end() {
        return depth * layerSize();
    }

    public int volume() {
        int total = 0;
        for (int layer = 0; layer < depth; layer++) {
            int side = width() - 2 * inset(layer);
            total += side * side;
        }
        return total;
    }

    public int inset(int layer) {
        return method == Method.PIT ? SETBACK * (layer / BENCH) : 0;
    }

    public int layer(int address) {
        return address / layerSize();
    }

    // Each bench is a continuous traverse. The gantry reverses at the ends of rows and layers.
    private boolean returning(int address) {
        return method == Method.PIT && (address / width() & 1) != 0;
    }

    public int xAt(int address) {
        int column = address % width();
        return returning(address) ? x + radius - column : x - radius + column;
    }

    public int yAt(int address) {
        return y + (method == Method.RAISE ? 1 : -1) * layer(address);
    }

    public int zAt(int address) {
        int row = address / width() % width();
        return method == Method.PIT && (layer(address) & 1) != 0 ? z + radius - row : z - radius + row;
    }

    public int centre(int layer) {
        return layer * layerSize() + layerSize() / 2;
    }

    public int first(int layer) {
        return layer >= depth ? end() : layer * layerSize() + (width() + 1) * inset(layer);
    }

    /** Walk across rows, skipping the untouched ledges entirely. */
    public int next(int address) {
        int layer = layer(address);
        int edge = inset(layer);
        if (address % width() < width() - edge - 1) return address + 1;
        if (address / width() % width() < width() - edge - 1) return address + 1 + 2 * edge;
        return first(layer + 1);
    }

    /** Skip only the rest of this chunk row when its palette contains no possible target. */
    public int afterChunkRow(int address) {
        int rowLeft = width() - 1 - inset(layer(address)) - address % width();
        int localX = xAt(address) & 15;
        return next(address + Math.min(rowLeft, returning(address) ? localX : 15 - localX));
    }

    /** One connected step to a selected target, staying on the current horizon. */
    public int step(int head, int target) {
        if (layer(head) != layer(target)) throw new IllegalArgumentException("Gallery crosses horizons");
        int dx = Integer.compare(xAt(target), xAt(head));
        return head + (dx != 0 ? dx : width() * Integer.compare(zAt(target), zAt(head)));
    }
}
