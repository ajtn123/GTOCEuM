// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/generator/BioOscillationGenerator.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use saved Minecraft fuel tiers and Modern recipe IO. Wear and growth advance only on paid cycles, with checked waste output.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.machine.multiblock.part.ConnectingRodHatch;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;

import java.util.Objects;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;
import static dev.gtoceum.core.common.data.GTORecipeDataKeys.ENERGY_CONTROL_MODULE_TIER;
import static dev.gtoceum.core.common.data.GTORecipeDataKeys.MACHINING_CONTROL_MODULE_TIER;

/** Retain the loaded fuel and simulated growth between 20-tick generation jobs. */
public final class BioOscillationGenerator extends ElectricMultiblockMachine implements ITierCasingMachine, CustomRecipeLogic.Holder {
    private static final int[] STAGE = {0, 100, 150, 250, 400, 600};
    private static final double[] SATURATION = {0, 0.01, 0.2, 0.5, 1, 0.5};
    private static final double[][] BONUS = {{}, {1.5, 12.1, 8.2, 2.5}, {1.8, 18, 17.2, 1.6},
            {2.5, 17.2, 20.4, 1.3}, {3.8, 18.25, 22.5, 1.2}, {5.1, 10.25, 32.6, 1.2}};
    private final TierCasings casings = new TierCasings(MACHINING_CONTROL_MODULE_TIER, ENERGY_CONTROL_MODULE_TIER);
    private ConnectingRodHatch hatch;
    private SensorPartMachine sensor;
    private BioOscillationElectricStimulator module;
    @SaveField private int fuel;
    @SaveField private int amount;
    @SaveField private int medium;
    @SaveField private int volume;
    @SaveField private int remaining;
    @SaveField private int cutoff;
    @SaveField private double points;
    @SaveField private int boostTicks;
    @SaveField private double boost;

    public BioOscillationGenerator(BlockEntityCreationInfo info) {
        super(info, new GenerationLogic(), m -> 1);
    }

    private static Item item(int tier) {
        return switch (tier) {
            case 1 -> GTOItems.BIO_CARDIOMYOCYTE_CLUSTER.asItem();
            case 2 -> GTOItems.MUTANT_CARDIOMYOCYTE_CLUSTER.asItem();
            case 3 -> GTOItems.DRAGON_CARDIOMYOCYTE_CLUSTER.asItem();
            case 4 -> GTOItems.MODIFIED_DRAGON_HEART.asItem();
            case 5 -> GTOItems.AWAKENED_DRAGON_HEART.asItem();
            default -> throw new IllegalArgumentException("Invalid fuel tier");
        };
    }

    private static MaterialRegistryEntry fluid(int tier, boolean waste) {
        return switch (tier) {
            case 1 -> waste ? GTMaterials.Biomass : GTOMaterials.BiomediumRaw;
            case 2 -> waste ? GTOMaterials.BiomediumRaw : GTOMaterials.EssenceMediumRaw;
            case 3 -> waste ? GTOMaterials.EnrichedDragonBreath : GTOMaterials.DragonSoulMediumRaw;
            case 4 -> waste ? GTOMaterials.DragonElement : GTOMaterials.WyvernInfusionSolvent;
            case 5 -> waste ? GTOMaterials.WyvernInfusionSolvent : GTOMaterials.DraconicInfusionSolvent;
            default -> throw new IllegalArgumentException("Invalid medium tier");
        };
    }

    @Override public TierCasings getTierCasings() { return casings; }
    @Override public boolean isGenerator() { return true; }
    public int fuelTier() { return fuel; }
    public double points() { return points; }
    public int boostTicks() { return boostTicks; }
    public int remaining() { return remaining; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        detach();
        casings.read(getPatternState(name));
        for (var part : getParts()) {
            if (part instanceof ConnectingRodHatch rod) hatch = rod;
            if (part instanceof SensorPartMachine gauge) sensor = gauge;
        }
        for (var entry : getPatternState(name).getCache().long2ObjectEntrySet()) {
            if (entry.getValue().getBlockState().hasBlockEntity()
                    && MetaMachine.getMachine(getLevel(), BlockPos.of(entry.getLongKey())) instanceof BioOscillationElectricStimulator part) {
                module = part;
                part.controller = this;
                part.getRecipeLogic().updateTickSubscription();
                break;
            }
        }
    }

    private void detach() {
        if (module != null && module.controller == this) module.controller = null;
        module = null;
        sensor = null;
        hatch = null;
    }

    @Override public void invalidateStructure(String name) {
        detach();
        super.invalidateStructure(name);
    }

