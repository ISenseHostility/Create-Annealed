package dev.createannealed.platform.fabric.legacy;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.GlassClient;
import dev.createannealed.client.legacy.BlowingMachineRenderer;
import dev.createannealed.client.legacy.CrucibleRenderer;
import dev.createannealed.client.legacy.ModPartials;
import dev.createannealed.registry.ModBlockEntities;
import dev.createannealed.registry.ModBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;

public class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModPartials.init();
        GlassClient.registerDescriptions();
        BlockEntityRenderers.register(ModBlockEntities.CRUCIBLE.get(), CrucibleRenderer::new);
        BlockEntityRenderers.register(ModBlockEntities.BLOWING_MACHINE.get(), BlowingMachineRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GLOBE_LANTERN.get(), RenderType.translucent());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GLASS_BRICKS.get(), RenderType.translucent());

        ColorProviderRegistry.ITEM.register((stack, layer) -> layer == 0 ? GlassClient.tint(stack) : -1, GlassClient.hotItems());
        for (Item item : GlassClient.hotItems())
            ItemProperties.register(item, CreateAnnealed.id("glowing"), (stack, level, entity, seed) -> GlassClient.isGlowing(stack) ? 1 : 0);

        //? if >=1.21 {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> GlassClient.addHeatTooltip(stack, lines));
        //?} else {
        /*ItemTooltipCallback.EVENT.register((stack, context, lines) -> GlassClient.addHeatTooltip(stack, lines));
        *///?}
    }
}
