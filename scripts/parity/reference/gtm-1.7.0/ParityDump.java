package com.gregtechceu.gtceu.utils.dev;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntCircuitIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;
import com.gregtechceu.gtceu.common.data.GTRecipeCapabilities;
import com.gregtechceu.gtceu.core.mixins.IngredientAccessor;
import com.gregtechceu.gtceu.core.mixins.ItemValueAccessor;
import com.gregtechceu.gtceu.core.mixins.TagValueAccessor;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Upstream GregTech Modern 1.7.0's side of GTOCEuM's parity dump, for Minecraft 1.20.1. It writes the same files and recipe schema
 * as {@code utils/dev/ParityDump} on the GTOCEuM {@code 26.1.2-gto} branch. Local reference tooling only.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID)
@GameTestHolder(GTCEu.MOD_ID)
public final class ParityDump {

    public static final String PROPERTY = "gtceu.parityDump";
    private static final int MAX_DEPTH = 8;

    private final IdentityHashMap<Object, Boolean> path = new IdentityHashMap<>();

    private ParityDump() {}

    /** The 1.20.1 game test server refuses to start without a test. This one never runs: the dump exits first. */
    @GameTestGenerator
    public static List<TestFunction> placeholder() {
        return List.of(new TestFunction("parity", "parity_placeholder", "gtceu:parity_placeholder", 1, 0, false,
                helper -> helper.succeed()));
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        String dir = System.getProperty(PROPERTY);
        if (dir == null) return;
        try {
            new ParityDump().write(event.getServer(), Path.of(dir));
            GTCEu.LOGGER.info("Parity dump written to {}", dir);
        } catch (Throwable e) {
            GTCEu.LOGGER.error("Parity dump failed", e);
        }
        if (System.getProperty(PROPERTY + ".exit") != null) Runtime.getRuntime().halt(0);
    }

    private void write(MinecraftServer server, Path dir) throws IOException {
        Files.createDirectories(dir);

        JsonObject registries = new JsonObject();
        registries.add("item", ids(BuiltInRegistries.ITEM));
        registries.add("block", ids(BuiltInRegistries.BLOCK));
        registries.add("fluid", ids(BuiltInRegistries.FLUID));
        registries.add("block_entity_type", ids(BuiltInRegistries.BLOCK_ENTITY_TYPE));
        registries.add("entity_type", ids(BuiltInRegistries.ENTITY_TYPE));
        registries.add("recipe_type", ids(BuiltInRegistries.RECIPE_TYPE));
        save(dir, "registries", registries);

        JsonObject machines = new JsonObject();
        for (MachineDefinition def : GTRegistries.MACHINES) {
            JsonObject m = new JsonObject();
            m.addProperty("tier", def.getTier());
            JsonArray types = new JsonArray();
            if (def.getRecipeTypes() != null) {
                for (GTRecipeType type : def.getRecipeTypes()) types.add(type.registryName.toString());
            }
            m.add("recipe_types", types);
            machines.add(def.getId().toString(), m);
        }
        save(dir, "machines", machines);

        JsonObject covers = new JsonObject();
        GTRegistries.COVERS.keys().forEach(k -> covers.add(k.toString(), new JsonObject()));
        save(dir, "covers", covers);

        JsonObject materials = new JsonObject();
        for (Material material : GTCEuAPI.materialManager.getRegisteredMaterials()) {
            materials.add(material.getResourceLocation().toString(), fields(material, 0));
        }
        save(dir, "materials", materials);

        JsonObject types = new JsonObject();
        for (GTRecipeType type : GTRegistries.RECIPE_TYPES) types.add(type.registryName.toString(), fields(type, 0));
        save(dir, "recipe_types", types);

        JsonObject recipes = new JsonObject();
        for (var recipe : server.getRecipeManager().getRecipes()) {
            if (recipe instanceof GTRecipe gt) recipes.add(gt.getId().toString(), recipe(gt));
        }
        save(dir, "recipes", recipes);

        save(dir, "config", reflect(ConfigHolder.INSTANCE, 0));
    }

    private JsonObject recipe(GTRecipe recipe) {
        JsonObject r = new JsonObject();
        r.addProperty("type", recipe.recipeType.registryName.toString());
        r.addProperty("duration", recipe.duration);
        long eut = 0;
        for (Content c : recipe.tickInputs.getOrDefault(GTRecipeCapabilities.EU, List.of())) eut += (Long) c.content;
        for (Content c : recipe.tickOutputs.getOrDefault(GTRecipeCapabilities.EU, List.of())) eut -= (Long) c.content;
        r.addProperty("eut", eut);
        r.add("item_inputs", entries(recipe.inputs.get(GTRecipeCapabilities.ITEM)));
        r.add("item_outputs", entries(recipe.outputs.get(GTRecipeCapabilities.ITEM)));
        r.add("fluid_inputs", entries(recipe.inputs.get(GTRecipeCapabilities.FLUID)));
        r.add("fluid_outputs", entries(recipe.outputs.get(GTRecipeCapabilities.FLUID)));
        JsonObject other = new JsonObject();
        other(other, "in", recipe.inputs);
        other(other, "out", recipe.outputs);
        other(other, "tick_in", recipe.tickInputs);
        other(other, "tick_out", recipe.tickOutputs);
        r.add("other", other);
        JsonArray conditions = new JsonArray();
        recipe.conditions.forEach(c -> conditions.add(reflect(c, 0)));
        r.add("conditions", conditions);
        r.addProperty("data", String.valueOf(recipe.data));
        return r;
    }

