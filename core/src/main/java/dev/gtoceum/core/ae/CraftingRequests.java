// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.helpers.MultiCraftingTracker;
import com.google.common.collect.ImmutableSet;
import com.gregtechceu.gtceu.api.sync_system.INBTSerializable;
import com.gregtechceu.gtceu.utils.GTUtil;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/**
 * Autocrafting for a part's slots. The products go to the network, where the part collects them like any other stock.
 */
final class CraftingRequests implements ICraftingRequester, INBTSerializable<CompoundTag> {
    private final IManagedGridNode node;
    private final IActionSource source;
    private final Runnable changed;
    private final MultiCraftingTracker[] trackers;

    CraftingRequests(IManagedGridNode node, IActionSource source, int slots, Runnable changed) {
        this(node, source, 1, slots, changed);
    }

    /**
     * Create this before the node joins a grid, because it registers a grid service.
     *
     * @param groups sets of slots whose jobs can be cancelled separately
     */
    CraftingRequests(IManagedGridNode node, IActionSource source, int groups, int slots, Runnable changed) {
        this.node = node;
        this.source = source;
        this.changed = changed;
        trackers = new MultiCraftingTracker[groups];
        for (int i = 0; i < groups; i++) trackers[i] = new MultiCraftingTracker(this, slots);
        node.addService(ICraftingRequester.class, this);
    }

    void request(int slot, AEKey what, long amount, Level level) {
        request(0, slot, what, amount, level);
    }

    void request(int group, int slot, AEKey what, long amount, Level level) {
        var grid = node.getGrid();
        if (grid == null || !grid.getCraftingService().isCraftable(what)) return;
        if (trackers[group].handleCrafting(slot, what, amount, level, grid.getCraftingService(), source)) changed.run();
    }

    void cancel() {
        for (int i = 0; i < trackers.length; i++) cancel(i);
    }

    void cancel(int group) {
        for (var link : trackers[group].getRequestedJobs()) link.cancel();
    }

    @Override
    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        var jobs = ImmutableSet.<ICraftingLink>builder();
        for (var tracker : trackers) jobs.addAll(tracker.getRequestedJobs());
        return jobs.build();
    }

    @Override
    public long insertCraftedItems(ICraftingLink link, AEKey what, long amount, Actionable mode) {
        return 0;
    }

    @Override
    public void jobStateChange(ICraftingLink link) {
        for (var tracker : trackers) tracker.jobStateChange(link);
        changed.run();
    }

    @Override
    public IGridNode getActionableNode() {
        return node.getNode();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        for (int i = 0; i < trackers.length; i++) {
            tag.put("group" + i, GTUtil.writeToTag(provider, trackers[i]::writeToNBT));
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        for (int i = 0; i < trackers.length; i++) {
            trackers[i].readFromNBT(GTUtil.readFromTag(provider, tag.getCompoundOrEmpty("group" + i)));
        }
    }
}
