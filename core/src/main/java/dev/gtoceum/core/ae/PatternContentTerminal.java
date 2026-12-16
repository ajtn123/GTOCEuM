// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Map;
import java.util.Set;

import appeng.api.networking.IGridNodeListener;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.reporting.AbstractDisplayPart;
import appeng.util.ConfigInventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class PatternContentTerminal extends AbstractDisplayPart {
    static final int ROWS = 32, COLUMNS = 9;
    final ConfigInventory rules = ConfigInventory.configTypes(ROWS * COLUMNS).changeListener(this::changed).build();
    int conflicts, mixedTypes;

    public PatternContentTerminal(IPartItem<?> item) { super(item, true); }

    /** Only the first mapping for each input takes effect. Report shadowed choices to their editor. */
    void collect(Map<AEKey, AEKey> choices, Set<AEKey> preferredKeys) {
        conflicts = mixedTypes = 0;
        for (int row = 0; row < ROWS; row++) {
            AEKey preferred = null;
            for (int column = 0; column < COLUMNS; column++) {
                var key = rules.getKey(row * COLUMNS + column);
                if (key == null) continue;
                if (preferred == null) {
                    preferred = key;
                } else if (preferred.getType() != key.getType()) {
                    mixedTypes |= 1 << row;
                } else if (!preferred.equals(key)) {
                    // A preferred key cannot also be an alias. Keep resolution idempotent across editors.
                    if (choices.containsKey(preferred) || preferredKeys.contains(key)) {
                        conflicts |= 1 << row;
                        continue;
                    }
                    var earlier = choices.putIfAbsent(key, preferred);
                    if (earlier != null && !earlier.equals(preferred)) conflicts |= 1 << row;
                    else preferredKeys.add(preferred);
                }
            }
        }
    }

    private void changed() {
        if (getHost() != null && !isClientSide()) getHost().markForSave();
        invalidate();
    }

    void invalidate() {
        getMainNode().ifPresent(grid -> grid.getService(PatternPreferences.class).dirty = true);
    }

    @Override protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        invalidate();
    }

    @Override public void readFromNBT(ValueInput input) {
        super.readFromNBT(input);
        rules.readFromChildTag(input, "Preferences");
        invalidate();
    }

    @Override public void writeToNBT(ValueOutput output) {
        super.writeToNBT(output);
        rules.writeToChildTag(output, "Preferences");
    }

    boolean accessible(ServerPlayer player) {
        var node = getGridNode();
        return node != null && node.isActive() && player.level() == getLevel()
                && getHost().getPart(getSide()) == this
                && getBlockEntity().getBlockPos().distSqr(player.blockPosition()) <= 36
                && CoreAE.permitsRemoteAccess(node.getGrid(), player);
    }

    @Override public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (super.onUseWithoutItem(player, pos)) return true;
        if (player instanceof ServerPlayer server && accessible(server))
            MenuOpener.open(CoreAE.PREFERENCES.get(), player, MenuLocators.forPart(this));
        return true;
    }
}
