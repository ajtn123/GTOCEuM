// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/data/transaction/manager/TradeEntry.java
// Source: src/main/java/com/gtocore/data/transaction/data/GTOTrade.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Energy comes from the towers of the station's ME network. No trade uses fluids or mana, so neither is here.
package dev.gtoceum.core.common.trade;

import appeng.api.networking.IGridNode;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One exchange: what it costs, what it gives, and when it is possible. */
public final class Trade {
    private static final int TICKS_PER_MINUTE = 1200;

    /** Who trades, and where the goods come from and go to. */
    public record Context(ServerLevel level, BlockPos pos, UUID customer, IItemHandlerModifiable input,
                          IItemHandlerModifiable output, @Nullable IGridNode power) {
        public Wallets wallets() { return Wallets.get(level.getServer()); }

        long now() { return level.getServer().overworld().getGameTime(); }
    }

    public interface Limit {
        /** How many times the trade is possible now. */
        int left(Context context);

        Component describe(int left);
    }

    public interface Effect {
        void run(Context context, int times);
    }

    public record Prize(int weight, ItemStack stack) {}

    /** One side of a trade. */
    public static final class Goods {
        public final List<ItemStack> items = new ArrayList<>();
        public final Map<Currency, Long> money = new EnumMap<>(Currency.class);
        public long energy;

        private void describe(List<Component> lines) {
            for (var stack : items) lines.add(line(stack));
            money.forEach((currency, amount) -> lines.add(Component.literal("  " + number(amount) + " ").append(currency.title())));
            if (energy > 0) lines.add(Component.literal("  " + number(energy) + " EU"));
        }

        boolean isEmpty() { return items.isEmpty() && money.isEmpty() && energy == 0; }
    }

    private final ItemStack icon;
    private final List<Component> notes = new ArrayList<>();
    private final List<Limit> limits = new ArrayList<>();
    private final List<Effect> effects = new ArrayList<>();
    private final List<Prize> prizes = new ArrayList<>();
    public final Goods cost = new Goods();
    public final Goods gain = new Goods();
    /** The voltage tier that has to be unlocked first, or -1. */
    private int unlock = -1;

