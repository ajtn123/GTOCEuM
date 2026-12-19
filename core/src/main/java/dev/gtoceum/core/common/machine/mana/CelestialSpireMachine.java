// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/CosmicCelestialSpireOfConvergence.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's recipe modifiers. The light is spent
//   when a recipe starts, not each time one is looked at.
// - The overclock level is set by a sneaking click with an empty hand, in place of GTOCore's control panel.
// - The ring stays in the world. GTOCore's renderer, which draws it turning, is left out.
package dev.gtoceum.core.common.machine.mana;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static dev.gtoceum.core.common.machine.mana.CelestialLight.*;

/** The Cosmic Celestial Spire of Convergence gathers light a hundred times as fast as a Celestial Condenser. */
public final class CelestialSpireMachine extends NoEnergyMultiblockMachine implements IOwnRecipeModifier {
    public static final int MAX_LEVEL = 4;
    private static final long CAPACITY = 5_000_000_000_000_000_000L;
    private static final int RATE = 100;

    @SaveField private long solaris;
    @SaveField private long lunara;
    @SaveField private long voidflux;
    @SaveField private long stellarm;
    @SaveField private int overclock;

    private final CelestialLight light = new CelestialLight(CAPACITY) {
        @Override public long held(String kind) {
            return switch (kind) {
                case SOLARIS -> solaris;
                case LUNARA -> lunara;
                case VOIDFLUX -> voidflux;
                default -> stellarm;
            };
        }

        @Override protected void set(String kind, long amount) {
            switch (kind) {
                case SOLARIS -> solaris = amount;
                case LUNARA -> lunara = amount;
                case VOIDFLUX -> voidflux = amount;
                default -> stellarm = amount;
            }
            setChanged();
        }
    };

    /** Runs a recipe as many times at once as the light allows. */
    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        var shortage = light.shortage(recipe, 1);
        if (shortage != null) return ModifierFunction.cancel(shortage);
        int limit = (int) Math.min(Integer.MAX_VALUE, light.parallel(recipe));
        int parallel = ParallelLogic.getParallelAmount(this, recipe, limit);
        return parallel < 1 ? ModifierFunction.NULL : ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallel)).parallels(parallel).build();
    }

    public CelestialSpireMachine(BlockEntityCreationInfo info) { super(info); }

    public CelestialLight light() { return light; }

    public int overclock() { return overclock; }

    public void setOverclock(int level) {
        overclock = Math.clamp(level, 0, MAX_LEVEL);
        setChanged();
    }

    /** The mana each gathering costs at an overclock level. */
    public static long mana(int level) { return level == 0 ? 0 : 1L << 4 * level + 10; }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (isFormed() && getOffsetTimer() % INTERVAL == 0) gatherLight();
        });
    }

    /** Gathers once. An overclock the hatches cannot feed is switched off, as in GTOCore. */
    public void gatherLight() {
        if (overclock > 0 && !ManaHatches.drain(ManaHatches.inputs(this), mana(overclock))) setOverclock(0);
        light.gather(getLevel(), (long) RATE << 5 * overclock);
        if (getOffsetTimer() % (4 * INTERVAL) == 0) getRecipeLogic().updateTickSubscription();
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        return recipe != null && super.beforeWorking(recipe) && light.spend(recipe, recipe.parallels);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        // The light may allow a different number at once next time.
        getRecipeLogic().markLastRecipeDirty();
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) {
            setOverclock((overclock + 1) % (MAX_LEVEL + 1));
            player.sendOverlayMessage(overclockText(overclock));
        }
        return InteractionResult.SUCCESS;
    }

    private static Component overclockText(int level) {
        return Component.translatable("gtoceum_core.machine.celestial_spire.overclock", level,
                FormattingUtil.formatNumbers(1L << 5 * level), FormattingUtil.formatNumbers(mana(level)));
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        var level = new IntSyncValue(this::overclock);
        sync.syncValue("celestialOverclock", level);
        widgets.add(Text.dynamic(() -> overclockText(level.getIntValue())).asWidget());
        for (var kind : KINDS) {
            var held = new LongSyncValue(() -> light.held(kind));
            sync.syncValue("celestial_" + kind, held);
            widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.machine.celestial_condenser.held." + kind,
                    FormattingUtil.formatNumbers(held.getLongValue()))).asWidget());
        }
        return widgets;
    }
}
