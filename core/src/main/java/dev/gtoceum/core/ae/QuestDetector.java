// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import dev.ftb.mods.ftbfiltersystem.api.FTBFilterSystemAPI;
import dev.ftb.mods.ftbfiltersystem.api.FilterException;
import dev.ftb.mods.ftbfiltersystem.filter.ItemTagFilter;
import dev.ftb.mods.ftbfiltersystem.filter.compound.RootFilter;
import dev.ftb.mods.ftbquests.integration.item_filtering.ItemMatchingSystem;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.FluidTask;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;

/** A personal or FTB team stock check. Spending needs separate consent for each quest category. */
final class QuestDetector {
    private final NetworkMachine machine;
    private UUID consentingTeam;
    private boolean consume, repeat;
    private long lastCheck = -100;
    private int completed;

    QuestDetector(NetworkMachine machine) { this.machine = machine; }

    void load(ValueInput input) {
        consentingTeam = input.read("questTeam", UUIDUtil.CODEC).orElse(null);
        consume = input.getBooleanOr("submitOnce", false);
        repeat = input.getBooleanOr("submitRepeats", false);
    }

    void save(ValueOutput output) {
        if (consentingTeam != null) output.store("questTeam", UUIDUtil.CODEC, consentingTeam);
        output.putBoolean("submitOnce", consume);
        output.putBoolean("submitRepeats", repeat);
    }

    private TeamData connected(ServerPlayer player) {
        var node = machine.getMainNode();
        if (!player.getUUID().equals(machine.owner) || !node.isActive() || machine.isRemoved()
                || !CoreAE.permitsRemoteAccess(node.getGrid(), player)) return null;
        var file = ServerQuestFile.getInstance();
        var team = file == null ? null : file.getTeamData(player).orElse(null);
        if (team == null || !team.isValid() || team.isLocked() || team.isProgressionPaused(player)) return null;
        if (!team.getTeamId().equals(consentingTeam)) {
            consume = repeat = false;
            consentingTeam = team.getTeamId();
            machine.setChanged();
        }
        return team;
    }

