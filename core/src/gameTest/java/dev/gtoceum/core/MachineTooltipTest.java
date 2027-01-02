// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.tooltip.TipLayout;
import dev.gtoceum.core.api.tooltip.TipSpec;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltips;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltipsA;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Every machine tooltip can be built and is brief, and each of its lines has a text with the right number of values. The
 * machine catalog of the quest book has the rest, so it needs a page for every multiblock.
 */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MachineTooltipTest {
    private static final Pattern VALUE = Pattern.compile("%(?:(\\d+)\\$)?s");
    private static final TagKey<Item> CATALOG = TagKey.create(Registries.ITEM, GtoceumCore.id("catalog/machines"));
    /** More lines than this belong in the catalog. */
    private static final int MOST = 16;

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_machine_tooltips"), MachineTooltipTest::check));
    }

    private static JsonObject texts(String locale) {
        var all = new JsonObject();
        for (String namespace : new String[]{"gtceu", "gtoceum_core", "gtoceum_tooltips"}) {
            String path = "/assets/" + namespace + "/lang/" + locale + ".json";
            var type = namespace.equals("gtceu") ? com.gregtechceu.gtceu.GTCEu.class : GtoceumCore.class;
            try (var in = type.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("Missing " + path);
                JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                        .entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
            } catch (IOException e) {
                throw new IllegalStateException(path, e);
            }
        }
        return all;
    }

    private static void inspect(Component line, List<JsonObject> locales, Set<String> problems) {
        if (line.getContents() instanceof TranslatableContents text) {
            String key = text.getKey();
            if (key.startsWith("gtoceum_") || key.startsWith("recipe_type.")) {
                for (var locale : locales) {
                    if (!locale.has(key)) {
                        problems.add("no text " + key);
                        continue;
                    }
                    int next = 0, needed = 0;
                    var values = VALUE.matcher(locale.get(key).getAsString().replace("%%", ""));
                    while (values.find()) needed = Math.max(needed,
                            values.group(1) == null ? ++next : Integer.parseInt(values.group(1)));
                    if (needed > text.getArgs().length) problems.add("too few values " + key);
                }
            }
            for (Object value : text.getArgs()) if (value instanceof Component part) inspect(part, locales, problems);
        }
        line.getSiblings().forEach(part -> inspect(part, locales, problems));
    }

    private static List<Component> all(TipSpec spec) {
        var layout = new TipLayout();
        spec.addTo(layout);
        var lines = new ArrayList<Component>();
        layout.show(lines);
        return lines;
    }

    private static List<Component> tooltip(com.gregtechceu.gtceu.api.machine.MachineDefinition definition) {
        var lines = new ArrayList<Component>();
        definition.getTooltipBuilder().accept(definition.asStack(), lines);
        return lines;
    }

    private static void check(GameTestHelper helper) {
        var locales = List.of(texts("en_us"), texts("zh_cn"));
        var problems = new TreeSet<String>();
        int specs = 0;
        for (var type : List.of(GTOMachineTooltips.class, GTOMachineTooltipsA.class)) {
            for (var field : type.getDeclaredFields()) {
                if (field.getType() != TipSpec.class) continue;
                try {
                    field.setAccessible(true);
                    var lines = all((TipSpec) field.get(null));
                    if (lines.isEmpty()) problems.add("empty " + field.getName());
                    lines.forEach(line -> inspect(line, locales, problems));
                    specs++;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        int machines = 0;
        for (var definition : GTRegistries.MACHINES) {
            if (!definition.getId().getNamespace().equals(GtoceumCore.ID)) continue;
            var lines = tooltip(definition);
            lines.forEach(line -> inspect(line, locales, problems));
            if (!lines.isEmpty()) machines++;
            if (lines.size() > MOST) problems.add(lines.size() + " lines on " + definition.getId().getPath());
            if (definition instanceof MultiblockMachineDefinition && !definition.asStack().is(CATALOG))
                problems.add("no catalog page for " + definition.getId().getPath());
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " tooltip problems: " +
                problems.stream().limit(12).toList());
        helper.assertTrue(specs > 100 && machines > 250, "Tooltips of " + specs + " kinds on " + machines + " machines");
        helper.assertTrue(!tooltip(GTOMachines.CREATIVE_HEAT_SOURCE.get()).isEmpty(), "The creative heat source is marked");
        helper.succeed();
    }
}
