// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** A card carries a location, never a recipe or the authority to use a controller. */
public final class MachineAccessPort extends TieredPartMachine {
    private final boolean terminal;
    @SaveField private String recorded = "";
    @SaveField private long source;

    public MachineAccessPort(BlockEntityCreationInfo info, boolean terminal) {
        super(info, terminal ? GTValues.UEV : GTValues.UIV);
        this.terminal = terminal;
    }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    static boolean sameTeam(MetaMachine a, MetaMachine b) {
        var owner = TeamResearch.team(a.getOwnerUUID());
        return owner != null && owner.equals(TeamResearch.team(b.getOwnerUUID()));
    }

    static void write(ItemStack stack, MetaMachine address, String kind) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString("gto_line_type", kind);
            tag.putString("gto_line_world", address.getLevel().dimension().identifier().toString());
            tag.putLong("gto_line_pos", address.getBlockPos().asLong());
        });
    }

    static MetaMachine read(ItemStack stack, MetaMachine host, String kind) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var tag = data.copyTag();
        var level = host.getLevel();
        if (!kind.equals(tag.getStringOr("gto_line_type", "")) ||
                !level.dimension().identifier().toString().equals(tag.getStringOr("gto_line_world", "")) ||
                !tag.contains("gto_line_pos")) return null;
        var pos = BlockPos.of(tag.getLongOr("gto_line_pos", 0));
        return level.hasChunkAt(pos) ? MetaMachine.getMachine(level, pos) : null;
    }

    private MultiblockControllerMachine host() {
        return isFormed() && !getControllers().isEmpty() ? getControllers().first() : null;
    }

    private GTRecipe resolve(MetaMachine center, String id) {
        if (terminal || !(host() instanceof CoilMultiblockMachine controller) || !controller.isFormed()
                || !controller.isWorkingEnabled() || !sameTeam(controller, center) || !recorded.equals(id)
                || !(getLevel() instanceof ServerLevel level)) return null;
        var key = Identifier.tryParse(id);
        if (key == null) return null;
        var holder = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, key));
        if (holder.isEmpty() || !(holder.get().value() instanceof GTRecipe recipe) ||
                recipe.recipeType != controller.getRecipeType() || recipe.getInputEUt().getTotalEU() <= 0 ||
                recipe.getInputEUt().getTotalEU() > controller.getMaxVoltage() ||
                recipe.data.getIntOr("ebf_temp", 0) > controller.getTemperature()) return null;
        return recipe;
    }

    GTRecipe step(ProcessingEncapsulatorMachine center) {
        var pos = BlockPos.of(source);
        if (!terminal || host() != center || recorded.isEmpty() || !getLevel().hasChunkAt(pos)) return null;
        return MetaMachine.getMachine(getLevel(), pos) instanceof MachineAccessPort link ?
                link.resolve(center, recorded) : null;
    }

    boolean isTerminal() { return terminal; }

    public boolean configure(ItemStack card) {
        if (!card.is(GTItems.TOOL_DATA_STICK.asItem()) || card.getCount() != 1 || isRemote()) return false;
        if (!terminal && host() instanceof CoilMultiblockMachine machine) {
            var recipe = machine.getRecipeLogic().getLastOriginRecipe();
            if (recipe == null || !machine.getRecipeLogic().isWorking()) return false;
            recorded = recipe.id.toString();
            write(card, this, "source");
        } else if (terminal && host() instanceof ProcessingEncapsulatorMachine center &&
                read(card, this, "source") instanceof MachineAccessPort link && link.resolve(center, link.recorded) != null) {
            recorded = link.recorded;
            source = link.getBlockPos().asLong();
        } else return false;
        setChanged();
        return true;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var card = context.getItemInHand();
        if (!card.is(GTItems.TOOL_DATA_STICK.asItem())) return super.onUse(context);
        if (!isRemote() && context.getPlayer() != null) {
            var player = context.getPlayer();
            var owner = host() == null ? null : TeamResearch.team(host().getOwnerUUID());
            boolean success = owner != null && owner.equals(TeamResearch.team(player.getUUID())) && configure(card);
            player.sendOverlayMessage(Component.translatable(success ? "gtoceum_core.line.recorded" :
                    "gtoceum_core.line.unavailable", recorded));
        }
        return InteractionResult.SUCCESS;
    }
}
