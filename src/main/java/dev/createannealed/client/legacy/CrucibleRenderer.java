package dev.createannealed.client.legacy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.createannealed.crucible.CrucibleBlockEntity;
import dev.createannealed.heat.GlassColor;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Draws the pool of molten glass. */
public class CrucibleRenderer extends SafeBlockEntityRenderer<CrucibleBlockEntity> {
    private static final float FLOOR = 4.5f / 16;
    private static final float DEPTH = 9.5f / 16;

    public CrucibleRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(CrucibleBlockEntity crucible, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        if (crucible.fill() <= 0)
            return;
        CachedBuffers.partial(ModPartials.MOLTEN_SURFACE, crucible.getBlockState())
                .translate(0, FLOOR + DEPTH * crucible.fill(), 0)
                .color(GlassColor.of(crucible.temperature()))
                .light(LightTexture.FULL_BRIGHT)
                .disableDiffuse()
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
    }
}
