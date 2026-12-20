// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/SuperManaTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Mana and Source are 1:1. The contents stay with the dropped block as item data. A right click shows them,
// in place of GTOCore's screen. Receivers that do not report their free space are left out of the automatic output.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import dev.gtoceum.core.integration.magic.SourceHatches;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/** Stores up to 2^63 - 1 mana, as a mana pool and a Source container, and fills the blocks next to it. */
public class SuperManaTankMachine extends MetaMachine implements IControllable {
    private static final String STORED = "gtoceum_mana";
    protected final NotifiableManaContainer mana = new NotifiableManaContainer(IO.OUT, Long.MAX_VALUE);
    @SaveField private boolean enabled = true;

    public SuperManaTankMachine(BlockEntityCreationInfo info) {
        super(info);
        attachPersistentTrait("mana", mana);
        if (ModList.get().isLoaded("botania")) BotaniaHatches.attachTank(this, mana);
        if (ModList.get().isLoaded("ars_nouveau")) SourceHatches.attachTank(this, mana);
    }

    public static long stored(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.max(0, data.copyTag().getLongOr(STORED, 0));
    }

    @Override public boolean isWorkingEnabled() { return enabled; }

    @Override
    public void setWorkingEnabled(boolean enabled) {
        this.enabled = enabled;
        setChanged();
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        var data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null) mana.insert(data.copyTag().getLongOr(STORED, 0), false);
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (mana.getStored() == 0) return;
        var tag = new CompoundTag();
        tag.putLong(STORED, mana.getStored());
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var result = super.onUse(context);
        if (result != InteractionResult.PASS || this instanceof IMuiMachine) return result;
        if (!isRemote()) context.getPlayer().sendOverlayMessage(
                Component.translatable("gtoceum_core.magic.stored_mana", FormattingUtil.formatNumbers(mana.getStored())));
        return InteractionResult.SUCCESS;
    }
}
