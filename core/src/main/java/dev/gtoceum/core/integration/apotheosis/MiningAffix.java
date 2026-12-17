// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/apotheosis/{NumeralStatsAffix,FTBUltimineAffix,BedrockMineRestoreAffix}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the current Placebo codec registry and GT saved data. Restrict bonuses to enabled deposits.

package dev.gtoceum.core.integration.apotheosis;

import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockore.BedrockOreVeinSavedData;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixDefinition;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.placebo.util.StepFunction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Locale;
import java.util.Map;

public final class MiningAffix extends Affix {
    private enum Effect implements StringRepresentable {
        ULTIMINE, ORE, FLUID;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        boolean enabled() {
            if (this == ULTIMINE) return ModList.get().isLoaded("ftbultimine");
            return !ConfigHolder.INSTANCE.worldgen.oreVeins.infiniteBedrockOresFluids &&
                    (this != ORE || ConfigHolder.INSTANCE.machines.doBedrockOres);
        }
    }

    private static final Codec<MiningAffix> CODEC = RecordCodecBuilder.create(i -> i.group(
            affixDef(), StringRepresentable.fromEnum(Effect::values).fieldOf("effect").forGetter(a -> a.effect),
            LootRarity.mapCodec(StepFunction.CODEC).fieldOf("values").forGetter(a -> a.values)
    ).apply(i, MiningAffix::new));

    private final Effect effect;
    private final Map<LootRarity, StepFunction> values;

    private MiningAffix(AffixDefinition definition, Effect effect, Map<LootRarity, StepFunction> values) {
        super(definition);
        this.effect = effect;
        this.values = values;
    }

    public static void register() {
        AffixRegistry.SERIALIZER.register(GtoceumCore.id("mining"), CODEC);
    }

    @Override public Codec<? extends Affix> getCodec() { return CODEC; }

    @Override public boolean canApplyTo(ItemStack stack, LootCategory category, LootRarity rarity) {
        return effect.enabled() && category == dev.shadowsoffire.apotheosis.Apoth.LootCategories.BREAKER && values.containsKey(rarity);
    }

    private float value(AffixInstance instance) {
        var steps = values.get(instance.getRarity());
        return steps == null ? 0 : steps.get(instance.level());
    }

    @Override public MutableComponent getDescription(AffixInstance instance, AttributeTooltipContext context) {
        float bonus = value(instance);
        var key = "affix." + id() + ".desc";
        if (effect == Effect.ULTIMINE) return Component.translatable(key, fmt(bonus * 100));
        return Component.translatable(key, Math.round(bonus), fmt(Math.max(100, bonus * 3.5f)));
    }

    @Override public Component getAugmentingText(AffixInstance instance, AttributeTooltipContext context) {
        var steps = values.get(instance.getRarity());
        var text = getDescription(instance, context);
        if (steps == null || steps.isConstant()) return text;
        float factor = effect == Effect.ULTIMINE ? 100 : 1;
        return text.append(valueBounds(Component.literal(fmt(steps.min() * factor)),
                Component.literal(fmt(steps.max() * factor))));
    }

    public static int chainLimit(ItemStack stack, int base, int ceiling) {
        for (var instance : AffixHelper.getAffixes(stack).values()) {
            if (instance.isValid() && instance.getAffix() instanceof MiningAffix affix && affix.effect == Effect.ULTIMINE)
                return Math.min(ceiling, (int) (base * (1 + affix.value(instance))));
        }
        return base;
    }

    // Apotheosis invokes onBlockBreak during a cancellable attempt, before claims and other vetoes are final.
    // Use the tool that actually harvested the ore, even if a chained break changed the player's held stack.
    public static void mined(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player) || !event.getState().is(Tags.Blocks.ORES)
                || !event.getTool().has(dev.shadowsoffire.apotheosis.Apoth.Components.AFFIXES)) return;
        for (var instance : AffixHelper.getAffixes(event.getTool()).values()) {
            if (instance.isValid() && instance.getAffix() instanceof MiningAffix affix &&
                    affix.effect != Effect.ULTIMINE && affix.effect.enabled())
                affix.restore(instance, player, event.getLevel(), event.getPos());
        }
    }

    private void restore(AffixInstance instance, Player player, ServerLevel server, net.minecraft.core.BlockPos pos) {
        float bonus = value(instance);
        int amount = Math.round(bonus * (player instanceof FakePlayer ? .05f : 1f));
        if (amount <= 0) return;
        int x = SectionPos.blockToSectionCoord(pos.getX());
        int z = SectionPos.blockToSectionCoord(pos.getZ());
        if (effect == Effect.ORE) {
            var data = BedrockOreVeinSavedData.getOrCreate(server);
            var entry = data.getOreVeinWorldEntry(x, z);
            if (entry == null || entry.getDefinition() == null) return;
            int current = entry.getOperationsRemaining();
            int next = restore(current, amount, bonus, BedrockOreVeinSavedData.MAXIMUM_VEIN_OPERATIONS);
            if (next <= current) return;
            entry.setOperationsRemaining(next);
            data.setDirty();
        } else {
            var data = BedrockFluidVeinSavedData.getOrCreate(server);
            var entry = data.getFluidVeinWorldEntry(x, z);
            if (entry == null || entry.getDefinition() == null) return;
            int current = entry.getOperationsRemaining();
            int next = restore(current, amount, bonus, BedrockFluidVeinSavedData.MAXIMUM_VEIN_OPERATIONS);
            if (next <= current) return;
            entry.setOperationsRemaining(next);
            data.setDirty();
        }
    }

    static int restore(int current, int amount, float bonus, int maximum) {
        int cap = Math.round(maximum * Math.max(1f, bonus * .035f));
        return Math.max(current, (int) Math.min(cap, (long) current + amount));
    }
}
