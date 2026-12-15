// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceResources;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Server-side destination and resource lookup until the star map is available. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class SpaceCommand {
    private SpaceCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var command = Commands.literal("gto_space").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (SpaceBody.MOON.installed()) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.space.survey_help"));
            }
            for (var body : SpaceBody.values()) {
                if (!body.installed()) continue;
                var status = PlanetDiscovery.unlocked(player, body) ? "discovered" : "survey";
                player.sendSystemMessage(Component.translatable("gtoceum_core.space." + status,
                        Component.translatable(body.translationKey()), body.tier(), body.ordinal()));
            }
            return 1;
        });
        command.then(Commands.literal("dyson").executes(ctx -> {
            var level = ctx.getSource().getLevel();
            ctx.getSource().sendSuccess(() -> dev.gtoceum.core.api.space.DysonMachines.status(level), false);
            return 1;
        }));
        var gases = Commands.literal("gas");
        var target = Commands.argument("player", EntityArgument.player());
        for (var body : SpaceBody.values()) {
            if (!body.installed()) continue;
            target.then(Commands.literal(body.path()).executes(ctx -> {
                var player = EntityArgument.getPlayer(ctx, "player");
                var team = TeamResearch.team(player.getUUID());
                if (team == null) return 0;
                boolean changed = PlanetDiscovery.unlock(TeamResearch.get(player.level()), team, body);
                ctx.getSource().sendSuccess(() -> Component.translatable("gtoceum_core.space.discovered",
                        Component.translatable(body.translationKey()), body.tier()), true);
                return changed ? 1 : 0;
            }));
            gases.then(Commands.literal(body.path()).executes(ctx -> {
                var recipes = SpaceResources.orbitalGases(ctx.getSource().getLevel().recipeAccess().recipeMap(), body);
                for (var recipe : recipes) {
                    for (var stack : RecipeHelper.getOutputFluids(recipe)) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("gtoceum_core.space.gas",
                                SpaceResources.circuit(recipe), stack.getAmount(), stack.getHoverName()), false);
                    }
                }
                if (recipes.isEmpty()) ctx.getSource().sendSuccess(() ->
                        Component.translatable("gtoceum_core.space.no_gas"), false);
                return recipes.size();
            }));
        }
        event.getDispatcher().register(command.then(gases).then(Commands.literal("unlock")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(target)));
    }
}
