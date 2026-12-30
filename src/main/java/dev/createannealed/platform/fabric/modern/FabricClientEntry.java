package dev.createannealed.platform.fabric.modern;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.GlassClient;
import dev.createannealed.client.modern.BlowingMachineRenderer;
import dev.createannealed.client.modern.CrucibleRenderer;
import dev.createannealed.client.modern.HeatTint;
import dev.createannealed.client.modern.PartialDrawer;
import dev.createannealed.registry.ModBlockEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PartialDrawer drawer = new FlyDrawer();
        BlockEntityRenderers.register(ModBlockEntities.CRUCIBLE.get(), context -> new CrucibleRenderer(drawer));
        BlockEntityRenderers.register(ModBlockEntities.BLOWING_MACHINE.get(), context -> new BlowingMachineRenderer(drawer));
        ItemTintSources.ID_MAPPER.put(CreateAnnealed.id("glass_heat"), HeatTint.CODEC);

        FabricTuningReceiver.init();
        GoggleBehaviours.register();
        GlassClient.registerDescriptions();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> GlassClient.addHeatTooltip(stack, lines));
    }
}
