// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/item/DataCrystalItem.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: store team and domain amounts as validated custom data. Derive used bytes from the amounts.
package dev.gtoceum.core.api.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

public record DataCrystal(UUID team, ResearchPoints points) {
    public static final Codec<DataCrystal> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("team").forGetter(DataCrystal::team),
            ResearchPoints.CODEC.fieldOf("points").forGetter(DataCrystal::points)).apply(i, DataCrystal::new));
    private static final String KEY = "gtoceum_core:research";

    public static long capacity(ItemStack stack) {
        if (stack.is(GTOItems.DATA_CRYSTAL_MK1.asItem())) return 1L << 12;
        if (stack.is(GTOItems.DATA_CRYSTAL_MK2.asItem())) return 1L << 17;
        if (stack.is(GTOItems.DATA_CRYSTAL_MK3.asItem())) return 1L << 22;
        if (stack.is(GTOItems.DATA_CRYSTAL_MK4.asItem())) return 1L << 27;
        if (stack.is(GTOItems.DATA_CRYSTAL_MK5.asItem())) return 1L << 32;
        return 0;
    }

    public static DataCrystal read(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag().read(KEY, CODEC).orElse(null);
    }

    public boolean fits(ItemStack stack) {
        try {
            return capacity(stack) > 0 && points.bytes() <= capacity(stack);
        } catch (ArithmeticException malformed) {
            return false;
        }
    }

    public ItemStack write(ItemStack stack) {
        if (!fits(stack)) throw new IllegalArgumentException("Research exceeds crystal capacity");
        var output = stack.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, output, tag -> tag.store(KEY, CODEC, this));
        return output;
    }
}
