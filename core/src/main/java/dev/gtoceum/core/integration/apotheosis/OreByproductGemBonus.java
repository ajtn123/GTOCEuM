// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/integration/apotheosis/OreByproductGemBonus.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Use Apotheosis' current bonus API, with purities in place of rarities.
// - Replace the bonus in the installed gem when the gems load, where GTOCore replaces the gem's whole file.
// - Find an ore's material through GregTech Modern 8's item tags.
package dev.gtoceum.core.integration.apotheosis;

import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.GemView;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.special.DropTransformBonus;
import dev.shadowsoffire.placebo.dynreg.RegistryCallback;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** Gives the Gem of the Royal Family in a mining tool a chance to turn an ore's drops into one of its byproducts. */
public final class OreByproductGemBonus extends GemBonus {
    private static final Identifier ID = GtoceumCore.id("ore_byproduct"), ROYALTY = Identifier.parse("apotheosis:overworld/royalty");
    private static final Codec<OreByproductGemBonus> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            gemClass(), Purity.mapCodec(Codec.floatRange(0, 1)).fieldOf("values").forGetter(bonus -> bonus.values))
            .apply(instance, OreByproductGemBonus::new));

    private final Map<Purity, Float> values;

    private OreByproductGemBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass);
        this.values = values;
    }

    public static void register() {
        GemBonus.CODEC.register(ID, CODEC);
        GemRegistry.INSTANCE.addCallback(RegistryCallback.reloadOnly(gems -> {
            var gem = gems.getValue(ROYALTY);
            if (gem != null) replace(gem);
        }));
    }

    /** Puts this bonus in the place of the gem's copper to gold one. Clients get the changed gem from the server. */
    @SuppressWarnings("unchecked")
    private static void replace(Gem gem) {
        try {
            // Apotheosis can add a bonus, but cannot replace an existing one. Change both the
            // serialized list and its lookup index, leaving bonuses from other mods intact.
            var bonuses = Gem.class.getDeclaredField("bonuses");
            bonuses.setAccessible(true);
            var current = (List<GemBonus>) bonuses.get(gem);
            var old = current.stream().filter(DropTransformBonus.class::isInstance).findFirst().orElse(null);
            if (old == null) return;
            var bonus = new OreByproductGemBonus(old.getGemClass(),
                    Map.of(Purity.FLAWED, 0.15f, Purity.NORMAL, 0.2f, Purity.FLAWLESS, 0.25f, Purity.PERFECT, 0.4f));
            var byCategory = Gem.class.getDeclaredField("bonusMap");
            byCategory.setAccessible(true);
            var index = (Map<LootCategory, GemBonus>) byCategory.get(gem);
            bonuses.set(gem, current.stream().map(each -> each == old ? bonus : each).toList());
            index.replaceAll((category, each) -> each == old ? bonus : each);
        } catch (ReflectiveOperationException e) {
            GtoceumCore.LOGGER.error("Could not change the bonus of {}", ROYALTY, e);
        }
    }

    @Override public Codec<OreByproductGemBonus> getCodec() { return CODEC; }

    @Override public boolean supports(Purity purity) { return values.containsKey(purity); }

    @Override
    public Component getSocketBonusTooltip(GemView gem, AttributeTooltipContext context) {
        return Component.translatable("gtoceum_core.gem.ore_byproduct", Affix.fmt(values.get(gem.purity()) * 100))
                .withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public void modifyLoot(GemInstance gem, ObjectArrayList<ItemStack> loot, LootContext context) {
        var state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        var material = state == null || loot.isEmpty() ? null : material(state);
        var ore = material == null ? null : material.getProperty(PropertyKey.ORE);
        if (ore == null || ore.getOreByProducts().size() == 0) return;
        var random = context.getRandom();
        if (random.nextFloat() >= values.get(gem.purity())) return;
        var byproducts = ore.getOreByProducts();
        var dust = ChemicalHelper.get(TagPrefix.dust, byproducts.get(random.nextInt(byproducts.size())).value());
        if (dust.isEmpty()) return;
        for (int i = 0; i < loot.size(); i++) {
            var drop = loot.get(i);
            // Silk touch keeps the ore.
            if (drop.isEmpty() || drop.is(state.getBlock().asItem()) || drop.is(Tags.Items.ORES)) continue;
            var entry = ChemicalHelper.getMaterialEntry(drop.getItem());
            if (entry != null && entry.material() == material) loot.set(i, dust.copyWithCount(drop.getCount()));
        }
    }

    private static @Nullable Material material(BlockState state) {
        if (state.getBlock() instanceof OreBlock ore) return ore.material;
        if (state.is(Tags.Blocks.ORES_QUARTZ)) return GTMaterials.NetherQuartz.get();
        if (!state.is(Tags.Blocks.ORES) || state.getBlock().asItem() == Items.AIR) return null;
        var entry = ChemicalHelper.getMaterialEntry(state.getBlock());
        return entry == null ? null : entry.material();
    }
}
