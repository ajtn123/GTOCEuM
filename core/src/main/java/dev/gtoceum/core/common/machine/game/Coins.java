// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/data/transaction/data/CoinExchange.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: One enum for both currencies. Coins go to the inventory first.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.ArcadeItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** A currency and its coins, from the smallest to the largest. */
public enum Coins {
    /** Technician coins: each is worth eight of the one before it. The slot machines and the Trading Station take them. */
    TECH(8, () -> Stream.of(GTMaterials.Copper, GTMaterials.Cupronickel, GTMaterials.Silver, GTMaterials.Gold,
            GTMaterials.Osmium, GTMaterials.Naquadah, GTMaterials.Neutronium, GTOMaterials.Adamantine,
            GTOMaterials.Infinity, GTOMaterials.Neutron).map(Coins::coin).toArray(Item[]::new)),
    /** What the other games pay: each is worth ten of the one before it. */
    GAME(10, () -> Arrays.stream(ArcadeItems.GAME_COINS).map(coin -> coin.get().asItem()).toArray(Item[]::new));

    private final int step;
    private final Supplier<Item[]> source;
    private Item[] items;

    Coins(int step, Supplier<Item[]> source) {
        this.step = step;
        this.source = source;
    }

    private static Item coin(MaterialRegistryEntry material) { return ChemicalHelper.get(GTOTagPrefix.COIN, material).getItem(); }

    private Item[] items() {
        if (items == null) items = source.get();
        return items;
    }

    public int count() { return items().length; }

    public Item item(int tier) { return items()[tier]; }

    public long value(int tier) {
        long value = 1;
        for (int i = 0; i < tier; i++) value *= step;
        return value;
    }

    /** What one coin is worth, or 0 for anything else. */
    public long value(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        for (int tier = 0; tier < count(); tier++) {
            if (stack.is(item(tier))) return value(tier);
        }
        return 0;
    }

    /** Puts coins into the inventory, largest first, and returns the value that did not fit. */
    public long give(Inventory inventory, long amount) {
        long left = amount;
        for (int tier = count() - 1; tier >= 0; tier--) {
            long value = value(tier);
            for (long coins = left / value; coins > 0; ) {
                int size = (int) Math.min(coins, item(tier).getDefaultMaxStackSize());
                var stack = new ItemStack(item(tier), size);
                inventory.add(stack);
                int given = size - stack.getCount();
                left -= given * value;
                coins -= given;
                if (given < size) break;
            }
        }
        return left;
    }

    public void drop(Level level, BlockPos pos, long amount) {
        for (int tier = count() - 1; tier >= 0; tier--) {
            long value = value(tier);
            for (long coins = amount / value; coins > 0; ) {
                int size = (int) Math.min(coins, item(tier).getDefaultMaxStackSize());
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new ItemStack(item(tier), size)));
                coins -= size;
            }
            amount %= value;
        }
    }
}
