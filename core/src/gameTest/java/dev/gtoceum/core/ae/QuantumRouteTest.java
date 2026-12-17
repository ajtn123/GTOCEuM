// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.config.CondenserOutput;
import appeng.api.config.Settings;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.integration.modules.curios.CuriosIntegration;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.blockentity.misc.CondenserBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.recipes.transform.TransformCircumstance;
import appeng.recipes.transform.TransformLogic;
import com.mojang.authlib.GameProfile;
import de.mari_023.ae2wtlib.api.AE2wtlibComponents;
import de.mari_023.ae2wtlib.api.StackWrapper;
import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import dev.gtoceum.core.EquippedCells;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.common.wireless.energy.EndpointTest;
import dev.gtoceum.core.common.wireless.energy.METeleportationEndpointMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** No synthetic grid links or creative AE power. The two bridge structures are the only route. */
public final class QuantumRouteTest {
    private static final BlockPos CENTER = new BlockPos(776, 204, 776);
    private static final UUID OWNER = UUID.fromString("be9c4923-f385-4e58-92f3-fd66411981e3");
    private final ServerLevel earth, nether;
    private final ServerPlayer player;
    private ItemStack removed;

    public QuantumRouteTest(ServerLevel earth, boolean restart) {
        this.earth = earth;
        nether = earth.getServer().getLevel(Level.NETHER);
        for (var level : List.of(earth, nether)) {
            level.setChunkForced(48, 48, true);
            level.getChunk(48, 48);
            if (!restart) build(level);
        }
        if (restart) {
            var bay = (NetworkMachine) nether.getBlockEntity(CENTER.west(3));
            if (bay == null || bay.disk.capacity() != 2048)
                throw new IllegalStateException("Nether disk bay lost its installed 1K component on restart");
        }
        player = FakePlayerFactory.get(earth, new GameProfile(OWNER, "Bridge-Tester"));
        player.setPos(Vec3.atCenterOf(CENTER.east(2).above()));
    }

