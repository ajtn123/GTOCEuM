// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/item/GregMembershipCardItem.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: A data component that also keeps the names, so that the tooltip needs no lookup.
package dev.gtoceum.core.common.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Lets its holder's wallet pay in a Trading Station. The players on the card may spend from it. */
public final class MembershipCard extends Item {
    public record Member(UUID id, String name) {
        static final Codec<Member> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
                Codec.STRING.fieldOf("name").forGetter(Member::name)).apply(instance, Member::new));
        static final StreamCodec<ByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id, ByteBufCodecs.STRING_UTF8, Member::name, Member::new);
    }

    public record Account(Member owner, List<Member> shared) {
        static final Codec<Account> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Member.CODEC.fieldOf("owner").forGetter(Account::owner),
                Member.CODEC.listOf().optionalFieldOf("shared", List.of()).forGetter(Account::shared))
                .apply(instance, Account::new));
        static final StreamCodec<ByteBuf, Account> STREAM_CODEC = StreamCodec.composite(Member.STREAM_CODEC, Account::owner,
                Member.STREAM_CODEC.apply(ByteBufCodecs.list()), Account::shared, Account::new);

        public boolean allows(UUID player) {
            return owner.id.equals(player) || shared.stream().anyMatch(member -> member.id.equals(player));
        }

        public String names() { return shared.stream().map(Member::name).collect(Collectors.joining(", ")); }
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GtoceumCore.ID);
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Account>> ACCOUNT =
            COMPONENTS.registerComponentType("membership",
                    builder -> builder.persistent(Account.CODEC).networkSynchronized(Account.STREAM_CODEC));

    public MembershipCard(Properties properties) { super(properties); }

    public static void register(IEventBus bus) { COMPONENTS.register(bus); }

    public static ItemStack issue(ItemStack card, Account account) {
        card.set(ACCOUNT.get(), account);
        return card;
    }

    public static @Nullable Account account(ItemStack card) { return card.get(ACCOUNT.get()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        var account = account(stack);
        if (account == null) {
            lines.accept(Trade.text("card.blank"));
            return;
        }
        lines.accept(Trade.text("card.owner", account.owner.name));
        if (!account.shared.isEmpty()) lines.accept(Trade.text("card.shared", account.names()));
    }
}
