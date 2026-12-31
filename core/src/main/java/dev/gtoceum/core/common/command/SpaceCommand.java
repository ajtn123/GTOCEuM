// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.command;

import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceResources;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Server-side destination and resource lookup. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class SpaceCommand {
    private SpaceCommand() {}

    private static void add(MutableComponent list, FluidStack fluid) {
        FormattingUtil.combineComponents(list, Component.translatable("gtoceum_core.chamber.fluid",
                formatNumbers(fluid.getAmount()), fluid.getHoverName()));
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var command = Commands.literal("gto_space").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (SpaceBody.MOON.installed()) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.space.survey_help"));
                if (SpaceBody.SOLAR_SURFACE.installed()) {
                    player.sendSystemMessage(Component.translatable("gtoceum_core.space.hazard_help"));
                }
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
        for (var mode : SpaceResources.CollectionMode.values()) {
            command.then(Commands.literal(mode.name().toLowerCase(java.util.Locale.ROOT))
                    .then(Commands.argument("drone", IntegerArgumentType.integer(1, 6))
                            .then(Commands.argument("circuit", IntegerArgumentType.integer(1, 32)).executes(ctx -> {
                                var source = ctx.getSource();
                                var recipes = SpaceResources.collection(source.getLevel().recipeAccess().recipeMap(),
                                        mode, IntegerArgumentType.getInteger(ctx, "drone"),
                                        IntegerArgumentType.getInteger(ctx, "circuit"));
                                for (var recipe : recipes) {
                                    var inputs = Component.empty();
                                    for (var fluid : RecipeHelper.getInputFluids(recipe)) add(inputs, fluid);
                                    var outputs = Component.empty();
                                    for (var item : RecipeHelper.getOutputItems(recipe))
                                        FormattingUtil.combineComponents(outputs, Component.translatable(
                                                "gtoceum_core.chamber.items", formatNumbers(item.getCount()), item.getHoverName()));
                                    for (var fluid : RecipeHelper.getOutputFluids(recipe)) add(outputs, fluid);
                                    source.sendSuccess(() -> Component.translatable("gtoceum_core.space.collection",
                                            inputs, outputs, formatNumbers(recipe.duration)), false);
                                }
                                if (recipes.isEmpty()) source.sendFailure(Component.translatable("gtoceum_core.space.no_collection"));
                                return recipes.size();
                            }))));
        }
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
                                SpaceResources.circuit(recipe), formatNumbers(stack.getAmount()),
                                        stack.getHoverName()), false);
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
