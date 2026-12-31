// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import cc.aoii.chemistry.machine.ChamberLayout;
import cc.aoii.chemistry.machine.ChamberPressure;
import cc.aoii.chemistry.machine.ChamberProgram;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.ChamberSchedule;
import cc.aoii.chemistry.reaction.OperatingWindow;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.mui.widgets.PopupPanel;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** A popup is bound to one slot for its whole lifetime, including when another player opens the plant. */
final class ChamberPanel {
    private static final String KEY = "gtoceum_core.chamber.";

    private ChamberPanel() {}

    static List<IWidget> overview(PanelSyncManager sync, ChamberRecipeLogic logic) {
        var result = new ArrayList<IWidget>();
        result.add(SyncedText.line(sync, "chamber_capacity", () -> Component.translatable(KEY + "capacity",
                logic.installed(), formatNumbers(logic.totalParallels()), formatNumbers(logic.heatLimit()))));
        result.add(SyncedText.line(sync, "chamber_power", () -> Component.translatable(KEY + "power",
                formatNumbers(logic.usedPower()), formatNumbers(logic.ratedPower()))));
        result.add(SyncedText.line(sync, "chamber_nitrogen", () -> reservoir(logic)));
        boolean complex = logic.layout() == ChamberLayout.COMPLEX;
        for (int i = 0; i < logic.layout().size; i++) {
            if (complex && i == 0) result.add(Text.lang(KEY + "front").asWidget());
            if (complex && i == logic.layout().base) result.add(Text.lang(KEY + "rear").asWidget());
            int slot = i;
            var name = "chamber_" + slot;
            var popup = sync.syncedPanel(name, true, (manager, handler) -> settings(manager, logic, slot));
            result.add(Flow.row().size(176, 17).childPadding(4)
                    .child(new ButtonWidget<>().size(24, 16).overlay(Text.of(Component.literal(letter(slot))))
                            .addTooltipLine(Text.lang(KEY + "open", color(logic, slot)))
                            .onMousePressed((context, button) -> {
                                popup.openPanel();
                                return true;
                            }))
                    .child(SyncedText.line(sync, name + "_state", () -> status(logic, slot))));
        }
        result.add(Text.lang(complex ? KEY + "complex_ports" : KEY + "ports").asWidget());
        return result;
    }

    private static ModularPanel<?> settings(PanelSyncManager sync, ChamberRecipeLogic logic, int slot) {
        // Keep the chamber identity visible when scrolling and leave the popup's close button clear.
        var title = Text.lang(KEY + "title", letter(slot), color(logic, slot)).asWidget()
                .textAlign(Alignment.Center).size(168, 10).left(18).top(5);
        var list = new ListWidget<>().size(192, 185).left(6).top(18).collapseDisabledChildren();
        list.child(SyncedText.line(sync, "state", () -> status(logic, slot)));
        list.child(toggle("run", new BooleanSyncValue(() -> logic.enabled(slot), v -> logic.setEnabled(slot, v))));
        if (logic.layout() == ChamberLayout.COMPLEX) {
            list.child(SyncedText.line(sync, "type", () -> Component.translatable(
                    logic.mode(slot) == 0 ? KEY + "follow" : KEY + "pinned", logic.programType(slot).getName())));
            list.child(SyncedText.line(sync, "from", () -> logic.source(slot) == 0
                    ? Component.translatable(KEY + "unlinked")
                    : Component.translatable(KEY + "from", letter(logic.source(slot) - 1))));
            list.child(Flow.row().size(184, 17).childPadding(4)
                    .child(action(sync, "mode", () -> logic.setMode(slot, (logic.mode(slot) + 1) % 3)))
                    .child(action(sync, "source", () -> {
                        int next = logic.source(slot) + 1;
                        if (next == slot + 1) next++;
                        logic.setSource(slot, next > logic.installed() ? 0 : next);
                    })));
        }
        list.child(SyncedText.line(sync, "batch", () -> current(logic.batch(slot))));
        list.child(SyncedText.line(sync, "job_cost", () -> ChamberInformation.paidCost(logic.batch(slot))));
        list.child(SyncedText.line(sync, "reservoir", () -> reservoir(logic)));
        list.child(SyncedText.line(sync, "gas_needed", () -> logic.requiredNitrogen(slot) == 0 ? null
                : Component.translatable(KEY + "gas_needed", formatNumbers(logic.requiredNitrogen(slot)))));
        list.child(SyncedText.line(sync, "pump", () -> !logic.enabled(slot) ||
                !ChamberPressure.belowAtmosphere(logic.kpa(slot)) && logic.requiredVacuum(slot) == 0 ? null
                : Component.translatable(KEY + "pump", formatNumbers(logic.reservedVacuum()),
                formatNumbers(logic.vacuum()))));
        list.child(SyncedText.line(sync, "vacuum_needed", () -> logic.requiredVacuum(slot) == 0 ? null
                : Component.translatable(KEY + "vacuum_needed", formatNumbers(logic.requiredVacuum(slot)))));
        list.child(SyncedText.line(sync, "outputs", () -> ChamberInformation.outputs(logic.batch(slot))));
        list.child(SyncedText.line(sync, "lock", () -> logic.lock(slot).isEmpty()
                ? Component.translatable(KEY + "automatic")
                : Component.translatable(KEY + "locked", shortName(logic.lock(slot)))));
        list.child(Flow.row().size(184, 17).childPadding(4)
                .child(action(sync, "select", () -> logic.selectRecipe(slot, false)))
                .child(action(sync, "clear", () -> logic.selectRecipe(slot, true))));
        list.child(SyncedText.line(sync, "limit", () -> reason(logic, slot)));
        for (var line : SyncedText.lines(sync, "preview", 6, () -> ChamberInformation.preview(logic, slot))) {
            list.child(line);
        }
        list.child(SyncedText.line(sync, "requested_cost", () -> ChamberInformation.requestedCost(logic, slot)));
        for (var line : SyncedText.lines(sync, "stock", ChamberStock.LINES, new ChamberStock(logic, slot))) {
            list.child(line);
        }
        for (var line : SyncedText.lines(sync, "charge", ChamberCharge.LINES, new ChamberCharge(logic, slot))) {
            list.child(line);
        }
        list.child(number("parallels", 1, ChamberRecipeLogic.MAX_PARALLELS,
                new IntSyncValue(() -> logic.requested(slot), v -> logic.setRequested(slot, v))));
        list.child(number("temperature", 0, ChamberProgram.MAX_KELVIN,
                new IntSyncValue(() -> logic.kelvin(slot), v -> logic.setKelvin(slot, v))));
        list.child(number("pressure", 0, ChamberProgram.MAX_KPA,
                new IntSyncValue(() -> logic.kpa(slot), v -> logic.setKpa(slot, v))));
        list.child(action(sync, "defaults", () -> {
            logic.setKelvin(slot, 0);
            logic.setKpa(slot, 0);
        }).size(184, 16));
        list.child(toggle("input", new BooleanSyncValue(() -> logic.sharedInputs(slot),
                v -> logic.setSharedInputs(slot, v))));
        list.child(toggle("output", new BooleanSyncValue(() -> logic.sharedOutputs(slot),
                v -> logic.setSharedOutputs(slot, v))));
        list.child(Text.lang(KEY + "settings").asWidget());
        list.child(Text.lang(KEY + "gas_hint").asWidget());
        list.child(Text.lang(KEY + "vacuum_hint").asWidget());
        list.child(Text.lang(logic.layout() == ChamberLayout.COMPLEX ? KEY + "expand" : KEY + "install").asWidget());
        // A row can first appear with no content. Keep its left edge fixed when a quote
        // arrives and wrap long names inside the same space as the controls.
        for (var child : list.getChildren()) {
            if (child instanceof TextWidget<?> text) text.width(184);
        }
        return PopupPanel.createPopupPanel("chemical_chamber_" + slot, 204, 209).child(title).child(list);
    }