    private void other(JsonObject out, String prefix, Map<RecipeCapability<?>, List<Content>> map) {
        map.forEach((cap, list) -> {
            if (cap == GTRecipeCapabilities.ITEM || cap == GTRecipeCapabilities.FLUID || cap == GTRecipeCapabilities.EU) {
                return;
            }
            JsonArray a = new JsonArray();
            list.forEach(c -> a.add(reflect(c.content, 0)));
            out.add(prefix + ":" + cap.name, a);
        });
    }

    private JsonArray entries(List<Content> list) {
        JsonArray a = new JsonArray();
        if (list == null) return a;
        for (Content c : list) {
            JsonObject o = new JsonObject();
            Object content = c.content;
            long amount = 1;
            String entry;
            if (content instanceof SizedIngredient sized) {
                amount = sized.getAmount();
                entry = item(sized.getInner());
            } else if (content instanceof Ingredient ingredient) {
                entry = item(ingredient);
            } else if (content instanceof FluidIngredient fluid) {
                amount = fluid.getAmount();
                entry = fluid(fluid);
            } else {
                entry = "custom:" + reflect(content, 0);
            }
            o.addProperty("i", entry);
            o.addProperty("n", amount);
            if (c.chance != c.maxChance) o.addProperty("chance", (long) c.chance * 10_000 / c.maxChance);
            a.add(o);
        }
        return a;
    }

    private String item(Ingredient ingredient) {
        if (ingredient instanceof SizedIngredient sized) return item(sized.getInner());
        if (ingredient instanceof IntCircuitIngredient) return "circuit:" + field(ingredient, "configuration");
        if (ingredient instanceof net.minecraftforge.common.crafting.StrictNBTIngredient) {
            ItemStack stack = ingredient.getItems()[0];
            return "item:" + key(stack.getItem()) + (stack.hasTag() ? stack.getTag().toString() : "");
        }
        if (ingredient.getClass() == Ingredient.class) {
            var values = ((IngredientAccessor) ingredient).getValues();
            List<String> names = new ArrayList<>();
            for (var v : values) {
                if (v instanceof TagValueAccessor tag) names.add("#" + tag.getTag().location());
                else if (v instanceof ItemValueAccessor item) names.add("item:" + key(item.getItem().getItem()) +
                        (item.getItem().hasTag() ? item.getItem().getTag().toString() : ""));
                else names.add("custom:" + reflect(v, 0));
            }
            return names.size() == 1 ? names.get(0) : names.stream().sorted().toList().toString();
        }
        return "custom:" + reflect(ingredient, 0);
    }

    private String fluid(FluidIngredient ingredient) {
        List<String> names = new ArrayList<>();
        for (var v : ingredient.values) {
            if (v instanceof FluidIngredient.TagValue) names.add("#" + ((TagKey<?>) field(v, "tag")).location());
            else v.getFluids().forEach(f -> names.add("fluid:" + key(f)));
        }
        Object nbt = field(ingredient, "nbt");
        return (names.size() == 1 ? names.get(0) : names.stream().sorted().toList().toString()) + (nbt != null ? nbt : "");
    }

    private static Object field(Object o, String name) {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                // look in the superclass
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("No field " + name + " in " + o.getClass());
    }

    private static <T> JsonArray ids(Registry<T> registry) {
        JsonArray a = new JsonArray();
        registry.keySet().stream().filter(k -> k.getNamespace().equals(GTCEu.MOD_ID)).map(ResourceLocation::toString)
                .sorted().forEach(a::add);
        return a;
    }

    /** IDs and display strings for objects that are compared by name, or null for other objects. */
    private String name(Object o) {
        if (o instanceof ResourceLocation id) return id.toString();
        if (o instanceof ResourceKey<?> key) return key.location().toString();
        if (o instanceof TagKey<?> tag) return "#" + tag.location();
        if (o instanceof Holder<?> holder) {
            return holder.unwrapKey().map(k -> k.location().toString()).orElseGet(() -> String.valueOf(holder));
        }
        if (o instanceof Material material) return "material:" + material.getResourceLocation();
        if (o instanceof GTRecipeType type) return type.registryName.toString();
        if (o instanceof MachineDefinition def) return def.getId().toString();
        if (o instanceof GTToolType tool) return "tool:" + tool.name;
        if (o instanceof MaterialFlag flag) return "flag:" + flag;
        if (o instanceof PropertyKey<?> key) return "property:" + key;
        if (o instanceof Component component) return component.getString();
        if (o instanceof Tag tag) return tag.toString();
        if (o instanceof ItemStack stack) {
            return stack.isEmpty() ? "empty" :
                    stack.getCount() + "x" + key(stack.getItem()) + (stack.hasTag() ? stack.getTag().toString() : "");
        }
        if (o instanceof FluidStack stack) {
            return stack.isEmpty() ? "empty" : stack.getAmount() + "x" + key(stack.getFluid());
        }
        if (o instanceof Ingredient ingredient) {
            return Arrays.stream(ingredient.getItems()).map(s -> "item:" + key(s.getItem())).sorted().toList()
                    .toString();
        }
        return key(o);
    }

