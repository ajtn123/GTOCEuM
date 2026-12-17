// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.hollingsworth.arsnouveau.api.source.ISourceCap;

/** Source exposure of a GT mana buffer is 1:1; simulate both ends before withdrawing anything. */
public final class ManaUnification {
    private ManaUnification() {}

    public static long transferSource(ISourceCap from, ISourceCap to, long limit, boolean simulate) {
        if (limit <= 0 || from == to || from.storageIdentity() == to.storageIdentity()) return 0;
        long offered = Math.clamp(from.extractSource(limit, true), 0, limit);
        long accepted = Math.clamp(to.receiveSource(offered, true), 0, offered);
        if (simulate || accepted == 0) return accepted;

        long withdrawn = Math.clamp(from.extractSource(accepted, false), 0, accepted);
        long received = Math.clamp(to.receiveSource(withdrawn, false), 0, withdrawn);
        // Third-party caps are allowed to accept a smaller amount on the actual call.
        if (received < withdrawn) from.refundSource(withdrawn - received);
        return received;
    }
}