    private static Component reservoir(ChamberRecipeLogic logic) {
        return Component.translatable(KEY + "reservoir", formatNumbers(logic.reservedNitrogen()),
                formatNumbers(logic.nitrogen()));
    }

    private static String letter(int slot) {
        return String.valueOf((char) ('A' + slot));
    }

    private static Component color(ChamberRecipeLogic logic, int slot) {
        return Component.translatable("color.minecraft." + logic.color(slot).getName());
    }

    private static Component status(ChamberRecipeLogic logic, int slot) {
        if (logic.layout() == ChamberLayout.COMPLEX && logic.state(slot) == ChamberSchedule.State.MISSING) {
            return Component.translatable(KEY + "thread");
        }
        var state = Component.translatable(KEY + "state." + logic.state(slot).name().toLowerCase(Locale.ROOT));
        var job = logic.batch(slot);
        return job == null ? state : Component.translatable(KEY + "progress", state,
                100L * logic.elapsed(slot) / Math.max(1, job.duration), formatNumbers(job.parallels));
    }

    private static Component current(GTRecipe job) {
        if (job == null) return null;
        var line = Component.translatable(KEY + "current", shortName(job.id.toString()),
                formatNumbers(job.getInputEUt().getTotalEU()));
        int temperature = job.data.getIntOr("vessel_kelvin", 0);
        if (temperature > 0) line.append(Component.translatable(KEY + "point", formatNumbers(temperature),
                formatNumbers(job.data.getIntOr("vessel_kpa", 0))));
        return line;
    }

    private static String shortName(String id) {
        return id.substring(id.indexOf('/') + 1).replace('_', ' ');
    }

    private static Component reason(ChamberRecipeLogic logic, int slot) {
        // An editable next-batch error belongs to the live preview, even while a paid job is running.
        if (logic.state(slot) == ChamberSchedule.State.CONDITIONS && logic.limit(slot) != OperatingWindow.Limit.NONE
                && (logic.batch(slot) != null || logic.preview(slot) == null)) {
            return ChamberInformation.problem(logic.limit(slot));
        }
        return logic.detail(slot);
    }

    private static ButtonWidget<?> action(PanelSyncManager sync, String name, Runnable change) {
        sync.registerSyncedAction(name, false, true, buf -> change.run());
        return new ButtonWidget<>().size(90, 16).overlay(Text.lang(KEY + name))
                .addTooltipLine(Text.lang(KEY + name + "_hint")).onMousePressed((context, button) -> {
                    sync.callSyncedAction(name, buf -> {});
                    return true;
                });
    }

    private static IWidget toggle(String name, BooleanSyncValue value) {
        return new ToggleButton().size(184, 16).value(value.allowC2S())
                .overlay(true, Text.lang(KEY + name + "_on")).overlay(false, Text.lang(KEY + name + "_off"))
                .addTooltipLine(Text.lang(KEY + name + "_hint"));
    }

    private static IWidget number(String name, int min, int max, IntSyncValue value) {
        return Flow.row().size(184, 17).childPadding(4)
                .child(new TextFieldWidget().size(54, 16).setNumbers(min, max).value(value.allowC2S()))
                .child(Text.lang(KEY + name).asWidget().addTooltipLine(Text.lang(KEY + name + "_hint")));
    }
}
