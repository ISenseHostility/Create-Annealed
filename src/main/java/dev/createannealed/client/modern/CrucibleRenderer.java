package dev.createannealed.client.modern;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.createannealed.crucible.CrucibleBlockEntity;
import dev.createannealed.heat.GlassColor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws the pool of molten glass. */
public class CrucibleRenderer implements BlockEntityRenderer<CrucibleBlockEntity, CrucibleRenderer.State> {
    private static final float FLOOR = 4.5f / 16;
    private static final float DEPTH = 9.5f / 16;

    private final PartialDrawer drawer;

    public CrucibleRenderer(PartialDrawer drawer) {
        this.drawer = drawer;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CrucibleBlockEntity crucible, State state, float partialTicks, Vec3 camera,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderState.extractBase(crucible, state, breaking);
        state.crucible = crucible.getBlockState();
        state.fill = crucible.fill();
        state.color = GlassColor.of(crucible.temperature());
    }

    @Override
    public void submit(State state, PoseStack ms, SubmitNodeCollector out, CameraRenderState camera) {
        if (state.fill <= 0)
            return;
        ms.pushPose();
        ms.translate(0, FLOOR + DEPTH * state.fill, 0);
        drawer.draw(PartialDrawer.Partial.MOLTEN_SURFACE, ms, out, state.crucible, LightCoordsUtil.FULL_BRIGHT, state.color);
        ms.popPose();
    }

    public static class State extends BlockEntityRenderState {
        private BlockState crucible;
        private float fill;
        private int color;
    }
}
