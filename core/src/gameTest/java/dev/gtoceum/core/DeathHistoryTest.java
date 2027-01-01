// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import de.maxhenkel.corpse.corelib.death.Death;
import de.maxhenkel.corpse.net.MessageOpenHistory;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Exercise the installed encoder and decoder with both large and allocation-heavy preview data. */
final class DeathHistoryTest {
    static void check(GameTestHelper helper) {
        var large = new CompoundTag();
        large.putByteArray("bytes", new byte[65_536]);
        roundTrip(helper, large, 24);
        var costly = new CompoundTag();
        var list = new ListTag();
        for (int i = 0; i < 3000; i++) list.add(new CompoundTag());
        costly.put("many_tags", list);
        roundTrip(helper, costly, 18);
    }

    private static void roundTrip(GameTestHelper helper, CompoundTag data, int count) {
        var player = UUID.randomUUID();
        var preview = Items.IRON_HELMET.getDefaultInstance();
        preview.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        List<Death> deaths = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            var death = new Death.Builder(player, UUID.randomUUID()).timestamp(count - i)
                    .dimension("minecraft:overworld").playerName("Explorer").build();
            death.getEquipment().put(EquipmentSlot.HEAD, preview);
            deaths.add(death);
        }
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            new MessageOpenHistory(deaths).toBytes(buffer);
            helper.assertTrue(buffer.readableBytes() < 1 << 20, "Corpse history payload size");
            var tags = buffer.readNbt().getListOrEmpty("Deaths");
            helper.assertTrue(tags.size() == count && tags.getCompoundOrEmpty(0).getListOrEmpty("Equipment").size() == 1
                    && !tags.getCompoundOrEmpty(count - 1).contains("Equipment"), "Keep newest previews and older metadata");
            for (int i = 0; i < count; i++) {
                var original = deaths.get(i);
                var decoded = Death.read(buffer.registryAccess(), tags.getCompoundOrEmpty(i));
                helper.assertTrue(original.getId().equals(decoded.getId()) && original.getTimestamp() == decoded.getTimestamp()
                        && original.getEquipment().get(EquipmentSlot.HEAD) == preview, "Lost or modified death record");
            }
            buffer.readerIndex(0);
            new MessageOpenHistory().fromBytes(buffer);
            helper.assertTrue(!buffer.isReadable(), "Corpse history decoder left trailing data");
        } finally {
            buffer.release();
        }
    }
}
