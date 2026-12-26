// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import cc.aoii.mineralogy.MineralCatalog;
import com.gregtechceu.gtceu.api.block.OreBlock;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.common.Tags;

import java.util.IdentityHashMap;
import java.util.Map;

/** Read loaded sections directly. Never ask getBlockState to synchronously generate an absent chunk. */
final class MineReader {
    private final ServerLevel level;
    private final MineBook.Site site;
    private final MineBudget budget;
    private final boolean tickets;
    private final boolean coreSample;
    private final boolean fluids;
    private final Map<LevelChunkSection, Boolean> mayContain = new IdentityHashMap<>();
    private LevelChunk current;

    MineReader(MiningRig rig, ServerLevel level, MineBook.Site site, MineBudget budget) {
        this.level = level;
        this.site = site;
        this.budget = budget;
        coreSample = rig.tier == com.gregtechceu.gtceu.api.GTValues.ULV;
        tickets = rig.remote != null || rig.tier >= com.gregtechceu.gtceu.api.GTValues.IV;
        fluids = rig.machine instanceof DigitalMining digital && digital.fluidMode() != DigitalMining.IGNORE;
    }

    LevelChunkSection section(BlockPos pos) {
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        if (current == null || current.getPos().x() != x || current.getPos().z() != z) {
            current = level.getChunkSource().getChunkNow(x, z);
            if (current == null) {
                if (tickets && budget.requestLoad()) {
                    level.getChunkSource().addTicketWithRadius(PhysicalMining.WORK_FACE.get(), new ChunkPos(x, z), 0);
                }
                return null;
            }
        }
        return current.getSection(current.getSectionIndex(pos.getY()));
    }

    boolean barren(LevelChunkSection section) {
        if (section.hasOnlyAir()) return true;
        return !mayContain.computeIfAbsent(section, key -> key.maybeHas(state ->
                state.is(Tags.Blocks.ORES) || fluids && !state.getFluidState().isEmpty()));
    }

    static BlockState state(LevelChunkSection section, BlockPos pos) {
        return section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    static String mineral(BlockState state) {
        if (!state.is(Tags.Blocks.ORES)) return null;
        if (state.getBlock() instanceof OreBlock ore) {
            if (MineralCatalog.isCollectible(ore.material)) return null;
            return ore.material.getResourceLocation().toString();
        }
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    /** Snapshot only. Hidden specimens are counted as ordinary overburden on the display. */
    String survey(MiningRig rig, MineAccess access, int checks) {
        var plan = site.work.plan;
        var report = site.assay;
        var pos = new BlockPos.MutableBlockPos();
        LevelChunkSection checked = null;
        boolean paid = false;
        while (report.cursor < plan.end() && checks-- > 0 && budget.read()) {
            int address = coreSample ? plan.centre(plan.layer(report.cursor)) : report.cursor;
            int next = coreSample ? plan.first(plan.layer(address) + 1) : plan.next(address);
            pos.set(plan.xAt(address), plan.yAt(address), plan.zAt(address));
            site.lastAddress = address;
            var section = section(pos);
            if (section == null) return "chunk";
            if (section != checked) {
                if (!access.permitted(pos)) return "protected";
                checked = section;
            }
            if (!paid) {
                if (!rig.drain(false)) return "energy";
                paid = true;
            }
            // There can be overburden in a section with no ore. Count it for stripping estimates.
            if (section.hasOnlyAir()) {
                report.cursor = coreSample ? next : plan.afterChunkRow(address);
                continue;
            }
            var state = state(section, pos);
            if (!state.isAir()) {
                String mineral = mineral(state);
                if (mineral != null) report.record(plan, address, mineral);
                else if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) report.unknown++;
                else report.rock++;
            }
            report.cursor = next;
        }
        if (report.cursor == plan.end()) site.work.phase = Excavation.Phase.READY;
        return "";
    }
}
