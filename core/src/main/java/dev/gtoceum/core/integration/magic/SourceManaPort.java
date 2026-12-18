// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;

/** Presents the recipe buffer to Ars Nouveau in the opposite direction, at one Source per mana. */
public final class SourceManaPort implements ISourceCap {
    private final NotifiableManaContainer mana;
    private final boolean accepts, provides;

    public SourceManaPort(NotifiableManaContainer mana) {
        this(mana, false);
    }

    /** A {@code tank} both takes and gives Source; other buffers work in their recipe direction. */
    public SourceManaPort(NotifiableManaContainer mana, boolean tank) {
        this.mana = mana;
        this.accepts = tank || mana.getHandlerIO() == IO.IN;
        this.provides = tank || mana.getHandlerIO() == IO.OUT;
    }

    @Override public Object storageIdentity() { return mana; }
    @Override public long getSourceLong() { return mana.getStored(); }
    @Override public long getSourceCapacityLong() { return mana.getCapacity(); }
    @Override public long getMaxReceiveLong() { return accepts ? mana.getCapacity() : 0; }
    @Override public long getMaxExtractLong() { return provides ? mana.getCapacity() : 0; }
    @Override public int getSource() { return ISourceCap.clampToInt(getSourceLong()); }
    @Override public int getSourceCapacity() { return ISourceCap.clampToInt(getSourceCapacityLong()); }
    @Override public int getMaxReceive() { return ISourceCap.clampToInt(getMaxReceiveLong()); }
    @Override public int getMaxExtract() { return ISourceCap.clampToInt(getMaxExtractLong()); }
    @Override public boolean canAcceptSource(int amount) { return receiveSource(amount, true) > 0; }
    @Override public boolean canProvideSource(int amount) { return extractSource(amount, true) > 0; }
    @Override public boolean canReceive() { return getMaxReceiveLong() > 0; }
    @Override public boolean canExtract() { return getMaxExtractLong() > 0; }

    // This capability is a transfer view, not a mutable-capacity Ars Source jar.
    @Override public void setSource(int amount) {}
    @Override public void setSource(long amount) {}
    @Override public void setMaxSource(int capacity) {}
    @Override public void setMaxSource(long capacity) {}

    @Override
    public long receiveSource(long amount, boolean simulate) {
        return accepts ? mana.insert(amount, simulate) : 0;
    }

    @Override
    public long extractSource(long amount, boolean simulate) {
        return provides ? mana.extract(amount, simulate) : 0;
    }

    @Override
    public long refundSource(long amount) {
        // Ars may roll back a partial withdrawal. This is not an ordinary insertion into an output hatch.
        return provides ? mana.insert(amount, false) : 0;
    }

    @Override
    public int receiveSource(int amount, boolean simulate) {
        return (int) receiveSource((long) amount, simulate);
    }

    @Override
    public int extractSource(int amount, boolean simulate) {
        return (int) extractSource((long) amount, simulate);
    }
}
