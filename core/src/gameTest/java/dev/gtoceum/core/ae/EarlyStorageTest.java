// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.FluidTransfers;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.PortableCellTest;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Supply the GT workshop and raw parts. Obtain the two presses and sky stone from a generated Pelara Mirror. */
public final class EarlyStorageTest {
    private static final BlockPos FLOOR = new BlockPos(104, 206, 104);
    private static final Vec3 START = Vec3.atBottomCenterOf(FLOOR.above());
    private final ServerLevel earth, mirror;
    private final ServerPlayer player;
    private final Map<Item, ItemStack> finds = new HashMap<>();
    private final WorkableTieredMachine laser, circuit, assembler;
    private final InscriberBlockEntity inscriber;
    private final DriveBlockEntity drive;
    private final ItemStack brush = new ItemStack(Items.BRUSH);
    private int brushed, mined;
    private final Set<Material> missingLeylineOres = new HashSet<>(Set.of(GTOMaterials.OriginCoreCrystal.get(),
            GTOMaterials.StarBloodCrystal.get(), GTOMaterials.SoulJadeCrystal.get(), GTOMaterials.RemnantSpiritStone.get()));

    public static Runnable prepare(MinecraftServer server) {
        var run = server.submit(() -> new EarlyStorageTest(server.overworld())).join();
        // Spread new terrain across server ticks and stop exploring once both presses and all four leyline ores are found.
        for (int i = 0; i < 144; i++) {
            int x = i % 12, z = i / 12;
            if (server.submit(() -> run.excavate(x, z)).join()) break;
        }
        server.submit(run::returnHome).join();
        return run::assemble;
    }

