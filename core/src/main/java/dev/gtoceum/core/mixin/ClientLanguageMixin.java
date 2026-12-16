// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.DeprecatedTranslationsInfo;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    @WrapOperation(
            method = "appendFrom(Ljava/lang/String;Ljava/util/List;Ljava/util/Map;Ljava/util/Map;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;open()Ljava/io/InputStream;")
    )
    private static InputStream gtoceum$readLanguageJson(Resource resource, Operation<InputStream> original,
                                                                  @Local(argsOnly = true) String language) throws IOException {
        // This no-fonts release still prepends private-use icons from its omitted font to enchantment names.
        if (resource.sourcePackId().equals("file/CozyUI+_v1.11_no-fonts.zip")) {
            return new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8));
        }
        InputStream input = original.call(resource);
        if (!resource.sourcePackId().equals("mod/elevatorid") || !(language.equals("cs_cz") || language.equals("en_gb"))) {
            return input;
        }
        try (input) {
            byte[] bytes = input.readAllBytes();
            String text = new String(bytes, StandardCharsets.UTF_8).stripTrailing();
            String lastLine = text.substring(text.lastIndexOf('\n') + 1).strip();
            if (lastLine.startsWith("\"tag.item.elevatorid.elevators\": \"") && lastLine.endsWith("\"")) {
                return new ByteArrayInputStream((text + "\n}\n").getBytes(StandardCharsets.UTF_8));
            }
            return new ByteArrayInputStream(bytes);
        }
    }

    @WrapOperation(
            method = "loadFrom",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/locale/DeprecatedTranslationsInfo;applyToMap(Ljava/util/Map;)V")
    )
    private static void gtoceum$keepCurrentTranslationKeys(DeprecatedTranslationsInfo info, Map<String, String> translations,
                                                           Operation<Void> original) {
        Map<String, String> renames = new HashMap<>(info.renamed());
        for (String oldKey : Set.of("debug.profiling.start.rebindable", "gamerule.lavaSourceConversion")) {
            // An absent old spelling should leave the existing current translation alone.
            if (!translations.containsKey(oldKey)) {
                renames.remove(oldKey);
            }
        }
        original.call(new DeprecatedTranslationsInfo(info.removed(), renames), translations);
    }
}
