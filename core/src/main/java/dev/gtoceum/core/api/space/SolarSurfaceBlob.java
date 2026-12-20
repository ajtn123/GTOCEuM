// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/worldgen/feature/SolarSurfaceBlobFeature.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Far Orbits uses lava oceans. Resolve the ore through Modern's material registry.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SolarSurfaceBlob extends Feature<NoneFeatureConfiguration> {
    public static void register(IEventBus bus) {
        DeferredRegister<Feature<?>> features = DeferredRegister.create(Registries.FEATURE, GtoceumCore.ID);
        features.register("meteorite", MeteoriteFeature::new);
        features.register("solar_surface_blob", SolarSurfaceBlob::new);
        features.register(bus);
    }

    public SolarSurfaceBlob() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var center = context.origin().mutable();
        if (!level.getLevel().dimension().equals(SpaceBody.SOLAR_SURFACE.surface()) ||
                !level.getBlockState(center.below()).is(Blocks.LAVA)) return false;
        var ore = ChemicalHelper.getBlockOrThrow(TagPrefix.ore, GTOMaterials.Tartarite).defaultBlockState();
        var pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int lobe = 0; lobe < 3; lobe++) {
            int rx = random.nextInt(2), ry = random.nextInt(2), rz = random.nextInt(2);
            float radius = (rx + ry + rz) * 0.333F + 0.5F;
            for (int x = -rx; x <= rx; x++) {
                for (int y = -ry; y <= ry; y++) {
                    for (int z = -rz; z <= rz; z++) {
                        if (x * x + y * y + z * z > radius * radius) continue;
                        pos.setWithOffset(center, x, y - 7, z);
                        if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).is(Blocks.LAVA)) continue;
                        setBlock(level, pos, ore);
                        placed = true;
                    }
                }
            }
            center.move(random.nextInt(2) - 1, -random.nextInt(2), random.nextInt(2) - 1);
        }
        return placed;
    }
}
