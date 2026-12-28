package dev.createannealed.platform.neoforge.modern;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.GlassClient;
import dev.createannealed.client.modern.BlowingMachineRenderer;
import dev.createannealed.client.modern.CrucibleRenderer;
import dev.createannealed.client.modern.HeatTint;
import dev.createannealed.registry.ModBlockEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = CreateAnnealed.ID, dist = Dist.CLIENT)
public class NeoForgeClientEntry {
    public NeoForgeClientEntry(IEventBus modBus) {
        StandaloneDrawer drawer = new StandaloneDrawer();
        modBus.addListener(drawer::register);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(ModBlockEntities.CRUCIBLE.get(), context -> new CrucibleRenderer(drawer));
            event.registerBlockEntityRenderer(ModBlockEntities.BLOWING_MACHINE.get(), context -> new BlowingMachineRenderer(drawer));
        });
        modBus.addListener((RegisterColorHandlersEvent.ItemTintSources event) ->
                event.register(CreateAnnealed.id("glass_heat"), HeatTint.CODEC));
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(GlassClient::registerDescriptions));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) ->
                GlassClient.addHeatTooltip(event.getItemStack(), event.getToolTip()));
    }
}
