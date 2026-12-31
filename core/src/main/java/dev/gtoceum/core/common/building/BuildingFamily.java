// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Explicit allow-list. A second input is an alternative recipe, never another set of outputs. */
public record BuildingFamily(String name, List<Identifier> inputs, List<Form> forms, String surface) {
    public enum Form {
        BLOCK, BARK, STAIRS, SLAB, VERTICAL_SLAB, QUARTER_SLAB, WALL, PILLAR, FENCE, FENCE_GATE, BUTTON, PRESSURE_PLATE, PANE, SHELF
    }

    public record Entry(BuildingFamily family, Form form, Identifier id, Block source, Block block) {}

    public record Woodcut(Identifier input, Identifier result, int count) {
        public Identifier recipeId() {
            return GtoceumCore.id("building/woodcutting/" + (input + "/" + result).replace(':', '/'));
        }
    }

    public static final List<Woodcut> WOODCUTS = readTable("woodcuts.tsv", 3, fields ->
            new Woodcut(Identifier.parse(fields[0]), Identifier.parse(fields[1]), Integer.parseInt(fields[2])));
    private static final Map<Identifier, Identifier> WOODEN_SLABS = WOODCUTS.stream()
            .filter(cut -> cut.result().getPath().endsWith("_slab"))
            .collect(Collectors.toUnmodifiableMap(Woodcut::input, Woodcut::result));

    public Identifier id(Form form) {
        if (form == Form.BLOCK || form == Form.BARK) return GtoceumCore.id(name);
        String stem = name.endsWith("_bricks") ? name.substring(0, name.length() - 1) : name;
        return GtoceumCore.id(stem + "_" + form.name().toLowerCase(Locale.ROOT));
    }

    public boolean wood() {
        return inputs.getFirst().getPath().endsWith("_planks");
    }

    public boolean glass() {
        return name.equals("glass") || name.endsWith("_glass");
    }

    /** Resolve the actual horizontal item, including Botania's separate log and plank slabs. */
    public @Nullable Identifier woodenSlab() {
        if (wood() && forms.contains(Form.SLAB)) return id(Form.SLAB);
        return WOODEN_SLABS.get(inputs.getFirst());
    }

    public static List<BuildingFamily> load() {
        return readTable("families.tsv", 5, fields -> {
            var inputs = Arrays.stream(fields[1].split(",")).map(Identifier::parse).toList();
            var forms = Arrays.stream(fields[2].split(",")).map(s -> Form.valueOf(s.toUpperCase(Locale.ROOT))).toList();
            return new BuildingFamily(fields[0], inputs, forms, fields[3]);
        });
    }

    private static <T> List<T> readTable(String file, int columns, Function<String[], T> parse) {
        var stream = Objects.requireNonNull(BuildingFamily.class.getResourceAsStream("/building/" + file), file);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.startsWith("#") && !line.isBlank()).map(line -> {
                var fields = line.split("\t");
                if (fields.length != columns) throw new IllegalArgumentException("Invalid line in " + file + ": " + line);
                return parse.apply(fields);
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
