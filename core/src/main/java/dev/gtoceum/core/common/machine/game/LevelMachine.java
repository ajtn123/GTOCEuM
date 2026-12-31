// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/klotski/KlotskiMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The level handling that this game and SokobanMachine share.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** A game with numbered levels that give up to three stars. Stars open more levels and pay in steps. */
public abstract class LevelMachine extends GameMachine {
    static final int CHAPTER = 50;
    private static final int STARS_PER_REWARD = 50;

    @SaveField protected int mode;
    @SaveField protected int level;
    @SaveField protected int moves;
    @SaveField protected int status;

    protected LevelMachine(BlockEntityCreationInfo info) { super(info); }

    protected abstract int levels();

    protected List<Component> modes() { return List.of(); }

    /** Coins for each {@value STARS_PER_REWARD} stars. */
    protected abstract int reward();

    protected abstract boolean unlocked(GameRecords records, UUID player, int mode, int level);

    protected abstract void reset();

    protected abstract boolean resetNeeded();

    protected final String stars(int mode) { return modes().isEmpty() ? leaderboard().id() : leaderboard().id() + "/" + mode; }

    private boolean unlocked(ServerPlayer player, int mode, int level) {
        return level < levels() && unlocked(records(), player.getUUID(), mode, level);
    }

    static Component rating(int stars) { return Component.literal("★".repeat(stars) + "☆".repeat(3 - stars)); }

    @Override protected void ensureStarted() {
        if (status == IDLE || resetNeeded()) start(null, mode, level);
    }

    void start(ServerPlayer player, int mode, int level) {
        this.mode = mode;
        this.level = Math.clamp(level, 0, levels() - 1);
        moves = 0;
        reset();
        status = PLAYING;
        begin(player);
        changed();
    }

    protected final void solved(int stars) {
        status = OVER;
        var records = records();
        if (records != null && recordHolder() != null) {
            addBalance((long) reward() * records.addStars(stars(mode), recordHolder(), level, stars, STARS_PER_REWARD));
        }
    }

    @Override protected void side(Sheet sheet, GameWindow.View view) {
        var info = sheet.section(1);
        if (!modes().isEmpty()) info.text(modes().get(mode));
        info.text(text("level_of", level + 1, levels()));
        details(info);
        info.text(rating(GameRecords.stars(records().starRow(stars(mode), view.player.getUUID()), level)));
        var buttons = sheet.section(1);
        buttons.button(text("restart"), (player, times) -> start(player, mode, level));
        buttons.button(text("next_level"), (player, times) -> start(player, mode, level + 1))
                .enabled(status == OVER && unlocked(view.player, mode, level + 1));
    }

    protected void details(Sheet.Section info) { info.text(text("moves", number(moves))); }

    @Override protected void settings(Sheet sheet, GameWindow.View view) {
        int chapters = Math.ceilDiv(levels(), CHAPTER);
        // Page 0 is where the player is now.
        int page = view.page == 0 ? mode * chapters + level / CHAPTER : view.page - 1;
        int shownMode = page / chapters, chapter = page % chapters;
        var row = records().starRow(stars(shownMode), view.player.getUUID());
        if (!modes().isEmpty()) {
            var section = sheet.section(modes().size());
            for (int i = 0; i < modes().size(); i++) {
                int first = i * chapters + 1;
                section.button(modes().get(i), () -> view.page = first).selected(i == shownMode);
            }
        }
        sheet.section(1).text(text("total_stars", number(GameRecords.totalStars(row)), STARS_PER_REWARD,
                number(reward())));
        var nav = sheet.section(text("chapters"), 10);
        for (int i = 0; i < chapters; i++) {
            int target = shownMode * chapters + i + 1;
            nav.button(Component.literal(String.valueOf(i + 1)), () -> view.page = target).selected(i == chapter);
        }
        var grid = sheet.section(text("levels"), 5);
        for (int i = chapter * CHAPTER; i < Math.min(levels(), (chapter + 1) * CHAPTER); i++) {
            int target = i;
            grid.button(Component.literal(i + 1 + " ").append(rating(GameRecords.stars(row, i))), (player, times) -> {
                start(player, shownMode, target);
                view.tab = 0;
            }).selected(shownMode == mode && i == level).enabled(unlocked(view.player, shownMode, i), text("locked"));
        }
    }
}
