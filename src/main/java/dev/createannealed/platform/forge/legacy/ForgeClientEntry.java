package dev.createannealed.platform.forge.legacy;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.legacy.BlowingMachineRenderer;
import dev.createannealed.client.legacy.CrucibleRenderer;
import dev.createannealed.client.GlassClient;
import dev.createannealed.client.legacy.ModPartials;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ForgeClientEntry {
    private ForgeClientEntry() {}

    public static void init(IEventBus modBus) {
        ModPartials.init();
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(ForgeClientEntry::setup));
        modBus.addListener(ForgeClientEntry::registerRenderers);
        modBus.addListener((RegisterColorHandlersEvent.Item event) ->
                event.register((stack, layer) -> layer == 0 ? GlassClient.tint(stack) : -1, GlassClient.hotItems()));
        MinecraftForge.EVENT_BUS.addListener((ItemTooltipEvent event) ->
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
