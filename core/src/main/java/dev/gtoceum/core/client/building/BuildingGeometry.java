// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;

/** UVs follow the position on the source cube. Composite materials keep the tint index of each layer. */
final class BuildingGeometry {
    private final JsonObject textures = new JsonObject();
    private final JsonArray elements = new JsonArray();
    private final BuildingSurface surface;

    private BuildingGeometry(BuildingSurface surface) {
        this.surface = surface;
        BuildingSurface.bind(textures, "particle", surface.side());
        for (int i = 0; i < surface.layers().size(); ++i) {
            var layer = surface.layers().get(i);
            BuildingSurface.bind(textures, "side" + i, layer.side());
            BuildingSurface.bind(textures, "up" + i, layer.top());
            BuildingSurface.bind(textures, "down" + i, layer.bottom());
        }
    }

    private static JsonArray point(double x, double y, double z) {
        var a = new JsonArray(3);
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }

    private void box(double x, double y, double z, double x2, double y2, double z2, String... hidden) {
        var skip = List.of(hidden);
        for (int i = 0; i < surface.layers().size(); ++i) {
            var part = new JsonObject();
            part.add("from", point(x, y, z));
            part.add("to", point(x2, y2, z2));
            var faces = new JsonObject();
            for (String side : List.of("down", "up", "north", "south", "west", "east")) {
                if (skip.contains(side)) continue;
                var face = new JsonObject();
                String slot = side.equals("down") || side.equals("up") ? side : "side";
                face.addProperty("texture", "#" + slot + i);
                int tint = surface.layers().get(i).tint();
                if (tint >= 0) face.addProperty("tintindex", tint);
                boolean external = switch (side) {
                    case "north" -> z == 0;
                    case "south" -> z2 == 16;
                    case "west" -> x == 0;
                    case "east" -> x2 == 16;
                    case "down" -> y == 0;
                    default -> y2 == 16;
                };
                if (external) face.addProperty("cullface", side);
                faces.add(side, face);
            }
            part.add("faces", faces);
            elements.add(part);
        }
    }

    /** Recessed shaft and full-width collars make the column distinct without a new sprite. */
    private void column() {
        box(0, 0, 0, 16, 2, 16);
        box(0, 14, 0, 16, 16, 16);
        box(1, 2, 1, 15, 14, 15, "up", "down");
        for (int i : new int[] {2, 7, 12}) {
            box(i, 2, 0, i + 2, 14, 1, "up", "down", "south");
            box(i, 2, 15, i + 2, 14, 16, "up", "down", "north");
            box(0, 2, i, 1, 14, i + 2, "up", "down", "east");
            box(15, 2, i, 16, 14, i + 2, "up", "down", "west");
        }
    }

    static JsonObject make(BuildingSurface surface, String shape) {
        var model = new BuildingGeometry(surface);
        switch (shape) {
            case "pillar" -> model.column();
            case "vertical_slab" -> model.box(0, 0, 0, 16, 16, 8);
            // The stone stair blockstate supplies rotations and UV locks. Leave out the full base.
            case "quarter_stairs" -> model.box(8, 0, 0, 16, 8, 16);
            case "quarter_outer_stairs" -> model.box(8, 0, 8, 16, 8, 16);
            case "quarter_inner_stairs" -> {
                // No internal faces between the three eighths, even on glass.
                model.box(8, 0, 0, 16, 8, 8, "south");
                model.box(8, 0, 8, 16, 8, 16, "north", "west");
                model.box(0, 0, 8, 8, 8, 16, "east");
            }
            case "cube_bottom_top" -> model.box(0, 0, 0, 16, 16, 16);
            case "slab" -> model.box(0, 0, 0, 16, 8, 16);
            case "slab_top" -> model.box(0, 8, 0, 16, 16, 16);
            case "stairs", "inner_stairs", "outer_stairs" -> {
                model.box(0, 0, 0, 16, 8, 16);
                model.box(8, 8, shape.equals("outer_stairs") ? 8 : 0, 16, 16, 16, "down");
                if (shape.equals("inner_stairs")) model.box(0, 8, 8, 8, 16, 16, "down", "east");
            }
            case "template_wall_post" -> model.box(4, 0, 4, 12, 16, 12);
            case "template_wall_side" -> model.box(5, 0, 0, 11, 14, 8, "south");
            case "template_wall_side_tall" -> model.box(5, 0, 0, 11, 16, 8, "south");
            case "wall_inventory" -> {
                model.box(4, 0, 4, 12, 16, 12);
                model.box(5, 0, 0, 11, 13, 4, "south");
                model.box(5, 0, 12, 11, 13, 16, "north");
            }
            case "button" -> model.box(5, 0, 6, 11, 2, 10);
            case "button_pressed" -> model.box(5, 0, 6, 11, 1.02, 10);
            case "button_inventory" -> model.box(5, 6, 6, 11, 10, 10);
            case "pressure_plate_up" -> model.box(1, 0, 1, 15, 1, 15);
            case "pressure_plate_down" -> model.box(1, 0, 1, 15, 0.5, 15);
            default -> throw new IllegalArgumentException("Unsupported layered model " + shape);
        }
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/" + (shape.equals("pressure_plate_up") ? "thin_block" : "block"));
        json.add("textures", model.textures);
        json.add("elements", model.elements);
        return json;
    }
}
