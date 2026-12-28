package dev.createannealed.platform.forge;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.platform.forge.legacy.ForgeClientEntry;
import dev.createannealed.platform.TuningConfig;
import dev.createannealed.registry.Registrar;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(CreateAnnealed.ID)
public class ForgeEntry {
    public ForgeEntry() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        Registrar.collect();
        modBus.addListener(ForgeEntry::register);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(CreateAnnealed::setup));

        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, TuningConfig.SPEC);
        modBus.addListener((ModConfigEvent.Loading event) -> TuningConfig.refresh(event.getConfig().getSpec()));
        modBus.addListener((ModConfigEvent.Reloading event) -> TuningConfig.refresh(event.getConfig().getSpec()));

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ForgeClientEntry.init(modBus));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(RegisterEvent event) {
        Registrar.register(event.getRegistryKey(), (id, value) ->
                event.register((net.minecraft.resources.ResourceKey) event.getRegistryKey(), id, () -> value));
    }
}
