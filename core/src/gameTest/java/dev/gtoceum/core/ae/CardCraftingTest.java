// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import appeng.crafting.CraftingPlan;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Exercise the installed card's real request method. Control only grid responses and async completion order. */
final class CardCraftingTest {
    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> type.getSimpleName();
                    default -> handler.apply(method.getName(), args);
                }));
    }

    private static final class Network {
        final List<AEKey> submitted = new ArrayList<>();
        final List<CompletableFuture<ICraftingPlan>> jobs = new ArrayList<>();
        final ICraftingService service = stub(ICraftingService.class, (method, args) -> switch (method) {
            case "isCraftable" -> true;
            case "getCpus" -> com.google.common.collect.ImmutableSet.of();
            case "getRequestedAmount" -> 0L;
            case "beginCraftingCalculation" -> {
                var future = new CompletableFuture<ICraftingPlan>();
                jobs.add(future);
                yield future;
            }
            case "submitJob" -> {
                submitted.add(((ICraftingPlan) args[0]).finalOutput().what());
                yield null;
            }
            default -> throw new AssertionError(method);
        });
        final IGrid grid = stub(IGrid.class, (method, args) -> switch (method) {
            case "getCraftingService" -> service;
            default -> throw new AssertionError(method);
        });

        void finish(int index, AEKey key) {
            jobs.get(index).complete(new CraftingPlan(new GenericStack(key, 1), 32, false, false,
                    new KeyCounter(), new KeyCounter(), new KeyCounter(), Map.of()));
        }
    }

    static void check(GameTestHelper helper) {
        var request = Arrays.stream(WirelessTerminalItem.class.getDeclaredMethods())
                .filter(m -> m.getName().endsWith("$requestCraftingIfPossible")).findFirst().orElseThrow();
        request.setAccessible(true);
        var terminal = AEItems.WIRELESS_TERMINAL.asItem();
        var upgrades = stub(IUpgradeInventory.class, (method, args) -> method.equals("isInstalled"));
        var a = new Network();
        var b = new Network();
        var iron = AEItemKey.of(Items.IRON_INGOT);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        class User {
            final UUID owner = UUID.randomUUID();
            final ItemStack stack = terminal.getDefaultInstance();

            void tick(Network network, AEKey key) {
                CardJobs.tick(stack, owner, network.grid, 0, () -> {
                    try {
                        request.invoke(terminal, helper.getLevel(), network.grid, key, 1, upgrades);
                    } catch (ReflectiveOperationException ex) {
                        throw new AssertionError(ex);
                    }
                });
            }
        }
        var first = new User();
        var second = new User();
        first.tick(a, iron);
        a.finish(0, iron);
        second.tick(b, gold);
        helper.assertTrue(b.submitted.isEmpty(), "Card submitted grid A's iron plan to grid B: " + b.submitted);
        b.finish(0, gold);
        first.tick(a, iron);
        second.tick(b, gold);
        helper.assertTrue(a.submitted.equals(List.of(iron)) && b.submitted.equals(List.of(gold)),
                "Unexpected card plan delivery " + a.submitted + " / " + b.submitted);
        first.tick(a, gold);
        helper.assertTrue(a.jobs.size() == 3, "A second resource was blocked by a pending job");
        a.finish(2, gold);
        first.tick(a, gold);
        helper.assertTrue(a.submitted.equals(List.of(iron, gold)), "Second resource was lost");
        // Enter through the actual mixed-in tick method after relinking, with an empty upgrade inventory.
        var tick = Arrays.stream(WirelessTerminalItem.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("ae2ImportExportCard$tickUpgradeCards")).findFirst().orElseThrow();
        tick.setAccessible(true);
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(first.owner, "Card-Relink"));
        try {
            tick.invoke(terminal, first.stack, player, helper.getLevel(), b.grid, null);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        helper.assertTrue(a.jobs.get(1).isCancelled(), "Relink left a pending craft on the original grid");
        first.tick(b, gold);
        helper.assertTrue(b.jobs.size() == 3, "Two terminals on one grid shared a pending job");
        CardJobs.logout(first.owner);
        helper.assertTrue(b.jobs.get(2).isCancelled() && !b.jobs.get(1).isCancelled(),
                "Logout affected another player's pending calculation");
        CardJobs.logout(second.owner);
    }
}
