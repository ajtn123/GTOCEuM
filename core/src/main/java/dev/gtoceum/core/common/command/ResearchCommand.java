// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.utils.ResearchManager;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchQueue;
import dev.gtoceum.core.api.research.ResearchOverview;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.machine.electric.DataExportMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.research.DataCenter;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The research overview and commands share the same team and queue checks. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ResearchCommand {
    private static final int PAGE_SIZE = 10;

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
            source.sendFailure(Component.literal("Unknown assembly line template. Use Tab to list recipes."));
            return 0;
        }
        var node = ResearchTemplate.node(target);
        if (team == null || !node.unlocked(TeamResearch.get(level), team)) {
            source.sendFailure(Component.literal("Research required. Use /gto_research info " + node.getSerializedName()));
            return 0;
        }
        var hit = player.pick(player.blockInteractionRange(), 1, false);
        var machine = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                ? MetaMachine.getMachine(level, block.getBlockPos()) : null;
        if (machine instanceof DataExportMachine exporter && team.equals(TeamResearch.team(exporter.getOwnerUUID()))) {
            if (!exporter.export(team, target)) {
                source.sendFailure(Component.literal("Check IV power, idle status, output space and blank input. Expected ")
                        .append(ResearchTemplate.carrier(node).getHoverName()));
                return 0;
            }
            source.sendSuccess(() -> Component.literal("Recording " + path), false);
        } else if (machine instanceof DataCenter center && center.isFormed() &&
                team.equals(TeamResearch.team(center.getOwnerUUID()))) {
            var held = player.getMainHandItem();
            var written = ResearchTemplate.write(level, team, target, held);
            if (held.getCount() != 1 || written.isEmpty()) {
                source.sendFailure(Component.literal("Hold one blank ").append(ResearchTemplate.carrier(node).getHoverName()));
                return 0;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, written);
            source.sendSuccess(() -> Component.literal("Recorded " + path), false);
        } else {
            source.sendFailure(Component.literal("Look at your team's Recipe Exporter or formed data center controller."));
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
        player.sendSystemMessage(Component.literal(node.getSerializedName() +
                (node.unlocked(history, team) ? " (unlocked)" : " (locked)")));
        for (var parent : node.prerequisites()) {
            player.sendSystemMessage(Component.literal((parent.unlocked(history, team) ? "Completed " : "Requires ") +
                    parent.getSerializedName()));
        }
        for (var entry : node.requirements().values().entrySet()) {
            player.sendSystemMessage(Component.literal(entry.getKey().getSerializedName() + " " +
                    history.points(team).get(entry.getKey()) + "/" + entry.getValue()));
        }
        String key = node.discoveryKey();
        player.sendSystemMessage(Component.literal((history.scanned(team, key) ? "Scanned " : "Scan for discount ") + key));
        player.sendSystemMessage(Component.literal(history.work(team, node) + "/" + node.requiredWork(history, team) + " CWU"));
        var names = ResearchTemplate.templates(source.getLevel().recipeAccess().recipeMap())
                .filter(recipe -> ResearchTemplate.node(recipe) == node).map(ResearchTemplate::exportName).sorted().toList();
        if (!names.isEmpty()) {
            var carrier = ResearchTemplate.carrier(node);
            player.sendSystemMessage(Component.translatable(ResearchManager.isStackDataItem(carrier, false)
                    ? "gtoceum_core.research.local_template" : "gtoceum_core.research.bank_template", carrier.getHoverName()));
            var options = Component.literal("/gto_research export ");
            for (var name : names) {
                if (!options.getSiblings().isEmpty()) options.append(", ");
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
        player.sendSystemMessage(Component.literal("Team research points " + history.points(team).values()));
        var nodes = ResearchNode.values();
        player.sendSystemMessage(Component.literal("Research " + page + "/" + Math.ceilDiv(nodes.size(), PAGE_SIZE) +
                "   /gto_research <page>   /gto_research info <node>"));
        for (var node : nodes.stream().skip((long) (page - 1) * PAGE_SIZE).limit(PAGE_SIZE).toList()) {
            String status = node.unlocked(history, team) ? "unlocked" :
                    !node.prerequisitesMet(history, team) ? "missing prerequisites" :
                    history.work(team, node) >= node.requiredWork(history, team) ? "needs research points" :
                    history.work(team, node) + "/" + node.requiredWork(history, team) + " CWU";
            player.sendSystemMessage(Component.literal(node.getSerializedName() + "  " + status));
        }
        player.sendSystemMessage(Component.literal("Team data centers (" + slots.size() + ")"));
        int index = 0;
        for (var slot : slots) {
            var pos = slot.position();
            player.sendSystemMessage(Component.literal("#" + (++index) + " " + pos.dimension().identifier() +
                    " " + pos.pos().toShortString() + "  " + slot.target().map(ResearchNode::getSerializedName).orElse("idle")));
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
            source.sendFailure(Component.literal("Unknown data center. Use /gto_research to list slots."));
            return 0;
        }
        var pos = slots.get(index).position();
        if (target == null) {
            if (!queue.cancel(team, pos)) {
                source.sendFailure(Component.literal("This slot is already idle."));
                return 0;
            }
        } else {
            var level = source.getLevel().getServer().getLevel(pos.dimension());
            if (level == null || !level.hasChunkAt(pos.pos()) ||
                    !(MetaMachine.getMachine(level, pos.pos()) instanceof DataCenter center) ||
                    !team.equals(TeamResearch.team(center.getOwnerUUID())) || !center.isFormed()) {
                source.sendFailure(Component.literal("The team's data center must be loaded and formed."));
                return 0;
            }
            if (center.getInputLimit() == 0) {
                source.sendFailure(Component.literal("Research requires LuV glass or higher throughout the data center."));
                return 0;
            }
            if (center.getEnergyContainer().getEnergyCapacity() < center.getResearchEUt()) {
                source.sendFailure(Component.literal("This center needs " + center.getResearchEUt() +
                        " EU/t. Increase energy storage or replace optional data hatches with casings."));
                return 0;
            }
            if (!queue.start(team, pos, target, TeamResearch.get(level))) {
                source.sendFailure(Component.literal("Check slot availability, remaining work and prerequisites with /gto_research."));
                return 0;
            }
        }
        source.sendSuccess(() -> Component.literal(target == null ? "Research paused." :
                "Research assigned to slot " + (index + 1) + "  " + target.getSerializedName()), false);
        return 1;
    }
}