    private EarlyStorageTest(ServerLevel earth) {
        this.earth = earth;
        mirror = earth.getServer().getLevel(PelaraMirror.DIMENSION);
        if (mirror == null) throw new IllegalStateException("Missing Pelara Mirror");
        PortableCellTest.mirrorBirds(earth, mirror);
        earth.setChunkForced(6, 6, true);
        earth.getChunk(6, 6);
        player = new FakePlayer(earth, new GameProfile(UUID.randomUUID(), "ME-Explorer")) {
            @Override public boolean teleportTo(ServerLevel target, double x, double y, double z, Set<Relative> relative,
                                                float yaw, float pitch, boolean camera) {
                // NeoForge's fake connection ignores the position packet. Use the coordinates the cell sent.
                if (!super.teleportTo(target, x, y, z, relative, yaw, pitch, camera)) return false;
                if (!relative.isEmpty()) throw new IllegalStateException("Expected absolute coordinates");
                setPos(x, y, z);
                return true;
            }
        };
        earth.setBlockAndUpdate(FLOOR, Blocks.STONE.defaultBlockState());
        player.setPos(START);
        var steel = ChemicalHelper.get(TagPrefix.plate, GTMaterials.Steel);
        var gold = ChemicalHelper.get(TagPrefix.plate, GTMaterials.Gold);
        var alloy = ChemicalHelper.get(TagPrefix.block, GTOMaterials.PulsatingAlloy);
        var spatial = craft(steel, gold, steel, gold, alloy, gold, steel, gold, steel);
        if (!spatial.is(CoreAE.ISSUE_SPATIAL_CELL.get())) throw new IllegalStateException("Spatial cell crafting conflict");
        player.setItemInHand(InteractionHand.MAIN_HAND, spatial);
        if (spatial.use(earth.getServer().getLevel(Level.NETHER), player, InteractionHand.MAIN_HAND) != InteractionResult.FAIL)
            throw new IllegalStateException("The spatial cell works in the Nether");
        laser = machine(FLOOR.north(4), GTMachines.LASER_ENGRAVER[GTValues.LV].get().getBlock());
        circuit = machine(FLOOR.north(4).east(2), GTMachines.CIRCUIT_ASSEMBLER[GTValues.LV].get().getBlock());
        assembler = machine(FLOOR.north(4).west(2), GTMachines.ASSEMBLER[GTValues.LV].get().getBlock());
        var power = FLOOR.south(4);
        earth.setBlockAndUpdate(power, AEBlocks.ENERGY_CELL.block().defaultBlockState());
        var cell = (EnergyCellBlockEntity) earth.getBlockEntity(power);
        cell.injectAEPower(cell.getAEMaxPower(), Actionable.MODULATE);
        earth.setBlockAndUpdate(power.east(), AEBlocks.INSCRIBER.block().defaultBlockState());
        inscriber = (InscriberBlockEntity) earth.getBlockEntity(power.east());
        earth.setBlockAndUpdate(power.west(), AEBlocks.DRIVE.block().defaultBlockState());
        drive = (DriveBlockEntity) earth.getBlockEntity(power.west());
        changeSides();
        if (player.level() != mirror || !player.blockPosition().equals(
                mirror.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, FLOOR)))
            throw new IllegalStateException("Pelara Mirror arrival " + player.level().dimension()
                    + " at " + player.blockPosition() + " over " + player.level().getBlockState(player.blockPosition().below()));
    }

    /** Holds the spatial cell for as long as it takes. */
    private void changeSides() {
        var cell = player.getMainHandItem();
        if (!cell.use(player.level(), player, InteractionHand.MAIN_HAND).consumesAction())
            throw new IllegalStateException("The spatial cell refused in " + player.level().dimension());
        cell.finishUsingItem(player.level(), player);
        player.stopUsingItem();
    }

    private WorkableTieredMachine machine(BlockPos pos, Block block) {
        earth.setBlockAndUpdate(pos, block.defaultBlockState());
        return (WorkableTieredMachine) MetaMachine.getMachine(earth, pos);
    }

    private ItemStack craft(ItemStack... slots) {
        var grid = CraftingInput.of(3, 3, List.of(slots));
        return earth.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, earth)
                .orElseThrow(() -> new IllegalStateException("No recipe for " + grid.items())).value().assemble(grid);
    }

    private boolean excavate(int x, int z) {
        var chunk = mirror.getChunk(x, z);
        if (!missingLeylineOres.isEmpty()) {
            chunk.findBlocks(state -> state.getBlock() instanceof OreBlock ore && missingLeylineOres.contains(ore.material),
                    (pos, state) -> missingLeylineOres.remove(((OreBlock) state.getBlock()).material));
        }
        if (mined == 3 && finds.containsKey(AEItems.LOGIC_PROCESSOR_PRESS.asItem())
                && finds.containsKey(AEItems.SILICON_PRESS.asItem())) return missingLeylineOres.isEmpty();
        for (var pos : List.copyOf(chunk.getBlockEntitiesPos())) {
            if (!chunk.getBlockState(pos).is(AEBlocks.SUSPICIOUS_SKY_STONE.block())) continue;
            if (!(chunk.getBlockEntity(pos) instanceof BrushableBlockEntity block))
                throw new IllegalStateException("Naturally generated suspicious stone has no block entity");
            var now = mirror.getGameTime();
            block.brush(now, mirror, player, Direction.UP, brush);
            var loot = block.getItem().copy();
            for (int i = 1; i < 10; i++) block.brush(now + i * 20L, mirror, player, Direction.UP, brush);
            var state = mirror.getBlockState(pos);
            if (loot.isEmpty() || !state.is(AEBlocks.SKY_STONE_BLOCK.block()))
                throw new IllegalStateException("No brush reward at " + pos + " " + loot + " " + state);
            finds.putIfAbsent(loot.getItem(), loot);
            brushed++;
            if (mined < 3) {
                var drops = Block.getDrops(state, mirror, pos, null, player, new ItemStack(Items.DIAMOND_PICKAXE));
                if (!mirror.destroyBlock(pos, false) || drops.size() != 1 || !drops.getFirst().is(AEBlocks.SKY_STONE_BLOCK.asItem()))
                    throw new IllegalStateException("Brushed sky stone cannot be harvested");
                mined++;
            }
            if (mined == 3 && finds.containsKey(AEItems.LOGIC_PROCESSOR_PRESS.asItem())
                    && finds.containsKey(AEItems.SILICON_PRESS.asItem())) return missingLeylineOres.isEmpty();
        }
        return false;
    }

    private void returnHome() {
        if (!missingLeylineOres.isEmpty())
            throw new IllegalStateException("Missing natural Pelara Mirror leyline ores: " + missingLeylineOres);
        GtoceumCore.LOGGER.info("Pelara Mirror leyline generated all four materials");
        if (mined < 3 || !finds.containsKey(AEItems.LOGIC_PROCESSOR_PRESS.asItem())
                || !finds.containsKey(AEItems.SILICON_PRESS.asItem()))
            throw new IllegalStateException("Missing press after brushing " + brushed + " stones, found " + finds.keySet());
        changeSides();
        if (player.level() != earth || !player.position().equals(START))
            throw new IllegalStateException("The spatial cell led back to " + player.position() + ", not to " + START);
        // Someone builds on the spot in the meantime.
        changeSides();
        earth.setBlockAndUpdate(FLOOR.above(), Blocks.STONE.defaultBlockState());
        changeSides();
        if (player.level() != earth || !player.position().equals(START.add(0, 1, 0)))
            throw new IllegalStateException("The spatial cell led to " + player.position() + ", not on top of the new block");
    }

    private ItemStack process(WorkableTieredMachine machine, ItemStack... items) {
        for (int i = 0; i < items.length; i++) machine.importItems.setStackInSlot(i, items[i]);
        var logic = machine.getRecipeLogic();
        var power = machine.energyContainer;
        power.changeEnergy(power.getEnergyCapacity());
        logic.findAndHandleRecipe();
        for (int i = 0; i < 300 && machine.exportItems.getStackInSlot(0).isEmpty(); i++) {
            power.changeEnergy(power.getEnergyCapacity() - power.getEnergyStored());
            logic.serverTick();
        }
        var result = machine.exportItems.extractItem(0, 64, false);
        if (result.isEmpty()) throw new IllegalStateException("No output from " + machine.getDefinition().getId()
                + " for " + List.of(items) + ", status " + logic.getStatus() + ", failure " + logic.getBestFailureReason());
        return result;
    }

    private ItemStack dust(int upgrades) {
        var inv = inscriber.getInternalInventory();
        for (int i = 0; i < upgrades; i++) inscriber.getUpgrades().setItemDirect(i, AEItems.SPEED_CARD.stack());
        inv.setItemDirect(2, AEBlocks.SKY_STONE_BLOCK.stack());
        var energy = inscriber.getMainNode().getGrid().getEnergyService();
        double before = energy.extractAEPower(1e6, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        int calls = 0;
        while ((inv.getStackInSlot(3).isEmpty() || inscriber.isSmash()) && calls < 130) {
            inscriber.tickingRequest(inscriber.getMainNode().getNode(), 1);
            calls++;
        }
        var result = inv.extractItem(3, 64, false);
        double used = before - energy.extractAEPower(1e6, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        if (!AEItems.SKY_DUST.is(result) || calls != (upgrades == 0 ? 117 : 21)
                || Math.abs(used - (upgrades == 0 ? 2020 : 2500)) > 0.01)
            throw new IllegalStateException("Inscriber " + upgrades + " cards, " + calls + " ticks, " + used + " AE, " + result);
        return result;
    }

    private void assemble() {
        if (!drive.getMainNode().isActive() || !inscriber.getMainNode().isActive())
            throw new IllegalStateException("Unpowered first ME drive");
        var logicPrint = process(laser, ChemicalHelper.get(TagPrefix.plate, GTMaterials.Gold),
                finds.get(AEItems.LOGIC_PROCESSOR_PRESS.asItem()));
        var recovered = laser.importItems.extractItemInternal(1, 1, false);
        if (!AEItems.LOGIC_PROCESSOR_PRESS.is(recovered))
            throw new IllegalStateException("Logic press consumed");
        var silicon = process(laser, ChemicalHelper.get(TagPrefix.plate, GTMaterials.Silicon),
                finds.get(AEItems.SILICON_PRESS.asItem()));
        if (!AEItems.SILICON_PRESS.is(laser.importItems.getStackInSlot(1)))
            throw new IllegalStateException("Silicon press consumed");
        FluidTransfers.fill(circuit.importFluids, GTMaterials.SolderingAlloy.getFluid(144));
        var processor = process(circuit, logicPrint, silicon, new ItemStack(Items.REDSTONE), GTItems.VACUUM_TUBE.asStack());
        if (!AEItems.LOGIC_PROCESSOR.is(processor)) throw new IllegalStateException("Missing Logic Processor");
        var dust = dust(0);
        dust.grow(dust(0).getCount());
        FluidTransfers.fill(assembler.importFluids, GTMaterials.Tin.getFluid(72));
        var component = process(assembler, GTItems.VACUUM_TUBE.asStack(2),
                ChemicalHelper.get(TagPrefix.plate, GTMaterials.NetherQuartz, 2), processor,
                ChemicalHelper.get(TagPrefix.plate, GTMaterials.Redstone, 2), dust,
                ChemicalHelper.get(TagPrefix.plate, GTMaterials.CertusQuartz, 2));
        var glass = AEBlocks.QUARTZ_GLASS.stack();
        var red = new ItemStack(Items.REDSTONE);
        var iron = new ItemStack(Items.IRON_INGOT);
        var cell = craft(glass, red, glass, red, component, red, iron, new ItemStack(Items.COPPER_INGOT), iron);
        if (!AEItems.ITEM_CELL_1K.is(cell)) throw new IllegalStateException("Failed to craft first item cell");
        drive.getInternalInventory().setItemDirect(0, cell);
        var inv = drive.getMainNode().getGrid().getStorageService().getInventory();
        var key = AEItemKey.of(recovered);
        var source = IActionSource.ofPlayer(player);
        if (inv.insert(key, 1, Actionable.MODULATE, source) != 1 || inv.extract(key, 1, Actionable.MODULATE, source) != 1)
            throw new IllegalStateException("First 1k drive could not store the press");
        // Check the upgraded cycle separately. The first cell needs no acceleration cards.
        dust(4);
        GtoceumCore.LOGGER.info("ME bootstrap passed: {} stones brushed, reusable presses, GT processor, 1k storage", brushed);
        earth.setChunkForced(6, 6, false);
    }
}
