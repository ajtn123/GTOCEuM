// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

/**
 * Makes NeoForge's tag invalidation listeners thread-safe. Minecraft 26.1 loads the data registries in parallel, and
 * every NeoForge composite holder set (such as an {@code OrHolderSet}) decoded there adds a listener to the named tag
 * sets it contains. NeoForge keeps them in a plain {@code ArrayList}, so two registries naming the same tag, such as
 * GregTech's ore and bedrock veins with {@code #minecraft:is_overworld}, can break the list and fail the world load.
 */
@Mixin(HolderSet.Named.class)
abstract class HolderSetNamedMixin<T> {

    @WrapMethod(method = "addInvalidationListener")
    private void gtoceum$addListenerSafely(Runnable runnable, Operation<Void> original) {
        synchronized (this) {
            original.call(runnable);
        }
    }

    @WrapMethod(method = "bind")
    private void gtoceum$bindSafely(List<Holder<T>> contents, Operation<Void> original) {
        synchronized (this) {
            original.call(contents);
        }
    }
}
