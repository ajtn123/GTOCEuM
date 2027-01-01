// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.transfer.fluid.IFluidHandlerModifiable;
import com.gregtechceu.gtceu.api.transfer.resource.FluidHandlerResourceHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Exercise the same transactional adapter as a pipe. Machine-internal transfers bypass the port's IO rules. */
public final class FluidTransfers {
    private FluidTransfers() {}

    public static int fill(IFluidHandlerModifiable tank, FluidStack stack) {
        return fill(tank, stack, false);
    }

    public static int fill(IFluidHandlerModifiable tank, FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) return 0;
        try (var tx = Transaction.openRoot()) {
            int moved = new FluidHandlerResourceHandler(tank).insert(FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) tx.commit();
            return moved;
        }
    }

    public static FluidStack drain(IFluidHandlerModifiable tank, FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) return FluidStack.EMPTY;
        try (var tx = Transaction.openRoot()) {
            int moved = new FluidHandlerResourceHandler(tank).extract(FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) tx.commit();
            return stack.copyWithAmount(moved);
        }
    }
}
