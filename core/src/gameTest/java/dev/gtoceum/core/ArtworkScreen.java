// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.client.color.GTItemTints;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Resolve real GUI, handheld and dropped models and capture two frames of the same fixed arrangement. */
final class ArtworkScreen extends Screen {
    private static int ticks;
    private int frames;
    private int firstFrame;
    private int firstTick;
    private final List<ItemStack> stacks = new ArrayList<>();
    private static final String[] ROWS = {"Combined 1–8", "Combined 9–16", "Catalysts and cores",
            "Cosmic forms", "Cosmic forms", "Material halos", "Parts and machines"};
    private static final int[] LENGTHS = {8, 8, 6, 6, 5, 8, 8};

    private ArtworkScreen(Minecraft mc) {
        super(Component.literal("Odyssey • Item rendering"));
        for (int i = 0; i < 16; i++) add("combined_singularity_" + i);
        for (var id : List.of("neutron_coin", "entangled_singularity", "cosmic_singularity", "eternity_catalyst",
                "infinity_catalyst", "spacetime_catalyst")) add(id);
        for (var prefix : List.of(TagPrefix.ingot, TagPrefix.nugget, TagPrefix.plate, TagPrefix.plateDouble,
                TagPrefix.foil, TagPrefix.rod, TagPrefix.rodLong, TagPrefix.wireFine, TagPrefix.dust,
                TagPrefix.dustSmall, TagPrefix.dustTiny)) stacks.add(ChemicalHelper.get(prefix, GTOMaterials.Cosmic));
        add("microcosm");
        add("atomic_archives");
        addIsotope(ChemicalHelper.get(GTOTagPrefix.PARTICLE_SOURCE, GTOMaterials.Californium252Source));
        for (var prefix : List.of(GTOTagPrefix.EXCITED_BERYLLIUM_TARGET, GTOTagPrefix.EXCITED_STAINLESS_STEEL_TARGET,
                GTOTagPrefix.EXCITED_ZIRCONIUM_CARBIDE_TARGET)) addIsotope(ChemicalHelper.get(prefix, GTMaterials.Uranium235));
        addIsotope(ChemicalHelper.get(GTOTagPrefix.BREEDER_ROD, GTMaterials.Thorium));
        addIsotope(ChemicalHelper.get(GTOTagPrefix.DEPLETED_BREEDER_ROD, GTMaterials.Thorium));
        for (var id : List.of("bioware_processor", "optical_assembly", "cosmic_computer", "supracausal_mainframe",
                "advanced_fusion_coil", "fission_fuel_component")) add(id);
        stacks.add(ChemicalHelper.get(TagPrefix.ingot, GTOMaterials.Infinity));
        stacks.add(GTMachines.MACERATOR[GTValues.LV].get().asStack(1));
        var random = RandomSource.create(0);
        for (int i = 0; i < stacks.size(); i++) {
            var stack = stacks.get(i);
            if (stack.isEmpty()) throw new AssertionError("Missing artwork sample " + i);
            var baked = mc.getModelManager().getItemModel(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            boolean layered = baked instanceof net.minecraft.client.renderer.item.CompositeModel;
            if ((i >= 33 && i <= 39 || i == 47) && !layered || i == 40 && layered)
                throw new AssertionError("Active and depleted halo mismatch for " + stack);
            for (var context : List.of(ItemDisplayContext.GUI, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, ItemDisplayContext.GROUND)) {
                var state = new ItemStackRenderState();
                mc.getItemModelResolver().updateForLiving(state, stack, context, mc.player);
                var material = state.pickParticleMaterial(random);
                if (state.isEmpty() || material == null || material.sprite().contents().name().getPath().equals("missingno"))
                    throw new AssertionError("Unresolved " + context + " model for " + stack);
                var sprite = material.sprite().contents();
                if (i < 22 && !sprite.isAnimated() || i >= 22 && i < 33 && !sprite.name().getPath().contains("/cosmic_base/"))
                    throw new AssertionError("Unexpected effect for " + stack + " using " + sprite.name());
            }
        }
        GtoceumCore.LOGGER.info("All 33 effects and machine models resolved in three display contexts");
    }

    private void addIsotope(ItemStack stack) {
        var tint = GTItemTints.get(stack.getItem());
        if (!(stack.getItem() instanceof TagPrefixItem item) || tint == null
                || tint.getColor(stack, 0) != item.material.getLayerARGB(0) || tint.getColor(stack, 1) != -1)
            throw new AssertionError("Expected a tinted isotope and uncolored housing for " + stack);
        stacks.add(stack);
    }

    private void add(String id) {
        stacks.add(BuiltInRegistries.ITEM.getValue(GtoceumCore.id(id)).getDefaultInstance());
    }

    static boolean tick(Minecraft mc, int attempts) {
        if (attempts != 1 || mc.player == null || mc.level == null || ticks < 0) return false;
        if (ticks == 0 && mc.screen != null) return true;
        if (++ticks == 1) {
            ClientCompatibility.check(mc);
            mc.setScreen(new ArtworkScreen(mc));
        }
        if (ticks > 240 || !(mc.screen instanceof ArtworkScreen screen)) throw new AssertionError("Artwork frame timeout");
        if (screen.frames >= 4 && screen.firstFrame == 0) {
            GridLoginClient.capture(mc, "item-effects");
            screen.firstFrame = screen.frames;
            screen.firstTick = ticks;
        } else if (screen.firstFrame != 0 && screen.frames - screen.firstFrame >= 4 && ticks - screen.firstTick >= 17) {
            GridLoginClient.capture(mc, "item-effects-next");
            ticks = -1;
            ClientCompatibility.bookKeys(mc);
            mc.setScreen(null);
        }
        return true;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        frames++;
        graphics.fillGradient(0, 0, width, height, 0xff102334, 0xff080f1b);
        int pitch = Math.min((width - 116) / 8, (height - 24) / ROWS.length);
        int left = (width - pitch * 8 - 102) / 2;
        int top = (height - pitch * ROWS.length) / 2;
        int index = 0;
        for (int row = 0; row < ROWS.length; row++) {
            int y = top + row * pitch;
            graphics.text(font, ROWS[row], left, y + pitch / 2 - 4, 0xffcfecff);
            for (int column = 0; column < LENGTHS[row]; column++) {
                int x = left + 102 + column * pitch;
                graphics.fill(x + 1, y + 1, x + pitch - 1, y + pitch - 1, 0xff1d3045);
                graphics.pose().pushMatrix();
                graphics.pose().translate(x + 3, y + 3);
                graphics.pose().scale((pitch - 6) / 16f);
                graphics.item(stacks.get(index++), 0, 0);
                graphics.pose().popMatrix();
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