    private static void build(ServerLevel level) {
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++)
            level.setBlockAndUpdate(CENTER.offset(x, y, 0), (x == 0 && y == 0
                    ? AEBlocks.QUANTUM_LINK.block() : AEBlocks.QUANTUM_RING.block()).defaultBlockState());
        level.setBlockAndUpdate(CENTER.below(2), AEBlocks.DENSE_ENERGY_CELL.block().defaultBlockState());
        var cell = (EnergyCellBlockEntity) level.getBlockEntity(CENTER.below(2));
        cell.injectAEPower(cell.getAEMaxPower(), Actionable.MODULATE);
        level.setBlockAndUpdate(CENTER.east(2), WirelessReceivers.ENDPOINT.get().getBlock().defaultBlockState());
        endpoint(level).setOwnerUUID(OWNER);
        if (level.dimension() == Level.NETHER) {
            level.setBlockAndUpdate(CENTER.west(2), CoreAE.SECURITY.get().defaultBlockState());
            control(level).owner = OWNER;
            level.setBlockAndUpdate(CENTER.west(3), CoreAE.DISK.get().defaultBlockState());
            level.setBlockAndUpdate(CENTER.above(2), WirelessReceivers.INTERFACE.get().getBlock().defaultBlockState());
        } else level.setBlockAndUpdate(CENTER.west(3), AEBlocks.CONDENSER.block().defaultBlockState());
    }

    private static NetworkMachine control(ServerLevel level) {
        return (NetworkMachine) level.getBlockEntity(CENTER.west(2));
    }

    private static METeleportationEndpointMachine endpoint(ServerLevel level) {
        return (METeleportationEndpointMachine) level.getBlockEntity(CENTER.east(2));
    }

    private static QuantumBridgeBlockEntity chamber(ServerLevel level) {
        var link = (QuantumBridgeBlockEntity) level.getBlockEntity(CENTER);
        if (!link.isFormed()) throw new IllegalStateException("Unformed bridge in " + level.dimension());
        return link;
    }

    private static void insert(ServerLevel level, ItemStack stack) {
        if (!chamber(level).getExposedInventoryForSide(Direction.SOUTH).addItems(stack).isEmpty())
            throw new IllegalStateException("Chamber rejected paired singularity");
    }

    public void pair() {
        var condenser = (CondenserBlockEntity) earth.getBlockEntity(CENTER.west(3));
        var inventory = condenser.getInternalInventory();
        inventory.setItemDirect(2, AEItems.CELL_COMPONENT_1K.stack());
        condenser.getConfigManager().putSetting(Settings.CONDENSER_OUTPUT, CondenserOutput.MATTER_BALLS);
        for (int i = 0; i < 4; i++) inventory.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        if (!AEItems.MATTER_BALL.is(inventory.extractItem(1, 1, false)) || condenser.getStoredPower() != 0)
            throw new IllegalStateException("Matter ball yield for ExtendedAE matrix recipes");
        inventory.setItemDirect(2, AEItems.CELL_COMPONENT_64K.stack());
        condenser.getConfigManager().putSetting(Settings.CONDENSER_OUTPUT, CondenserOutput.SINGULARITY);
        for (int batch = 0; batch < 4000; batch++) {
            if (!inventory.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).isEmpty())
                throw new IllegalStateException("Condenser rejected input at " + batch);
        }
        var singularity = inventory.extractItem(1, 1, false);
        if (!AEItems.SINGULARITY.is(singularity) || condenser.getStoredPower() != 0)
            throw new IllegalStateException("Survival condenser yield");
        var pos = CENTER.west(3).above();
        var item = new ItemEntity(earth, pos.getX(), pos.getY(), pos.getZ(), singularity);
        earth.addFreshEntity(item);
        earth.addFreshEntity(new ItemEntity(earth, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.ENDER_PEARL)));
        if (!TransformLogic.tryTransform(item, TransformCircumstance::isExplosion))
            throw new IllegalStateException("AE2 entanglement recipe failed");
        var result = earth.getEntitiesOfClass(ItemEntity.class, new AABB(pos),
                entity -> AEItems.QUANTUM_ENTANGLED_SINGULARITY.is(entity.getItem())).getFirst();
        var pair = result.getItem().copy();
        result.discard();
        if (pair.getCount() != 2) throw new IllegalStateException("Expected exactly one entangled pair");
        insert(earth, pair.split(1));
        insert(nether, pair);
    }

    public void connected() {
        if (chamber(earth).getQEFrequency() == 0 || chamber(earth).getQEFrequency() != chamber(nether).getQEFrequency()
                || !endpoint(earth).destinations(player).equals(List.of(endpoint(nether))))
            throw new IllegalStateException("No physical Overworld–Nether ME route");
    }

    public void revokeAndDisconnect() {
        connected();
        var source = endpoint(earth);
        var input = (WirelessEnergyInterfaceMachine) nether.getBlockEntity(CENTER.above(2));
        input.energyContainer.addEnergy(32768);
        EndpointTest.select(player, source);
        control(nether).owner = UUID.randomUUID();
        source.transfer();
        if (player.containerMenu != player.inventoryMenu || !source.destinations(player).isEmpty()
                || source.stored() != 0 || player.level() != earth)
            throw new IllegalStateException("Remote access revocation left a usable endpoint");
        control(nether).owner = OWNER;
        control(nether).setChanged();
        connected();
        removed = chamber(earth).getInternalInventory().extractItem(0, 1, false);
    }

    public void reconnect() {
        if (!endpoint(earth).destinations(player).isEmpty() ||
                endpoint(earth).getMainNode().getGrid() == endpoint(nether).getMainNode().getGrid())
            throw new IllegalStateException("Physical bridge stayed connected without a singularity");
        testEquippedTerminal();
        insert(earth, removed);
    }

    /** Reuse the loose half of the actual pair as a wearable terminal link to the Nether ring. */
    private void testEquippedTerminal() {
        var solar = earth.getServer().getLevel(SpaceBody.SOLAR_SURFACE.surface());
        if (solar == null) throw new IllegalStateException("Missing Solar Surface");
        var visitor = FakePlayerFactory.get(solar, new GameProfile(UUID.randomUUID(), "Solar-Quantum"));
        var terminal = WTDefinition.of("pattern_encoding").universalTerminalStack();
        var item = (ItemWT) terminal.getItem();
        var card = BuiltInRegistries.ITEM.getOptional(Identifier.parse("ae2wtlib:quantum_bridge_card")).orElseThrow();
        if (!item.getUpgrades(terminal).addItems(new ItemStack(card)).isEmpty())
            throw new IllegalStateException("Cannot install quantum bridge card");
        terminal.set(AE2wtlibComponents.SINGULARITY, new StackWrapper(removed));
        item.injectAEPower(terminal, Double.MAX_VALUE, Actionable.MODULATE);
        var worn = EquippedCells.equip(visitor, terminal);
        var location = new AtomicReference<ItemMenuHostLocator>();
        CuriosIntegration.forEachStack(visitor, (kind, index, current) -> {
            if (current == worn) location.set(MenuLocators.forCurioSlot(kind, index));
        });
        var disk = (NetworkMachine) nether.getBlockEntity(CENTER.west(3));
        disk.interact(player, AEItems.CELL_COMPONENT_1K.stack());
        var key = AEItemKey.of(Items.EMERALD);
        var source = IActionSource.ofPlayer(visitor);
        var weather = solar.getWeatherData();
        boolean rain = weather.isRaining();
        try {
            weather.setRaining(false);
            control(nether).owner = visitor.getUUID();
            var remote = item.getMenuHost(visitor, java.util.Objects.requireNonNull(location.get()), null);
            remote.tick();
            var retained = remote.getInventory();
            if (remote.getActionableNode() == null || retained.insert(key, 3, Actionable.MODULATE, source) != 3)
                throw new IllegalStateException("Equipped quantum link failed " + remote.getLinkStatus());
            weather.setRaining(true);
            if (!NetworkMachine.stormBetween(solar, nether) || NetworkMachine.stormBetween(nether, earth)
                    || NetworkMachine.stormBetween(solar, solar)
                    || retained.extract(key, 3, Actionable.SIMULATE, source) != 0)
                throw new IllegalStateException("Incorrect solar boundary or stale cached access");
            remote.tick();
            if (remote.getLinkStatus().connected() || remote.getActionableNode() != null
                    || retained.extract(key, 3, Actionable.MODULATE, source) != 0)
                throw new IllegalStateException("Equipped quantum card bypassed solar storm");
            weather.setRaining(false);
            control(nether).owner = OWNER;
            remote.tick();
            if (remote.getLinkStatus().connected()) throw new IllegalStateException("Storm recovery bypassed revocation");
            control(nether).owner = visitor.getUUID();
            remote.tick();
            if (retained.extract(key, 3, Actionable.MODULATE, source) != 3)
                throw new IllegalStateException("Equipped quantum terminal failed to reconnect");
            GtoceumCore.LOGGER.info("Equipped quantum terminal passed solar storm and revocation checks");
        } finally {
            weather.setRaining(rain);
            control(nether).owner = OWNER;
        }
    }

    public void depart() {
        connected();
        EndpointTest.select(player, endpoint(earth));
    }

    public void arrived() {
        var input = (WirelessEnergyInterfaceMachine) nether.getBlockEntity(CENTER.above(2));
        if (player.level() != nether || input.energyContainer.getEnergyStored() != 0 || endpoint(earth).stored() != 0)
            throw new IllegalStateException("Physical bridge fare or arrival failed: " + player.level().dimension()
                    + " remaining=" + input.energyContainer.getEnergyStored() + " buffered=" + endpoint(earth).stored());
        GtoceumCore.LOGGER.info("Physical Quantum Bridge passed: condenser, pairing, revocation, split, relink and paid travel");
    }
}