    void open(ServerPlayer player) {
        if (machine.owner == null) machine.owner = player.getUUID();
        if (connected(player) == null) {
            TerminalAction.tell(player, "detector.offline");
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, user) -> new Controls(id, player),
                machine.getBlockState().getBlock().getName()));
    }

    void tick(long now) {
        if (now - lastCheck < 100 || machine.owner == null || !machine.getMainNode().isActive()) return;
        lastCheck = now;
        var player = machine.getLevel().getServer().getPlayerList().getPlayer(machine.owner);
        if (player != null) scan(player);
    }

    private void scan(ServerPlayer player) {
        var team = connected(player);
        if (team == null) return;
        var grid = machine.getMainNode().getGrid();
        completed = 0;
        for (var task : team.getFile().getAllTasks()) {
            if (!(task instanceof ItemTask || task instanceof FluidTask)) continue;
            if (task.consumesResources() && !(task.getQuest().canBeRepeated() ? repeat : consume)) continue;
            if (team.isCompleted(task) || !team.canStartTasks(task.getQuest()) || !inSequence(task, team)) continue;
            long required = task.getMaxProgress();
            if (task.consumesResources()) required -= team.getProgress(task);
            if (required <= 0) continue;
            var plan = plan(task, grid, player, required);
            if (plan.isEmpty()) continue;
            if (connected(player) != team || machine.getMainNode().getGrid() != grid) return;
            if (task.consumesResources() && !withdraw(player, grid.getStorageService().getInventory(), plan)) continue;
            team.setProgress(task, task.getMaxProgress());
            completed++;
        }
    }

    private static boolean inSequence(Task task, TeamData team) {
        if (!task.getQuest().getRequireSequentialTasks()) return true;
        var order = task.getQuest().getTasksAsList();
        int index = order.indexOf(task);
        return index == 0 || index > 0 && team.isCompleted(order.get(index - 1));
    }

    /** Never submit partial requirements. Exact component variants remain distinct until the FTB filter accepts them. */
    static List<GenericStack> plan(Task task, IGrid grid, ServerPlayer player, long required) {
        var service = grid.getStorageService();
        var storage = service.getInventory();
        var source = IActionSource.ofPlayer(player);
        if (task instanceof FluidTask fluid) {
            var stack = new FluidStack(fluid.getFluid(), 1);
            stack.applyComponents(fluid.getFluidDataComponentPatch());
            var key = AEFluidKey.of(stack);
            return key != null && storage.extract(key, required, Actionable.SIMULATE, source) == required
                    ? List.of(new GenericStack(key, required)) : List.of();
        }
        if (!(task instanceof ItemTask item) || item.isOnlyFromCrafting() || item.isTaskScreenOnly()) return List.of();
        return planItems(item, service.getCachedInventory(), storage, source, required);
    }

    static List<GenericStack> planItems(ItemTask item, KeyCounter stock, MEStorage storage,
                                         IActionSource source, long required) {
        var container = item.getItemStack();
        if (container.isEmpty()) return List.of();
        var plan = new ArrayList<GenericStack>();
        for (var candidate : candidates(container, stock, item.getQuestFile().holderLookup())) {
            if (!(candidate.getKey() instanceof AEItemKey key) || !item.test(key.toStack())) continue;
            long available = storage.extract(key, required, Actionable.SIMULATE, source);
            if (available <= 0) continue;
            plan.add(new GenericStack(key, available));
            required -= available;
            if (required == 0) return plan;
        }
        // Filled-container requirements also accept the corresponding quantity of stored fluid.
        var content = ContainerItemStrategies.getContainedStack(container.copyWithCount(1));
        if (content != null && content.what() instanceof AEFluidKey fluid && content.amount() > 0
                && required <= Long.MAX_VALUE / content.amount()) {
            long amount = required * content.amount();
            if (storage.extract(fluid, amount, Actionable.SIMULATE, source) == amount) {
                plan.add(new GenericStack(fluid, amount));
                return plan;
            }
        }
        return List.of();
    }

    // FTB's display stacks use client screens. Search real ME keys and leave matching to ItemTask.test.
    private static Iterable<? extends Map.Entry<AEKey, Long>> candidates(ItemStack request, KeyCounter stock,
                                                                         HolderLookup.Provider registries) {
        if (!ItemMatchingSystem.INSTANCE.isItemFilter(request))
            return stock.findFuzzy(AEItemKey.of(request), FuzzyMode.IGNORE_ALL);
        if (ModList.get().isLoaded("ftbfiltersystem")) {
            var tag = SmartFilters.singleTag(request, registries);
            if (tag != null) {
                // Hundreds of specimen quests each name a small tag. Avoid walking the entire grid for each one.
                var matches = new ArrayList<Map.Entry<AEKey, Long>>();
                for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
                    matches.addAll(stock.findFuzzy(AEItemKey.of(holder.value()), FuzzyMode.IGNORE_ALL));
                return matches;
            }
        }
        return stock;
    }

    private static final class SmartFilters {
        static TagKey<Item> singleTag(ItemStack request, HolderLookup.Provider registries) {
            var api = FTBFilterSystemAPI.api();
            if (!api.isFilterItem(request)) return null;
            try {
                var filter = api.parseFilter(request, registries);
                if (filter instanceof RootFilter root && root.getChildren().size() == 1)
                    filter = root.getChildren().getFirst();
                return filter instanceof ItemTagFilter tag ? tag.getTagKey() : null;
            } catch (FilterException ignored) {
                return null;
            }
        }
    }

    static boolean withdraw(ServerPlayer player, MEStorage storage, List<GenericStack> plan) {
        var source = IActionSource.ofPlayer(player);
        var taken = new KeyCounter();
        for (var step : plan) {
            long paid = storage.extract(step.what(), step.amount(), Actionable.MODULATE, source);
            if (paid > 0) taken.add(step.what(), paid);
            if (paid != step.amount()) {
                var overflow = new KeyCounter();
                for (var entry : taken) {
                    long amount = entry.getLongValue();
                    long restored = storage.insert(entry.getKey(), amount, Actionable.MODULATE, source);
                    if (restored < amount) overflow.add(entry.getKey(), amount - restored);
                }
                if (!overflow.isEmpty())
                    player.getInventory().placeItemBackInInventory(DiskBay.recoveryDisk(player.level(), overflow));
                return false;
            }
        }
        return true;
    }

    private final class Controls extends AbstractContainerMenu {
        private final SimpleContainer icons = new SimpleContainer(9);
        private final ServerPlayer owner;
        private final UUID team;

        Controls(int id, ServerPlayer player) {
            super(MenuType.GENERIC_9x1, id);
            owner = player;
            team = consentingTeam;
            for (int i = 0; i < 9; i++) addSlot(new Slot(icons, i, 8 + 18 * i, 18) {
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            addStandardInventorySlots(player.getInventory(), 8, 49);
            render();
        }

        private void icon(int slot, ItemStack item, String name, Object... args) {
            item.set(DataComponents.CUSTOM_NAME, Component.translatable("gtoceum_core.ae.detector." + name, args));
            icons.setItem(slot, item);
        }

        private void render() {
            icon(1, new ItemStack(Items.SPYGLASS), "check", completed);
            icon(4, new ItemStack(consume ? Items.LIME_DYE : Items.GRAY_DYE), consume ? "consume_on" : "consume_off");
            icon(7, new ItemStack(repeat ? Items.LIME_DYE : Items.GRAY_DYE), repeat ? "repeat_on" : "repeat_off");
        }

        @Override public boolean stillValid(Player player) {
            return player == owner && player.level() == machine.getLevel()
                    && machine.getBlockPos().distSqr(player.blockPosition()) <= 36
                    && connected(owner) != null && team.equals(consentingTeam);
        }

        @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

        @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
            if (input == ContainerInput.PICKUP && button == 0 && stillValid(player)) {
                if (slot == 1 && owner.level().getGameTime() - lastCheck >= 20) {
                    lastCheck = owner.level().getGameTime();
                    scan(owner);
                } else if (slot == 4 || slot == 7) {
                    if (slot == 4) consume = !consume;
                    else repeat = !repeat;
                    machine.setChanged();
                }
                render();
            }
            sendAllDataToRemote();
        }
    }
}
