// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Every player's account: money, what they unlocked, and how often they used a trade with a limit. */
public final class Wallets extends SavedData {
    /** GTO gives this many technician coins to a new customer. */
    public static final int WELCOME_COINS = 37;

    /** Trades that count against a limit until a game time. */
    private record Use(long until, int count) {
        static final Codec<Use> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("until").forGetter(Use::until),
                Codec.INT.fieldOf("count").forGetter(Use::count)).apply(instance, Use::new));
    }

    private static final class Wallet {
        static final Codec<Wallet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(wallet -> wallet.name),
                Codec.unboundedMap(Currency.CODEC, Codec.LONG).fieldOf("money").forGetter(wallet -> wallet.money),
                Codec.STRING.listOf().fieldOf("marks").forGetter(wallet -> List.copyOf(wallet.marks)),
                Codec.unboundedMap(Codec.STRING, Use.CODEC.listOf()).fieldOf("uses").forGetter(wallet -> wallet.uses))
                .apply(instance, Wallet::new));

        String name;
        final Map<Currency, Long> money = new EnumMap<>(Currency.class);
        final Set<String> marks;
        final Map<String, List<Use>> uses = new HashMap<>();

        Wallet(String name, Map<Currency, Long> money, List<String> marks, Map<String, List<Use>> uses) {
            this.name = name;
            this.money.putAll(money);
            this.marks = new HashSet<>(marks);
            uses.forEach((key, list) -> this.uses.put(key, new ArrayList<>(list)));
        }
    }

    private static final Codec<Wallets> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Wallet.CODEC)
            .xmap(Wallets::new, data -> data.wallets);
    private static final SavedDataType<Wallets> TYPE = new SavedDataType<>(
            GtoceumCore.id("wallets"), level -> new Wallets(Map.of()), level -> CODEC);

    private final Map<UUID, Wallet> wallets;
    private int revision;

    /** How the world stores the wallets. */
    public static Codec<Wallets> codec() { return CODEC; }

    private Wallets(Map<UUID, Wallet> wallets) { this.wallets = new HashMap<>(wallets); }

    public static Wallets get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private void changed() {
        revision++;
        setDirty();
    }

    /** Changes whenever any wallet does. */
    public int revision() { return revision; }

    public boolean has(UUID player) { return wallets.containsKey(player); }

    /** Opens an account with the welcome gift. Does nothing for a customer. */
    public void open(Player player) {
        if (has(player.getUUID())) return;
        wallets.put(player.getUUID(), new Wallet(player.getName().getString(),
                Map.of(Currency.TECH, (long) WELCOME_COINS), List.of(), Map.of()));
        changed();
    }

    /** Keeps the name that others see up to date. */
    public void rename(Player player) {
        var wallet = wallets.get(player.getUUID());
        var name = player.getName().getString();
        if (wallet == null || wallet.name.equals(name)) return;
        wallet.name = name;
        changed();
    }

    public @Nullable String name(UUID player) {
        var wallet = wallets.get(player);
        return wallet == null ? null : wallet.name;
    }

    /** Every customer, by name. */
    public List<UUID> customers() {
        var players = new ArrayList<>(wallets.keySet());
        players.sort((a, b) -> wallets.get(a).name.compareToIgnoreCase(wallets.get(b).name));
        return players;
    }

    public long amount(UUID player, Currency currency) {
        var wallet = wallets.get(player);
        return wallet == null ? 0 : wallet.money.getOrDefault(currency, 0L);
    }

    public void add(UUID player, Currency currency, long amount) {
        var wallet = wallets.get(player);
        if (wallet == null || amount <= 0) return;
        long old = amount(player, currency);
        wallet.money.put(currency, old + Math.min(amount, Long.MAX_VALUE - old));
        changed();
    }

    /** Takes the whole amount or nothing. */
    public boolean take(UUID player, Currency currency, long amount) {
        long old = amount(player, currency);
        if (amount < 0 || old < amount) return false;
        if (amount > 0) {
            wallets.get(player).money.put(currency, old - amount);
            changed();
        }
        return true;
    }

    public boolean marked(UUID player, String mark) {
        var wallet = wallets.get(player);
        return wallet != null && wallet.marks.contains(mark);
    }

    public void mark(UUID player, String mark) {
        var wallet = wallets.get(player);
        if (wallet != null && wallet.marks.add(mark)) changed();
    }

    /** How often a limit is used up at a game time. */
    public int uses(UUID player, String limit, long now) {
        var wallet = wallets.get(player);
        if (wallet == null) return 0;
        int count = 0;
        for (var use : wallet.uses.getOrDefault(limit, Collections.emptyList())) if (use.until > now) count += use.count;
        return count;
    }

    public void use(UUID player, String limit, int count, long now, long until) {
        var wallet = wallets.get(player);
        if (wallet == null) return;
        var uses = wallet.uses.computeIfAbsent(limit, key -> new ArrayList<>());
        uses.removeIf(use -> use.until <= now);
        uses.add(new Use(until, count));
        changed();
    }
}
