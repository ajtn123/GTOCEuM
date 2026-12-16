// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/data/techtree/BaseNodes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve normal-preset prerequisites from a name-indexed registry and saved team history.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.util.StringRepresentable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Nodes are registered in dependency order. Only stable upstream names go into recipes and world saves. */
public final class ResearchNode implements StringRepresentable {
    private static final Map<String, ResearchNode> NODES = new LinkedHashMap<>();
    static {
        ResearchBranches.register();
    }

    public static final Codec<ResearchNode> CODEC = Codec.STRING.comapFlatMap(id -> {
        var node = NODES.get(id);
        return node == null ? DataResult.error(() -> "Unknown research node " + id) : DataResult.success(node);
    }, ResearchNode::getSerializedName);

    private final String id;
    private final int carrierTier;
    private final long computation;
    private final float discount;
    private final Supplier<String> discovery;
    private final ResearchPoints requirements;
    private final List<ResearchNode> prerequisites;

    private ResearchNode(String id, int carrierTier, long computation, float discount, Supplier<String> discovery,
                         ResearchPoints requirements, List<ResearchNode> prerequisites) {
        this.id = id;
        this.carrierTier = carrierTier;
        this.computation = computation;
        this.discount = discount;
        this.discovery = discovery;
        this.requirements = requirements;
        this.prerequisites = prerequisites;
    }

    static ResearchNode register(String id, int carrierTier, long computation, float discount, Supplier<String> discovery,
                                 ResearchPoints requirements, ResearchNode... prerequisites) {
        if (computation < 0 || !(discount >= 0 && discount <= 1)) throw new IllegalArgumentException(id);
        if (carrierTier < 0 || carrierTier > 7) throw new IllegalArgumentException(id);
        var node = new ResearchNode(id, carrierTier, computation, discount, discovery, requirements, List.of(prerequisites));
        if (NODES.putIfAbsent(id, node) != null) throw new IllegalArgumentException("Duplicate research node " + id);
        return node;
    }

    public static ResearchNode require(String id) {
        var node = NODES.get(id);
        if (node == null) throw new IllegalArgumentException("Unknown research node " + id);
        return node;
    }

    public static Collection<ResearchNode> values() {
        return Collections.unmodifiableCollection(NODES.values());
    }

    public static ResearchNode component(int tier) {
        int index = tier - GTValues.LuV;
        return require("component_in_assembly_line" + (index == 0 ? "" : index));
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public ResearchPoints requirements() {
        return requirements;
    }

    public int carrierTier() {
        return carrierTier;
    }

    public String discoveryKey() {
        return discovery.get();
    }

    public List<ResearchNode> prerequisites() {
        return prerequisites;
    }

    public Component title() {
        return Component.translatableWithFallback("gtoceum_core.technology." + id, id.replace('_', ' '));
    }

    public Component scanName() {
        String key = discoveryKey();
        int split = key.indexOf('/');
        Identifier target = Identifier.parse(key.substring(split + 1));
        return switch (key.substring(0, split)) {
            case "item" -> BuiltInRegistries.ITEM.getOptional(target)
                    .map(item -> item.getDefaultInstance().getHoverName()).orElse(Component.literal(key));
            case "fluid" -> BuiltInRegistries.FLUID.getOptional(target)
                    .map(fluid -> fluid.getFluidType().getDescription()).orElse(Component.literal(key));
            case "material" -> GTRegistries.MATERIALS.getOptional(target)
                    .<Component>map(material -> material.getLocalizedName()).orElse(Component.literal(key));
            default -> Component.literal(key);
        };
    }

    public long requiredWork(boolean scanned) {
        return scanned ? (long) (computation * (1 - discount)) : computation;
    }

    public long requiredWork(TeamResearch history, UUID team) {
        return requiredWork(history.scanned(team, discovery.get()));
    }

    public boolean prerequisitesMet(TeamResearch history, UUID team) {
        if (team == null) return false;
        for (var parent : prerequisites) if (!parent.unlocked(history, team)) return false;
        return true;
    }

    public boolean unlocked(TeamResearch history, UUID team) {
        if (!prerequisitesMet(history, team) || history.work(team, this) < requiredWork(history, team)) return false;
        var points = history.points(team);
        for (var entry : requirements.values().entrySet()) {
            if (points.get(entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    public static boolean isDiscovery(String key, String group) {
        for (var node : NODES.values()) {
            String target = node.discovery.get();
            if (target.equals(key) || target.equals(group)) return true;
        }
        return false;
    }
}
