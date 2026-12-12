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
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.io.Reader;
import java.util.List;
import java.util.Map;

@Mixin(TagLoader.class)
abstract class TagLoaderMixin {
    @Shadow
    @Final
    private String directory;

    @WrapOperation(
            method = "load",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/StrictJsonParser;parse(Ljava/io/Reader;)Lcom/google/gson/JsonElement;")
    )
    private JsonElement gtoceum$upgradeLegacyTags(Reader reader, Operation<JsonElement> original,
                                                 @Local FileToIdConverter lister,
                                                 @Local Map.Entry<Identifier, List<Resource>> entry,
                                                 @Local Resource resource) {
        return LegacyDataFixes.upgrade(directory, lister.fileToId(entry.getKey()), resource.sourcePackId(),
                original.call(reader));
    }
}
