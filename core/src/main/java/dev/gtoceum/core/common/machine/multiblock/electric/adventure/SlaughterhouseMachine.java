// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/adventure/SlaughterhouseMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use simulated mobs, current loot tables and normal output checks for items and XP. Skip world entity removal.
package dev.gtoceum.core.common.machine.multiblock.electric.adventure;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Rolls reloadable loot tables without adding sample mobs to the world or touching living entities nearby. */
public final class SlaughterhouseMachine extends ElectricMultiblockMachine implements ITierCasingMachine, CustomRecipeLogic.Holder {
    private static final EntityType<?>[] PASSIVE = {EntityType.CHICKEN, EntityType.RABBIT, EntityType.SHEEP,
            EntityType.COW, EntityType.HORSE, EntityType.PIG, EntityType.DONKEY, EntityType.SKELETON_HORSE,
            EntityType.IRON_GOLEM, EntityType.WOLF, EntityType.GOAT, EntityType.PARROT, EntityType.CAMEL,
            EntityType.CAT, EntityType.FOX, EntityType.LLAMA, EntityType.PANDA, EntityType.POLAR_BEAR};
    private static final EntityType<?>[] HOSTILE = {EntityType.GHAST, EntityType.ZOMBIE, EntityType.PILLAGER,
            EntityType.ZOMBIE_VILLAGER, EntityType.SKELETON, EntityType.DROWNED, EntityType.WITCH, EntityType.SPIDER,
            EntityType.CREEPER, EntityType.HUSK, EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.ZOMBIFIED_PIGLIN,
            EntityType.SLIME, EntityType.VINDICATOR, EntityType.ENDERMAN};
    private final TierCasings casings = new TierCasings(GTORecipeDataKeys.GLASS_TIER);
    @SaveField private ItemStack selector = ItemStack.EMPTY;
    @SaveField private boolean filterComponents;

    public SlaughterhouseMachine(BlockEntityCreationInfo info) { super(info, new CustomRecipeLogic(), m -> 1); }
    @Override public TierCasings getTierCasings() { return casings; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        casings.read(getPatternState(name));
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || !player.isShiftKeyDown()) return super.onUse(context);
        if (!held.isEmpty() && (!selector.isEmpty() || !(held.getItem() instanceof SpawnEggItem)
                && !BossSummonerMachine.isSummoner(held))) return super.onUse(context);
        if (!isRemote()) {
            if (!held.isEmpty()) selector = held.split(1);
            else if (!selector.isEmpty()) {
                player.setItemInHand(context.getHand(), selector);
                selector = ItemStack.EMPTY;
            } else {
                filterComponents = !filterComponents;
                player.sendOverlayMessage(Component.translatable(filterComponents
                        ? "gtoceum_core.slaughter.filter" : "gtoceum_core.slaughter.all"));
            }
            getRecipeLogic().markLastRecipeDirty();
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!selector.isEmpty()) drops.add(selector.copy());
    }

    private Mob sample(ServerLevel level, int circuit, int tier) {
        if (BossSummonerMachine.isSummoner(selector))
            return BossSummonerMachine.invader(level, getBlockPos(), getOwnerUUID(), tier, false);
        var pool = circuit == 1 ? PASSIVE : HOSTILE;
        var type = selector.isEmpty() ? pool[level.getRandom().nextInt(pool.length)] : SpawnEggItem.getType(selector);
        if (type == null || BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(Tags.EntityTypes.BOSSES) || type == EntityType.WITHER || type == EntityType.ENDER_DRAGON)
            return null;
        return type.create(level, EntitySpawnReason.LOAD) instanceof Mob mob ? mob : null;
    }

    @Override public GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level) || !isFormed()) return null;
        int tier = Math.min(getTier(), getCasingTier(GTORecipeDataKeys.GLASS_TIER));
        if (tier < 1 || getOverclockVoltage() <= 0) return null;
        int[] circuit = {0};
        double[] speed = {0};
        forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack))
                circuit[0] = Math.max(circuit[0], IntCircuitBehaviour.getCircuitConfiguration(stack));
            else if (stack.canPerformAction(ItemAbilities.SWORD_SWEEP)) {
                stack.forEachModifier(EquipmentSlot.MAINHAND, (key, mod) -> {
                    if (key.equals(Attributes.ATTACK_DAMAGE)) speed[0] += Math.max(0, mod.amount()) * stack.getCount();
                });
            }
        });
        if (circuit[0] != 1 && circuit[0] != 2) return null;
        var player = FakePlayerFactory.getMinecraft(level);
        var source = level.damageSources().playerAttack(player);
        var origin = Vec3.atCenterOf(getBlockPos().relative(getFrontFacing().getOpposite(), 3).above());
        int parallel = (int) Math.pow(3, tier - 1);
        int rolls = Math.min(16, parallel);
        int xp = 0;
        var output = new ArrayList<ItemStack>();
        for (int i = 0; i < rolls; i++) {
            var mob = sample(level, circuit[0], tier);
            if (mob == null) continue;
            int copies = parallel / rolls + (i < parallel % rolls ? 1 : 0);
            mob.setPos(origin);
            xp = Math.clamp(xp + (long) mob.getExperienceReward(level, player) * copies, 0, Integer.MAX_VALUE);
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, origin)
                    .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                    .withParameter(LootContextParams.ATTACKING_ENTITY, player)
                    .withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, player)
                    .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                    .withLuck(tier * 0.5f).create(LootContextParamSets.ENTITY);
            var key = mob.getType().getDefaultLootTable();
            if (key.isEmpty()) continue;
            var table = level.getServer().reloadableRegistries().getLootTable(key.get());
            for (var stack : table.getRandomItems(params)) {
                if (stack.isEmpty() || filterComponents && !stack.isComponentsPatchEmpty()) continue;
                var stored = output.stream().filter(s -> ItemStack.isSameItemSameComponents(s, stack)).findFirst().orElse(null);
                long count = (long) stack.getCount() * copies + (stored == null ? 0 : stored.getCount());
                if (count > Integer.MAX_VALUE) return null;
                if (stored == null) output.add(stack.copyWithCount((int) count));
                else stored.setCount((int) count);
            }
        }
        var recipe = GTRecipeBuilder.ofRaw().duration(Math.max(60, 600 - (int) Math.min(540, speed[0])))
                .EUt(getOverclockVoltage()).circuitMeta(circuit[0]);
        output.forEach(recipe::outputItems);
        if (xp > 0) recipe.outputFluids(new FluidStack(GTOFluids.XP_JUICE.getFluid(), xp));
        return recipe.build();
    }
}
