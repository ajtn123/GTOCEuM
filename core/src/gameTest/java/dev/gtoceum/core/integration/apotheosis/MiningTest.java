// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.apotheosis;

import com.gregtechceu.gtceu.api.cover.filter.Filters;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.FluidVeinWorldEntry;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.ftb.mods.ftbultimine.api.shape.ShapeContext;
import dev.gtoceum.core.GtoceumCore;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.Optional;

public final class MiningTest {
    public static void check(GameTestHelper h, ServerPlayer player, ShapeContext area, BlockPos pos) {
        var gem = GemRegistry.INSTANCE.holder(Identifier.parse("apotheosis:overworld/earth"));
        var other = GemRegistry.INSTANCE.holder(Identifier.parse("apotheosis:overworld/royalty"));
        var select = new GemFilter(gem.getId(), Purity.FLAWLESS, false);
        var encoded = GemFilter.CODEC.encodeStart(NbtOps.INSTANCE, select).getOrThrow();
        var filter = GemFilter.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        var any = Filters.loadItemFilter(GemFilter.ITEM.asStack());
        var earth = gem.get().toStack(Purity.FLAWLESS);
        h.assertTrue(filter.equals(select) && filter.test(earth) && any.test(earth) && !any.test(Items.STONE.getDefaultInstance())
                && !filter.test(other.get().toStack(Purity.FLAWLESS)) && !filter.test(gem.get().toStack(Purity.PERFECT))
                && new GemFilter(null, Purity.FLAWLESS, true).test(gem.get().toStack(Purity.PERFECT)),
                "Gem type, purity, exclusion and GT filter registration");
        royalty(h, other.get(), pos);

        var tool = player.getMainHandItem();
        var rarity = RarityRegistry.INSTANCE.holder(Identifier.parse("apotheosis:mythic"));
        AffixHelper.setRarity(tool, rarity.get());
        var chain = AffixRegistry.INSTANCE.holder(GtoceumCore.id("ultimine"));
        var fluid = AffixRegistry.INSTANCE.holder(GtoceumCore.id("fluid"));
        h.assertTrue(chain.isBound() && fluid.isBound() && AffixRegistry.INSTANCE.holder(GtoceumCore.id("ore")).isBound(),
                "The mining affixes must load through Placebo");
        AffixHelper.applyAffix(tool, new AffixInstance(chain, 1, rarity, tool));
        AffixHelper.applyAffix(tool, new AffixInstance(fluid, 1, rarity, tool));
        h.assertTrue(area.maxBlocks() == 48 && MiningAffix.chainLimit(tool, 100, 128) == 128,
                "Mythic chain bonus respects the server cap");
        var level = h.getLevel();
        var data = BedrockFluidVeinSavedData.getOrCreate(level);
        var key = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        var holder = level.registryAccess().lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements()
                .filter(entry -> entry.value().canGenerate()).findFirst().orElseThrow();
        var entry = new FluidVeinWorldEntry(holder, 100, 123);
        var old = data.veinFluids.put(key, entry);
        try {
            NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos, Blocks.STONE.defaultBlockState(), null,
                    new ArrayList<>(), player, tool));
            h.assertTrue(entry.getOperationsRemaining() == 123, "Plain stone cannot restore deposits");
            NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos, Blocks.IRON_ORE.defaultBlockState(), null,
                    new ArrayList<>(), player, tool));
            h.assertTrue(entry.getOperationsRemaining() == 127, "Fake player restores 5% of 75 rounded to four operations");
            h.assertTrue(MiningAffix.restore(262499, 75, 75, 100000) == 262500 &&
                    MiningAffix.restore(150000, 5, 5, 100000) == 150000, "Never exceed a cap or reduce existing reserves");
        } finally {
            if (old == null) data.veinFluids.remove(key);
            else data.veinFluids.put(key, old);
        }
    }

    /** The Gem of the Royal Family turns the drops of an ore into one of its byproducts, but not a mined ore block. */
    private static void royalty(GameTestHelper h, Gem gem, BlockPos pos) {
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        h.assertTrue(gem.getBonus(LootCategory.forItem(pick)) instanceof OreByproductGemBonus,
                "The active mining bonus must match the replacement");
        var sent = Gem.CODEC.encodeStart(h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), gem).getOrThrow();
        var bonuses = sent.asCompound().orElseThrow().getListOrEmpty("bonuses");
        h.assertTrue(bonuses.size() == 4 && bonuses.toString().contains("gtoceum_core:ore_byproduct")
                && !bonuses.toString().contains("apotheosis:drop_transform"), "Clients get only the changed mining bonus");
        SocketHelper.setSockets(pick, 1);
        var stack = gem.toStack(Purity.PERFECT);
        pick = SocketHelper.socketGemInItem(pick, stack);
        var instance = SocketHelper.getGems(pick).stream().filter(GemInstance::isValid).findFirst().orElseThrow();
        int changed = 0, kept = 0;
        for (var block : new Block[]{Blocks.COPPER_ORE, Blocks.NETHER_QUARTZ_ORE, ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Tin)}) {
            var state = block.defaultBlockState();
            var drop = block == Blocks.COPPER_ORE ? new ItemStack(Items.RAW_COPPER, 3) : block == Blocks.NETHER_QUARTZ_ORE ?
                    new ItemStack(Items.QUARTZ, 3) : ChemicalHelper.get(TagPrefix.rawOre, GTMaterials.Tin, 3);
            int before = changed;
            for (int roll = 0; roll < 200; roll++) {
                var params = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.BLOCK_STATE, state)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withParameter(LootContextParams.TOOL, pick)
                        .create(LootContextParamSets.BLOCK);
                var context = new LootContext.Builder(params).create(Optional.empty());
                var loot = ObjectArrayList.of(drop.copy(), new ItemStack(block), new ItemStack(Items.STICK));
                instance.modifyLoot(loot, context);
                h.assertTrue(loot.get(1).is(block.asItem()) && loot.get(2).is(Items.STICK) && loot.getFirst().getCount() == 3,
                        "Only the ore's own drops change: " + loot);
                if (ItemStack.isSameItem(loot.getFirst(), drop)) kept++;
                else {
                    h.assertTrue(ChemicalHelper.getPrefix(loot.getFirst().getItem()) == TagPrefix.dust.get(), "Byproduct dust: " + loot);
                    changed++;
                }
            }
            h.assertTrue(changed - before > 40 && changed - before < 120, block + " changed " + (changed - before) + " of 200 times");
        }
        h.assertTrue(kept > changed, "A perfect gem works 40% of the time");
    }
}
