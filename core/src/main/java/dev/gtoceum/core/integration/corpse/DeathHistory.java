// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/corpse/MessageOpenHistoryMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Measure network NBT with the current decoder and keep oversized equipment out of history previews.
package dev.gtoceum.core.integration.corpse;

import de.maxhenkel.corpse.corelib.death.Death;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtAccounterException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.List;

/** Corpse supplies newest records first. Only outgoing history previews are shortened. */
public final class DeathHistory {
    // Reserve space for the root, list and payload header. Heap usage and wire size are independent limits.
    private static final int MAX_BYTES = (1 << 20) - 1024;
    private static final long MAX_HEAP = 2_000_000L;
    private final FriendlyByteBuf scratch = new FriendlyByteBuf(Unpooled.buffer(512, MAX_BYTES));
    private int bytes;
    private long heap;

    private DeathHistory() {}

    public static void write(RegistryFriendlyByteBuf buffer, List<Death> deaths) {
        var result = new CompoundTag();
        var entries = new ListTag();
        result.put("Deaths", entries);
        var budget = new DeathHistory();
        try {
            boolean equipment = true;
            for (var death : deaths) {
                // The pin still writes Equipment when withItems is false. Never mutate the Death itself.
                var entry = death.write(buffer.registryAccess(), false);
                if (equipment && budget.accept(entry)) {
                    entries.add(entry);
                    continue;
                }
                equipment = false;
                entry.remove("Equipment");
                if (!budget.accept(entry)) break;
                entries.add(entry);
            }
            buffer.writeNbt(result);
        } finally {
            budget.scratch.release();
        }
    }

    private boolean accept(CompoundTag entry) {
        scratch.clear();
        try {
            scratch.writeNbt(entry);
            int length = scratch.readableBytes();
            if (length > MAX_BYTES - bytes) return false;
            var cost = new NbtAccounter(MAX_HEAP - heap, 510);
            scratch.readNbt(cost);
            long usage = cost.getUsage() + Integer.BYTES; // ListTag charges for its element references.
            if (usage > MAX_HEAP - heap) return false;
            heap += usage;
            bytes += length;
            return true;
        } catch (IndexOutOfBoundsException | EncoderException | DecoderException | NbtAccounterException tooLarge) {
            return false;
        }
    }
}
