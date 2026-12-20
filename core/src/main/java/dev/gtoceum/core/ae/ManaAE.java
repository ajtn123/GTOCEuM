// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.behaviors.ContainerItemStrategy;
import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.behaviors.GenericSlotCapacities;
import appeng.api.behaviors.StackExportStrategy;
import appeng.api.behaviors.StackImportStrategy;
import appeng.api.features.P2PTunnelAttunement;
import appeng.api.parts.RegisterPartCapabilitiesEvent;
import appeng.api.stacks.AEKeyType;
import appeng.core.definitions.AEBlocks;
import appeng.items.parts.PartItem;
import appeng.items.storage.BasicStorageCell;
import appeng.items.storage.StorageTier;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegisterEvent;
import velrondevs.botania.api.BotaniaCapabilities;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ManaAE {
    private static final List<StorageTier> TIERS = List.of(StorageTier.SIZE_1K, StorageTier.SIZE_4K,
            StorageTier.SIZE_16K, StorageTier.SIZE_64K, StorageTier.SIZE_256K);
    private static final Map<StorageTier, Supplier<BasicStorageCell>> CELLS = new LinkedHashMap<>();

    private ManaAE() {}

    static void register(IEventBus bus, DeferredRegister.Items items) {
        for (var tier : TIERS) {
            CELLS.put(tier, items.registerItem(cellName(tier), props -> new BasicStorageCell(
                    props.stacksTo(1), tier.idleDrain(), tier.bytes() / 1024, 1, 1, ManaKey.TYPE)));
        }
        bus.addListener((RegisterEvent event) -> event.register(AEKeyType.REGISTRY_KEY, ManaKey.ID, () -> ManaKey.TYPE));
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            GenericSlotCapacities.register(ManaKey.TYPE, 10_000L);
            if (ModList.get().isLoaded("botania")) {
                ContainerItemStrategy.register(ManaKey.TYPE, ManaKey.class, new ManaContainerItems());
                StackImportStrategy.register(ManaKey.TYPE, ManaBuses::new);
                StackExportStrategy.register(ManaKey.TYPE, ManaBuses::new);
                ExternalStorageStrategy.register(ManaKey.TYPE, ManaBuses::new);
            }
        }));
        if (ModList.get().isLoaded("botania")) {
            ManaInterfacePort.register(bus);
            Tunnel.register(bus, items);
        }
    }

    public static Item starterCell() { return CELLS.get(StorageTier.SIZE_1K).get(); }

    public static void forEachCell(java.util.function.BiConsumer<Item, String> visitor) {
        CELLS.forEach((tier, cell) -> visitor.accept(cell.get(), tier.namePrefix()));
    }

    static void recipes() {
        var powder = CoreRecipes.optionalItem("botania:mana_powder");
        if (powder == null) return;
        CELLS.forEach((tier, cell) -> VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreAE.id(cellName(tier)),
                new ItemStack(cell.get()), "GPG", "RCR", "III", 'G', net.minecraft.world.item.Items.GLASS,
                'P', powder, 'R', net.minecraft.world.item.Items.REDSTONE,
                'C', tier.componentSupplier().get(), 'I', net.minecraft.world.item.Items.IRON_INGOT));
    }

    /** Loaded only with Botania installed. */
    public static final class Tunnel {
        private static Supplier<PartItem<ManaTunnelPart>> item;

        public static Item item() { return item.get(); }

        private static void register(IEventBus bus, DeferredRegister.Items items) {
            item = items.registerItem("mana_p2p_tunnel", p -> new PartItem<>(p, ManaTunnelPart.class, ManaTunnelPart::new));
            bus.addListener((RegisterPartCapabilitiesEvent event) -> event.register(BotaniaCapabilities.MANA_RECEIVER,
                    (part, side) -> part.getExposedApi(), ManaTunnelPart.class));
            bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
                    () -> P2PTunnelAttunement.registerAttunementTag(item.get())));
        }
    }

    private static String cellName(StorageTier tier) { return "mana_storage_cell_" + tier.namePrefix(); }
}
