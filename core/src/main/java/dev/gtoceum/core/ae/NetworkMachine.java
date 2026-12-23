// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;
import java.util.UUID;

import appeng.api.implementations.items.IStorageComponent;
import appeng.api.networking.GridFlags;
import appeng.api.networking.crafting.ICraftingCpuProvider;
import appeng.api.storage.IStorageProvider;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import dev.gtoceum.core.api.space.SpaceEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class NetworkMachine extends AENetworkedBlockEntity implements DiskBay.Host {
    final MachineCpus cpus;
    final DiskBay disk;
    final QuestDetector detector;
    final TargetMarker.Router router;
    UUID owner;
    private boolean shareTeam;
    private String teamMember = "";

    public NetworkMachine(BlockPos pos, BlockState state) {
        super(CoreAE.MACHINE.get(), pos, state);
        cpus = state.is(CoreAE.CPU.get()) ? new MachineCpus(this) : null;
        disk = state.is(CoreAE.DISK.get()) || state.is(CoreAE.ACCESS.get()) ? new DiskBay(this) : null;
        router = state.is(CoreAE.ROUTER.get()) ? new TargetMarker.Router(this) : null;
        detector = CoreAE.QUEST != null && state.is(CoreAE.QUEST.get()) ? new QuestDetector(this) : null;
        var node = getMainNode();
        if (networked()) {
            node.setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(disk != null ? 96 : 2);
            if (cpus != null) node.addService(ICraftingCpuProvider.class, cpus);
            if (disk != null) node.addService(IStorageProvider.class, disk);
        } else {
            node.setInWorldNode(false);
        }
    }

    @Override
    protected Item getItemFromBlockEntity() {
        return getBlockState().getBlock().asItem();
    }

    @Override
    public net.minecraft.network.chat.Component storageName() {
        return getName();
    }

    @Override
    public boolean usesArray() {
        return getBlockState().is(CoreAE.ACCESS.get());
    }

    boolean networked() {
        return cpus != null || disk != null || detector != null || isSecurity();
    }

    boolean isSecurity() {
        return getBlockState().is(CoreAE.SECURITY.get());
    }

    boolean authorized(ServerPlayer player) {
        if (owner == null || owner.equals(player.getUUID())) return true;
        if (!shareTeam || player.getTeam() == null) return false;
        var controller = player.level().getServer().getPlayerList().getPlayer(owner);
        if (controller != null) return controller.getTeam() == player.getTeam();
        return player.level().getScoreboard().getPlayersTeam(teamMember) == player.getTeam();
    }

    static boolean stormBetween(Level here, Level there) {
        return here != there && (SpaceEnvironment.solarStorm(here) || SpaceEnvironment.solarStorm(there));
    }

    boolean accepts(ItemStack stack) {
        return disk != null && (getBlockState().is(CoreAE.DISK.get()) && stack.getItem() instanceof IStorageComponent
                || stack.is(CoreAE.DRIVE.get()))
                || router != null && stack.is(CoreAE.MARKER.get());
    }

    void interact(ServerPlayer player, ItemStack held) {
        if (!authorized(player)) {
            TerminalAction.tell(player, "denied");
            return;
        }
        if (detector != null) detector.open(player);
        else if (disk != null) disk.use(player, held);
        else if (router != null) router.use(player, held);
        else if (cpus != null) cpus.describe(player);
        else if (getBlockState().is(CoreAE.ARRAY.get())) TerminalAction.tell(player, "array");
        else if (isSecurity()) {
            if (owner == null) owner = player.getUUID();
            if (player.isShiftKeyDown() && player.getUUID().equals(owner)) {
                shareTeam = !shareTeam;
                teamMember = player.getScoreboardName();
            }
            TerminalAction.tell(player, shareTeam ? "team" : "private");
        } else TerminalAction.tell(player, "structure");
        setChanged();
    }

    static void tick(Level level, BlockPos pos, BlockState state, NetworkMachine machine) {
        if (machine.detector != null && !level.isClientSide()) machine.detector.tick(level.getGameTime());
        if (machine.cpus != null && level.getGameTime() % 20 == 0) machine.cpus.refresh();
        if (machine.disk != null && state.is(CoreAE.ACCESS.get()) && level.getGameTime() % 20 == 0) {
            machine.disk.refreshArray();
        }
    }

    @Override
    public void onReady() {
        super.onReady();
        if (cpus != null && !isClientSide()) cpus.refresh();
    }

    @Override
    public void loadTag(ValueInput input) {
        super.loadTag(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        shareTeam = input.getBooleanOr("team", false);
        teamMember = input.getStringOr("teamMember", "");
        if (detector != null) detector.load(input);
        if (disk != null) disk.load(input);
        if (cpus != null) cpus.load(input);
        if (router != null) router.load(input);
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
        output.putBoolean("team", shareTeam);
        if (shareTeam) output.putString("teamMember", teamMember);
        if (detector != null) detector.save(output);
        if (disk != null) disk.save(output);
        if (cpus != null) cpus.save(output);
        if (router != null) router.save(output);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        if (disk != null) disk.drop(drops);
        if (router != null) router.drop(drops);
        if (cpus != null) cpus.dismantle(drops);
    }
}
