// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/electrochemistry/HalfReaction.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Store ions and the fuel role in Modern recipe data and expose both immutable sides to the viewer.
package dev.gtoceum.core.api.electrochemistry;

import net.minecraft.nbt.CompoundTag;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Recipe metadata contains stable ion names. Only the bath combines halves into runnable batches. */
public final class HalfReaction {
    public static final String KEY = "gtoceum_core:half_reaction";
    private final ElectrolyteType electrolyte;
    private final Map<Ions, Long> produced;
    private final Map<Ions, Long> required;
    private final long charge;
    private final boolean fuel;

    private HalfReaction(ElectrolyteType electrolyte, Map<Ions, Long> produced, Map<Ions, Long> required, boolean fuel) {
        this.fuel = fuel;
        this.electrolyte = Objects.requireNonNull(electrolyte);
        this.produced = Map.copyOf(produced);
        this.required = Map.copyOf(required);
        charge = Math.subtractExact(charge(produced), charge(required));
        if (charge == 0) throw new IllegalArgumentException("Half reaction must transfer charge");
    }

    private static long charge(Map<Ions, Long> amounts) {
        long sum = 0;
        for (var entry : amounts.entrySet()) {
            if (entry.getValue() <= 0) throw new IllegalArgumentException("Non-positive ion amount");
            sum = Math.addExact(sum, Math.multiplyExact(entry.getValue(), entry.getKey().charge()));
        }
        return sum;
    }

    public long charge() {
        return charge;
    }

    public boolean fuel() {
        return fuel;
    }

    public ElectrolyteType electrolyte() { return electrolyte; }
    public Map<Ions, Long> required() { return required; }
    public Map<Ions, Long> produced() { return produced; }

    public boolean canSupply(long batches, HalfReaction other, long otherBatches) {
        if (electrolyte != other.electrolyte) return false;
        for (var entry : other.required.entrySet()) {
            if (Math.multiplyExact(produced.getOrDefault(entry.getKey(), 0L), batches) <
                    Math.multiplyExact(entry.getValue(), otherBatches)) return false;
        }
        return true;
    }

    public boolean permits(HalfReaction other, MembraneType type) {
        return required.keySet().stream().allMatch(type::permits) &&
                other.required.keySet().stream().allMatch(type::permits) &&
                (produced.keySet().stream().anyMatch(type::permits) || other.produced.keySet().stream().anyMatch(type::permits));
    }

    public void contribute(Map<Ions, Long> net, long batches) {
        produced.forEach((ion, amount) -> net.merge(ion, Math.multiplyExact(amount, batches), Math::addExact));
        required.forEach((ion, amount) -> net.merge(ion, Math.multiplyExact(-amount, batches), Math::addExact));
    }

    public static CompoundTag encode(ElectrolyteType electrolyte, IonAmount... ions) {
        return encode(electrolyte, false, ions);
    }

    public static CompoundTag encode(ElectrolyteType electrolyte, boolean fuel, IonAmount... ions) {
        return encode(builder(electrolyte).fuel(fuel).ions(ions).build());
    }

    public static CompoundTag encode(HalfReaction half) {
        var tag = new CompoundTag();
        tag.putString("electrolyte", half.electrolyte.name());
        if (half.fuel) tag.putBoolean("fuel", true);
        half.produced.forEach((ion, amount) -> tag.putLong("out_" + ion.name(), amount));
        half.required.forEach((ion, amount) -> tag.putLong("in_" + ion.name(), amount));
        return tag;
    }

    public static HalfReaction decode(CompoundTag tag) {
        var produced = new EnumMap<Ions, Long>(Ions.class);
        var required = new EnumMap<Ions, Long>(Ions.class);
        for (var key : tag.keySet()) {
            if (key.startsWith("out_")) produced.put(Ions.valueOf(key.substring(4)), tag.getLongOr(key, 0));
            else if (key.startsWith("in_")) required.put(Ions.valueOf(key.substring(3)), tag.getLongOr(key, 0));
        }
        return new HalfReaction(ElectrolyteType.valueOf(tag.getStringOr("electrolyte", "")), produced, required,
                tag.getBooleanOr("fuel", false));
    }

    /** Keep amounts on each side separate, even for an ion present in both lists. */
    public java.util.List<net.minecraft.network.chat.Component> displayLines() {
        var lines = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        lines.add(net.minecraft.network.chat.Component.translatable("gtoceum_core.ions.electrolyte",
                net.minecraft.network.chat.Component.translatable("gtoceum_core.ions." + electrolyte.name())));
        for (var ion : Ions.values()) {
            var name = net.minecraft.network.chat.Component.translatable("gtoceum_core.ions." + ion.name());
            if (required.containsKey(ion)) lines.add(net.minecraft.network.chat.Component.translatable(
                    "gtoceum_core.ions.required", required.get(ion), name));
            if (produced.containsKey(ion)) lines.add(net.minecraft.network.chat.Component.translatable(
                    "gtoceum_core.ions.produced", produced.get(ion), name));
        }
        return lines;
    }

    public static Builder builder(ElectrolyteType electrolyte) {
        return new Builder(electrolyte);
    }

    public static final class Builder {
        private final ElectrolyteType electrolyte;
        private boolean fuel;
        private final Map<Ions, Long> produced = new EnumMap<>(Ions.class);
        private final Map<Ions, Long> required = new EnumMap<>(Ions.class);

        private Builder(ElectrolyteType electrolyte) {
            this.electrolyte = electrolyte;
        }

        public Builder ions(IonAmount... amounts) {
            for (var amount : amounts) produced.merge(amount.ion(), amount.amount(), Math::addExact);
            return this;
        }

        public Builder requiredIons(IonAmount... amounts) {
            for (var amount : amounts) required.merge(amount.ion(), amount.amount(), Math::addExact);
            return this;
        }

        public Builder fuel(boolean fuel) {
            this.fuel = fuel;
            return this;
        }

        public HalfReaction build() {
            return new HalfReaction(electrolyte, produced, required, fuel);
        }
    }
}
