// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/generated/resources/assets/gtocore/lang/zh_cn.json and en_us.json
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - A stand-in for GTOLib's GTOValues, which is closed: it holds only the tier names GTOCore's machine definitions
//   use. The values are read back from the machine names in GTOCore's generated language files.
package dev.gtoceum.core.api;

import com.gregtechceu.gtceu.api.GTValues;

import net.minecraft.ChatFormatting;

/** The tier names GTOCore's machine definitions use. */
public final class GTOValues {

    /** GregTech's formatted voltage names, each followed by a formatting reset. */
    public static final String[] VNFR = new String[GTValues.VNF.length];

    /** The Chinese counterparts of GregTech's {@link GTValues#VLVH} tier adjectives, with their colours. */
    public static final String[] VLVHCN = {
            "原始", "基础", "§b进阶", "§6进阶", "§5进阶", "§9精英", "§d精英", "§c精英", "§3终极", "§4史诗", "§a史诗",
            "§2史诗", "§e史诗", "§9§l传奇", "§c§lMAX"
    };

    static {
        for (int tier = 0; tier < VNFR.length; tier++) VNFR[tier] = GTValues.VNF[tier] + ChatFormatting.RESET;
    }

    private GTOValues() {}
}
