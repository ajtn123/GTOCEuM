// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/SlotBoostingItems.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Offer the slots this pack has, store the choice in item data, and count the XP a player really has. The
// vanilla total keeps XP already spent on enchanting.
package dev.gtoceum.core.common.item;

import com.google.common.collect.HashMultimap;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;
import java.util.UUID;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Spends XP on one more permanent Curios slot. The item is not used up. */
public final class SlotEnhancerItem extends Item {
    public static final int XP_PER_SLOT = 2000;
    private static final List<String> SLOTS = List.of("charm", "necklace", "ring");
    private static final String SELECTED = "selected_slot";

    public SlotEnhancerItem(Properties properties) { super(properties.stacksTo(1)); }

    private static int selected(ItemStack stack) {
        return Math.floorMod(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getIntOr(SELECTED, 0), SLOTS.size());
    }

    private static Component slotName(String slot) { return Component.translatable("curios.identifier." + slot); }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("gtoceum_core.slot_enhancer.name", super.getName(stack), slotName(SLOTS.get(selected(stack))));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        var stack = player.getItemInHand(hand);
        if (!ModList.get().isLoaded("curios")) return InteractionResult.FAIL;
        if (!player.isShiftKeyDown()) {
            int next = (selected(stack) + 1) % SLOTS.size();
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(SELECTED, next));
            int count = Slots.count(user, SLOTS.get(next));
            user.sendOverlayMessage(Component.translatable("gtoceum_core.slot_enhancer.selected",
                    slotName(SLOTS.get(next)), count, formatNumbers(count * XP_PER_SLOT)));
            return InteractionResult.SUCCESS;
        }
        var slot = SLOTS.get(selected(stack));
        int count = Slots.count(user, slot);
        int cost = count * XP_PER_SLOT, xp = experience(user);
        if (count == 0 || xp < cost) {
            user.sendOverlayMessage(count == 0 ? Component.translatable("gtoceum_core.slot_enhancer.no_slot", slotName(slot))
                    : Component.translatable("gtoceum_core.slot_enhancer.needs_xp", formatNumbers(cost),
                    formatNumbers(xp)));
            return InteractionResult.FAIL;
        }
        user.giveExperiencePoints(-cost);
        Slots.add(user, slot);
        user.sendOverlayMessage(Component.translatable("gtoceum_core.slot_enhancer.added", slotName(slot), count + 1));
        return InteractionResult.SUCCESS;
    }

    /** The XP points in the player's current level and bar. */
    public static int experience(Player player) {
        int level = player.experienceLevel;
        double whole = level <= 16 ? level * level + 6.0 * level : level <= 31 ? 2.5 * level * level - 40.5 * level + 360
                : 4.5 * level * level - 162.5 * level + 2220;
        return (int) Math.min(Integer.MAX_VALUE, whole + Math.floor(player.experienceProgress * player.getXpNeededForNextLevel()));
    }

    /** Loaded only with Curios installed. */
    private static final class Slots {
        private static int count(Player player, String slot) {
            return CuriosApi.getCuriosInventory(player).flatMap(worn -> worn.getStacksHandler(slot))
                    .map(handler -> handler.getSlots()).orElse(0);
        }

        private static void add(Player player, String slot) {
            CuriosApi.getCuriosInventory(player).ifPresent(worn -> {
                var modifiers = HashMultimap.<String, AttributeModifier>create();
                Identifier id = GtoceumCore.id("slot_enhancer/" + UUID.randomUUID());
                modifiers.put(slot, new AttributeModifier(id, 1, AttributeModifier.Operation.ADD_VALUE));
                worn.addPermanentSlotModifiers(modifiers);
                worn.getStacksHandler(slot).ifPresent(handler -> handler.update());
            });
        }
    }
}
