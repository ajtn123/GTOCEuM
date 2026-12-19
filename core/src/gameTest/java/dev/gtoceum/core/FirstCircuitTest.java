// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.steam.SteamVacuumPumpMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.UUID;

final class FirstCircuitTest {
    private FirstCircuitTest() {}

    private static ItemStack unique(GameTestHelper h, CraftingInput input, Identifier expected) {
        var level = h.getLevel();
        var matches = level.recipeAccess().recipeMap().byType(RecipeType.CRAFTING).stream()
                .filter(recipe -> recipe.value().matches(input, level)).toList();
        h.assertTrue(matches.size() == 1 && matches.getFirst().id().identifier().equals(expected),
                "Ambiguous crafting grid for " + expected + " " + matches.stream().map(r -> r.id().identifier()).toList());
        return matches.getFirst().value().assemble(input);
    }

    private static CraftingInput ring(ItemStack corner, ItemStack side) {
        return CraftingInput.of(3, 3, List.of(corner, side, corner, side, ItemStack.EMPTY, side, corner, side, corner));
    }

    static void recipes(GameTestHelper h) {
        var bolt = ChemicalHelper.get(TagPrefix.bolt, GTMaterials.Steel);
        var wire = ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Copper);
        var raw = unique(h, CraftingInput.of(3, 2, List.of(bolt, GTItems.GLASS_TUBE.asStack(), bolt, wire, wire, wire)),
                GtoceumCore.id("shaped/raw_vacuum_tube"));
        h.assertTrue(raw.is(GTOItems.RAW_VACUUM_TUBE.asItem()) && raw.getCount() == 1,
                "The grid makes an unsealed tube");
        var glass = new ItemStack(Items.GLASS);
        var iron = new ItemStack(Items.IRON_INGOT);
        unique(h, ring(glass, iron), GtoceumCore.id("shaped/matter_condenser"));
        if (ModList.get().isLoaded("stellaris"))
            unique(h, ring(iron, glass), Identifier.parse("stellaris:fluid_tank_t1"));
        var manager = h.getLevel().getServer().getRecipeManager();
        h.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE,
                        GtoceumCore.id("alloy_smelter/netherite_ingot"))).isPresent()
                        && manager.byKey(ResourceKey.create(Registries.RECIPE,
                        Identifier.parse("gtceu:alloy_smelter/alloy_smelt_netherite_to_ingot"))).isEmpty(),
                "Single netherite block casting recipe");
    }

    static void seal(GameTestHelper h) {
        var block = new BlockPos(4, 2, 4);
        h.setBlock(block, GTOMachines.STEAM_VACUUM_PUMP.first().get().getBlock());
        // A freshly placed machine binds its recipe handlers in onLoad.
        h.runAfterDelay(2, () -> runPump(h, h.absolutePos(block)));
    }

    private static void runPump(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var pump = (SteamVacuumPumpMachine) MetaMachine.getMachine(level, pos);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "TubeMaker"));
        var hand = InteractionHand.MAIN_HAND;
        var raw = GTOItems.RAW_VACUUM_TUBE.asStack(2);
        player.setItemInHand(hand, raw);
        player.setShiftKeyDown(true);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit));
        h.assertTrue(raw.getCount() == 2 && pump.getVacuumTier() == 0, "An idle pump must not seal a tube");
        pump.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.pipeHugeFluid, GTMaterials.Bronze));
        var logic = pump.getRecipeLogic();
        pump.steamTank.setFluidInTank(0, GTMaterials.Steam.getFluid(16000));
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking(), "Steam pump did not start with " + pump.importItems.getStackInSlot(0)
                + ", handlers " + pump.getCapabilitiesProxy().size() + ", candidates " + logic.searchRecipe().hasNext()
                + ", loaded recipes " + level.recipeAccess().recipeMap().byType(pump.getRecipeType()).size());
        // Exercise four real steam cycles. The pump refreshes its vacuum once per second.
        for (int i = 0; i < 1260; i++) {
            if (i % 250 == 0) pump.steamTank.setFluidInTank(0, GTMaterials.Steam.getFluid(16000));
            logic.serverTick();
        }
        h.assertTrue(logic.getTotalContinuousRunningTime() > 1200, "Steam pump stalled at "
                + logic.getTotalContinuousRunningTime() + " ticks, " + logic.getStatus());
        for (int second = 0; second < 59; second++) pump.updateVacuum(true);
        h.assertTrue(pump.getVacuumTier() == 0, "A minute of running makes the vacuum");
        h.runAfterDelay(22, () -> {
            h.assertTrue(pump.getVacuumTier() == 1, "Bronze vacuum pump must provide tier one");
            for (int second = 0; second < 60; second++) pump.updateVacuum(true);
            for (int second = 0; second < 30; second++) pump.updateVacuum(false);
            h.assertTrue(pump.getVacuumTier() == 1, "The vacuum lasts half a minute after two minutes of running");
            pump.updateVacuum(false);
            h.assertTrue(pump.getVacuumTier() == 0, "Then it is gone");
            pump.updateVacuum(true);
            pump.updateVacuum(true);
            h.assertTrue(pump.getVacuumTier() == 1, "The pump goes on from where it stopped");
            player.setShiftKeyDown(false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit));
            h.assertTrue(raw.getCount() == 2, "Normal click cannot spend a raw tube");
            player.setShiftKeyDown(true);
            var click = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit));
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos.above()).inflate(0.5),
                    entity -> entity.getItem().is(GTItems.VACUUM_TUBE.asItem()));
            h.assertTrue(click.isCanceled() && click.getCancellationResult() == InteractionResult.SUCCESS
                            && raw.getCount() == 1 && drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                    "Sneak-use should consume one raw tube and return one vacuum tube");
            h.succeed();
        });
    }
}
