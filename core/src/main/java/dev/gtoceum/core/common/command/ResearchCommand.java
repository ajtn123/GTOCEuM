// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.ResearchManager;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchQueue;
import dev.gtoceum.core.api.research.ResearchOverview;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.machine.electric.DataExportMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.DataCenter;
import dev.gtoceum.core.utils.Places;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.TreeMap;
import java.util.UUID;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** The research overview and commands share the same team and queue checks. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ResearchCommand {
    private static final int PAGE_SIZE = 10;

    private static MutableComponent text(String key, Object... values) {
        return Component.translatable("gtoceum_core.research.command." + key, values);
    }

    private static Component progress(TeamResearch history, UUID team, ResearchNode node) {
        return Component.translatable("gtoceum_core.tree.progress", formatNumbers(history.work(team, node)),
                formatNumbers(node.requiredWork(history, team)));
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var slot = Commands.argument("slot", IntegerArgumentType.integer(1));
        var info = Commands.literal("info");
        var tree = Commands.literal("tree").executes(ctx -> ResearchOverview.send(ctx.getSource().getPlayerOrException()));
        for (var node : ResearchNode.values()) {
            slot.then(Commands.literal(node.getSerializedName()).executes(ctx -> change(ctx, node)));
            tree.then(Commands.literal(node.getSerializedName()).executes(ctx ->
                    ResearchOverview.send(ctx.getSource().getPlayerOrException(), node)));
            info.then(Commands.literal(node.getSerializedName()).executes(ctx -> details(ctx, node)));
        }
        int pages = Math.ceilDiv(ResearchNode.values().size(), PAGE_SIZE);
        event.getDispatcher().register(Commands.literal("gto_research").executes(ctx -> list(ctx, 1))
                .then(Commands.literal("map").executes(ctx -> dev.gtoceum.core.api.research.SpaceProgressOverview.send(ctx.getSource().getPlayerOrException())))
                .then(tree)
                .then(Commands.argument("page", IntegerArgumentType.integer(1, pages))
                        .executes(ctx -> list(ctx, IntegerArgumentType.getInteger(ctx, "page"))))
                .then(info)
                .then(Commands.literal("export").then(Commands.argument("recipe", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ResearchTemplate.templates(
                                ctx.getSource().getLevel().recipeAccess().recipeMap()).map(ResearchTemplate::exportName), builder))
                        .executes(ResearchCommand::export)))
                .then(Commands.literal("start").then(slot))
                .then(Commands.literal("cancel").then(Commands.argument("slot", IntegerArgumentType.integer(1))
                        .executes(ctx -> change(ctx, null)))));
    }

    private static int export(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        var source = ctx.getSource();
        var player = source.getPlayerOrException();
        var level = player.level();
        var team = TeamResearch.team(player.getUUID());
        String path = StringArgumentType.getString(ctx, "recipe");
        var target = ResearchTemplate.templates(level.recipeAccess().recipeMap())
                .filter(recipe -> ResearchTemplate.exportName(recipe).equals(path)).findFirst().orElse(null);
        if (target == null) {
            source.sendFailure(text("unknown_template"));
            return 0;
        }
        var node = ResearchTemplate.node(target);
        if (team == null || !node.unlocked(TeamResearch.get(level), team)) {
            source.sendFailure(text("template_locked", node.title(), node.getSerializedName()));
            return 0;
        }
        var hit = player.pick(player.blockInteractionRange(), 1, false);
        var machine = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                ? MetaMachine.getMachine(level, block.getBlockPos()) : null;
        if (machine instanceof DataExportMachine exporter && team.equals(TeamResearch.team(exporter.getOwnerUUID()))) {
            if (!exporter.export(team, target)) {
                source.sendFailure(text("exporter_not_ready", ResearchTemplate.carrier(node).getHoverName()));
                return 0;
            }
            source.sendSuccess(() -> text("recording", path), false);
        } else if (machine instanceof DataCenter center && center.isFormed() &&
                team.equals(TeamResearch.team(center.getOwnerUUID()))) {
            var held = player.getMainHandItem();
            var written = ResearchTemplate.write(level, team, target, held);
            if (held.getCount() != 1 || written.isEmpty()) {
                source.sendFailure(text("hold_blank", ResearchTemplate.carrier(node).getHoverName()));
                return 0;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, written);
            source.sendSuccess(() -> text("recorded", path), false);
        } else {
            source.sendFailure(text("no_exporter"));
            return 0;
        }
        return 1;
    }

    private static int details(CommandContext<CommandSourceStack> ctx, ResearchNode node) throws CommandSyntaxException {
        var source = ctx.getSource();
        var player = source.getPlayerOrException();
        var team = TeamResearch.team(player.getUUID());
        if (team == null) return 0;
        var history = TeamResearch.get(source.getLevel());
        player.sendSystemMessage(text(node.unlocked(history, team) ? "unlocked" : "locked",
                node.title(), node.getSerializedName()));
        for (var parent : node.prerequisites()) {
            player.sendSystemMessage(text(parent.unlocked(history, team) ? "completed" : "requires",
                    parent.title(), parent.getSerializedName()));
        }
        for (var entry : node.requirements().values().entrySet()) {
            player.sendSystemMessage(entry.getKey().describe(history.points(team).get(entry.getKey()), entry.getValue()));
        }
        player.sendSystemMessage(Component.translatable(history.scanned(team, node.discoveryKey())
                ? "gtoceum_core.tree.scanned" : "gtoceum_core.tree.scan", node.scanName()));
        player.sendSystemMessage(progress(history, team, node));
        var names = ResearchTemplate.templates(source.getLevel().recipeAccess().recipeMap())
                .filter(recipe -> ResearchTemplate.node(recipe) == node).map(ResearchTemplate::exportName).sorted().toList();
        if (!names.isEmpty()) {
            var carrier = ResearchTemplate.carrier(node);
            player.sendSystemMessage(Component.translatable(ResearchManager.isStackDataItem(carrier, false)
                    ? "gtoceum_core.research.local_template" : "gtoceum_core.research.bank_template", carrier.getHoverName()));
            var options = Component.literal("/gto_research export ");
            for (var name : names) {
                if (!options.getSiblings().isEmpty()) options.append(Component.translatable("gtceu.universal.list_separator"));
                options.append(Component.literal(name).withStyle(style -> style.withUnderlined(true)
                        .withClickEvent(new ClickEvent.SuggestCommand("/gto_research export " + name))));
            }
            player.sendSystemMessage(options);
        }
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx, int page) throws CommandSyntaxException {
        var source = ctx.getSource();
        var player = source.getPlayerOrException();
        var team = TeamResearch.team(player.getUUID());
        if (team == null) return 0;
        var history = TeamResearch.get(source.getLevel());
        var slots = ResearchQueue.get(source.getLevel()).slots(team);
        var points = Component.empty();
        new TreeMap<>(history.points(team).values()).forEach((tag, amount) ->
                points.append(points.getSiblings().isEmpty() ? "" : " · ").append(tag.describe(amount)));
        player.sendSystemMessage(FormattingUtil.labeled("gtoceum_core.research.command.points",
                points.getSiblings().isEmpty() ? Component.literal("0") : points));
        var nodes = ResearchNode.values();
        player.sendSystemMessage(text("page", page, Math.ceilDiv(nodes.size(), PAGE_SIZE)));
        for (var node : nodes.stream().skip((long) (page - 1) * PAGE_SIZE).limit(PAGE_SIZE).toList()) {
            var status = node.unlocked(history, team) ? Component.translatable("gtoceum_core.tree.done") :
                    !node.prerequisitesMet(history, team) ? text("missing_prerequisites") :
                    history.work(team, node) >= node.requiredWork(history, team) ? text("missing_points") :
                    progress(history, team, node);
            player.sendSystemMessage(text("node", node.title(), node.getSerializedName(), status));
        }
        player.sendSystemMessage(text("centers", slots.size()));
        int index = 0;
        for (var slot : slots) {
            player.sendSystemMessage(Component.translatable("gtoceum_core.tree.center", ++index, Places.text(slot.position()),
                    slot.target().map(ResearchNode::title).orElseGet(() -> text("idle"))));
        }
        return 1;
    }

    private static int change(CommandContext<CommandSourceStack> ctx, ResearchNode target) throws CommandSyntaxException {
        var source = ctx.getSource();
        var team = TeamResearch.team(source.getPlayerOrException().getUUID());
        var queue = ResearchQueue.get(source.getLevel());
        var slots = queue.slots(team);
        int index = IntegerArgumentType.getInteger(ctx, "slot") - 1;
        if (index >= slots.size()) {
            source.sendFailure(text("unknown_center"));
            return 0;
        }
        var pos = slots.get(index).position();
        if (target == null) {
            if (!queue.cancel(team, pos)) {
                source.sendFailure(text("already_idle"));
                return 0;
            }
        } else {
            var level = source.getLevel().getServer().getLevel(pos.dimension());
            if (level == null || !level.hasChunkAt(pos.pos()) ||
                    !(MetaMachine.getMachine(level, pos.pos()) instanceof DataCenter center) ||
                    !team.equals(TeamResearch.team(center.getOwnerUUID())) || !center.isFormed()) {
                source.sendFailure(text("center_not_formed"));
                return 0;
            }
            if (center.getInputLimit() == 0) {
                source.sendFailure(text("glass_too_low"));
                return 0;
            }
            if (center.getEnergyContainer().getEnergyCapacity() < center.getResearchEUt()) {
                source.sendFailure(text("not_enough_energy", formatNumbers(center.getResearchEUt())));
                return 0;
            }
            if (!queue.start(team, pos, target, TeamResearch.get(level))) {
                source.sendFailure(text("cannot_start"));
                return 0;
            }
        }
        source.sendSuccess(() -> target == null ? text("paused") :
                text("assigned", index + 1, target.title()), false);
        return 1;
    }
}
