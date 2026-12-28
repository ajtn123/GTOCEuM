// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.arsmeteorites.arsmeteorites.ArsMeteorites;
import com.arsmeteorites.arsmeteorites.common.ArrayControls;
import com.arsmeteorites.arsmeteorites.common.Attunement;
import com.arsmeteorites.arsmeteorites.common.MeteoriteArray.Size;
import com.arsmeteorites.arsmeteorites.common.RecipeRegistry;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.UUID;

/** Exercise the same survey, equipment and recipe checks as the compass and automation. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MeteoriteArrayTest {
    private MeteoriteArrayTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> tests.register(GtoceumCore.id("meteorite_array"), helper -> {
            if (ModList.get().isLoaded("arsmeteorites")) Array.check(helper);
            else helper.succeed();
        }));
    }

    private static final class Array {

        static void check(GameTestHelper h) {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(5, 2, 5));
            level.setBlockAndUpdate(pos, BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
            var tile = (RitualBrazierTile) level.getBlockEntity(pos);
            var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "meteorite"));
            player.setPos(pos.getX(), pos.getY() + 1, pos.getZ());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
            var iron = RecipeRegistry.getTypeByInput(Items.IRON_INGOT);
            h.assertTrue(RecipeRegistry.production() && iron != null && iron.industrial(), "Pack meteorites active");
            checkRecipes(h);
            var focus = pedestal(h, pos.north(), iron.focus());
            var other = pedestal(h, pos.south(), ItemStack.EMPTY);
            String id = "minecraft:iron_ingot";
            h.assertTrue(ArrayControls.configure(tile, player, Size.SMALL, 0, 0, id, false).equals("tier"),
                    "Bare brazier size limit");
            for (var side : Direction.Plane.HORIZONTAL) {
                pedestal(h, pos.relative(side, 3), GTItems.FIELD_GENERATOR_HV.asStack());
            }
            h.assertTrue(ArrayControls.configure(tile, player, Size.MEDIUM, 4, -3, id, false).isEmpty(), "HV medium");
            h.assertTrue(ArrayControls.configure(tile, player, Size.SMALL, 0, 0, id, false).isEmpty(), "Retain small");
            var pylon = (ArcanePedestalTile) level.getBlockEntity(pos.east(3));
            pylon.setStack(GTItems.FIELD_GENERATOR_LV.asStack());
            h.assertTrue(ArrayControls.configure(tile, player, Size.MEDIUM, 0, 0, id, false).equals("tier"),
                    "The weakest pylon must cap size");
            var tabletId = Identifier.parse("arsmeteorites:ritual_conjure_meteorites");
            var tablet = ArsMeteorites.getItem(tabletId);
            var behavior = DispenserBlock.DISPENSER_REGISTRY.get(tablet);
            h.assertTrue(behavior != null, "Tablet dispenser behavior");
            var dispenser = pos.west();
            var state = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST);
            level.setBlockAndUpdate(dispenser, state);
            var from = new BlockSource(level, dispenser, state, (DispenserBlockEntity) level.getBlockEntity(dispenser));
            focus.setStack(ItemStack.EMPTY);
            var supply = behavior.dispense(from, new ItemStack(tablet));
            h.assertTrue(supply.getCount() == 1 && tile.ritual == null, "Mismatched array keeps its tablet");
            focus.setStack(iron.focus());
            tile.setRitual(tabletId);
            h.assertTrue(tile.ritual.canStart(null), "Saved smaller setup survives a failed edit");
            focus.setStack(ItemStack.EMPTY);
            h.assertTrue(!tile.ritual.canStart(null), "Missing attunement must not fall back to stone");
            focus.setStack(iron.focus());
            other.setStack(iron.focus());
            h.assertTrue(!tile.ritual.canStart(null), "Duplicated attunements");
            other.setStack(DimensionRecords.stack(Level.NETHER));
            var moon = RecipeRegistry.getTypeByInput(GTItems.ROBOT_ARM_EV.asItem());
            h.assertTrue(moon != null && moon.survey() != null, "The lunar recipe requires proof");
            focus.setStack(moon.focus());
            h.assertTrue(ArrayControls.configure(tile, player, Size.SMALL, 0, 0, "gtceu:ev_robot_arm", false)
                    .equals("survey"), "Reject a different world's record");
            var target = ResourceKey.create(Registries.DIMENSION, moon.survey());
            if (level.getServer().getLevel(target) != null) {
                other.setStack(moon.surveyRecord());
                h.assertTrue(ArrayControls.configure(tile, player, Size.SMALL, 0, 0, "gtceu:ev_robot_arm", false)
                        .isEmpty(), "Accept the correct lunar record");
            } else {
                focus.setStack(iron.focus());
                other.setStack(ItemStack.EMPTY);
            }
            tile.startRitual(null);
            h.assertTrue(tile.ritual.isRunning() && focus.getStack().is(Attunement.ITEM.get()),
                    "Redstone start keeps the attunement");
            if (level.getServer().getLevel(target) != null) {
                h.assertTrue(ItemStack.isSameItemSameComponents(other.getStack(), moon.surveyRecord()),
                        "Redstone start keeps the record");
            }
            h.assertTrue(pylon.getStack().is(GTItems.FIELD_GENERATOR_LV.asItem()), "Pylons stay installed");
            h.assertTrue(behavior.dispense(from, supply).getCount() == 1, "Busy array keeps the next tablet");
            tile.ritual.setFinished();
            tile.tick();
            h.assertTrue(tile.ritual == null && behavior.dispense(from, supply).isEmpty() &&
                    tile.ritual != null && tile.ritual.isRunning(), "Idle configured array accepts one tablet and starts");
            h.assertTrue(focus.getStack().is(Attunement.ITEM.get()), "Dispenser preserves the attunement");
            var saved = tile.saveWithFullMetadata(level.registryAccess());
            var copy = (RitualBrazierTile) BlockEntity.loadStatic(pos, tile.getBlockState(), saved, level.registryAccess());
            h.assertTrue(copy != null && copy.ritual != null && copy.ritual.isRunning(), "Cast survives a reload");
            var restored = copy.saveWithFullMetadata(level.registryAccess());
            h.assertTrue(saved.equals(restored), "Reload preserves the setup, seed, radius, shape, cursor and price");
            h.succeed();
        }

        private static void checkRecipes(GameTestHelper h) {
            var level = h.getLevel();
            var recipes = level.getServer().getRecipeManager();
            var gem = ArsMeteorites.getItem("ars_nouveau:source_gem");
            int crafted = 0;
            for (var type : RecipeRegistry.getAllTypes()) {
                if (type.input() == Items.AIR) continue;
                var selector = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(type.input());
                var id = GtoceumCore.id("meteorite_attunement/" + selector.getPath());
                var holder = recipes.byKey(ResourceKey.create(Registries.RECIPE, id)).orElseThrow();
                var pattern = CraftingInput.of(3, 3, List.of(
                        new ItemStack(gem), new ItemStack(type.consumeitem()), new ItemStack(gem),
                        new ItemStack(Items.GOLD_INGOT), new ItemStack(type.input()), new ItemStack(Items.GOLD_INGOT),
                        new ItemStack(gem), new ItemStack(Items.AMETHYST_SHARD), new ItemStack(gem)));
                h.assertTrue(holder.value() instanceof ShapedRecipe recipe && recipe.matches(pattern, level) &&
                        ItemStack.isSameItemSameComponents(recipe.assemble(pattern), type.focus()),
                        "Crafting and the pedestal must agree on " + selector);
                crafted++;
            }
            h.assertTrue(crafted == 48, "One reusable attunement per non-default recipe");
        }

        private static ArcanePedestalTile pedestal(GameTestHelper h, BlockPos pos, ItemStack stack) {
            var level = h.getLevel();
            level.setBlockAndUpdate(pos, BlockRegistry.ARCANE_PEDESTAL.get().defaultBlockState());
            var tile = (ArcanePedestalTile) level.getBlockEntity(pos);
            tile.setStack(stack);
            return tile;
        }
    }
}
