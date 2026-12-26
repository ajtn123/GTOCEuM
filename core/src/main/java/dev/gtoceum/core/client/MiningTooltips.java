// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Set;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class MiningTooltips {
    private static final Set<String> GT = Set.of("lp_steam_miner", "hp_steam_miner", "lv_miner", "mv_miner",
            "hv_miner", "ev_large_miner", "iv_large_miner", "luv_large_miner", "mv_bedrock_ore_miner",
            "hv_bedrock_ore_miner", "ev_bedrock_ore_miner");
    private static final Set<String> CORE = Set.of("lv_digital_miner", "mv_digital_miner", "hv_digital_miner",
            "digital_miner", "void_miner", "large_void_miner", "planet_core_drilling");

    private MiningTooltips() {}

    @SubscribeEvent
    public static void append(ItemTooltipEvent event) {
        var id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        var lines = event.getToolTip();
        if (id.getNamespace().equals(GtoceumCore.ID) && id.getPath().equals("satellite_control_center")) {
            lines.add(label("satellite_tip"));
            return;
        }
        String name = id.getPath();
        if (!(id.getNamespace().equals("gtceu") && GT.contains(name)) &&
                !(id.getNamespace().equals(GtoceumCore.ID) && CORE.contains(name))) return;
        lines.removeIf(MiningTooltips::superseded);
        lines.add(label("open"));
        if (name.contains("bedrock_ore")) lines.add(label("deep_tip"));
        else if (name.equals("void_miner") || name.equals("large_void_miner") || name.equals("planet_core_drilling")) {
            lines.add(label("remote_tip"));
            lines.add(label(switch (name) {
                case "void_miner" -> "outpost_tip";
                case "large_void_miner" -> "regional_tip";
                default -> "planet_tip";
            }));
        } else {
            lines.add(label("tool"));
        }
    }

    private static Component label(String key) {
        return Component.translatable("gtoceum_core.mining." + key).withStyle(ChatFormatting.AQUA);
    }

    // Upstream tooltips assume a timed block picker or an inexhaustible bedrock recipe.
    private static boolean superseded(Component line) {
        if (line.getContents() instanceof TranslatableContents t) {
            String key = t.getKey();
            if (key.startsWith("gtceu.machine.bedrock_ore_miner.") ||
                    key.equals("gtceu.machine.miner.per_block") || key.equals("gtceu.machine.miner.multi.modes") ||
                    key.equals("gtceu.machine.miner.multi.description") ||
                    key.equals("gtceu.machine.miner.multi.production")) return true;
            for (var arg : t.getArgs()) {
                if (arg instanceof Component part && superseded(part)) return true;
            }
        }
        return line.getSiblings().stream().anyMatch(MiningTooltips::superseded);
    }
}
