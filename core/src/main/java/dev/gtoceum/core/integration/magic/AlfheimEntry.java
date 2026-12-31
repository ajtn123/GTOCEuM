// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/integration/mythic_botany/AlfheimHelper.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Every way into Alfheim is checked when a player travels, so the native gate needs no mixin. Relics are named
// by ID. Players who entered through the GregTech gate return to where they stood.
package dev.gtoceum.core.integration.magic;

import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import velrondevs.masterfulbotany.common.helper.MasterfulPlayerData;
import velrondevs.masterfulbotany.common.world.alfheim.Alfheim;
import velrondevs.masterfulbotany.config.MasterfulConfig;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Who may enter Alfheim, and where they return to. Loaded only with Masterful Botany installed. */
public final class AlfheimEntry {
    /** A player needs all of these at once, for their first entry only. */
    public static final List<String> RELICS = List.of(
            "botania:king_key", "botania:flugel_eye", "botania:infinite_fruit", "botania:thor_ring", "botania:odin_ring",
            "botania:loki_ring", "masterfulbotany:mjoellnir", "extrabotany:excalibur", "extrabotany:failnaught",
            "extrabotany:rhein_hammer", "extrabotany:achilles_shield", "extrabotany:void_archives");
    /** Masterful Botany sets this flag when a player drinks Kvasir's Mead, and keeps its data through death. */
    private static final String KNOWLEDGE = "KvasirKnowledge";
    private static final String RELICS_SHOWN = "enterAlfheim";
    private static final String RETURN = "gtoceum_core:alfheim_return";

    private AlfheimEntry() {}

    public static void register(IEventBus bus) {
        bus.addListener(AlfheimEntry::travel);
        bus.addListener(AlfheimEntry::changedDimension);
    }

    /** Why the player may not pass through a gate, or null if they may. */
    public static @Nullable Component refusal(ServerPlayer player) {
        if (!MasterfulPlayerData.has(player, KNOWLEDGE)) return Component.translatable("gtoceum_core.alfheim.needs_mead");
        if (player.isCreative() || player.isSpectator() || MasterfulPlayerData.has(player, RELICS_SHOWN)) return null;
        var carried = carried(player);
        var missing = RELICS.stream().map(CoreRecipes::optionalItem)
                .filter(item -> item != null && !carried.contains(item)).toList();
        if (!missing.isEmpty()) return Component.translatable("gtoceum_core.alfheim.needs_relics",
                ComponentUtils.formatList(missing, Component.translatable("gtceu.universal.list_separator"), item -> item.getDefaultInstance().getHoverName()));
        MasterfulPlayerData.getData(player).putBoolean(RELICS_SHOWN, true);
        return null;
    }

    private static Set<Item> carried(Player player) {
        var items = new HashSet<Item>();
        player.getInventory().forEach(stack -> items.add(stack.getItem()));
        if (ModList.get().isLoaded("curios")) Worn.add(player, items);
        return items;
    }

    /** Loaded only with Curios installed. */
    private static final class Worn {
        private static void add(Player player, Set<Item> items) {
            CuriosApi.getCuriosInventory(player).ifPresent(worn -> worn.getCurios().values().forEach(slots -> {
                for (int i = 0; i < slots.getSlots(); i++) items.add(slots.getStacks().getStackInSlot(i).getItem());
            }));
        }
    }

    /** Covers the native gate and other mods' teleports. Creative players and spectators may go anywhere. */
    private static void travel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getDimension().equals(Alfheim.DIMENSION) ||
                !MasterfulConfig.lockAlfheim || player.isCreative() || player.isSpectator()) return;
        var refusal = refusal(player);
        if (refusal == null) return;
        event.setCanceled(true);
        player.sendSystemMessage(refusal);
    }

    /** Remembers where a player stood when the GregTech gate at {@code gate} took them to Alfheim. */
    static void remember(ServerPlayer player, BlockPos gate, Vec3 stood, float yaw) {
        var tag = new CompoundTag();
        tag.putLong("gate", gate.asLong());
        tag.putDouble("x", stood.x);
        tag.putDouble("y", stood.y);
        tag.putDouble("z", stood.z);
        tag.putFloat("yaw", yaw);
        player.getPersistentData().put(RETURN, tag);
    }

    /**
     * The Alfheim end of the gate lands a player on top of the Overworld end's column, which for this gate is the
     * roof of its frame. A player who used that end goes back to where they stood instead.
     */
    private static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var saved = player.getPersistentData().getCompound(RETURN);
        if (saved.isEmpty()) return;
        player.getPersistentData().remove(RETURN);
        if (!event.getFrom().equals(Alfheim.DIMENSION) || !event.getTo().equals(Level.OVERWORLD)) return;
        var tag = saved.get();
        var gate = BlockPos.of(tag.getLongOr("gate", 0));
        var landed = player.blockPosition();
        if (landed.getX() != gate.getX() || landed.getZ() != gate.getZ()) return;
        var stood = new Vec3(tag.getDoubleOr("x", 0), tag.getDoubleOr("y", 0), tag.getDoubleOr("z", 0));
        var body = player.getDimensions(player.getPose()).makeBoundingBox(stood);
        // Someone may have built over the spot, or dug the floor away.
        if (!player.level().noCollision(player, body) ||
                player.level().noCollision(player, body.expandTowards(0, -3, 0))) return;
        player.connection.teleport(stood.x, stood.y, stood.z, tag.getFloatOr("yaw", player.getYRot()), player.getXRot());
    }
}
