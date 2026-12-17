// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.client.color.GTItemTints;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.client.renderer.item.CompositeModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Compose a small set of animated rims with the current, potentially resource-pack supplied, GT icons. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class MaterialHalos {
    private static final Set<String> ISOTOPE_ICONS = Set.of("particle_source", "beryllium_target",
            "stainless_steel_target", "zirconium_carbide_target", "breeder_rod");
    private static Map<Identifier, Identifier> layers = Map.of();

    private MaterialHalos() {}

    @SubscribeEvent
    public static void collect(RegisterClientExtensionsEvent event) {
        var ids = new HashMap<Identifier, Identifier>();
        ids.put(GtoceumCore.id("atomic_archives"), GtoceumCore.id("halo/quantum"));
        ids.put(GtoceumCore.id("microcosm"), GtoceumCore.id("halo/cosmic"));
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof TagPrefixItem form)) continue;
            var icon = form.tagPrefix.getMaterialIconType(form.material);
            if (icon != null && ISOTOPE_ICONS.contains(icon.name())) {
                // GT normally reuses the isotope color for layer 1. Our second layer is the metal housing.
                GTItemTints.register((stack, layer) -> layer == 1 ? -1 : form.material.getLayerARGB(layer), form);
            }
            String glow = rim(form);
            if (glow != null) ids.put(BuiltInRegistries.ITEM.getKey(item), GtoceumCore.id("halo/" + glow));
        }
        layers = Map.copyOf(ids);
    }

    private static @Nullable String rim(TagPrefixItem form) {
        switch (form.tagPrefix.name) {
            case "particle_source", "excited_beryllium_target", "excited_stainless_steel_target",
                    "excited_zirconium_carbide_target", "breeder_rod" -> { return "radioactive"; }
        }
        var set = form.material.getMaterialIconSet().id;
        if (!set.getNamespace().equals(GtoceumCore.ID)) return null;
        return switch (set.getPath()) {
            case "amprosium", "neutronium" -> "white";
            case "quantum_chromo_dynamically" -> "quantum";
            case "chaos", "chaos_infinity_old" -> "chaos";
            case "cosmic_neutronium" -> "neutron";
            case "magnetohydrodynamically_constrained_star_matter" -> "star";
            case "infinity", "eternity" -> "infinite";
            case "magmatter" -> "magmatter";
            case "cosmic_translucent" -> "astral";
            case "astroid" -> "asteroid";
            default -> null;
        };
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        // Only use this reload's models. Never retain a previous atlas or model bakery.
        var models = event.getBakingResult().itemStackModels();
        int combined = 0;
        for (var entry : layers.entrySet()) {
            var base = models.get(entry.getKey());
            var rim = models.get(entry.getValue());
            if (base == null || rim == null) continue;
            models.put(entry.getKey(), new CompositeModel(List.of(rim, base)));
            combined++;
        }
        GtoceumCore.LOGGER.info("Applied {} animated material halos to {} selected items", combined, layers.size());
    }
}
