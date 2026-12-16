// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Hides retired ExtendedAE interface items from JEI's ingredient list. */
@JeiPlugin
public final class RetiredInterfaceJeiPlugin implements IModPlugin {
    private static final Identifier UID = Identifier.fromNamespaceAndPath("gtoceum_core", "retired_interfaces");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        var retired = new ArrayList<ItemStack>();
        for (String path : List.of("ex_interface", "ex_interface_part", "interface_upgrade",
                "oversize_interface", "oversize_interface_part")) {
            BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("extendedae", path))
                    .ifPresent(item -> retired.add(new ItemStack(item)));
        }
        if (!retired.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, retired);
        }
    }
}