    /** The registry ID of a registered game object, or null. */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static String key(Object o) {
        for (Registry<?> registry : List.of(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK,
                BuiltInRegistries.FLUID, BuiltInRegistries.ENTITY_TYPE, BuiltInRegistries.MOB_EFFECT,
                BuiltInRegistries.ENCHANTMENT, BuiltInRegistries.SOUND_EVENT)) {
            ResourceLocation id = ((Registry) registry).getKey(o);
            if (id != null && ((Registry) registry).containsKey(id) && ((Registry) registry).get(id) == o) {
                return id.toString();
            }
        }
        return null;
    }

    private JsonElement reflect(Object o, int depth) {
        if (o == null) return JsonNull.INSTANCE;
        if (o instanceof Boolean b) return new JsonPrimitive(b);
        if (o instanceof Number n) return new JsonPrimitive(n);
        if (o instanceof CharSequence || o instanceof Character) return new JsonPrimitive(o.toString());
        if (o instanceof Enum<?> e) return new JsonPrimitive(e.name());
        if (o instanceof Class<?> c) return new JsonPrimitive(c.getSimpleName());
        String name = name(o);
        if (name != null) return new JsonPrimitive(name);
        if (o instanceof HolderSet<?> set) {
            if (set.unwrapKey().isPresent()) return new JsonPrimitive("#" + set.unwrapKey().get().location());
            JsonArray a = new JsonArray();
            set.forEach(h -> a.add(name(h)));
            return a;
        }
        if (o instanceof Supplier<?> supplier && depth <= MAX_DEPTH) {
            try {
                return reflect(supplier.get(), depth + 1);
            } catch (Throwable e) {
                // some suppliers load client classes, which a server cannot
                return new JsonPrimitive("<supplier " + e.getClass().getSimpleName() + ">");
            }
        }
        if (o instanceof Function<?, ?> || o instanceof Runnable || o.getClass().isSynthetic() ||
                o.getClass().getName().contains("$$Lambda")) {
            return new JsonPrimitive("<function>");
        }
        if (depth > MAX_DEPTH || path.containsKey(o)) return new JsonPrimitive("<" + o.getClass().getSimpleName() + ">");
        path.put(o, true);
        try {
            if (o instanceof Map<?, ?> map) {
                JsonObject out = new JsonObject();
                new TreeMap<>(stringKeys(map)).forEach((k, v) -> out.add(k, reflect(v, depth + 1)));
                return out;
            }
            if (o instanceof Collection<?> || o.getClass().isArray()) {
                List<JsonElement> items = new ArrayList<>();
                Iterable<?> it = o instanceof Collection<?> c ? c : arrayList(o);
                for (Object e : it) items.add(reflect(e, depth + 1));
                if (o instanceof Set<?>) items.sort((a, b) -> a.toString().compareTo(b.toString()));
                JsonArray a = new JsonArray();
                items.forEach(a::add);
                return a;
            }
            return fields(o, depth);
        } finally {
            path.remove(o);
        }
    }

    /** An object's fields, including those of objects that are otherwise written by name. */
    private JsonObject fields(Object o, int depth) {
        path.put(o, true);
        try {
            JsonObject out = new JsonObject();
            out.addProperty("$class", o.getClass().getSimpleName());
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                if (c.getName().startsWith("java.") || c.getName().startsWith("net.minecraft.")) break;
                for (Field f : c.getDeclaredFields()) {
                    int mod = f.getModifiers();
                    if (Modifier.isStatic(mod) || Modifier.isTransient(mod) || f.isSynthetic() ||
                            f.getName().equals("hashCode") || f.getName().equals("hash")) {
                        continue;
                    }
                    try {
                        f.setAccessible(true);
                        out.add(f.getName(), reflect(f.get(o), depth + 1));
                    } catch (Throwable e) {
                        out.addProperty(f.getName(), "<" + e.getClass().getSimpleName() + ">");
                    }
                }
            }
            return out;
        } finally {
            path.remove(o);
        }
    }

    private Map<String, Object> stringKeys(Map<?, ?> map) {
        Map<String, Object> out = new TreeMap<>();
        map.forEach((k, v) -> {
            String key = name(k);
            out.put(key != null ? key : String.valueOf(k), v);
        });
        return out;
    }

    private static List<Object> arrayList(Object array) {
        int n = java.lang.reflect.Array.getLength(array);
        List<Object> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(java.lang.reflect.Array.get(array, i));
        return list;
    }

    private static void save(Path dir, String name, JsonElement json) throws IOException {
        Files.writeString(dir.resolve(name + ".json"),
                new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create().toJson(json));
    }
}
