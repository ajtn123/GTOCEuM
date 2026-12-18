// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import appeng.api.client.StorageCellModels;
import appeng.api.stacks.AEItemKey;
import appeng.client.api.AEKeyRenderer;
import appeng.client.api.AEKeyRendering;
import appeng.client.renderer.keytypes.ItemKeyRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.gtoceum.core.ae.ManaAE;
import dev.gtoceum.core.ae.ManaKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import java.util.List;

final class ManaKeyRenderer implements AEKeyRenderer<ManaKey, ItemStackRenderState> {
    private final ItemKeyRenderer icon = new ItemKeyRenderer();

    static void register() {
        AEKeyRendering.register(ManaKey.TYPE, ManaKey.class, new ManaKeyRenderer());
    }

    static void registerCells() {
        ManaAE.forEachCell((item, tier) -> StorageCellModels.registerModel(item,
                Identifier.parse("ae2:block/drive_" + tier + "_fluid_cell")));
    }

    private static AEItemKey iconKey() {
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse("botania:mana_powder"))
                .orElseGet(appeng.core.definitions.AEItems.FLUIX_DUST::asItem);
        return AEItemKey.of(item);
    }

    @Override public Class<ItemStackRenderState> stateClass() { return ItemStackRenderState.class; }
    @Override public ItemStackRenderState createState() { return icon.createState(); }
    @Override public List<Component> getTooltip(ManaKey key) { return List.of(key.getDisplayName()); }

    @Override
    public void drawInGui(Minecraft minecraft, GuiGraphicsExtractor gui, int x, int y, ManaKey key) {
        icon.drawInGui(minecraft, gui, x, y, iconKey());
    }

    @Override
    public void extract(ItemStackRenderState state, ManaKey key, Level level, int light) {
        icon.extract(state, iconKey(), level, light);
    }

    @Override
    public void submit(PoseStack pose, ItemStackRenderState state, SubmitNodeCollector collector, int light) {
        icon.submit(pose, state, collector, light);
    }
}
