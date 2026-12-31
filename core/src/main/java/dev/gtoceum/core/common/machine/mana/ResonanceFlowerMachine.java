// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/ResonanceFlowerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's recipe logic. Recipes are known by
//   their IDs, and at most 2^31 - 1 run at once.
// - A missing resonance ingredient stops the machine before the tick's mana is spent, and the machine waits for it.
// - Nether Stars and Stabilizer Cores go in with a right click, in place of GTOCore's slot in the machine's screen.
// - A resonance ingredient is kept in the recipe data by its ID and amount, without components.
// - Share the displayed item or fluid and frequency with the recipe viewer.
package dev.gtoceum.core.common.machine.mana;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.LongSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Feeds a recipe its resonance ingredient at a steady beat while it runs. The machine learns the recipes it runs: each
 * level shortens them and runs more at once. Finishing a recipe without a stable operation left shifts how long
 * recipes take and how much resonance ingredient they need.
 */
public final class ResonanceFlowerMachine extends WorkableMultiblockMachine implements IOwnRecipeModifier,
        dev.gtoceum.core.api.machine.multiblock.IDisplayWindow {
    /** A recipe it has no room to remember replaces the one it ran longest ago. */
    public static final int MAX_RECIPES = 10;
    public static final int MAX_LEVEL = 256;
    private static final String KEPT = "gtoceum_resonance", RECIPES = "recipes", RECIPE = "recipe", LEVEL = "level",
            PROGRESS = "progress", ITEM = "item", FLUID = "fluid", AMOUNT = "amount", FREQUENCY = "frequency";
    private static final int STAR_OPERATIONS = 5, CORE_OPERATIONS = 10_000_000, FULL = 100_000_000;

    /** The recipes learned, from the one run longest ago to the latest. */
    @SaveField private CompoundTag learned = new CompoundTag();
    @SaveField private double time = 1;
    @SaveField private double element = 1;
    @SaveField private int stableOperations;
    @SaveField private ItemStack stabilizer = ItemStack.EMPTY;

    public ResonanceFlowerMachine(BlockEntityCreationInfo info) { super(info, new Logic()); }

    // Recipe data

    /** Recipe data for an ingredient that the machine takes once every {@code frequency} ticks. */
    public static CompoundTag resonance(ItemStack stack, int frequency) {
        return resonance(ITEM, BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), frequency);
    }

    public static CompoundTag resonance(FluidStack stack, int frequency) {
        return resonance(FLUID, BuiltInRegistries.FLUID.getKey(stack.getFluid()), stack.getAmount(), frequency);
    }

    private static CompoundTag resonance(String kind, Identifier id, int amount, int frequency) {
        if (amount < 1 || frequency < 1 || id.equals(BuiltInRegistries.ITEM.getKey(Items.AIR)))
            throw new IllegalArgumentException("Not a resonance ingredient: " + amount + " " + id);
        var tag = new CompoundTag();
        tag.putString(kind, id.toString());
        tag.putInt(AMOUNT, amount);
        tag.putInt(FREQUENCY, frequency);
        return tag;
    }

    public record Pulse(ItemStack item, FluidStack fluid, int frequency) {
        public Component description() {
            return item.isEmpty() ? Component.translatable("gtoceum_core.machine.resonance_flower.fluid",
                    FormattingUtil.formatNumbers(fluid.getAmount()), fluid.getHoverName(),
                            FormattingUtil.formatNumbers(frequency)) :
                    Component.translatable("gtoceum_core.machine.resonance_flower.item",
                            FormattingUtil.formatNumbers(item.getCount()), item.getHoverName(),
                                    FormattingUtil.formatNumbers(frequency));
        }
    }

    /** The base cost per pulse, before applying the machine's level discount. */
    public static @Nullable Pulse displayPulse(GTRecipe recipe) {
        if (!(recipe.data.get(GTORecipeDataKeys.RESONANCE) instanceof CompoundTag tag)) return null;
        int amount = tag.getIntOr(AMOUNT, 1), frequency = tag.getIntOr(FREQUENCY, 1);
        var item = tag.contains(ITEM);
        var id = Identifier.tryParse(tag.getStringOr(item ? ITEM : FLUID, ""));
        if (id == null || amount < 1 || frequency < 1) return null;
        if (item) {
            var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id), amount);
            return stack.isEmpty() ? null : new Pulse(stack, FluidStack.EMPTY, frequency);
        }
        var stack = new FluidStack(BuiltInRegistries.FLUID.getValue(id), amount);
        return stack.isEmpty() ? null : new Pulse(ItemStack.EMPTY, stack, frequency);
    }

    public static @Nullable Component describe(GTRecipe recipe) {
        var pulse = displayPulse(recipe);
        return pulse == null ? null : pulse.description();
    }

    /** What the machine takes on this tick of the recipe, or null for nothing. The amount ignores parallel runs. */
    public @Nullable GTRecipe pulse(GTRecipe recipe, int progress) {
        if (!(recipe.data.get(GTORecipeDataKeys.RESONANCE) instanceof CompoundTag tag)) return null;
        if (progress == 0 || progress % tag.getIntOr(FREQUENCY, 1) != 0) return null;
        int amount = Math.max(1, (int) (tag.getIntOr(AMOUNT, 1) * element));
        var item = tag.getString(ITEM);
        return item.isPresent() ?
                GTRecipeBuilder.ofRaw().inputItems(BuiltInRegistries.ITEM.getValue(Identifier.parse(item.get())), amount).build() :
                GTRecipeBuilder.ofRaw().inputFluids(new FluidStack(BuiltInRegistries.FLUID.getValue(
                        Identifier.parse(tag.getStringOr(FLUID, ""))), amount)).build();
    }

    // Levels

    /** The operations it takes to reach the next level. */
    public static long requirement(int level) {
        if (level <= 0) return 10;
        if (level <= 4) return 10 + level * 100L;
        if (level <= 8) return 410 + (level - 4) * 200L;
        if (level <= 16) return 1210 + (level - 8) * 400L;
        if (level <= 32) return 4410 + (level - 16) * 800L;
        if (level <= 48) return 17210 + (level - 32) * 2600L;
        if (level <= 64) return 58900 + (level - 48) * 9400L;
        if (level <= 96) return 360_000 + (level - 64) * 5_000_000L;
        if (level <= 128) return 180_000_000 + (level - 96) * 64_000_000L;
        if (level <= 192) return 2_400_000_000L + (level - 128) * 800_000_000_000_000L;
        return 52_000_000_000_000_000L + (level - 192) * 140_000_000_000_000_000L;
    }

    /** What is left of a recipe's duration at a level. */
    public static double durationFactor(int level) {
        if (level >= 64) return 0.1;
        if (level <= 0) return 1;
        return level <= 8 ? 1 - level * 0.025 : 0.8 - (level - 8) * 0.0125;
    }

    /** How many of a recipe run at once at a level. */
    public static long parallel(int level) {
        if (level >= MAX_LEVEL) return Long.MAX_VALUE;
        if (level <= 0) return 1;
        if (level <= 4) return 1 + level * 10L;
        if (level <= 8) return 50 + (level - 4) * 20L;
        if (level <= 16) return 200 + (level - 8) * 40L;
        if (level <= 32) return 800 + (level - 16) * 80L;
        if (level <= 48) return 2400 + (level - 32) * 250L;
        if (level <= 64) return 8000 + (level - 48) * 800L;
        if (level <= 96) return 24_000 + (level - 64) * 50_000L;
        if (level <= 128) return 1_800_000 + (level - 96) * 600_000L;
        if (level <= 192) return 42_000_000 + (level - 128) * 800_000_000L;
        return 52_000_000_000L + (level - 192) * 140_000_000_000L;
    }

    private CompoundTag entry(Identifier recipe) {
        return learned.getListOrEmpty(RECIPES).compoundStream()
                .filter(entry -> entry.getStringOr(RECIPE, "").equals(recipe.toString())).findFirst().orElseGet(CompoundTag::new);
    }

    public int level(Identifier recipe) { return entry(recipe).getIntOr(LEVEL, 0); }

    /** Counts finished operations of a recipe, and raises its level as far as they go. */
    public void learn(Identifier recipe, long operations) {
        var recipes = learned.getListOrEmpty(RECIPES).copy();
        var entry = entry(recipe).copy();
        recipes.removeIf(other -> other instanceof CompoundTag tag && tag.getStringOr(RECIPE, "").equals(recipe.toString()));
        int level = Math.max(1, entry.getIntOr(LEVEL, 1));
        long progress = entry.getLongOr(PROGRESS, 0) + operations;
        while (level < MAX_LEVEL && progress >= requirement(level)) progress -= requirement(level++);
        entry.putString(RECIPE, recipe.toString());
        entry.putInt(LEVEL, level);
        entry.putLong(PROGRESS, level < MAX_LEVEL ? progress : 0);
        recipes.add(entry);
        while (recipes.size() > MAX_RECIPES) recipes.removeFirst();
        remember(recipes);
    }

    private void remember(ListTag recipes) {
        learned = new CompoundTag();
        learned.put(RECIPES, recipes);
        setChanged();
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        int level = level(recipe.id);
        int parallel = ParallelLogic.getParallelAmount(this, recipe, (int) Math.min(Integer.MAX_VALUE, parallel(level)));
        return parallel < 1 ? ModifierFunction.NULL : ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallel)).parallels(parallel)
                .durationMultiplier(time * durationFactor(level)).build();
    }

    // Stability

    public double timeFluctuation() { return time; }

    public double elementFluctuation() { return element; }

    public int stableOperations() { return stableOperations; }

    public void fluctuate(RandomSource random) {
        time = Math.clamp(time * (0.2 + random.nextDouble() * 2.4), 0.05, 20);
        element = Math.clamp(element * (0.5 + random.nextDouble() * 1.3), 0.1, 16);
        setChanged();
    }

    private static boolean stabilizes(ItemStack stack) {
        return stack.is(Items.NETHER_STAR) || stack.is(GTOItems.STABILIZER_CORE.asItem());
    }

    private void refill() {
        if (stableOperations >= FULL || stabilizer.isEmpty()) return;
        if (stabilizer.is(Items.NETHER_STAR)) {
            stableOperations += STAR_OPERATIONS * stabilizer.getCount();
            stabilizer = ItemStack.EMPTY;
        } else {
            stableOperations += CORE_OPERATIONS;
            stabilizer = stabilizer.copyWithCount(stabilizer.getCount() - 1);
        }
        setChanged();
    }

    @Override
    public void afterWorking() {
        var finished = getRecipeLogic().getLastRecipe();
        super.afterWorking();
        if (finished != null) learn(finished.id, finished.parallels);
        refill();
        if (stableOperations > 0) stableOperations--;
        else fluctuate(getLevel().getRandom());
        // The next run has another level, length or parallel.
        getRecipeLogic().markLastRecipeDirty();
        setChanged();
    }

    /** Puts Nether Stars or Stabilizer Cores in. A sneaking click with an empty hand takes them out. */
    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        var player = context.getPlayer();
        var held = context.getItemInHand();
        if (player == null || (held.isEmpty() ? !player.isShiftKeyDown() || stabilizer.isEmpty() : !stabilizes(held)))
            return super.onUse(context);
        if (!isRemote()) {
            if (ItemStack.isSameItemSameComponents(held, stabilizer)) {
                int moved = Math.min(held.getCount(), stabilizer.getMaxStackSize() - stabilizer.getCount());
                stabilizer = stabilizer.copyWithCount(stabilizer.getCount() + moved);
                held.shrink(moved);
            } else {
                var old = stabilizer;
                stabilizer = held.copy();
                player.setItemInHand(context.getHand(), old);
            }
            setChanged();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (!stabilizer.isEmpty()) drops.add(stabilizer.copy());
    }

    // The dropped machine keeps what it learned.

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        var data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null) data.copyTag().getList(KEPT).ifPresent(this::remember);
    }

    @Override
    public void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        var recipes = learned.getListOrEmpty(RECIPES);
        if (recipes.isEmpty()) return;
        var tag = new CompoundTag();
        tag.put(KEPT, recipes.copy());
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    // Screen

    private CompoundTag latest() {
        var recipes = learned.getListOrEmpty(RECIPES);
        return recipes.isEmpty() ? new CompoundTag() : recipes.getCompoundOrEmpty(recipes.size() - 1);
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        var level = new IntSyncValue(() -> latest().getIntOr(LEVEL, 0));
        var progress = new LongSyncValue(() -> latest().getLongOr(PROGRESS, 0));
        var stable = new IntSyncValue(this::stableOperations);
        var times = new DoubleSyncValue(this::timeFluctuation);
        var elements = new DoubleSyncValue(this::elementFluctuation);
        sync.syncValue("resonanceLevel", level);
        sync.syncValue("resonanceProgress", progress);
        sync.syncValue("resonanceStable", stable);
        sync.syncValue("resonanceTime", times);
        sync.syncValue("resonanceElement", elements);
        widgets.add(Text.dynamic(() -> text("level", level.getIntValue(), FormattingUtil.formatNumbers(progress.getLongValue()),
                FormattingUtil.formatNumbers(requirement(level.getIntValue())))).asWidget());
        widgets.add(Text.dynamic(() -> text("effect",
                FormattingUtil.formatNumbers(durationFactor(level.getIntValue()) * 100),
                FormattingUtil.formatNumbers(Math.min(Integer.MAX_VALUE, parallel(level.getIntValue()))))).asWidget());
        widgets.add(Text.dynamic(() -> text("stable", FormattingUtil.formatNumbers(stable.getIntValue()))).asWidget());
        widgets.add(Text.dynamic(() -> text("time", decimal(times.getDoubleValue()))).asWidget());
        widgets.add(Text.dynamic(() -> text("element", decimal(elements.getDoubleValue()))).asWidget());
        return widgets;
    }

    private static String decimal(double value) { return String.format(Locale.ROOT, "%.3f", value); }

    private static Component text(String key, Object... args) {
        return Component.translatable("gtoceum_core.machine.resonance_flower." + key, args);
    }

    private static final class Logic extends RecipeLogic {
        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            var machine = (ResonanceFlowerMachine) getMachine();
            var pulse = machine.pulse(recipe, getProgress());
            if (pulse != null && !RecipeHelper.matchRecipe(machine, pulse).isSuccess()) {
                return ActionResult.fail(text("missing", describe(recipe)), pulse.inputs.containsKey(ItemRecipeCapability.CAP) ?
                        ItemRecipeCapability.CAP : FluidRecipeCapability.CAP, IO.IN);
            }
            var result = super.handleTickRecipe(recipe);
            return pulse == null || !result.isSuccess() ? result :
                    RecipeHelper.handleRecipeIO(machine, pulse, IO.IN, Map.of());
        }
    }
}
