// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.client.integrations.jei.JEIPlugin;
import brachy.modularui.api.IMuiScreen;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.drawable.text.RichText;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.widget.WidgetTree;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import cc.aoii.chemistry.Chemistry;
import cc.aoii.chemistry.machine.ChamberProgram;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ProcessMachines;
import cc.aoii.chemistry.machine.ReactorLogic;
import cc.aoii.chemistry.material.IndustrialGases;
import cc.aoii.chemistry.material.InorganicCompounds;
import cc.aoii.chemistry.reaction.OperatingWindow.Cost;
import cc.aoii.chemistry.reaction.OperatingWindow.Limit;
import cc.aoii.chemistry.reaction.OperatingWindow.Point;
import cc.aoii.chemistry.reaction.SpecialReaction;
import cc.aoii.chemistry.recipe.SpecialRecipe;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.gui.GTRecipeViewerWidget;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.integration.recipeviewer.jei.recipe.GTRecipeJEICategory;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.pattern.ChamberPanelFixture;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static mezz.jei.api.recipe.RecipeIngredientRole.*;

/** Read the synchronized JEI recipes and build the same ModularUI layouts a player opens. */
final class ChemistryJeiClient {
    private ChemistryJeiClient() {}

    /** Wait for the actual reactor and both text fields to agree at each step. */
    static final class ReactorCheck {
        private enum Step { OPEN, INITIAL, EDITED, CAPTURE, RESET }

        private static final List<String> DEFAULTS = List.of("0", "0");
        private static final List<String> TARGETS = List.of("320", "300");
        private static final String KEY = "gregtech_chemistry.reactor.";
        private final CompletableFuture<Boolean> fixed;
        private Step step = Step.OPEN;
        private int waited;
        private CompletableFuture<List<String>> read;
        private List<String> serverValues, clientValues;
        private List<String> rows;

        ReactorCheck(Minecraft mc, BlockPos subject) {
            var server = mc.getSingleplayerServer();
            fixed = server.submit(() -> start(MetaMachine.getMachine(server.overworld(), subject)));
        }

        /** Hold a real paid batch while the player edits the next quote. ULV uses a fixed recipe. */
        private static boolean start(MetaMachine machine) {
            boolean fixed = machine.getDefinition() == GTOMachines.ULV_CHEMICAL_REACTOR[ULV].get();
            var gas = GTMaterials.NitrogenDioxide.getFluid(2000);
            if (machine instanceof LargeReactorMachine reactor) {
                LargeReactorTest.bus(reactor, IO.IN).getInventory().storage.setStackInSlot(0, IntCircuitBehaviour.stack(2));
                LargeReactorTest.ports(reactor, IO.IN).getFirst().tank.setFluidInTank(0, gas);
                reactor.getEnergyContainer().changeEnergy(reactor.getEnergyContainer().getEnergyCapacity());
            } else {
                var single = (SimpleTieredMachine) machine;
                single.importItems.setStackInSlot(0, fixed ?
                        ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.CalciumCarbide, 3) : IntCircuitBehaviour.stack(2));
                single.importFluids.setFluidInTank(0, fixed ? GTMaterials.Water.getFluid(2000) : gas);
                single.energyContainer.changeEnergy(single.energyContainer.getEnergyCapacity());
            }
            var logic = (ReactorLogic) ((IRecipeLogicMachine) machine).getRecipeLogic();
            logic.setRecipeLocked(true);
            logic.findAndHandleRecipe();
            String expected = fixed ? "acetylene" : ChamberPanelFixture.RECIPE;
            if (!logic.isWorking() || logic.getLockedRecipe() == null ||
                    !logic.getLockedRecipe().id.getPath().endsWith("/" + expected))
                throw new AssertionError("Cannot start " + expected + " in " + machine.getDefinition().getId() +
                        " " + logic.getBestFailureReason());
            logic.setStatus(RecipeLogic.Status.SUSPEND);
            return fixed;
        }

