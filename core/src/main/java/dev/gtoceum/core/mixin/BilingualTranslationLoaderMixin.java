// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.ComponentSerialization;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.io.Reader;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

@Pseudo
@Mixin(targets = "pageqwq.bilingualtooltips.NeoForgeTranslationLoader", remap = false)
abstract class BilingualTranslationLoaderMixin {
    @WrapOperation(
            method = "readLanguage",
            at = @At(value = "INVOKE",
                    target = "Lcom/google/gson/Gson;fromJson(Ljava/io/Reader;Ljava/lang/reflect/Type;)Ljava/lang/Object;"),
            require = 0
    )
    private static Object gtoceum$readTranslations(Gson gson, Reader reader, Type mapType, Operation<Object> original) {
        // Minecraft reads language files as JSON objects, where the last duplicate key wins.
        JsonObject entries = gson.fromJson(reader, JsonObject.class);
        if (entries == null) {
            return Map.of();
        }
        Map<String, String> translations = new HashMap<>();
        entries.entrySet().forEach(entry -> {
            var value = entry.getValue();
            String text = value.isJsonPrimitive()
                    ? value.getAsString()
                    : ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, value)
                            .getOrThrow(message -> new JsonParseException("Invalid translation for " + entry.getKey() + ": " + message))
                            .getString();
            translations.put(entry.getKey(), text);
        });
        return translations;
    }
}
