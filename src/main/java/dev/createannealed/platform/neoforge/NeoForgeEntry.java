package dev.createannealed.platform.neoforge;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.platform.TuningConfig;
import dev.createannealed.registry.ModBlockEntities;
import dev.createannealed.registry.Registrar;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(CreateAnnealed.ID)
public class NeoForgeEntry {
    public NeoForgeEntry(IEventBus modBus, ModContainer container) {
        Registrar.collect();
        modBus.addListener(NeoForgeEntry::register);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(CreateAnnealed::setup));
        modBus.addListener(NeoForgeEntry::registerCapabilities);

        container.registerConfig(ModConfig.Type.SERVER, TuningConfig.SPEC);
        modBus.addListener((ModConfigEvent.Loading event) -> TuningConfig.refresh(event.getConfig().getSpec()));
        modBus.addListener((ModConfigEvent.Reloading event) -> TuningConfig.refresh(event.getConfig().getSpec()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(RegisterEvent event) {
        Registrar.register(event.getRegistryKey(), (id, value) ->
                event.register((net.minecraft.resources.ResourceKey) event.getRegistryKey(), id, () -> value));
        //? if >=1.21.5 {
        /*if (CreateAnnealed.HAS_TESTS)
            dev.createannealed.gametest.modern.GlassTestFunctions.register(event.getRegistryKey(), (name, test) ->
                    event.register(net.minecraft.core.registries.Registries.TEST_FUNCTION, CreateAnnealed.id(name), () -> test));
        *///?}
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        //? if <1.21.9 {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CRUCIBLE.get(),
                (crucible, side) -> new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(crucible, side));
        //?} else {
        /*event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CRUCIBLE.get(),
                (crucible, side) -> new net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper(crucible, side));
        *///?}
    }
}
