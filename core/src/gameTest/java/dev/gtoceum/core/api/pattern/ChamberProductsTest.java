// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import cc.aoii.chemistry.machine.CatalystHatchPartMachine;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.chemistry.ChamberCharge;
import dev.gtoceum.core.common.chemistry.ChamberStock;
import dev.gtoceum.core.common.chemistry.ChemicalPlantMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.*;

/** Two chambers share the last catalyst use and then carry opposite ash rolls through a controller reload. */
public final class ChamberProductsTest {
    private final GameTestHelper test;
    private final ChemicalPlantMachine plant;
    private final ChamberRecipeLogic logic;
    private final CatalystHatchPartMachine.CatalystHandler tray;
    private final FluidHatchPartMachine feed;
    private final ChamberCharge quote;

    public static void check(GameTestHelper test) {
        var plant = (ChemicalPlantMachine) new FactoryLines(test.getLevel()).form(MultiBlockA.CHEMICAL_PLANT.get(),
                test.absolutePos(new BlockPos(8, 4, 8)), "chemical_plant", 'a', 'b',
                GTOMachines.CATALYST_HATCH.get().getBlock(),
                GTMachines.ITEM_IMPORT_BUS[IV].get().getBlock(), GTMachines.ITEM_EXPORT_BUS[IV].get().getBlock(),
                GTMachines.FLUID_IMPORT_HATCH_4X[IV].get().getBlock(), GTMachines.FLUID_EXPORT_HATCH_4X[IV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[IV].get().getBlock(), GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock(),
                GTBlocks.CASING_PTFE_INERT.get());
        plant.setOverclockCountLimit(0);
        plant.setBatchEnabled(false);
        var suite = new ChamberProductsTest(test, plant);
        suite.lastUse();
        var rolls = suite.holdProducts();
        PlantRecoveryTest.reload(test, plant, loaded -> new ChamberProductsTest(test, loaded).release(rolls));
    }

    private ChamberProductsTest(GameTestHelper test, ChemicalPlantMachine plant) {
        this.test = test;
        this.plant = plant;
        test.assertTrue(plant.isFormed() && plant.chambers().installed() == 2, "Two active plant chambers required");
        logic = plant.chambers();
        quote = new ChamberCharge(logic, 0);
        tray = FactoryLines.part(plant, CatalystHatchPartMachine.class).getTrait(CatalystHatchPartMachine.CatalystHandler.class);
        feed = plant.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
    }

    private void run(int ticks) {
        var power = plant.getEnergyContainer();
        for (int i = 0; i < ticks; i++) {
            power.changeEnergy(power.getEnergyCapacity());
            logic.serverTick();
        }
    }

    private static Component row(List<Component> rows, String name) {
        for (var row : rows) {
            if (row.getContents() instanceof TranslatableContents text
                    && text.getKey().equals("gtoceum_core.chamber." + name)) return (Component) text.getArgs()[0];
        }
        throw new IllegalStateException("Missing chamber quote " + name + " in " + rows);
    }

    private void lastUse() {
        var silver = ChemicalHelper.get(GTOTagPrefix.CATALYST.get(), GTMaterials.Silver.get());
        var worn = silver.copy();
        worn.setDamageValue(silver.getMaxDamage() - 1);
        test.assertTrue(worn.isDamageableItem() && tray.insertItem(0, worn, false).isEmpty(),
                "Expected a silver catalyst with one use left");
        feed.tank.setFluidInTank(0, GTMaterials.Methanol.getFluid(2000));
        feed.tank.setFluidInTank(1, GTMaterials.Oxygen.getFluid(2000));
        plant.getEnergyContainer().changeEnergy(plant.getEnergyContainer().getEnergyCapacity());
        logic.selectRecipe(0, false);
        logic.selectRecipe(1, false);
        catalystUses(0, silver, 1);
        catalystUses(1, silver, 1);
        // A distinct bus prevents pooling. The separate tray remains visible only to its assigned chamber.
        var bus = FactoryLines.bus(plant, IV, IO.IN);
        var hatch = FactoryLines.part(plant, CatalystHatchPartMachine.class);
        int shared = hatch.getPaintingColor();
        bus.setDistinct(true);
        hatch.setPaintingColor(logic.color(0).getMapColor().col);
        var unknown = Component.translatable("gtoceum_core.chamber.stock_unknown");
        test.assertTrue(ChamberStock.describe(logic, 0).contains(unknown)
                        && ChamberStock.describe(logic, 1).equals(List.of(unknown)),
                "Distinct stock must not be pooled or disclose another chamber's catalyst");
        catalystUses(0, silver, 1);
        hatch.setPaintingColor(shared);
        bus.setDistinct(false);
        var panel = quote.get();
        test.assertTrue(panel.size() == 3 && row(panel, "feed").getSiblings().size() == 3
                        && row(panel, "catalysts").getSiblings().equals(List.of(silver.getHoverName()))
                        && row(panel, "yield").getSiblings().size() == 1 && panel == quote.get(),
                "The panel must distinguish catalyst wear, two spent reagents and a guaranteed product");
        test.assertTrue(logic.lock(0).endsWith("/formaldehyde") && logic.lock(0).equals(logic.lock(1))
                        && tray.getStackInSlot(0).getDamageValue() == silver.getMaxDamage() - 1,
                "Both simulated matches must see the same final use without spending it");
        logic.findAndHandleRecipe();
        int first = logic.batch(0) != null ? 0 : 1;
        int waiting = 1 - first;
        run(3);
        logic.findAndHandleRecipe();
        catalystUses(waiting, silver, 0);
        test.assertTrue(logic.elapsed(first) == 3 && logic.batch(waiting) == null && tray.getStackInSlot(0).isEmpty()
                        && feed.tank.getFluidInTank(0).getAmount() == 1000 && feed.tank.getFluidInTank(1).getAmount() == 1000,
                "A single remaining catalyst use must pay exactly one chamber and leave the other feeds intact");
        logic.setSharedOutputs(first, false);
        test.assertTrue(tray.insertItem(0, silver, false).isEmpty(), "Could not replace the spent catalyst");
        catalystUses(waiting, silver, silver.getMaxDamage());
        logic.findAndHandleRecipe();
        catalystUses(waiting, silver, silver.getMaxDamage() - 1);
        test.assertTrue(logic.batch(waiting) != null && feed.tank.isEmpty() && tray.getStackInSlot(0).getDamageValue() == 1,
                "Only the waiting chamber may use the replacement");
        run(logic.batch(waiting).duration + 2);
        test.assertTrue(logic.finished(first) && logic.batch(waiting) == null
                        && FactoryLines.stored(plant, GTMaterials.Formaldehyde.getFluid(1)) == 1000,
                "One blocked outlet must leave the other chamber free to deliver");
        logic.setSharedOutputs(first, true);
        logic.markLastRecipeDirty();
        run(2);
        test.assertTrue(logic.batch(first) == null && tray.getStackInSlot(0).getDamageValue() == 1
                        && FactoryLines.stored(plant, GTMaterials.Formaldehyde.getFluid(1)) == 2000,
                "Retrying a held product spent the catalyst again or lost the charge");
    }

    private void catalystUses(int slot, ItemStack catalyst, long remaining) {
        var stock = ChamberStock.describe(logic, slot);
        var life = Component.translatable("gtoceum_core.chamber.catalyst_life", catalyst.getHoverName(),
                FormattingUtil.formatNumbers(remaining));
        if (stock.contains(Component.empty().append(life))) return;
        var ports = logic.previewInputs(slot);
        var recipe = logic.nextTemplate(slot);
        String routes = ports == null ? "unpooled " + plant.getParts().stream()
                .flatMap(part -> part.getRecipeHandlers().stream().map(list ->
                        part.getClass().getSimpleName() + "/" + list.getHandlerIO() + "/" + list.isDistinct())).toList()
                : ports.stream().map(part -> part.getClass().getSimpleName()).toList().toString();
        String ingredients = recipe == null ? "no recipe" : recipe.id + " " + recipe.inputs.keySet() + " " +
                recipe.tickInputs.keySet() + " item choices " + recipe.getInputContents(ItemRecipeCapability.CAP).stream()
                .map(row -> SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(row.content())).length).toList()
                + " fluid choices " + recipe.getInputContents(FluidRecipeCapability.CAP).stream()
                .map(row -> SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(row.content())).length).toList();
        test.fail("Expected " + remaining + " tray uses on " + slot + ", got " + stock + " from " + routes +
                " for " + ingredients + ", tray " + tray.getStackInSlot(0));
    }

    @SuppressWarnings("unchecked")
    private Object2IntMap<SizedIngredient> itemChances() {
        return (Object2IntMap<SizedIngredient>) logic.getChanceCaches().get(ItemRecipeCapability.CAP);
    }

    private record Rolls(int winner, int cached) {}

    private Rolls holdProducts() {
        var bus = FactoryLines.bus(plant, IV, IO.IN);
        bus.getCircuitSlot().setCurrentCircuit(2);
        bus.getInventory().storage.insertItem(0, new ItemStack(Items.COAL, 2), false);
        feed.tank.setFluidInTank(0, GTMaterials.Oxygen.getFluid(4000));
        for (int slot = 0; slot < 2; slot++) {
            logic.selectRecipe(slot, true);
            logic.selectRecipe(slot, false);
            test.assertTrue(logic.lock(slot).endsWith("/carbon_dioxide_from_coal_gem"), "Wrong coal reaction");
        }
        var ash = logic.nextTemplate(0).getOutputContents(ItemRecipeCapability.CAP).getFirst();
        test.assertTrue(ash.isChanced() && ash.chance() * 9 == ash.maxChance(), "Expected the real 1/9 ash byproduct");
        var panel = quote.get();
        var selector = row(panel, "retain").getSiblings().getFirst();
        var chance = row(panel, "rolls").getSiblings().getFirst();
        test.assertTrue(panel.size() == 4 && selector.equals(Component.translatable("gtoceum_core.chamber.circuit", 2))
                        && chance.getContents() instanceof TranslatableContents rate
                        && rate.getKey().equals("gtoceum_core.chamber.rate")
                        && rate.getArgs()[1].equals("1/9")
                        && row(panel, "yield").getSiblings().size() == 1,
                "A new lock must replace the catalyst quote with the retained selector, gas and exact ash chance");
        // Start at the boundary of GT's fractional chance accumulator. The next two charges must
        // produce a hit and a miss in scheduler order, independently of the server's random seed.
        itemChances().put(ItemRecipeCapability.CAP.of(ash.content()), ash.maxChance() - ash.chance());
        var preview = ChamberStock.describe(logic, 0);
        test.assertTrue(preview.equals(ChamberStock.describe(logic, 1)) && itemChances().size() == 1
                        && itemChances().containsValue(ash.maxChance() - ash.chance())
                        && feed.tank.getFluidInTank(0).getAmount() == 4000
                        && bus.getInventory().storage.getStackInSlot(0).getCount() == 2,
                "Reading two stock panels must not spend the same stock or advance the shared ash counter");
        logic.findAndHandleRecipe();
        test.assertTrue(logic.batch(0) != null && logic.batch(1) != null && feed.tank.isEmpty()
                        && bus.getInventory().storage.getStackInSlot(0).isEmpty(), "Both coal orders must be paid");
        test.assertTrue(itemChances().size() == 1, "Both chambers must use the same ash counter");
        test.assertTrue(panel.equals(quote.get()) && panel.equals(new ChamberCharge(logic, 1).get()),
                "The two next-charge quotes must agree even when paid rolls differ");
        var rolls = new Rolls(ashCount(0) == 1 ? 0 : 1, itemChances().values().iterator().nextInt());
        logic.setSharedOutputs(0, false);
        logic.setSharedOutputs(1, false);
        run(logic.batch(0).duration + 4);
        held(rolls);
        return rolls;
    }

    private int ashCount(int slot) {
        int total = 0;
        for (var product : logic.batch(slot).getOutputContents(ItemRecipeCapability.CAP)) {
            var stack = ItemRecipeCapability.CAP.of(product.content());
            test.assertTrue(product.chance() == product.maxChance()
                            && stack.ingredient().test(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ash)),
                    "A paid chamber must contain only the resolved ash output");
            total += stack.count();
        }
        return total;
    }

    private void held(Rolls rolls) {
        int winner = rolls.winner();
        test.assertTrue(itemChances().size() == 1 && itemChances().containsValue(rolls.cached()),
                "Reload or blocked output changed the saved ash counter");
        test.assertTrue(logic.finished(0) && logic.finished(1) && ashCount(winner) == 1 && ashCount(1 - winner) == 0
                        && !logic.sharedOutputs(0) && !logic.sharedOutputs(1), "Reload or retry changed a paid ash roll");
        products(0, 0);
    }

    private void products(int gas, int ash) {
        var out = FactoryLines.bus(plant, IV, IO.OUT).getInventory().storage;
        int delivered = 0;
        for (int slot = 0; slot < out.getSlots(); slot++) {
            var stack = out.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            test.assertTrue(stack.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ash).getItem()), "Unexpected solid");
            delivered += stack.getCount();
        }
        test.assertTrue(delivered == ash && FactoryLines.stored(plant, GTMaterials.CarbonDioxide.getFluid(1)) == gas
                        && FactoryLines.stored(plant, GTMaterials.Formaldehyde.getFluid(1)) == 2000
                        && tray.getStackInSlot(0).getDamageValue() == 1,
                "Expected exactly " + gas + " mB carbon dioxide and " + ash + " ash with no extra wear");
    }

    private void release(Rolls rolls) {
        held(rolls);
        int winner = rolls.winner();
        logic.setSharedOutputs(1 - winner, true);
        logic.markLastRecipeDirty();
        run(3);
        test.assertTrue(logic.batch(1 - winner) == null && logic.finished(winner) && ashCount(winner) == 1,
                "The miss delivered the other chamber's ash");
        products(1000, 0);
        logic.setSharedOutputs(winner, true);
        logic.markLastRecipeDirty();
        run(3);
        test.assertTrue(logic.batch(winner) == null && logic.usedPower() == 0 && itemChances().size() == 1
                        && itemChances().containsValue(rolls.cached()), "Export retried a completed roll or charged power");
        products(2000, 1);
        parallelTools();
    }

    /** The last use in a tray serves both lanes. An ordinary input bus must still spend one tool per lane. */
    private void parallelTools() {
        var bus = FactoryLines.bus(plant, IV, IO.IN);
        bus.getCircuitSlot().setCurrentCircuit(0);
        logic.setEnabled(1, false);
        logic.setRequested(0, 2);
        var worn = tray.getStackInSlot(0).copy();
        worn.setDamageValue(worn.getMaxDamage() - 1);
        tray.setStackInSlot(0, worn);
        feed.tank.setFluidInTank(0, GTMaterials.Methanol.getFluid(2000));
        feed.tank.setFluidInTank(1, GTMaterials.Oxygen.getFluid(2000));
        logic.selectRecipe(0, true);
        logic.selectRecipe(0, false);
        var one = logic.nextTemplate(0);
        test.assertTrue(one != null && logic.lock(0).endsWith("/formaldehyde"), "Expected the silver catalyst route");
        var cap = ItemRecipeCapability.CAP;
        var two = one.copy();
        var rows = two.getInputContents(cap);
        rows.add(rows.getFirst());
        test.assertTrue(cap.getMaxParallelByInput(plant, two, 16, false) == 0,
                "One catalyst slot cannot satisfy two independent rows");
        var silver = ChemicalHelper.get(GTOTagPrefix.CATALYST.get(), GTMaterials.Silver.get());
        test.assertTrue(tray.insertItem(1, silver.copy(), false).isEmpty() &&
                        cap.getMaxParallelByInput(plant, two, Integer.MAX_VALUE, false) == Integer.MAX_VALUE &&
                        tray.getStackInSlot(0).getDamageValue() == worn.getMaxDamage() - 1 &&
                        ItemStack.matches(tray.extractItemInternal(1, 1, false), silver),
                "Two physical tools satisfy both rows without overflow or simulated wear");
        catalystUses(0, silver, 1);
        logic.findAndHandleRecipe();
        var parallel = logic.batch(0);
        test.assertTrue(parallel != null && parallel.parallels == 2 && tray.getStackInSlot(0).isEmpty() &&
                        feed.tank.isEmpty(), "One wear point must pay for a full two-lane batch");
        run(parallel.duration + 1);
        var product = GTMaterials.Formaldehyde.getFluid(1);
        test.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, product) == 4000,
                "The final tray use must deliver two additional buckets");

        test.assertTrue(bus.getInventory().storage.insertItem(0, silver.copy(), false).isEmpty(),
                "Put one catalyst in the ordinary bus");
        feed.tank.setFluidInTank(0, GTMaterials.Methanol.getFluid(2000));
        feed.tank.setFluidInTank(1, GTMaterials.Oxygen.getFluid(2000));
        logic.findAndHandleRecipe();
        var ordinary = logic.batch(0);
        test.assertTrue(ordinary != null && ordinary.parallels == 1 && bus.getInventory().storage.getStackInSlot(0).isEmpty()
                        && feed.tank.getFluidInTank(0).getAmount() == 1000 && feed.tank.getFluidInTank(1).getAmount() == 1000,
                "The ordinary bus must buy just one lane and consume the catalyst");
        run(ordinary.duration + 1);
        test.assertTrue(logic.batch(0) == null && FactoryLines.stored(plant, product) == 5000,
                "Excess feed cannot repeat an ordinary bus order without another catalyst");
    }
}
