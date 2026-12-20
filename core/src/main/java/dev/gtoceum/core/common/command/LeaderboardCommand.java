// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.machine.game.GameMachine;
import dev.gtoceum.core.common.machine.game.GameRecords;
import dev.gtoceum.core.common.machine.game.Leaderboard;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/** Shows the same tables as the game machines, without a machine. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class LeaderboardCommand {
    private static final int SHOWN = 10;

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("gto_leaderboard");
        for (var board : Leaderboard.values()) {
            int pages = board.pages().size(), subs = board.subs().size();
            var command = Commands.literal(board.id()).executes(ctx -> show(ctx, board, 1, 1));
            if (pages > 0) {
                var page = Commands.argument("page", IntegerArgumentType.integer(1, pages))
                        .executes(ctx -> show(ctx, board, IntegerArgumentType.getInteger(ctx, "page"), 1));
                if (subs > 0) {
                    page.then(Commands.argument("variant", IntegerArgumentType.integer(1, subs)).executes(ctx -> show(ctx, board,
                            IntegerArgumentType.getInteger(ctx, "page"), IntegerArgumentType.getInteger(ctx, "variant"))));
                }
                command.then(page);
            }
            root.then(command);
        }
        event.getDispatcher().register(root);
    }

    private static int show(CommandContext<CommandSourceStack> context, Leaderboard board, int page, int sub) {
        var source = context.getSource();
        var title = Component.empty().append(board.title());
        if (!board.pages().isEmpty()) title.append(" - ").append(board.pages().get(page - 1));
        if (!board.subs().isEmpty()) title.append(" - ").append(board.subs().get(sub - 1));
        source.sendSuccess(() -> title, false);
        var rows = board.rows(GameRecords.get(source.getServer()), page - 1, sub - 1);
        if (rows.isEmpty()) {
            source.sendSuccess(() -> GameMachine.text("no_record"), false);
            return 0;
        }
        source.sendSuccess(() -> line(board.header()), false);
        int shown = Math.min(SHOWN, rows.size());
        for (int i = 0; i < shown; i++) {
            var row = Component.literal(i + 1 + ". ").append(line(rows.get(i)));
            source.sendSuccess(() -> row, false);
        }
        return shown;
    }

    private static Component line(List<Component> cells) {
        var line = Component.empty();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) line.append(" | ");
            line.append(cells.get(i));
        }
        return line;
    }
}
