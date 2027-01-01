// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTItems;
import de.maxhenkel.easyvillagers.datacomponents.VillagerData;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.machine.noenergy.VillageTradingStationMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.Collections;
import java.util.Optional;

final class MagicEconomyTest {
    static void check(GameTestHelper h) {
        var level = h.getLevel();
        var gem = CoreRecipes.modItem("ars_nouveau:source_gem");
        var block = CoreRecipes.modItem("ars_nouveau:source_gem_block");
        var small = CraftingInput.of(2, 2, Collections.nCopies(4, new ItemStack(gem)));
        var full = CraftingInput.of(3, 3, Collections.nCopies(9, new ItemStack(gem)));
        var unpack = CraftingInput.of(1, 1, java.util.List.of(new ItemStack(block)));
        var manager = level.recipeAccess();
        h.assertFalse(manager.getRecipeFor(RecipeType.CRAFTING, small, level)
                .map(r -> r.value().assemble(small).is(block)).orElse(false), "Four gems made a block");
        var packed = manager.getRecipeFor(RecipeType.CRAFTING, full, level).orElseThrow().value()
                .assemble(full);
        var gems = manager.getRecipeFor(RecipeType.CRAFTING, unpack, level).orElseThrow().value()
                .assemble(unpack);
        h.assertTrue(packed.is(block) && packed.getCount() == 1 && gems.is(gem) && gems.getCount() == 9,
                "Source Gem crafting must conserve nine units");

        var pos = h.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(pos, MagicPorts.VILLAGE_TRADING_STATION.getBlock().defaultBlockState());
        var station = (VillageTradingStationMachine) MetaMachine.getMachine(level, pos);
        var person = EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        var offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 2), Optional.of(new ItemCost(Items.BOOK)),
                new ItemStack(Items.BOOKSHELF), 1, 0, 0));
        person.setOffers(offers);
        var stack = new ItemStack(CoreRecipes.modItem("easy_villagers:villager"));
        VillagerData.applyToItem(stack, person);
        station.villagers.setStackInSlot(0, stack);
        station.input.setStackInSlot(0, new ItemStack(Items.EMERALD, 4));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "MagicTester"));
        var slot = station.villagerSlot(0);
        h.assertTrue(slot.mayPickup(player), "A villager without a trade should be removable");
        station.select(0, 1);
        h.assertFalse(slot.mayPickup(player), "Selecting a trade must lock its villager");
        station.select(0, 0);
        h.assertTrue(slot.mayPickup(player), "Clearing the trade must unlock the same slot");
        h.assertFalse(slot.canTake(false).mayPickup(player), "The trade condition must respect slot permissions");
        station.select(0, 1);
        station.process(false);
        h.assertTrue(station.input.getStackInSlot(0).getCount() == 4, "Missing second payment");
        station.input.setStackInSlot(1, new ItemStack(Items.BOOK, 2));
        for (int i = 0; i < 9; i++) station.output.setStackInSlot(i, new ItemStack(Items.STONE, 64));
        station.process(false);
        h.assertTrue(station.input.getStackInSlot(0).getCount() == 4, "Blocked output consumed payment");
        station.output.setStackInSlot(0, ItemStack.EMPTY);
        station.process(false);
        station.process(false);
        h.assertTrue(station.output.getStackInSlot(0).is(Items.BOOKSHELF) &&
                station.output.getStackInSlot(0).getCount() == 1 && station.input.getStackInSlot(0).getCount() == 2,
                "Trade stock persisted in the villager");
        station.process(true);
        h.assertTrue(station.output.getStackInSlot(0).getCount() == 2 && station.input.isEmpty(), "Restock");
        station.villagers.setStackInSlot(9, station.villagers.extractItemInternal(0, 1, false));
        station.select(9, 1);
        station.upgrades.setStackInSlot(0, new ItemStack(GTItems.FIELD_GENERATOR_LV.asItem(), 2));
        station.process(false);
        var updated = VillagerData.createEasyVillager(station.villagers.getStackInSlot(9), level).getOffers().getFirst();
        h.assertTrue(updated.getMaxUses() == 3 && updated.getUses() == 1 && station.upgrades.isEmpty(), "Offer upgrade");
        level.setBlockAndUpdate(pos, MagicPorts.EXP_OBELISK.getBlock().defaultBlockState());
        var obelisk = (dev.gtoceum.core.common.machine.mana.ExperienceObelisk) MetaMachine.getMachine(level, pos);
        player.setExperienceLevels(17);
        player.setExperiencePoints(3);
        obelisk.transfer(player, 1, true, true);
        h.assertTrue(player.experienceLevel == 16 && obelisk.tank.getFluidInTank(0).getAmount() == 42 * 20,
                "Deposit a level across the XP curve boundary");
        obelisk.transfer(player, Integer.MAX_VALUE, false, false);
        h.assertTrue(player.experienceLevel == 17 && Math.round(player.experienceProgress * player.getXpNeededForNextLevel()) == 3
                && obelisk.tank.getFluidInTank(0).isEmpty(), "Withdraw all without rounding XP away");
        var orb = new net.minecraft.world.entity.ExperienceOrb(level, pos.getCenter(), net.minecraft.world.phys.Vec3.ZERO, 3);
        var access = (dev.gtoceum.core.mixin.ExperienceOrbAccessor) orb;
        access.gtoceum$count(3);
        obelisk.tank.fillInternal(new net.neoforged.neoforge.fluids.FluidStack(
                dev.gtoceum.core.common.data.GTOFluids.XP_JUICE.getFluid(), Integer.MAX_VALUE - 121), false);
        obelisk.absorb(orb);
        h.assertTrue(access.gtoceum$count() == 1 && !orb.isRemoved() &&
                obelisk.tank.getFluidInTank(0).getAmount() == Integer.MAX_VALUE - 1, "Partial merged orb intake");
        level.removeBlock(pos, false);
    }
}
