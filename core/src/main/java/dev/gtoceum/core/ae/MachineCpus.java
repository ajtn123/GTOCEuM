// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCpuProvider;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ParallelHatchPartMachine;
import dev.gtoceum.core.common.block.BlockMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** One interface per controller. A face-connected bank replaces the old fixed multiblock footprint. */
final class MachineCpus implements ICraftingCpuProvider {
    private final NetworkMachine host;
    private final Set<ManagedCpu> cpus = new LinkedHashSet<>();
    private Specs specs = Specs.EMPTY;

    MachineCpus(NetworkMachine host) {
        this.host = host;
    }

    record Specs(long bytes, int processors, int threads) {
        static final Specs EMPTY = new Specs(0, 0, 0);

        static Specs scan(Level level, BlockPos origin) {
            BlockPos controller = null;
            for (var side : Direction.values()) {
                var pos = origin.relative(side);
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(CoreAE.SUPER.get())) continue;
                if (controller != null) return EMPTY;
                controller = pos;
            }
            if (controller == null) return EMPTY;
            int glass = -1, multiplier = 1, count = 0, highest = 0;
            boolean hatch = false;
            long bytes = 0;
            var seen = new HashSet<BlockPos>();
            var open = new ArrayDeque<BlockPos>();
            open.add(controller);
            seen.add(controller);
            while (!open.isEmpty()) {
                var from = open.remove();
                for (var side : Direction.values()) {
                    var pos = from.relative(side);
                    if (!seen.add(pos) || !level.hasChunkAt(pos)) continue;
                    var state = level.getBlockState(pos);
                    if (state.is(CoreAE.SUPER.get()) || state.is(CoreAE.CPU.get()) && !pos.equals(origin)) return EMPTY;
                    if (from.equals(controller)) {
                        for (var entry : BlockMap.GLASSMAP.int2ObjectEntrySet()) {
                            if (entry.getValue().get() == state.getBlock()) glass = Math.max(glass, entry.getIntKey());
                        }
                        if (level.getBlockEntity(pos) instanceof ParallelHatchPartMachine parallel) {
                            if (hatch) return EMPTY;
                            hatch = true;
                            multiplier = parallel.getCurrentParallel();
                        }
                    }
                    for (int i = 0; i < CoreAE.CORES.size(); i++) {
                        if (!state.is(CoreAE.CORES.get(i).get())) continue;
                        if (++count > 481) return EMPTY;
                        if (i == 4) highest++;
                        bytes += 1L << (28 + 2 * i);
                        open.add(pos);
                        break;
                    }
                }
            }
            if (glass < 0 || count == 0) return EMPTY;
            return new Specs(highest == 481 ? Long.MAX_VALUE : bytes,
                    (int) Math.min(Integer.MAX_VALUE - 1L, (long) multiplier * count - 1), 1 << Math.min(glass, 8));
        }
    }

    void refresh() {
        specs = Specs.scan(host.getLevel(), host.getBlockPos());
        // A reconfiguration must never discard an in-flight job. Retire idle CPUs on the next pass.
        boolean changed = cpus.removeIf(cpu -> !cpu.isBusy() && !cpu.hasBufferedReturns()
                && (cpu.getAvailableStorage() != specs.bytes()
                || cpu.getCoProcessors() != specs.processors() || cpus.size() > specs.threads()));
        if (changed) {
            requestCpuUpdate();
            host.setChanged();
        }
    }

    @Override
    public boolean canOfferCpu(long bytes, IActionSource source) {
        return bytes >= 0 && bytes <= specs.bytes() && cpus.size() < specs.threads();
    }

    @Override
    public int getOfferedCoProcessors() {
        return specs.processors();
    }

    @Override
    public ManagedCpu offerCpu(ICraftingPlan plan, IActionSource source) {
        if (!canOfferCpu(plan.bytes(), source)) return null;
        var cpu = createCpu(specs.bytes(), specs.processors(), host.getName());
        cpus.add(cpu);
        host.setChanged();
        return cpu;
    }

    @Override
    public Set<ManagedCpu> getCraftingCpus() {
        return cpus;
    }

    @Override
    public BlockEntity getCpuHost() {
        return host;
    }

    @Override
    public IGridNode getActionableNode() {
        return host.getActionableNode();
    }

    void save(ValueOutput output) {
        var list = output.childrenList("cpus");
        for (var cpu : cpus) {
            var tag = list.addChild();
            tag.putLong("capacity", cpu.getAvailableStorage());
            tag.putInt("processors", cpu.getCoProcessors());
            cpu.writeToNBT(tag.child("job"));
        }
    }

    void load(ValueInput input) {
        cpus.clear();
        for (var tag : input.childrenListOrEmpty("cpus")) {
            var cpu = createCpu(tag.getLongOr("capacity", 0), tag.getIntOr("processors", 0), host.getName());
            cpu.readFromNBT(tag.childOrEmpty("job"));
            cpus.add(cpu);
        }
    }

    void dismantle(java.util.List<net.minecraft.world.item.ItemStack> drops) {
        var returns = new appeng.api.stacks.KeyCounter();
        for (var cpu : cpus) cpu.dismantle(returns);
        cpus.clear();
        if (!returns.isEmpty()) {
            var recovery = new DiskBay(host);
            recovery.recover(returns, drops);
        }
    }

    void describe(ServerPlayer player) {
        refresh();
        if (specs.threads() == 0) TerminalAction.tell(player, "structure");
        else TerminalAction.tell(player, "cpu", formatNumbers(specs.bytes()), formatNumbers(specs.processors() + 1),
                formatNumbers(specs.threads()),
                cpus.stream().filter(ManagedCpu::isBusy).count());
    }
}
