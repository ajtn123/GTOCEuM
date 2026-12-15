// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Controller storage that cannot feed consumable ingredients to the multiblock. */
public abstract class SwarmMachine extends ElectricMultiblockMachine {
    @SaveField private ItemStack swarm = ItemStack.EMPTY;
    private final List<Material> tiers;

    protected SwarmMachine(BlockEntityCreationInfo info, Material... tiers) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
        this.tiers = List.of(tiers);
    }

    protected static ParamKey module(String key) { return ParamKey.of(key, key + ".desc"); }
    protected boolean installed(ParamKey key) { return StructureModules.has(this, key.nameKey()); }
    protected int swarmSize() { return swarm.getCount(); }
    protected int swarmTier() { return tierOf(swarm); }

    private int tierOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
        return entry == null || entry.tagPrefix() != GTOTagPrefix.NANITES.get() ? 0 : tiers.indexOf(entry.material()) + 1;
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || swarm.isEmpty() : tierOf(held) == 0))
            return super.onUse(context);
        if (!isRemote()) {
            var old = swarm;
            swarm = held.copy();
            player.setItemInHand(context.getHand(), old);
            getRecipeLogic().markLastRecipeDirty();
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!swarm.isEmpty()) drops.add(swarm.copy());
    }
}