    boolean connected(BioOscillationElectricStimulator part) {
        return module == part && part.controller == this && !isRemoved() && !part.isRemoved() && isFormed() && part.isFormed()
                && Objects.equals(TeamResearch.team(getOwnerUUID()), TeamResearch.team(part.getOwnerUUID()));
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || !context.getItemInHand().isEmpty()) return super.onUse(context);
        if (!isRemote()) {
            cutoff = (cutoff + 100) % 1100;
            player.sendOverlayMessage(Component.translatable("gtoceum_core.oscillator.status",
                    cutoff / 10, formatNumbers(remaining / 10.0), formatNumbers(points), formatNumbers(boostTicks)));
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    public static long power(int fuel, int grade, int count, int volume, int control, double boost) {
        if (fuel < 1 || grade < 1 || count <= 0 || volume <= 0) return 0;
        return (long) (Math.pow(fuel, grade) * count * volume * 8 * boost * (control == 3 ? 1.5 : control == 2 ? 1.2 : 1));
    }

    @Override public GTRecipe createCustomRecipe() {
        if (!isFormed()) return null;
        if (medium > 0 && remaining <= cutoff) {
            return GTRecipeBuilder.ofRaw().duration(1).outputFluids(fluid(medium, true).getFluid(volume)).build();
        }
        if (hatch == null || hatch.grade() == 0) return null;
        int[] candidate = {fuel, amount};
        int control = getCasingTier(MACHINING_CONTROL_MODULE_TIER);
        if (fuel == 0) forEachInputItem(stack -> {
            if (candidate[0] != 0 || stack.isEmpty()) return;
            for (int i = 1; i <= 5; i++) {
                if (stack.is(item(i)) && control >= Math.min(i, 3) && (medium == 0 || i <= medium)) {
                    candidate[0] = i;
                    candidate[1] = Math.min(64, stack.getCount());
                    break;
                }
            }
        });
        if (candidate[0] < 1 || control < Math.min(3, candidate[0])) return null;
        int bath = medium;
        int quantity = volume;
        if (bath == 0) for (int i = candidate[0]; i <= 5; i++) {
            long available = inputFluidAmount(fluid(i, false).getFluid());
            if (available > 0) {
                bath = i;
                quantity = (int) Math.min(1_000_000_000, available);
                break;
            }
        }
        if (bath < candidate[0]) return null;
        long rate = power(candidate[0], hatch.grade(), candidate[1], quantity, getCasingTier(ENERGY_CONTROL_MODULE_TIER),
                boostTicks > 0 ? boost : 1);
        var builder = GTRecipeBuilder.ofRaw().duration(20).EUt(-rate);
        if (fuel == 0) builder.inputItems(new net.minecraft.world.item.ItemStack(item(candidate[0]), candidate[1]));
        if (medium == 0) builder.inputFluids(fluid(bath, false).getFluid(quantity));
        var recipe = builder.build();
        recipe.data = recipe.data.copy();
        recipe.data.putInt("rod", hatch.grade());
        recipe.data.putInt("fuel", candidate[0]);
        recipe.data.putInt("clusters", candidate[1]);
        recipe.data.putInt("medium", bath);
        recipe.data.putInt("volume", quantity);
        return recipe;
    }

    private void accept(GTRecipe recipe) {
        hatch.spend();
        fuel = recipe.data.getIntOr("fuel", 0);
        amount = recipe.data.getIntOr("clusters", 0);
        if (medium == 0) {
            medium = recipe.data.getIntOr("medium", 0);
            volume = recipe.data.getIntOr("volume", 0);
            remaining = 1000;
        }
        setChanged();
    }

    private void finish(boolean generation) {
        if (!generation) {
            medium = volume = remaining = 0;
        } else if (fuel > 0) {
            double fraction = remaining / 1000.0;
            points += 4 * (1 << (fuel - 1)) * fraction / (SATURATION[fuel] + fraction);
            remaining = Math.max(0, remaining - 1);
            boostTicks = Math.max(0, boostTicks - 20);
            if (points > 7 * STAGE[fuel]) {
                fuel = amount = boostTicks = 0;
                points = 0;
            }
            if (sensor != null) sensor.update((float) points);
            if (module != null) module.getRecipeLogic().updateTickSubscription();
        }
        setChanged();
    }

    void stimulate(int cost, int expectedFuel) {
        if (fuel == 0 || fuel != expectedFuel || cost <= 0 || points <= cost) return;
        points -= cost;
        double age = points / STAGE[fuel];
        boost = BONUS[fuel][age <= 1 ? 0 : age <= 3 ? 1 : age <= 6 ? 2 : 3];
        boostTicks = Math.min(1200, boostTicks + cost * 1200 / 1000);
        setChanged();
    }

    private static final class GenerationLogic extends CustomRecipeLogic {
        @Override protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            var machine = (BioOscillationGenerator) getMachine();
            int grade = recipe.data.getIntOr("rod", 0);
            if (io == IO.IN && grade != 0 && (machine.hatch == null || machine.hatch.grade() != grade))
                return ActionResult.FAIL_NO_REASON;
            var result = super.handleRecipeIO(recipe, io);
            if (result.isSuccess()) {
                if (io == IO.IN && grade > 0) machine.accept(recipe);
                if (io == IO.OUT) machine.finish(grade > 0);
            }
            return result;
        }
    }
}
