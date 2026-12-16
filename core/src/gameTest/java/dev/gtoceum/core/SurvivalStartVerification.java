// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.item.tool.ToolHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Gather distinct natural drops and consume actual crafting results in a disposable generated Overworld. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class SurvivalStartVerification {
    private final Map<Item, Integer> supply = new HashMap<>();
    private final List<BlockPos> grass = new ArrayList<>();
    private final List<BlockPos> logs = new ArrayList<>();
    private int gravel;
    private int leaves;

    @SubscribeEvent
    public static void run(ServerStartedEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.start")) return;
        var server = event.getServer();
        Thread.ofPlatform().daemon().name("Survival start").start(() -> {
            try {
                var test = new SurvivalStartVerification();
                var level = server.overworld();
                var spawn = server.submit(() -> level.getRespawnData().pos()).join();
                for (int radius = 0; radius <= 12 && !test.ready(); radius++) {
                    for (int dx = -radius; dx <= radius && !test.ready(); dx++) {
                        for (int dz = -radius; dz <= radius && !test.ready(); dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                            int x = (spawn.getX() >> 4) + dx;
                            int z = (spawn.getZ() >> 4) + dz;
                            server.submit(() -> test.gather(level, x, z)).join();
                        }
                    }
                }
                server.submit(() -> test.start(level)).join();
                GtoceumCore.LOGGER.info("Survival start passed");
            } catch (Throwable failure) {
                GtoceumCore.LOGGER.error("Survival start failed", failure);
            } finally {
                server.halt(false);
            }
        });
    }

    private int count(Item item) { return supply.getOrDefault(item, 0); }

    private boolean ready() {
        return count(Items.FLINT) >= 3 && count(Items.STICK) >= 2 && grass.size() >= 16 && logs.size() >= 8;
    }

    private void gather(ServerLevel level, int cx, int cz) {
        var chunk = level.getChunk(cx, cz);
        var at = new BlockPos.MutableBlockPos();
        for (int x = cx << 4; x < (cx + 1) << 4; x++) for (int z = cz << 4; z < (cz + 1) << 4; z++) {
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
            int low = Math.max(level.getMinY(), Math.min(48, top - 24));
            for (int y = top; y >= low; y--) {
                var state = chunk.getBlockState(at.set(x, y, z));
                if (state.isAir()) continue;
                if (state.is(Blocks.GRAVEL) && count(Items.FLINT) < 3) {
                    gatherDrops(level, at, ItemStack.EMPTY);
                    gravel++;
                } else if (state.is(BlockTags.LEAVES) && count(Items.STICK) < 2) {
                    gatherDrops(level, at, ItemStack.EMPTY);
                    leaves++;
                } else if (state.is(Blocks.SHORT_GRASS) && grass.size() < 64) grass.add(at.immutable());
                else if (state.is(BlockTags.LOGS) && logs.size() < 64) logs.add(at.immutable());
            }
        }
    }

    private void gatherDrops(ServerLevel level, BlockPos pos, ItemStack tool) {
        var state = level.getBlockState(pos);
        for (var stack : Block.getDrops(state, level, pos.immutable(), null, null, tool))
            supply.merge(stack.getItem(), stack.getCount(), Integer::sum);
    }

    private ItemStack take(Item item) {
        if (count(item) < 1) throw new IllegalStateException("Missing " + item + " from " + supply);
        supply.merge(item, -1, Integer::sum);
        return new ItemStack(item);
    }

    private ItemStack craft(ServerLevel level, int width, ItemStack... slots) {
        var grid = CraftingInput.of(width, slots.length / width, List.of(slots));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .orElseThrow(() -> new IllegalStateException("Missing crafting recipe for " + grid.items()));
        var output = recipe.value().assemble(grid);
        if (output.isEmpty()) throw new IllegalStateException("Empty result for " + recipe.id());
        GtoceumCore.LOGGER.info("Survival start crafted {} from {}", output, recipe.id().identifier());
        return output;
    }

    private void start(ServerLevel level) {
        GtoceumCore.LOGGER.info("Survival start seed {} sampled {} gravel and {} leaves, found {} grass and {} logs. Drops {}",
                level.getSeed(), gravel, leaves, grass.size(), logs.size(), supply);
        if (!ready()) throw new IllegalStateException("No starter materials within twelve chunks");
        var knife = craft(level, 1, take(Items.FLINT), take(Items.STICK));
        if (!knife.is(BuiltInRegistries.ITEM.getValue(Identifier.parse("farmersdelight:flint_knife"))))
            throw new IllegalStateException("Unexpected starter knife " + knife);
        var sample = grass.getFirst();
        for (var control : List.of(ItemStack.EMPTY, new ItemStack(Items.SHEARS))) {
            var drops = Block.getDrops(level.getBlockState(sample), level, sample, null, null, control);
            if (drops.stream().anyMatch(stack -> stack.is(GTOItems.PLANT_FIBER.asItem()))
                    || control.is(Items.SHEARS) && drops.stream().noneMatch(stack -> stack.is(Items.SHORT_GRASS)))
                throw new IllegalStateException("Incorrect short grass drops for " + control + ": " + drops);
        }
        for (var pos : grass) {
            gatherDrops(level, pos, knife);
            if (count(GTOItems.PLANT_FIBER.asItem()) > 0) break;
        }
        var axe = craft(level, 2, take(Items.FLINT), take(Items.FLINT), take(GTOItems.PLANT_FIBER.asItem()), take(Items.STICK));
        if (!axe.is(ToolHelper.get(GTToolType.AXE, GTMaterials.Flint).getItem()))
            throw new IllegalStateException("Unexpected starter axe " + axe);
        var planks = new ArrayList<ItemStack>();
        for (var pos : logs) {
            var log = level.getBlockState(pos).getBlock().asItem();
            gatherDrops(level, pos, axe);
            if (count(log) == 0) continue;
            var output = craft(level, 1, take(log));
            if (!output.is(ItemTags.PLANKS)) throw new IllegalStateException("Expected planks from " + log);
            for (int i = 0; i < output.getCount(); i++) planks.add(output.copyWithCount(1));
            if (planks.size() >= 4) break;
        }
        if (planks.size() < 4 || !craft(level, 2, planks.subList(0, 4).toArray(ItemStack[]::new)).is(Items.CRAFTING_TABLE))
            throw new IllegalStateException("Missing first crafting table");
    }
}
