// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import appeng.api.stacks.GenericStack;
import appeng.client.api.integrations.jei.IngredientConverter;
import appeng.client.api.integrations.jei.IngredientConverters;
import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.ae.ManaKey;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IModIngredientRegistration;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A ghost ingredient, not a craftable item or a shortcut to a charged tablet. */
@JeiPlugin
public final class ManaJeiPlugin implements IModPlugin {
    private record Mana(long amount) {}

    private static final IIngredientType<Mana> TYPE = new IIngredientType<>() {
        @Override public Class<Mana> getIngredientClass() { return Mana.class; }
        @Override public String getUid() { return ManaKey.ID.toString(); }
    };

    @Override public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath(GtoceumCore.ID, "mana"); }

    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        if (!GtoceumCore.hasAE2Fork() || !ModList.get().isLoaded("botania")) return;
        registration.register(TYPE, List.of(new Mana(1)), new Helper(), new Renderer(),
                Codec.LONG.xmap(Mana::new, Mana::amount));
        IngredientConverters.register(new IngredientConverter<Mana>() {
            @Override public IIngredientType<Mana> getIngredientType() { return TYPE; }
            @Override public @Nullable Mana getIngredientFromStack(GenericStack stack) {
                return stack.what() == ManaKey.INSTANCE ? new Mana(Math.max(1, stack.amount())) : null;
            }
            @Override public GenericStack getStackFromIngredient(Mana ingredient) {
                return new GenericStack(ManaKey.INSTANCE, ingredient.amount());
            }
        });
    }

    private static final class Helper implements IIngredientHelper<Mana> {
        @Override public IIngredientType<Mana> getIngredientType() { return TYPE; }
        @Override public String getDisplayName(Mana ingredient) { return ManaKey.NAME.getString(); }
        @Override public Object getUid(Mana ingredient, UidContext context) { return ManaKey.ID; }
        @Override public Identifier getIdentifier(Mana ingredient) { return ManaKey.ID; }
        @Override public Mana copyIngredient(Mana ingredient) { return ingredient; }
        @Override public Mana normalizeIngredient(Mana ingredient) { return new Mana(1); }
        @Override public long getAmount(Mana ingredient) { return ingredient.amount(); }
        @Override public Mana copyWithAmount(Mana ingredient, long amount) { return new Mana(Math.max(1, amount)); }
        @Override public String getErrorInfo(Mana ingredient) { return String.valueOf(ingredient); }
    }

    @SuppressWarnings("removal")
    private static final class Renderer implements IIngredientRenderer<Mana> {
        @Override public void render(GuiGraphicsExtractor graphics, Mana ingredient) {
            graphics.item(ManaKeyRenderer.iconKey().toStack(), 0, 0);
        }
        @Override public List<Component> getTooltip(Mana ingredient, TooltipFlag flag) { return List.of(ManaKey.NAME); }
    }
}
