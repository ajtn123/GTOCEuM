// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/noenergy/PlatformDeployment/PlatformDeploymentMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the active player and NeoForge placement hooks, persist the prepaid job and pause at obstructions.
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.pattern.MultiBlockFileReader;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Place the selected preset outward from the front face. Never clear existing terrain or force-load chunks. */
public final class PlatformDeploymentMachine extends MetaMachine {
    private static final int[] VALUE = {200, 1000, 5000};
    @SaveField private int[] credit = new int[3];
    @SaveField private int selected;
    @SaveField private int cursor = -1;
    @SaveField private UUID operator;
    @SaveField private int rotation;
    private Layout layout;

    public PlatformDeploymentMachine(BlockEntityCreationInfo info) { super(info); }

    private record Preset(String name, String author, String shape, int[] cost, Map<Character, BlockState> palette) {
        private static final List<Preset> ALL = read();

        private static List<Preset> read() {
            var presets = new ArrayList<Preset>();
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    Preset.class.getResourceAsStream("/gtoceum_core/platforms.json")), StandardCharsets.UTF_8)) {
                for (var raw : JsonParser.parseReader(reader).getAsJsonArray()) {
                    var data = raw.getAsJsonObject();
                    var palette = new HashMap<Character, BlockState>();
                    for (var entry : data.getAsJsonObject("palette").entrySet()) {
                        var block = entry.getValue().getAsJsonObject();
                        var id = Identifier.parse(block.get("id").getAsString());
                        var state = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow().defaultBlockState();
                        for (var property : block.getAsJsonObject("properties").entrySet()) {
                            var key = state.getBlock().getStateDefinition().getProperty(property.getKey());
                            if (key != null) state = with(state, key, property.getValue().getAsString());
                        }
                        palette.put(entry.getKey().charAt(0), state);
                    }
                    var cost = new int[3];
                    for (int i = 0; i < 3; i++) cost[i] = data.getAsJsonArray("cost").get(i).getAsInt();
                    presets.add(new Preset(data.get("name").getAsString(), data.get("author").getAsString(),
                            data.get("shape").getAsString(), cost, Map.copyOf(palette)));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return List.copyOf(presets);
        }

        private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> key, String value) {
            return state.setValue(key, key.getValue(value).orElseThrow());
        }
    }

    private record Layout(List<String[]> rows, int width, int depth, int volume) {
        static Layout load(Preset preset) {
            var rows = MultiBlockFileReader.platform(preset.shape);
            int width = rows.getFirst()[0].length();
            return new Layout(rows, width, rows.size(), width * rows.size() * rows.getFirst().length);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel server) subscribeServerTick(() -> {
            if (operator == null || cursor < 0) return;
            var player = server.getServer().getPlayerList().getPlayer(operator);
            if (player != null && player.level() == server) advance(player, 128);
        });
    }

    private boolean allowed(ServerPlayer player) {
        var team = TeamResearch.team(getOwnerUUID());
        return team != null && team.equals(TeamResearch.team(player.getUUID()));
    }

    private Preset preset() { return Preset.ALL.get(selected); }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (isRemote()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !allowed(player)) return InteractionResult.FAIL;
        var stack = context.getItemInHand();
        boolean sneak = player.isShiftKeyDown();
        if (!stack.isEmpty()) {
            if (!transfer(player, stack, sneak)) return super.onUse(context);
        } else if (cursor >= 0) {
            if (sneak) {
                cursor = -1;
                operator = null;
            } else {
                operator = operator == null ? player.getUUID() : null;
            }
        } else if (sneak) {
            selected = (selected + 1) % Preset.ALL.size();
            layout = null;
        } else if (begin(player)) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.platform.running", preset().name));
            return InteractionResult.SUCCESS;
        }
        setChanged();
        status(player);
        return InteractionResult.SUCCESS;
    }

    private void status(ServerPlayer player) {
        var p = preset();
        player.sendOverlayMessage(Component.translatable("gtoceum_core.platform.status",
                p.name.replace('_', ' '), p.author, formatNumbers(credit[0]), formatNumbers(p.cost[0]),
                        formatNumbers(credit[1]), formatNumbers(p.cost[1]), formatNumbers(credit[2]),
                                formatNumbers(p.cost[2])));
    }

    private boolean transfer(ServerPlayer player, ItemStack stack, boolean withdraw) {
        for (int kind = 0; kind < credit.length; kind++) for (int size = 0; size < VALUE.length; size++) {
            if (!stack.is(GTOItems.INDUSTRIAL_COMPONENTS[kind][size].asItem())) continue;
            if (withdraw) {
                int amount = Math.min(credit[kind] / VALUE[size], stack.getMaxStackSize());
                if (amount > 0) {
                    credit[kind] -= amount * VALUE[size];
                    player.getInventory().placeItemBackInInventory(new ItemStack(stack.getItem(), amount));
                }
            } else {
                int amount = Math.min(stack.getCount(), (Integer.MAX_VALUE - credit[kind]) / VALUE[size]);
                credit[kind] += amount * VALUE[size];
                stack.shrink(amount);
            }
            return true;
        }
        return false;
    }

    private boolean begin(ServerPlayer player) {
        var p = preset();
        for (int i = 0; i < 3; i++) if (credit[i] < p.cost[i]) return false;
        layout = Layout.load(p);
        for (int i = 0; i < 3; i++) credit[i] -= p.cost[i];
        rotation = switch (getFrontFacing()) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            default -> 3;
        };
        operator = player.getUUID();
        cursor = 0;
        setChanged();
        return true;
    }

    public void advance(ServerPlayer player, int limit) {
        if (cursor < 0 || !player.getUUID().equals(operator) || !allowed(player) || player.level() != getLevel()) return;
        if (layout == null) layout = Layout.load(preset());
        var turn = Rotation.values()[rotation];
        for (int i = 0; i < limit && cursor < layout.volume; i++) {
            int x = cursor % layout.width;
            int z = cursor / layout.width % layout.depth;
            int y = cursor / layout.width / layout.depth;
            char symbol = layout.rows.get(z)[y].charAt(x);
            var state = preset().palette.get(symbol);
            if (state != null && !state.isAir()) {
                var offset = new BlockPos(x - layout.width / 2, y, z + 1).rotate(turn);
                var pos = getBlockPos().offset(offset);
                if (!place(player, pos, state.rotate(player.level(), pos, turn))) {
                    operator = null;
                    player.sendOverlayMessage(Component.translatable("gtoceum_core.platform.blocked", pos.toShortString()));
                    break;
                }
            }
            cursor++;
        }
        if (cursor == layout.volume) {
            cursor = -1;
            operator = null;
            layout = null;
            player.sendOverlayMessage(Component.translatable("gtoceum_core.platform.finished"));
        }
        setChanged();
    }

    private static boolean place(ServerPlayer player, BlockPos pos, BlockState state) {
        var level = player.level();
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.isLoaded(pos)
                || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, new ItemStack(state.getBlock())))
            return false;
        var previous = level.getBlockState(pos);
        if (!previous.isAir()) return previous.equals(state);
        if (!level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) return false;
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return false;
        if (EventHooks.onBlockPlace(player, before, Direction.UP) || !level.getBlockState(pos).is(state.getBlock())) {
            before.restore();
            return false;
        }
        return true;
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        for (int kind = 0; kind < credit.length; kind++) {
            int left = credit[kind];
            for (int size = VALUE.length - 1; size >= 0; size--) {
                while (left >= VALUE[size]) {
                    int count = Math.min(64, left / VALUE[size]);
                    drops.add(new ItemStack(GTOItems.INDUSTRIAL_COMPONENTS[kind][size].asItem(), count));
                    left -= count * VALUE[size];
                }
            }
        }
    }
}
