// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.ftb;

import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftblibrary.client.config.EditableConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.json5.Json5Util;
import dev.ftb.mods.ftblibrary.util.NameMap;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskClient;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class ResearchTask extends AbstractBooleanTask {
    private static TaskType type;
    private String node = "data_base";

    public static void register() {
        type = TaskTypes.register(GtoceumCore.id("research"), ResearchTask::new,
                () -> ItemIcon.ofItem(GTOItems.DATA_CRYSTAL_MK1.asItem()));
    }

    public ResearchTask(long id, Quest quest) { super(id, quest); }

    @Override public TaskType getType() { return type; }
    @Override public int autoSubmitOnPlayerTick() { return 20; }
    @Override public boolean checkOnLogin() { return true; }

    private ResearchNode resolve() {
        for (var entry : ResearchNode.values()) if (entry.getSerializedName().equals(node)) return entry;
        return null;
    }

    @Override public Component getAltTitle() {
        var entry = resolve();
        return entry == null ? Component.literal("? " + node) : entry.title();
    }

    @Override public boolean canSubmit(TeamData team, ServerPlayer player) {
        var entry = resolve();
        return entry != null && entry.unlocked(TeamResearch.get(player.level()), team.getTeamId());
    }

    @Override public void writeData(Json5Object json, HolderLookup.Provider provider) {
        super.writeData(json, provider);
        json.addProperty("node", node);
    }

    @Override public void readData(Json5Object json, HolderLookup.Provider provider) {
        super.readData(json, provider);
        node = Json5Util.getString(json, "node").orElse("");
    }

    @Override public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(node);
    }

    @Override public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        node = buffer.readUtf();
    }

    @Override public void fillConfigGroup(EditableConfigGroup group) {
        super.fillConfigGroup(group);
        var first = ResearchNode.require("data_base");
        var choices = NameMap.of(first, List.copyOf(ResearchNode.values())).id(ResearchNode::getSerializedName)
                .name(ResearchNode::title).create();
        group.addEnum("node", java.util.Objects.requireNonNullElse(resolve(), first),
                selected -> node = selected.getSerializedName(), choices);
    }

    @Override public TaskClient client() { return Client.INSTANCE; }

    private static final class Client implements TaskClient {
        private static final Client INSTANCE = new Client();

        @Override public void onButtonClicked(dev.ftb.mods.ftbquests.quest.task.Task task,
                dev.ftb.mods.ftblibrary.client.gui.widget.Button button, boolean canClick) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player != null && task instanceof ResearchTask research && research.resolve() != null)
                player.connection.sendCommand("gto_research tree " + research.node);
        }
    }
}
