// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Keep seed and shears drops ahead of the Stone Age knife fallback, preserving other mods' loot. */
public final class GrassFiber extends LootModifier {
    private static final MapCodec<GrassFiber> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, GrassFiber::new));

    public static void register(IEventBus bus) {
        DeferredRegister<MapCodec<? extends IGlobalLootModifier>> modifiers =
                DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, GtoceumCore.ID);
        modifiers.register("grass_fiber", () -> CODEC);
        modifiers.register(bus);
    }

    private GrassFiber(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    public MapCodec<GrassFiber> codec() {
        return CODEC;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (loot.stream().noneMatch(s -> s.is(Items.WHEAT_SEEDS) || s.is(Items.SHORT_GRASS)
                || s.is(GTOItems.PLANT_FIBER.asItem()))) {
            loot.add(new ItemStack(GTOItems.PLANT_FIBER.asItem()));
        }
        return loot;
    }
}
