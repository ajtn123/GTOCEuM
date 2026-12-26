// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.common.machine.trait.miner.MiningDriver;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Common server-side scheduler. Every work order points at a finite, player-approved volume. */
public final class PhysicalMining {
    private static final DeferredRegister<TicketType> TICKETS = DeferredRegister.create(Registries.TICKET_TYPE,
            GtoceumCore.ID);
    // Full chunk, no entity simulation, no persistence. Stops renewing as soon as the head moves or pauses.
    static final Supplier<TicketType> WORK_FACE = TICKETS.register("mine_work_face",
            () -> new TicketType(80, TicketType.FLAG_LOADING));

    private PhysicalMining() {}

    public static void register(IEventBus bus) {
        TICKETS.register(bus);
        MineBook.register(bus);
        bus.addListener(MiningOrders::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MiningOrders::click);
        MiningDriver.install(PhysicalMining::tick, "gtoceum_core.mining.open");
    }

    /** Used by the digital miner's range overlay. Only valid for a local single-site machine. */
    public static MinePlan footprint(ServerLevel level, BlockPos controller) {
        var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, controller);
        if (machine == null) return null;
        var queue = MineBook.get(level).bound(machine);
        if (queue == null || queue.sites.isEmpty()) return null;
        var site = queue.sites.getFirst();
        return site.dimension == level.dimension() ? site.work.plan : null;
    }

    static void tick(RecipeLogic logic, ServerLevel level) {
        var book = MineBook.get(level);
        var queue = book.bound(logic.getMachine());
        if (queue == null || queue.sites.isEmpty()) {
            if (!logic.isIdle()) logic.setStatus(RecipeLogic.Status.IDLE);
            return;
        }
        var rig = new MiningRig(logic, level);
        var machineOwner = rig.machine.getOwnerUUID();
        if (machineOwner != null && !machineOwner.equals(com.gregtechceu.gtceu.common.machine.owner.MachineOwner.EMPTY)
                && !MineAccess.sameTeam(queue.owner, machineOwner)) {
            waiting(logic, "owner");
            return;
        }
        int now = level.getServer().getTickCount();
        var budget = MineBook.get(level.getServer().overworld()).budget.at(now);
        int count = Math.min(rig.sites, queue.sites.size());
        int heads = rig.remote == null ? 1 : rig.remote.scale.heads;
        int start = Math.floorMod(queue.next, count);
        int attempts = 0;
        boolean working = false;
        String stalled = "";
        boolean changed = false;
        for (int i = 0; i < count && attempts < heads; i++) {
            int index = (start + i) % count;
            var site = queue.sites.get(index);
            if (!site.work.busy()) continue;
            if (site.retry > now) {
                if (stalled.isEmpty()) stalled = site.reason;
                continue;
            }
            // Give each operating face a share of the global budget, even across dimensions.
            budget.beginFace();
            attempts++;
            int cursor = site.work.cursor;
            int survey = site.assay.cursor;
            int mined = site.work.mined;
            int cuts = site.work.cuts.remaining();
            String reason = MineAccess.sameTeam(site.operator, queue.owner) ? operate(rig, site, budget) : "owner";
            site.retry = reason.isEmpty() ? 0 : now + (reason.equals("chunk") ? 4 + Math.floorMod(index + now, 3) : 20);
            if (heads > 1 || !reason.isEmpty() || !site.work.busy()) queue.next = index + 1;
            if (reason.isEmpty()) working |= site.work.busy();
            else if (stalled.isEmpty()) stalled = reason;
            changed |= !reason.equals(site.reason);
            if (rig.miner != null && (now % 10 == 0 || !site.work.busy() || !reason.equals(site.reason))) {
                var work = site.work;
                var plan = work.plan;
                var startPos = new BlockPos(plan.x() - plan.radius(), plan.y(), plan.z() - plan.radius());
                var head = new BlockPos(plan.xAt(site.lastAddress), plan.yAt(site.lastAddress), plan.zAt(site.lastAddress));
                int progress = work.phase == Excavation.Phase.SURVEY ? site.assay.cursor : work.cursor;
                int end = plan.end();
                if (work.phase == Excavation.Phase.BACKFILL || work.phase == Excavation.Phase.RESTORED) {
                    progress = work.filled + work.occupied;
                    end = progress + work.cuts.remaining();
                }
                rig.miner.reportMining(startPos, head, progress, end, reason.equals("storage"),
                        work.phase == Excavation.Phase.EXHAUSTED || work.phase == Excavation.Phase.RESTORED);
            }
            site.reason = reason;
            if (reason.isEmpty() || cursor != site.work.cursor || survey != site.assay.cursor ||
                    mined != site.work.mined || cuts != site.work.cuts.remaining()) book.setDirty();
        }
        if (working) logic.setStatus(RecipeLogic.Status.WORKING);
        else if (stalled.isEmpty()) logic.setStatus(RecipeLogic.Status.IDLE);
        else if (changed || !logic.isWaiting()) waiting(logic, stalled);
    }

    private static void waiting(RecipeLogic logic, String reason) {
        logic.setWaiting(Component.translatable("gtoceum_core.mining.wait." + reason));
    }

    private static String operate(MiningRig rig, MineBook.Site site, MineBudget budget) {
        var level = rig.level.getServer().getLevel(site.dimension);
        var work = site.work;
        var plan = work.plan;
        if (level == null || !rig.permitted(level, plan)) return "range";
        if (!budget.canRead()) return "";
        var access = new MineAccess(level, site.operator);
        var reader = new MineReader(rig, level, site, budget);
        int checks = 128 << Math.min(4, rig.tier);
        if (work.phase == Excavation.Phase.SURVEY) {
            if (!rig.drain(true)) return "energy";
            return reader.survey(rig, access, checks);
        }
        if (work.phase == Excavation.Phase.DIG && rig.backlog()) return "storage";
        if (!budget.canWrite()) return "";
        // Pay once per work tick. Failed edits keep their paid credit and do not drain again on retry.
        if (site.workCredit < 40) {
            if (!rig.drain(true) || !rig.drain(false)) return "energy";
            site.workCredit += rig.credit(work.pit());
        }
        var pos = new BlockPos.MutableBlockPos();
        var initialPhase = work.phase;
        int edited = 0;
        while (work.busy() && work.phase == initialPhase && checks-- > 0 && budget.canWrite() && budget.read()) {
            boolean seek = work.seeking();
            int address = seek ? work.cursor : work.address();
            site.lastAddress = address;
            pos.set(plan.xAt(address), plan.yAt(address), plan.zAt(address));
            var section = reader.section(pos);
            if (section == null) return "chunk";
            if (seek) {
                boolean empty = reader.barren(section);
                work.scanned(!empty && rig.accepts(MineReader.state(section, pos)) && access.permitted(pos), empty);
                continue;
            }
            var state = MineReader.state(section, pos);
            if (work.phase == Excavation.Phase.BACKFILL) {
                if (!state.isAir()) {
                    work.restored(false);
                    continue;
                }
                if (site.workCredit < 40) break;
                String reason = Backfill.place(rig, site, access, pos.immutable());
                if (!reason.isEmpty()) return reason;
                work.restored(true);
            } else {
                if (state.isAir()) {
                    work.opened(address, false, false);
                    continue;
                }
                if (work.target == address && !rig.accepts(state)) {
                    work.lostTarget();
                    continue;
                }
                if (site.workCredit < 40) break;
                String reason = extract(rig, access, pos.immutable(), state);
                if (!reason.isEmpty()) return reason;
                work.opened(address, true, state.is(Tags.Blocks.ORES));
            }
            site.workCredit -= 40;
            if (rig.miner != null) rig.miner.miningStepCompleted();
            budget.wrote();
            if (edited == 0 && work.pit()) {
                PitMotion.show(level, site, rig.tier, pos, initialPhase == Excavation.Phase.BACKFILL);
            }
            if (edited++ == 0 && (rig.level.getGameTime() & 3) == 0) {
                var dust = state.isAir() ? level.getBlockState(pos) : state;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dust),
                        pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 4, 0.25, 0.15, 0.25, 0.02);
            }
            if (site.workCredit < 40) break;
        }
        return "";
    }

    private static String extract(MiningRig rig, MineAccess access, BlockPos pos, BlockState state) {
        boolean ore = state.is(Tags.Blocks.ORES);
        if (state.hasBlockEntity() || state.getDestroySpeed(access.level, pos) < 0) return "blocked";
        if (!state.getFluidState().isEmpty()) {
            if (rig.miner == null || !rig.accepts(state) || ore) return "fluid";
            if (!access.allowBreak(pos, state)) return "protected";
            return rig.miner.getRLMachine().mineSpecialTarget(access.level, pos, state) ? "" : "fluid";
        }
        if (!MineAccess.terrain(state)) return "blocked";
        if (ore && !rig.accepts(state)) return "filter";
        if (!access.permitted(pos)) return "protected";
        var drops = rig.drops(access.level, pos, state);
        if (!rig.fits(drops)) return "storage";
        // The live block and permissions are authoritative even if the original survey is stale.
        if (!access.allowBreak(pos, state)) return "protected";
        if (!access.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())) return "blocked";
        rig.deliver(drops);
        return "";
    }
}
