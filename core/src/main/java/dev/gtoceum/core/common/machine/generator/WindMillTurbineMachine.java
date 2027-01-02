// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/generator/WindMillTurbineMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a saved rotor stack, native EU emitter, right-click exchange and Overworld weather.
package dev.gtoceum.core.common.machine.generator;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.List;

public final class WindMillTurbineMachine extends TieredMachine {
    private final NotifiableEnergyContainer power;
    @SaveField private ItemStack rotor = ItemStack.EMPTY;
    private double speed;
    /** The installed rotor's material for the renderer: -1 none, 0 wood, 1 iron, 2 steel, 3 carbon. */
    @SyncToClient private int blades = -1;
    /** The rotor's turn each tick for the renderer, in degrees. */
    @SyncToClient private float turn;
    private float angle, lastAngle;

    public WindMillTurbineMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        long voltage = GTValues.V[tier];
        power = attachTrait(new NotifiableEnergyContainer(64 * voltage, 0, 0, voltage, 1));
        power.setSideOutputCondition(side -> side == getFrontFacing());
    }

    private static int index(ItemStack stack) {
        if (stack.is(GTOItems.WOOD_ROTOR.get())) return 0;
        if (stack.is(GTOItems.IRON_ROTOR.get())) return 1;
        if (stack.is(GTOItems.STEEL_ROTOR.get())) return 2;
        if (stack.is(GTOItems.CARBON_ROTOR.get())) return 3;
        return -1;
    }

    @Override public void onLoad() {
        super.onLoad();
        syncRotor();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 != 0 || rotor.isEmpty()) return;
            var level = getLevel();
            if (level.dimension() != Level.OVERWORLD) return;
            double weather = level.isThundering() ? 2 : level.isRaining() ? 1.5 : 1;
            spin(weather * Math.sqrt(Math.max(0, getBlockPos().getY() + 4 * weather * GTValues.random().nextDouble())));
        });
    }

    /** Sends the rotor and its speed to clients when either changed. */
    private void syncRotor() {
        if (isRemote()) return;
        int material = index(rotor);
        float degrees = (float) Math.min(36, speed * 20);
        if (material == blades && Math.abs(degrees - turn) < 0.1F && (degrees == 0) == (turn == 0)) return;
        blades = material;
        turn = degrees;
        getSyncDataHolder().markClientSyncFieldDirty("blades");
        getSyncDataHolder().markClientSyncFieldDirty("turn");
    }

    public int blades() { return blades; }
    public float turn() { return turn; }

    @Override public void clientTick() {
        super.clientTick();
        lastAngle = angle;
        angle += turn;
        if (angle >= 360) {
            angle -= 360;
            lastAngle -= 360;
        }
    }

    public float bladeAngle(float partialTick) { return lastAngle + (angle - lastAngle) * partialTick; }

    public boolean clear() {
        var facing = getFrontFacing();
        var origin = getBlockPos();
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) {
            var pos = origin.offset(facing.getAxis() == Direction.Axis.Z ? x : 0, y,
                    facing.getAxis() == Direction.Axis.X ? x : 0);
            var blade = pos.relative(facing.getOpposite());
            if (!getLevel().isLoaded(blade) || !getLevel().isEmptyBlock(blade)) return false;
            if (!pos.equals(origin) && MetaMachine.getMachine(getLevel(), pos) instanceof WindMillTurbineMachine other
                    && other.getFrontFacing() == facing && !other.rotor.isEmpty()) return false;
        }
        return true;
    }

    public void spin(double wind) {
        int type = index(rotor);
        if (type < 0) return;
        int min = type == 0 ? 4 : type == 3 ? 2 : 10;
        int damage;
        if (!clear()) {
            damage = (int) (40 * speed) + 1;
            speed = 0;
        } else if (wind > min) {
            damage = (int) Math.min(rotor.getMaxDamage(), Math.pow(Math.ceil(wind / (10 * (type + 1))), 16) + 1);
            speed = Math.min(0.05 * wind, speed + 0.04);
            power.addEnergy(20L * (long) (GTValues.V[tier] * speed * 20 / (10 * (tier + 1))));
        } else return;
        if (rotor.getDamageValue() + damage >= rotor.getMaxDamage()) {
            rotor = ItemStack.EMPTY;
            speed = 0;
        } else rotor.setDamageValue(rotor.getDamageValue() + damage);
        syncRotor();
        setChanged();
    }

    public boolean exchange(ItemStack input) {
        if (!rotor.isEmpty() || index(input) < 0) return false;
        rotor = input.split(1);
        syncRotor();
        setChanged();
        return true;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext ctx) {
        var player = ctx.getPlayer();
        var stack = ctx.getItemInHand();
        if (player == null || !(rotor.isEmpty() ? index(stack) >= 0 : stack.isEmpty())) return super.onUse(ctx);
        if (!isRemote()) {
            if (!rotor.isEmpty()) {
                player.setItemInHand(ctx.getHand(), rotor);
                rotor = ItemStack.EMPTY;
                speed = 0;
                syncRotor();
                setChanged();
            } else exchange(stack);
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!rotor.isEmpty()) drops.add(rotor.copy());
    }
}