        private boolean quoted(ModularPanel<?> panel) {
            rows = panelRows(panel);
            if (fixed.join()) return rows.contains(label(KEY + "fixed"));
            boolean edited = step == Step.EDITED;
            return rows.contains(label(KEY + "current", 293, 600)) &&
                    rows.contains(label(KEY + "forward", edited ? 320 : 293, edited ? 300 : 600)) &&
                    rows.contains(label("gregtech_chemistry.vessel.preview", edited ? 870 : 640, edited ? 20 : 30));
        }

        boolean finish(Minecraft mc, BlockPos subject) {
            if (step == Step.CAPTURE) {
                var ui = ((IMuiScreen) mc.screen).screen();
                press(ui.getPanelManager().getOpenPanel("reactor_settings"), label(KEY + "defaults"));
                step = Step.RESET;
                return false;
            }
            return ready(mc, subject);
        }

        boolean ready(Minecraft mc, BlockPos subject) {
            if (++waited > 400) throw new AssertionError("Reactor settings stalled at " + step +
                    ", server " + serverValues + ", fields " + clientValues + ", rows " + rows + " in " + mc.screen);
            if (!fixed.isDone()) return false;
            fixed.join();
            if (!(mc.screen instanceof IMuiScreen wrapper)) return false;
            var ui = wrapper.screen();
            var panel = ui.getPanelManager().getOpenPanel("reactor_settings");
            if (step == Step.OPEN) {
                if (panel == null) press(ui.getMainPanel(), "K");
                step = Step.INITIAL;
                return false;
            }
            if (panel == null) return false;
            var fields = WidgetTree.flatStreamBFS(panel).filter(TextFieldWidget.class::isInstance)
                    .map(TextFieldWidget.class::cast).toList();
            if (fields.size() != 2 || !fields.stream().allMatch(TextFieldWidget::isNumbers))
                throw new AssertionError("Expected two numeric temperature and pressure fields");
            clientValues = fields.stream().map(TextFieldWidget::getText).toList();
            if (read == null) {
                var server = mc.getSingleplayerServer();
                read = server.submit(() -> {
                    var machine = MetaMachine.getMachine(server.overworld(), subject);
                    if (!(machine instanceof IRecipeLogicMachine host) || !(host.getRecipeLogic() instanceof ReactorLogic logic))
                        throw new AssertionError("Missing server reactor at " + subject);
                    return List.of(Integer.toString(logic.kelvin()), Integer.toString(logic.kpa()));
                });
            }
            if (!read.isDone()) return false;
            serverValues = read.join();
            read = null;
            var expected = step == Step.EDITED ? TARGETS : DEFAULTS;
            if (!serverValues.equals(expected) || !clientValues.equals(expected) || !quoted(panel)) return false;
            if (step == Step.INITIAL) {
                for (int i = 0; i < fields.size(); i++) {
                    fields.get(i).setText(TARGETS.get(i));
                    fields.get(i).onRemoveFocus(ui.getContext());
                }
                step = Step.EDITED;
            } else if (step == Step.EDITED) {
                GtoceumCore.LOGGER.info("Reactor at {} held the paid batch and displayed {}", subject, rows);
                step = Step.CAPTURE;
                return true;
            } else {
                GtoceumCore.LOGGER.info("Reactor at {} applied 320 K, 300 kPa and reset on both sides", subject);
                return true;
            }
            return false;
        }
    }

    private static void press(ModularPanel<?> panel, String label) {
        for (var child : WidgetTree.iterableBFS(panel)) {
            if (child instanceof ButtonWidget<?> button && button.getOverlay() instanceof Text text
                    && text.get().getString().equals(label)) {
                button.onMousePressed(0);
                return;
            }
        }
        throw new AssertionError("Missing " + panel.getName() + " button " + label);
    }

    /** Inspect the restored order without replacing its saved next-batch controls. */
    static boolean paidPlant(Minecraft mc, int ticks) {
        if (ticks > 400) throw new AssertionError("Missing saved chamber A settings in " + mc.screen);
        if (!(mc.screen instanceof IMuiScreen screen)) return false;
        var ui = screen.screen();
        var panel = ui.getPanelManager().getOpenPanel("chemical_chamber_0");
        if (panel == null) {
            if (ticks % 20 == 0) press(ui.getMainPanel(), "A");
            return false;
        }
        var rows = panelRows(panel);
        return rows.contains(label("gtoceum_core.chamber.progress", label("gtoceum_core.chamber.state.paused"), 0, 2))
                && rows.contains(label("gtoceum_core.chamber.reservoir", 0, 1000))
                && rows.contains(label("gtoceum_core.chamber.locked", ChamberPanelFixture.RECIPE.replace('_', ' ')))
                && rows.contains(label("gtoceum_core.chamber.gas_needed", 1000))
                && rows.contains(label("gtoceum_core.chamber.job_cost", 2, 640, 38400))
                && rows.stream().anyMatch(row -> row.endsWith(label("gtoceum_core.chamber.point", 293, 600)));
    }

    /** Verify the laid out rows, including prices that only appear after an edit. */
    static void checkChamberBounds(Minecraft mc, int slot) {
        var ui = ((IMuiScreen) mc.screen).screen();
        var panel = ui.getPanelManager().getOpenPanel("chemical_chamber_" + slot);
        var close = panel.getChildren().stream().filter(ButtonWidget.class::isInstance).findFirst()
                .orElseThrow(() -> new AssertionError("Missing chamber close button"));
        for (var child : panel.getChildren()) {
            if (child != close && child.getArea().intersects(close.getArea()))
                throw new AssertionError("Chamber close button covered by " + child);
        }
        int lines = 0;
        for (var child : WidgetTree.iterableBFS(panel)) {
            if (child instanceof TextWidget<?> text && text.isEnabled() && text.getParent() instanceof ListWidget<?, ?> list) {
                var bounds = text.getArea();
                if (bounds.rx < 0 || bounds.width <= 0 || bounds.relativeEndX() > list.getArea().width)
                    throw new AssertionError("Clipped chamber row " + text.getKey().getString() +
                            " at " + bounds.rx + " to " + bounds.relativeEndX() + " of " + list.getArea().width);
                lines++;
            }
        }
        if (lines == 0) throw new AssertionError("Missing chamber text rows");
    }

    private static List<String> panelRows(ModularPanel<?> panel) {
        return WidgetTree.flatStreamBFS(panel).filter(TextWidget.class::isInstance)
                .map(TextWidget.class::cast).filter(TextWidget::isEnabled)
                .map(row -> row.getKey().getString()).toList();
    }

    /** Advance on synchronized rows. Client text fields alone cannot prove that the server accepted an edit. */
    static final class ChamberCheck {
        private enum Step { OPEN, SELECT, CLEAR, RESELECT, EDIT, PRICE, VERIFY }

        private static final String KEY = "gtoceum_core.chamber.";
        private final ChamberPanelFixture fixture;
        private final String letter;
        private Step step = Step.OPEN;
        private int waited;
        private CompletableFuture<Void> verified;

        ChamberCheck(ChamberPanelFixture fixture) {
            this.fixture = fixture;
            this.letter = String.valueOf((char) ('A' + fixture.slot));
        }

        boolean ready(Minecraft mc, BlockPos subject) {
            if (++waited > 400) throw new AssertionError("Timed out at " + fixture + " " + step + " in " + mc.screen);
            if (!(mc.screen instanceof IMuiScreen screen)) return false;
            var ui = screen.screen();
            if (step == Step.OPEN) {
                press(ui.getMainPanel(), letter);
                step = Step.SELECT;
                return false;
            }
            var panel = ui.getPanelManager().getOpenPanel("chemical_chamber_" + fixture.slot);
            if (panel == null) return false;
            var rows = panelRows(panel);
            String title = label(KEY + "title", letter, Component.translatable("color.minecraft." + fixture.color.getName()));
            String automatic = label(KEY + "automatic");
            String locked = label(KEY + "locked", ChamberPanelFixture.RECIPE.replace('_', ' '));
            boolean complex = fixture == ChamberPanelFixture.COMPLEX;
            var reactor = GTRecipeTypes.LARGE_CHEMICAL_RECIPES.get().getName();
            var gas = GTMaterials.NitrogenDioxide.getFluid(1).getHoverName();
            String limit = label(KEY + "feed_limit", gas, 1);
            String residue = label(KEY + "residual", 1, Component.translatable(KEY + "fluid", 500, gas));
            if (!rows.contains(title)) return false;
            switch (step) {
                case SELECT, RESELECT -> {
                    if (!rows.contains(automatic) || rows.contains(locked) || rows.contains(residue)) return false;
                    if (complex && (!rows.contains(label(KEY + "follow", reactor))
                            || !rows.contains(label(KEY + "unlinked")))) return false;
                    press(panel, label(KEY + "select"));
                    step = step == Step.SELECT ? Step.CLEAR : Step.EDIT;
                }
                case CLEAR, EDIT -> {
                    if (!rows.containsAll(List.of(locked, limit, residue,
                            label("gregtech_chemistry.vessel.preview", 640, 30),
                            label(KEY + "requested_cost", 1, 640, 30, 19200)))) return false;
                    if (step == Step.CLEAR) {
                        press(panel, label(KEY + "clear"));
                        step = Step.RESELECT;
                    } else {
                        var fields = WidgetTree.flatStreamBFS(panel).filter(TextFieldWidget.class::isInstance)
                                .map(TextFieldWidget.class::cast).toList();
                        if (!fields.stream().map(TextFieldWidget::getText).toList().equals(List.of("1", "0", "0"))
                                || !fields.stream().allMatch(TextFieldWidget::isNumbers))
                            throw new AssertionError("Missing chamber parallel, temperature or pressure control");
                        var targets = List.of("2", "340", "250");
                        for (int i = 0; i < fields.size(); i++) {
                            fields.get(i).setText(targets.get(i));
                            fields.get(i).onRemoveFocus(ui.getContext());
                        }
                        // Edit opposite switches on the two machines to catch crossed bindings.
                        toggle(panel, complex ? "output_on" : "input_on").onMousePressed(0);
                        if (complex) {
                            press(panel, label(KEY + "mode"));
                            press(panel, label(KEY + "source"));
                        }
                        step = Step.PRICE;
                    }
                }
                case PRICE -> {
                    if (!rows.containsAll(List.of(locked, label(KEY + "next", Component.translatable(KEY + "forward"),
                            340, 250), label("gregtech_chemistry.vessel.preview", 960, 15),
                            label(KEY + "requested_cost", 2, 960, 30, 28800),
                            label(KEY + "gas_target", 2, 300)))) return false;
                    if (rows.contains(limit) || rows.contains(residue) || !rows.contains(complex
                            ? label(KEY + "stock_unknown") : label(KEY + "feed_limit", gas, 0))) return false;
                    if (complex && (!rows.contains(label(KEY + "pinned", reactor))
                            || !rows.contains(label(KEY + "from", "A")))) return false;
                    toggle(panel, "run_off");
                    toggle(panel, complex ? "output_off" : "input_off");
                    toggle(panel, complex ? "input_on" : "output_on");
                    var server = mc.getSingleplayerServer();
                    verified = server.submit(() -> fixture.verify(server.overworld(), subject));
                    step = Step.VERIFY;
                }
                case VERIFY -> {
                    if (!verified.isDone()) return false;
                    verified.join();
                    GtoceumCore.LOGGER.info("{} chamber {} lock, ports and preview passed", fixture, letter);
                    return true;
                }
            }
            return false;
        }

        private static ToggleButton toggle(ModularPanel<?> panel, String key) {
            String expected = label(KEY + key);
            for (var child : WidgetTree.iterableBFS(panel)) {
                if (child instanceof ToggleButton toggle && toggle.isEnabled()
                        && toggle.getCurrentOverlay(toggle.getWidgetThemeEntry(toggle.getTheme())) instanceof Text text
                        && expected.equals(text.get().getString())) return toggle;
            }
            throw new AssertionError("Missing " + panel.getName() + " switch " + expected);
        }
    }

    static void show() {
        var recipes = checkLayouts();
        var runtime = JEIPlugin.instance();
        var type = GTRecipeJEICategory.TYPES.apply(GTRecipeTypes.CHEMICAL_RECIPES.getCategory());
        runtime.getRecipesGui().showRecipes(runtime.getRecipeManager().getRecipeCategory(type), recipes, List.of());
        if (!(Minecraft.getInstance().screen instanceof IRecipesGui)) throw new AssertionError("Missing reactor JEI page");
        GtoceumCore.LOGGER.info("Chemistry JEI layouts and costs passed for seven categories and twelve recipes");
    }

    /** Read the live JEI registry again without interrupting the player's mounted terminal. */
    static void checkResync(boolean rejoined) {
        var screen = Minecraft.getInstance().screen;
        checkLayouts();
        if (Minecraft.getInstance().screen != screen) throw new AssertionError("JEI displaced the mounted terminal");
        GtoceumCore.LOGGER.info("Chemistry JEI checks passed after {}", rejoined ? "reconnect" : "recipe sync");
    }

    private static List<GTRecipe> checkLayouts() {
        ControllerModels.check(Minecraft.getInstance(), false, true);
        GtoceumCore.LOGGER.info("Checked {} fluid models with AE2 and Chemistry",
                ControllerModels.fluids(Minecraft.getInstance()).size());
        catalysts(GTRecipeTypes.CHEMICAL_RECIPES, GTOMachines.ULV_CHEMICAL_REACTOR[ULV], GTMachines.CHEMICAL_REACTOR[LV]);
        catalysts(GTRecipeTypes.LARGE_CHEMICAL_RECIPES, GTMultiMachines.LARGE_CHEMICAL_REACTOR,
                MultiBlockA.CHEMICAL_PLANT, MultiBlockA.CHEMICAL_COMPLEX);
        catalysts(ProcessMachines.RETORT, ProcessMachines.RETORTS[LV], ProcessMachines.RETORTS[MV]);
        catalysts(ProcessMachines.EVAPORATOR, ProcessMachines.EVAPORATORS[LV], ProcessMachines.EVAPORATORS[MV],
                ProcessMachines.EVAPORATORS[HV]);
        catalysts(ProcessMachines.FILTER_PRESS, ProcessMachines.FILTER_PRESSES[LV], ProcessMachines.FILTER_PRESSES[MV]);
        catalysts(ProcessMachines.COMPACT_GAS_COMPRESSOR, ProcessMachines.COMPACT_GAS_COMPRESSORS[LV],
                ProcessMachines.COMPACT_GAS_COMPRESSORS[MV], ProcessMachines.COMPACT_GAS_COMPRESSORS[HV]);

        catalysts(GTRecipeTypes.CRACKING_RECIPES, GTMultiMachines.CRACKER);
        catalysts(GTRecipeTypes.PYROLYSE_RECIPES, GTMultiMachines.CRACKER);
        catalysts(GTRecipeTypes.CHEMICAL_BATH_RECIPES, GCYMMachines.LARGE_CHEMICAL_BATH);
        catalysts(GTRecipeTypes.ORE_WASHER_RECIPES, GCYMMachines.LARGE_CHEMICAL_BATH);

        var forward = reactor(GTRecipeTypes.CHEMICAL_RECIPES, false);
        var reverse = reactor(GTRecipeTypes.CHEMICAL_RECIPES, true);
        reactor(GTRecipeTypes.LARGE_CHEMICAL_RECIPES, false);
        reactor(GTRecipeTypes.LARGE_CHEMICAL_RECIPES, true);
        vessels();
        electrodes();
        return List.of(forward, reverse);
    }

    /** Chlorine has two valid reductions at the same feed. The electrolyte and ion columns distinguish them. */
    private static void electrodes() {
        var type = GTORecipeTypes.ELECTROPLATING_RECIPES;
        catalysts(type, MultiBlockH.ELECTROPLATING_BATH, MultiBlockH.GIANT_ELECTROCHEMICAL_WORKSTATION);
        var chlorine = GTMaterials.Chlorine.getFluid(1000);
        var brine = page(type, "chlorine", 10, 40);
        brine.item(CRAFTING_STATION, ChemicalHelper.get(TagPrefix.plate, GTMaterials.Platinum));
        brine.fluid(INPUT, GTMaterials.SaltWater.getFluid(1000));
        brine.fluid(OUTPUT, chlorine);
        brine.fluid(OUTPUT, GTMaterials.Water.getFluid(1000));
        brine.ions("WATER", "+1", "SODIUM", true);

        var aqueous = page(type, "chlorine_reduction", 200, 30);
        var molten = page(type, "molten_chlorine_reduction", 200, 30);
        aqueous.fluid(INPUT, chlorine);
        molten.fluid(INPUT, chlorine);
        molten.item(OUTPUT, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 2));
        aqueous.ions("WATER", "-1", "CHLORIDE", true);
        molten.ions("MOLTEN_SALT", "-1", "SODIUM", false);
        for (var page : List.of(brine, aqueous, molten)) {
            var job = page.job;
            if (!SpecialReaction.Process.ELECTRODE.id().equals(job.data.getStringOr(SpecialRecipe.PROCESS, ""))
                    || !("special/" + job.id.getPath()).equals(job.data.getStringOr("chemistry_reaction", ""))
                    || !"forward".equals(job.data.getStringOr("chemistry_direction", "")))
                throw new AssertionError("Missing electrode metadata in JEI for " + job.id);
        }

        var runtime = JEIPlugin.instance();
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(INPUT, NeoForgeTypes.FLUID_STACK, chlorine);
        var category = GTRecipeJEICategory.TYPES.apply(type.getCategory());
        var matches = runtime.getRecipeManager().createRecipeLookup(category).limitFocus(List.of(focus)).get().toList();
        if (!matches.contains(aqueous.job) || !matches.contains(molten.job))
            throw new AssertionError("Chlorine uses must show both aqueous and molten-salt reduction");
    }

    private static void catalysts(GTRecipeTypeEntry machine, MachineEntry<?>... expected) {
        var type = GTRecipeJEICategory.TYPES.apply(machine.getCategory());
        var catalysts = JEIPlugin.instance().getRecipeManager().createCraftingStationLookup(type)
                .getItemStack().map(ItemStack::getItem).toList();
        for (var entry : expected) {
            if (!catalysts.contains(entry.asItem())) throw new AssertionError("Missing " + entry.getId() + " in " + type);
        }
    }

    private static GTRecipe reactor(GTRecipeTypeEntry machine, boolean reverse) {
        String path = reverse ? "nitrogen_dioxide_from_tetroxide" : "dinitrogen_tetroxide_from_dioxide";
        var dioxide = GTMaterials.NitrogenDioxide.getFluid(2000);
        var tetroxide = GTMaterials.DinitrogenTetroxide.getFluid(1000);
        var page = page(machine, path, reverse ? 120 : 640, 30);
        page.item(CRAFTING_STATION, IntCircuitBehaviour.stack(reverse ? 22 : 2));
        page.fluid(INPUT, reverse ? tetroxide : dioxide);
        page.fluid(OUTPUT, reverse ? dioxide : tetroxide);

        // Test recipes and uses of the same gas, independent of the unfiltered category lookup.
        var runtime = JEIPlugin.instance();
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(reverse ? OUTPUT : INPUT,
                NeoForgeTypes.FLUID_STACK, dioxide);
        var type = GTRecipeJEICategory.TYPES.apply(machine.getCategory());
        if (runtime.getRecipeManager().createRecipeLookup(type).limitFocus(List.of(focus)).get().noneMatch(page.job::equals))
            throw new AssertionError("JEI focus cannot find " + page.job.id);

        var automatic = reverse ? new Point(510, 100) : new Point(293, 600);
        var direction = Component.translatable("gtoceum_core.chamber." + (reverse ? "reverse" : "forward"));
        var title = label("gtoceum_core.chamber.plant", direction);
        var window = reverse ? label("gregtech_chemistry.vessel.window", 360, 510, 100, 200)
                : label("gregtech_chemistry.vessel.window", 293, 340, 250, 600);
        var summary = machine == GTRecipeTypes.LARGE_CHEMICAL_RECIPES ? label("gregtech_chemistry.reactor.ptfe") : title;
        page.tooltip(summary, title, window, label("gtoceum_core.chamber.standard", automatic.kelvin(), automatic.kpa()));

        var program = ChamberRecipeLogic.program(page.job);
        var rating = ChamberProgram.plantRating(1600);
        var rated = new Cost(page.job.duration, Math.toIntExact(page.job.getInputEUt().getTotalEU()));
        var best = program.preview(rating, 0, 0, V[LV], rated);
        var changed = reverse ? program.preview(rating, 510, 80, V[LV], rated)
                : program.preview(rating, 340, 250, V[LV], rated);
        var blocked = program.preview(rating, 0, 0, V[ULV], rated);
        if (!automatic.equals(best.point()) || !rated.equals(best.cost())
                || !(reverse ? new Cost(114, 30) : new Cost(960, 15)).equals(changed.cost())
                || blocked.limit() != Limit.VOLTAGE || blocked.cost() != null)
            throw new AssertionError("Incorrect automatic, modified or blocked quote for " + page.job.id);
        return page.job;
    }

    private static void vessels() {
        var calcite = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite, 5);
        var lime = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Quicklime, 2);
        var gas = GTMaterials.CarbonDioxide.getFluid(1000);
        var hot = page(ProcessMachines.RETORT, "quicklime_from_calcite", 100, 30);
        hot.item(INPUT, calcite);
        hot.item(OUTPUT, lime);
        hot.fluid(OUTPUT, gas);
        hot.tooltip(label("gregtech_chemistry.vessel.window", 1050, 1600, 100, 200),
                fastest(LV, 1350, 100), fastest(MV, 1600, 100));

        var cold = page(ProcessMachines.RETORT, "calcite_from_quicklime", 50, 30);
        cold.item(INPUT, lime);
        cold.fluid(INPUT, gas);
        cold.item(OUTPUT, calcite);
        cold.tooltip(label("gregtech_chemistry.vessel.window", 350, 650, 200, 600),
                fastest(LV, 650, 300), fastest(MV, 650, 600));

        var salt = page(ProcessMachines.EVAPORATOR, "salt_crystals", 140, 30);
        var slurry = GTRegistries.MATERIALS.getValue(Chemistry.id("salt_crystal_slurry")).getFluid(1000);
        salt.fluid(INPUT, GTMaterials.SaltWater.getFluid(2000));
        salt.fluid(OUTPUT, GTMaterials.DistilledWater.getFluid(1000));
        salt.fluid(OUTPUT, slurry);
        salt.tooltip(label("gregtech_chemistry.vessel.window", 365, 450, 60, 140),
                fastest(LV, 450, 60), fastest(MV, 450, 60), fastest(HV, 450, 60));

        var press = page(ProcessMachines.FILTER_PRESS, "salt_crystals", 40, 16);
        press.fluid(INPUT, slurry);
        press.item(OUTPUT, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 2));
        press.fluid(OUTPUT, GTMaterials.SaltWater.getFluid(1000));

        var nitrogen = page(ProcessMachines.COMPACT_GAS_COMPRESSOR, "high_pressure_nitrogen", 300, 30);
        nitrogen.fluid(INPUT, GTMaterials.Nitrogen.getFluid(250));
        nitrogen.fluid(OUTPUT, IndustrialGases.HighPressureNitrogen.getFluid(250));
    }

    private static String fastest(int tier, int kelvin, int kpa) {
        return label("gregtech_chemistry.vessel.fastest", VNF[tier], kelvin, kpa);
    }

    /** The panels and recipe pages write 1000 as 1,000. */
    private static String label(String key, Object... args) {
        if (!I18n.exists(key)) throw new AssertionError("Missing translation for " + key);
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Integer number) args[i] = FormattingUtil.formatNumbers(number);
        }
        return Component.translatable(key, args).getString();
    }

    private static Page page(GTRecipeTypeEntry machine, String path, int ticks, long euPerTick) {
        var runtime = JEIPlugin.instance();
        var manager = runtime.getRecipeManager();
        var type = GTRecipeJEICategory.TYPES.apply(machine.getCategory());
        var id = machine.get().id.withSuffix("/" + path);
        var matches = manager.createRecipeLookup(type).get().filter(job -> id.equals(job.id)).toList();
        if (matches.size() != 1) throw new AssertionError("JEI has " + matches.size() + " entries for " + id);
        var job = matches.getFirst();
        if (job.recipeCategory != machine.getCategory() || job.duration != ticks || job.getInputEUt().getTotalEU() != euPerTick)
            throw new AssertionError("Incorrect JEI category or rated cost for " + id);
        var layout = manager.createRecipeLayoutDrawable(manager.getRecipeCategory(type), job,
                runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup())
                .orElseThrow(() -> new AssertionError("JEI could not lay out " + id));
        var view = new GTRecipeViewerWidget(job);
        var total = WidgetTree.findFirstWithNameNullable(view, "max_eu");
        long energy = RecipeHelper.applyDurationMultiplier(job).duration * euPerTick;
        if (!(total instanceof TextWidget<?> text)
                || !text.getKey().getString().equals(label("gtceu.recipe.total", FormattingUtil.formatNumbers(energy))))
            throw new AssertionError("Incorrect displayed total EU for " + id);
        return new Page(job, layout.getRecipeSlotsView(), view);
    }

    private record Page(GTRecipe job, IRecipeSlotsView slots, GTRecipeViewerWidget view) {
        void ions(String medium, String charge, String ion, boolean produced) {
            var rows = WidgetTree.flatStreamBFS(view).filter(TextWidget.class::isInstance)
                    .map(child -> ((TextWidget<?>) child).getKey().getString()).toList();
            String electrolyte = label("gregtech_chemistry.ions.electrolyte", label("gregtech_chemistry.ions." + medium));
            String amount = label("gtoceum_core.jei.ion_amount", "1", label("gregtech_chemistry.ions." + ion));
            String required = label("gtoceum_core.jei.ion_in");
            String output = label("gtoceum_core.jei.ion_out");
            if (!rows.contains(electrolyte) || !rows.contains(label("gtoceum_core.jei.charge", charge))
                    || !rows.contains(required) || !rows.contains(output) || !rows.contains(amount))
                throw new AssertionError("Missing electrolyte or ions for " + job.id + " in " + rows);
            // Check the actual column. The entire panel has both captions and must never count as a match.
            int matches = 0;
            for (var child : WidgetTree.iterableBFS(view)) {
                if (!(child instanceof Flow column)) continue;
                var labels = WidgetTree.flatStreamBFS(column).filter(TextWidget.class::isInstance)
                        .map(widget -> ((TextWidget<?>) widget).getKey().getString()).toList();
                if (labels.contains(required) == labels.contains(output) || !labels.contains(amount)) continue;
                if (labels.contains(output) != produced) throw new AssertionError("Swapped ion columns for " + job.id);
                matches++;
            }
            if (matches == 0) throw new AssertionError("Missing ion column for " + job.id);
        }

        void item(RecipeIngredientRole role, ItemStack stack) {
            if (stack.isEmpty() || slots.getSlotViews(role).stream().flatMap(s -> s.getItemStacks())
                    .noneMatch(s -> ItemStack.matches(s, stack)))
                throw new AssertionError("Missing " + role + " " + stack + " in " + job.id);
        }

        void fluid(RecipeIngredientRole role, FluidStack fluid) {
            if (fluid.isEmpty() || slots.getSlotViews(role).stream().flatMap(s -> s.getIngredients(NeoForgeTypes.FLUID_STACK))
                    .noneMatch(s -> FluidStack.matches(s, fluid)))
                throw new AssertionError("Missing " + role + " " + fluid + " in " + job.id);
        }

        void tooltip(String summary, String... lines) {
            for (var child : view.textComponents.getChildren()) {
                if (!(child instanceof TextWidget<?> row) || !row.getKey().getString().equals(summary)
                        || !row.hasTooltip() || !(row.getTooltip().getRichText() instanceof RichText rich)) continue;
                var actual = rich.getAsText().stream().flatMap(line -> line.left().stream()).map(Component::getString).toList();
                if (actual.containsAll(List.of(lines))) return;
                throw new AssertionError("Incorrect JEI hints for " + job.id + " " + actual);
            }
            throw new AssertionError("Missing JEI settings for " + job.id + " " + summary);
        }
    }
}
