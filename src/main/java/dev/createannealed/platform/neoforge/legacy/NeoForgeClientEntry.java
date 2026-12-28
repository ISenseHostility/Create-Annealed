package dev.createannealed.platform.neoforge.legacy;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.legacy.BlowingMachineRenderer;
import dev.createannealed.client.legacy.CrucibleRenderer;
import dev.createannealed.client.GlassClient;
import dev.createannealed.client.legacy.ModPartials;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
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
        ModPartials.init();
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(NeoForgeClientEntry::setup));
        modBus.addListener(NeoForgeClientEntry::registerRenderers);
        modBus.addListener((RegisterColorHandlersEvent.Item event) ->
                event.register((stack, layer) -> layer == 0 ? GlassClient.tint(stack) : -1, GlassClient.hotItems()));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) ->
                GlassClient.addHeatTooltip(event.getItemStack(), event.getToolTip()));
    }

    private static void setup() {
        GlassClient.registerDescriptions();
        // Switches to a full-bright model while the glass glows.
        for (Item item : GlassClient.hotItems())
            ItemProperties.register(item, CreateAnnealed.id("glowing"), (stack, level, entity, seed) -> GlassClient.isGlowing(stack) ? 1 : 0);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.CRUCIBLE.get(), CrucibleRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BLOWING_MACHINE.get(), BlowingMachineRenderer::new);
    }
}
