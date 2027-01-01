// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.supermartijn642.fusion.integration.iris.IrisPBRTextureCreationHandler;
import net.irisshaders.iris.pbr.texture.PBRType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

/** Fusion 1.3.18 shares one set across both passes of Iris's atlas loader. */
@Mixin(IrisPBRTextureCreationHandler.class)
abstract class FusionPbrMixin {
    @WrapOperation(method = "createPBRTexture", at = @At(value = "INVOKE",
            target = "Ljava/util/Set;add(Ljava/lang/Object;)Z"))
    private static boolean gtoceum$visitEachMap(Set<?> visited, Object key, Operation<Boolean> add,
                                                  @Local(argsOnly = true) PBRType type) {
        // Deduplicate the pieces of one sheet using the map's actual ID.
        // Processing glass_n must still leave glass_s available to Iris.
        var id = (Identifier) key;
        return add.call(visited, id.withPath(type.appendSuffix(id.getPath())));
    }
}
