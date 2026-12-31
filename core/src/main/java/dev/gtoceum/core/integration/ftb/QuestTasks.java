// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/ftbquests/ScheduledTask.java, ModTask.java, DifficultyTask.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Register JSON5 tasks with modern FTB Quests. Time repeatable quests by team completion and target only the normal pack preset.
package dev.gtoceum.core.integration.ftb;

import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftblibrary.client.config.EditableConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.json5.Json5Util;
import dev.ftb.mods.ftbquests.api.event.progress.ProgressType;
import dev.ftb.mods.ftbquests.api.neoforge.FTBQuestsEvent;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** FTB task types for scheduled availability, installed mods, and this pack's normal preset. */
public final class QuestTasks {
    private static TaskType scheduledType;
    private static TaskType modType;
    private static TaskType difficultyType;

    private QuestTasks() {}

    /** Call during common setup once FTB Quests is loaded. */
    public static void register() {
        scheduledType = TaskTypes.register(GtoceumCore.id("scheduled"), Scheduled::new,
                () -> ItemIcon.ofItem(Items.CLOCK));
        modType = TaskTypes.register(GtoceumCore.id("mod"), ModLoaded::new,
                () -> ItemIcon.ofItem(Items.COMPARATOR));
        difficultyType = TaskTypes.register(GtoceumCore.id("difficulty"), Difficulty::new,
                () -> ItemIcon.ofItem(Items.DIAMOND));
        NeoForge.EVENT_BUS.addListener(QuestTasks::completed);
    }

    // A timer expiring or a player viewing a quest does not spend its next cooldown.
    private static void completed(FTBQuestsEvent.QuestProgress event) {
        var change = event.getEventData();
        if (change.type() != ProgressType.COMPLETED) return;
        var data = change.progressData();
        var team = data.teamData();
        if (!(team.getFile() instanceof ServerQuestFile file)
                || data.object().getTasks().stream().noneMatch(Scheduled.class::isInstance)) return;
        var level = file.server.overworld();
        QuestTaskTimes.get(level).complete(team.getTeamId(), data.object().id,
                level.getGameTime() / 20L, data.date().getTime() / 1000L);
    }

    /** A repeatable timer measured by persistent world game time or wall-clock time. */
    public static final class Scheduled extends AbstractBooleanTask {
        private long intervalSeconds;
        private boolean inGameTime;
        private boolean fixedBoundary;

        public Scheduled(long id, Quest quest) { super(id, quest); }

        @Override public TaskType getType() { return scheduledType; }
        @Override public int autoSubmitOnPlayerTick() { return 20; }
        @Override public boolean checkOnLogin() { return true; }

        @Override public boolean canSubmit(TeamData team, ServerPlayer player) {
            if (intervalSeconds <= 0 || player == null || team == null || !team.isValid()) return false;
            var stamp = QuestTaskTimes.get(player.level()).get(team.getTeamId(), getQuest().id);
            if (stamp == null) return true;
            long now = inGameTime ? player.level().getServer().overworld().getGameTime() / 20L : System.currentTimeMillis() / 1000L;
            long then = inGameTime ? stamp.gameTimeSeconds() : stamp.wallTimeSeconds();
            return ready(now, then, intervalSeconds, fixedBoundary);
        }

        @Override public Component getAltTitle() {
            return Component.translatable("ftbquests.task.gtoceum_core.scheduled."
                    + (inGameTime ? "game" : "wall") + (fixedBoundary ? "_fixed" : ""), formatNumbers(intervalSeconds));
        }

        @Override public void writeData(Json5Object json, HolderLookup.Provider provider) {
            super.writeData(json, provider);
            json.addProperty("interval_seconds", intervalSeconds);
            json.addProperty("in_game_time", inGameTime);
            json.addProperty("fixed_boundary", fixedBoundary);
        }

        @Override public void readData(Json5Object json, HolderLookup.Provider provider) {
            super.readData(json, provider);
            intervalSeconds = Json5Util.getLong(json, "interval_seconds").orElse(0L);
            inGameTime = Json5Util.getBoolean(json, "in_game_time").orElse(false);
            fixedBoundary = Json5Util.getBoolean(json, "fixed_boundary").orElse(false);
        }

