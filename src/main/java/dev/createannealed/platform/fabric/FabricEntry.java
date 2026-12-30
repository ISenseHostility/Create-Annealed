package dev.createannealed.platform.fabric;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.registry.Registrar;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
//? if !fly {
import dev.createannealed.platform.TuningConfig;
//? if >=1.21 {
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents;
import net.neoforged.fml.config.ModConfig;
//?} else {
/*import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import fuzs.forgeconfigapiport.api.config.v2.ModConfigEvents;
import net.minecraftforge.fml.config.ModConfig;
*///?}
//?}

public class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        for (ResourceKey<?> key : Registrar.collect())
            registerAll(key);
        CreateAnnealed.setup();
        //? if fly {
        /*if (CreateAnnealed.HAS_TESTS)
            dev.createannealed.gametest.modern.GlassTestFunctions.register(net.minecraft.core.registries.Registries.TEST_FUNCTION,
                    (name, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, CreateAnnealed.id(name), test));
        *///?}

        //? if fly {
        /*dev.createannealed.platform.fabric.modern.FabricTuningFile.load();
        dev.createannealed.platform.fabric.modern.FabricTuningSync.init();
        *///?} elif >=1.21 {
        NeoForgeConfigRegistry.INSTANCE.register(CreateAnnealed.ID, ModConfig.Type.SERVER, TuningConfig.SPEC);
        NeoForgeModConfigEvents.loading(CreateAnnealed.ID).register(config -> TuningConfig.refresh(config.getSpec()));
        NeoForgeModConfigEvents.reloading(CreateAnnealed.ID).register(config -> TuningConfig.refresh(config.getSpec()));
        //?} else {
        /*ForgeConfigRegistry.INSTANCE.register(CreateAnnealed.ID, ModConfig.Type.SERVER, TuningConfig.SPEC);
        ModConfigEvents.loading(CreateAnnealed.ID).register(config -> TuningConfig.refresh(config.getSpec()));
        ModConfigEvents.reloading(CreateAnnealed.ID).register(config -> TuningConfig.refresh(config.getSpec()));
        *///?}
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerAll(ResourceKey<?> key) {
        Registry registry = BuiltInRegistries.REGISTRY./*? if >=1.21.2 {*//*getValueOrThrow*//*?} else {*/getOrThrow/*?}*/((ResourceKey) key);
        Registrar.register(key, (id, value) -> Registry.register(registry, id, value));
    }
}