    public Trade(ItemStack icon) { this.icon = icon.copyWithCount(1); }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("gtoceum_core.trade." + key, args);
    }

    static String number(long value) { return FormattingUtil.formatNumbers(value); }

    private static Component line(ItemStack stack) {
        return Component.literal("  " + number(stack.getCount()) + " ").append(stack.getHoverName());
    }

    // What the trade is

    public Trade note(String key, Object... args) {
        notes.add(text(key, args));
        return this;
    }

    public Trade unlock(int tier) {
        unlock = tier;
        return this;
    }

    public Trade takes(ItemStack stack) {
        cost.items.add(stack);
        return this;
    }

    public Trade takes(Currency currency, long amount) {
        cost.money.put(currency, amount);
        return this;
    }

    public Trade takesEnergy(long amount) {
        cost.energy = amount;
        return this;
    }

    public Trade gives(ItemStack stack) {
        gain.items.add(stack);
        return this;
    }

    public Trade gives(Currency currency, long amount) {
        gain.money.put(currency, amount);
        return this;
    }

    public Trade givesEnergy(long amount) {
        gain.energy = amount;
        return this;
    }

    public Trade prize(int weight, ItemStack stack) {
        prizes.add(new Prize(weight, stack));
        return this;
    }

    public Trade limit(Limit limit) {
        limits.add(limit);
        return this;
    }

    public Trade then(Effect effect) {
        effects.add(effect);
        return this;
    }

    /** Possible once for each customer. */
    public Trade once(String mark) {
        return limit(new Limit() {
            @Override public int left(Context context) { return context.wallets().marked(context.customer, mark) ? 0 : 1; }

            @Override public Component describe(int left) { return text(left > 0 ? "once" : "once_used"); }
        }).then((context, times) -> context.wallets().mark(context.customer, mark));
    }

    /** Each use counts for some minutes of game time. Trades that share a name share the limit. */
    public Trade limited(String name, int most, int minutes) {
        return limit(new Limit() {
            @Override public int left(Context context) {
                return Math.max(0, most - context.wallets().uses(context.customer, name, context.now()));
            }

            @Override public Component describe(int left) {
                return text("limited", number(most), number(minutes), number(Math.max(0, left)));
            }
        }).then((context, times) -> {
            long now = context.now();
            context.wallets().use(context.customer, name, times, now, now + (long) minutes * TICKS_PER_MINUTE);
        });
    }

    /** Possible once in each period of game time. The periods are the same for everyone. */
    public Trade oncePer(String name, int minutes) {
        return limit(new Limit() {
            @Override public int left(Context context) {
                return context.wallets().uses(context.customer, name, context.now()) == 0 ? 1 : 0;
            }

            @Override public Component describe(int left) { return text(left > 0 ? "weekly" : "weekly_used"); }
        }).then((context, times) -> {
            long now = context.now(), period = (long) minutes * TICKS_PER_MINUTE;
            context.wallets().use(context.customer, name, 1, now, (now / period + 1) * period);
        });
    }

    // What the window shows

    public ItemStack icon() { return icon; }

    /** The money that changes hands, or what else the trade is. */
    public Component label() {
        if (!gain.money.isEmpty()) return Component.literal("+" + number(gain.money.values().iterator().next()));
        if (!cost.money.isEmpty()) return Component.literal("-" + number(cost.money.values().iterator().next()));
        return text(cost.isEmpty() ? "free" : "swap");
    }

    public List<Component> describe(@Nullable Context context) {
        var lines = new ArrayList<Component>();
        lines.add(icon.getHoverName());
        lines.addAll(notes);
        if (!cost.isEmpty()) {
            lines.add(text("cost"));
            cost.describe(lines);
        }
        if (!gain.isEmpty()) {
            lines.add(text("gain"));
            gain.describe(lines);
        }
        if (!prizes.isEmpty()) {
            int total = prizes.stream().mapToInt(Prize::weight).sum();
            lines.add(text("prizes"));
            for (var prize : prizes) {
                lines.add(line(prize.stack).copy().append(Component.translatable("gtceu.universal.padded_parentheses",
                        FormattingUtil.formatNumber2Places(100.0 * prize.weight / total) + "%")));
            }
        }
        if (context == null) return lines;
        if (!unlocked(context)) {
            lines.add(text("locked", com.gregtechceu.gtceu.api.GTValues.VN[unlock]));
            return lines;
        }
        for (var limit : limits) lines.add(limit.describe(limit.left(context)));
        int times = times(context);
        lines.add(times == Integer.MAX_VALUE ? text("unlimited") : text("times", number(times)));
        if (times >= 10) lines.add(text("more"));
        return lines;
    }

    // Trading

    public static String voltage(int tier) { return "voltage_" + tier; }

    private boolean unlocked(Context context) {
        return unlock < 0 || context.wallets().marked(context.customer, voltage(unlock));
    }

    private static int count(IItemHandlerModifiable from, ItemStack wanted) {
        long count = 0;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            var stack = from.getStackInSlot(slot);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) count += stack.getCount();
        }
        return (int) Math.min(Integer.MAX_VALUE, count);
    }

    /** How many times the customer could trade now. */
    public int times(Context context) {
        if (!context.wallets().has(context.customer) || !unlocked(context)) return 0;
        long times = Integer.MAX_VALUE;
        for (var limit : limits) times = Math.min(times, limit.left(context));
        for (var stack : cost.items) times = Math.min(times, count(context.input, stack) / stack.getCount());
        for (var price : cost.money.entrySet()) {
            times = Math.min(times, context.wallets().amount(context.customer, price.getKey()) / price.getValue());
        }
        if (cost.energy > 0) times = Math.min(times, energyTimes(context, cost.energy, false));
        if (gain.energy > 0) times = Math.min(times, energyTimes(context, gain.energy, true));
        return (int) Math.max(0, times);
    }

    private static int energyTimes(Context context, long each, boolean deposit) {
        return WirelessGrid.room(context.power, deposit).divide(BigInteger.valueOf(each))
                .min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

    /** Trades up to this many times at once, and returns how many. */
    public int run(Context context, int wanted) {
        int times = Math.min(wanted, times(context));
        if (times <= 0) return 0;
        if (cost.energy > 0 && !WirelessGrid.settle(context.power, cost.energy * times, false)) return 0;
        if (gain.energy > 0 && !WirelessGrid.settle(context.power, gain.energy * times, true)) return 0;
        var wallets = context.wallets();
        cost.money.forEach((currency, amount) -> wallets.take(context.customer, currency, amount * times));
        for (var stack : cost.items) remove(context.input, stack, stack.getCount() * times);
        gain.money.forEach((currency, amount) -> wallets.add(context.customer, currency, amount * times));
        for (var stack : gain.items) deliver(context, stack, stack.getCount() * times);
        if (!prizes.isEmpty()) {
            int total = prizes.stream().mapToInt(Prize::weight).sum();
            for (int i = 0; i < times; i++) {
                int roll = context.level.getRandom().nextInt(total);
                for (var prize : prizes) {
                    if ((roll -= prize.weight) >= 0) continue;
                    deliver(context, prize.stack, prize.stack.getCount());
                    break;
                }
            }
        }
        for (var effect : effects) effect.run(context, times);
        return times;
    }

    private static void remove(IItemHandlerModifiable from, ItemStack wanted, int amount) {
        for (int slot = 0; slot < from.getSlots() && amount > 0; slot++) {
            var stack = from.getStackInSlot(slot);
            if (!ItemStack.isSameItemSameComponents(stack, wanted)) continue;
            int taken = Math.min(amount, stack.getCount());
            from.setStackInSlot(slot, stack.copyWithCount(stack.getCount() - taken));
            amount -= taken;
        }
    }

    /** What does not fit into the output lands beside the machine. */
    private static void deliver(Context context, ItemStack goods, int amount) {
        while (amount > 0) {
            int size = Math.min(amount, goods.getMaxStackSize());
            var rest = ItemHandlerHelper.insertItemStacked(context.output, goods.copyWithCount(size), false);
            if (!rest.isEmpty()) Block.popResource(context.level, context.pos.above(), rest);
            amount -= size;
        }
    }
}
