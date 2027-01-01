// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.building.BuildingFamily.Entry;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.HashMap;
import java.util.Map;

/** One item places either member of the pair. Both share the same text, drops and block entity type. */
public final class BuildingSigns {
    private static final Map<String, WoodType> TYPES = new HashMap<>();
    private static final Map<Block, Block> WALLS = new HashMap<>();

    private BuildingSigns() {}

    public static Identifier wallId(Entry entry) {
        return GtoceumCore.id(entry.family().name() + (entry.form() == Form.SIGN ? "_wall_sign" : "_wall_hanging_sign"));
    }

    static SignBlock create(BuildingFamily family, Form form, Properties p) {
        WoodType type = TYPES.computeIfAbsent(family.name(), name ->
                WoodType.register(new WoodType(GtoceumCore.id(name).toString(), BlockSetType.OAK)));
        p.forceSolidOn().noCollision().strength(1.0F);
        return form == Form.SIGN ? new StandingSignBlock(type, p) : new CeilingHangingSignBlock(type, p);
    }

    static void registerWall(Entry entry, RegisterEvent.RegisterHelper<Block> registry) {
        var sign = (SignBlock) entry.block();
        var id = wallId(entry);
        var p = Properties.ofFullCopy(sign).overrideLootTable(sign.getLootTable())
                .overrideDescription(sign.getDescriptionId()).setId(ResourceKey.create(Registries.BLOCK, id));
        var wall = entry.form() == Form.SIGN ? new WallSignBlock(sign.type(), p) : new WallHangingSignBlock(sign.type(), p);
        registry.register(id, wall);
        WALLS.put(sign, wall);
    }

    static SignItem item(Entry entry, Item.Properties p) {
        Block sign = entry.block(), wall = WALLS.get(sign);
        p.stacksTo(16);
        return entry.form() == Form.SIGN ? new SignItem(sign, wall, p) : new HangingSignItem(sign, wall, p);
    }

    static void entities(BlockEntityTypeAddBlocksEvent event) {
        WALLS.forEach((sign, wall) -> event.modify(sign instanceof StandingSignBlock
                ? BlockEntityType.SIGN : BlockEntityType.HANGING_SIGN, sign, wall));
    }
}