        @Override public void writeNetData(RegistryFriendlyByteBuf buffer) {
            super.writeNetData(buffer);
            buffer.writeVarLong(intervalSeconds);
            buffer.writeBoolean(inGameTime);
            buffer.writeBoolean(fixedBoundary);
        }

        @Override public void readNetData(RegistryFriendlyByteBuf buffer) {
            super.readNetData(buffer);
            intervalSeconds = buffer.readVarLong();
            inGameTime = buffer.readBoolean();
            fixedBoundary = buffer.readBoolean();
        }

        @Override public void fillConfigGroup(EditableConfigGroup group) {
            super.fillConfigGroup(group);
            group.addLong("interval_seconds", intervalSeconds, value -> intervalSeconds = value,
                    0L, 0L, Long.MAX_VALUE);
            group.addBool("in_game_time", inGameTime, value -> inGameTime = value, false);
            group.addBool("fixed_boundary", fixedBoundary, value -> fixedBoundary = value, false);
        }
    }

    /** Completes when the configured mod ID is present in the loaded pack. */
    public static final class ModLoaded extends AbstractBooleanTask {
        private String modId = "";

        public ModLoaded(long id, Quest quest) { super(id, quest); }

        @Override public TaskType getType() { return modType; }
        @Override public int autoSubmitOnPlayerTick() { return 20; }

        @Override public boolean canSubmit(TeamData team, ServerPlayer player) {
            return !modId.isBlank() && ModList.get().isLoaded(modId);
        }

        @Override public Component getAltTitle() {
            return Component.translatable("ftbquests.task.gtoceum_core.mod.requires", modId);
        }

        @Override public void writeData(Json5Object json, HolderLookup.Provider provider) {
            super.writeData(json, provider);
            json.addProperty("mod_id", modId);
        }

        @Override public void readData(Json5Object json, HolderLookup.Provider provider) {
            super.readData(json, provider);
            modId = text(Json5Util.getString(json, "mod_id").orElse(""));
        }

        @Override public void writeNetData(RegistryFriendlyByteBuf buffer) {
            super.writeNetData(buffer);
            buffer.writeUtf(modId, 256);
        }

        @Override public void readNetData(RegistryFriendlyByteBuf buffer) {
            super.readNetData(buffer);
            modId = buffer.readUtf(256);
        }

        @Override public void fillConfigGroup(EditableConfigGroup group) {
            super.fillConfigGroup(group);
            group.addString("mod_id", modId, value -> modId = text(value), "");
        }
    }

    /** Unknown and disabled presets must stay locked even when a chapter was authored for another pack. */
    public static final class Difficulty extends AbstractBooleanTask {
        private String preset = "normal";

        public Difficulty(long id, Quest quest) { super(id, quest); }

        @Override public TaskType getType() { return difficultyType; }
        @Override public int autoSubmitOnPlayerTick() { return 20; }

        @Override public boolean canSubmit(TeamData team, ServerPlayer player) {
            return preset.equals("any") || preset.equals("normal");
        }

        @Override public Component getAltTitle() {
            String key = "ftbquests.task.gtoceum_core.difficulty.";
            return Component.translatableWithFallback(key + preset, preset);
        }

        @Override public void writeData(Json5Object json, HolderLookup.Provider provider) {
            super.writeData(json, provider);
            json.addProperty("preset", preset);
        }

        @Override public void readData(Json5Object json, HolderLookup.Provider provider) {
            super.readData(json, provider);
            preset = text(Json5Util.getString(json, "preset").orElse("normal"));
        }

        @Override public void writeNetData(RegistryFriendlyByteBuf buffer) {
            super.writeNetData(buffer);
            buffer.writeUtf(preset, 256);
        }

        @Override public void readNetData(RegistryFriendlyByteBuf buffer) {
            super.readNetData(buffer);
            preset = buffer.readUtf(256);
        }

        @Override public void fillConfigGroup(EditableConfigGroup group) {
            super.fillConfigGroup(group);
            group.addString("preset", preset, value -> preset = text(value), "normal");
        }
    }

    private static String text(String input) {
        return input == null || input.length() > 256 ? "" : input.trim();
    }

    static boolean ready(long now, long then, long interval, boolean fixedBoundary) {
        if (interval <= 0 || now < then) return false;
        if (!fixedBoundary) return now - then >= interval;
        return Math.floorDiv(now, interval) > Math.floorDiv(then, interval);
    }
}
