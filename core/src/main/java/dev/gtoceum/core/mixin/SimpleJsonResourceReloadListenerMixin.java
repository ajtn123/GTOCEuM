// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.gtoceum.core.LegacyDataFixes;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.Reader;
import java.util.Map;

@Mixin(SimpleJsonResourceReloadListener.class)
abstract class SimpleJsonResourceReloadListenerMixin {
    @WrapOperation(
            method = "scanDirectory(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/FileToIdConverter;Lcom/mojang/serialization/DynamicOps;Lcom/mojang/serialization/Codec;Ljava/util/Map;)V",
            at = @At(value = "INVOKE", target = "Lcom/google/gson/JsonParser;parseReader(Ljava/io/Reader;)Lcom/google/gson/JsonElement;")
    )
    private static JsonElement gtoceum$upgradeLegacyData(Reader reader, Operation<JsonElement> original,
                                                         @Local(argsOnly = true) FileToIdConverter lister,
                                                         @Local Map.Entry<Identifier, Resource> entry) {
        return LegacyDataFixes.upgrade(lister.prefix(), lister.fileToId(entry.getKey()), entry.getValue().sourcePackId(),
                original.call(reader));
    }
}
