package dev.gtoceum.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class PortSmokeTest {
    private PortSmokeTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "core_loaded"), helper -> {
                helper.assertTrue(ModList.get().isLoaded(GtoceumCore.ID), "GTOCEuM Core must load");
                helper.succeed();
            })
        );
    }
}
