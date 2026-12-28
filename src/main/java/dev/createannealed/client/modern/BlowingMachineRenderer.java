package dev.createannealed.client.modern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import dev.createannealed.blowing.BlowOutcome;
import dev.createannealed.blowing.BlowingMachineBlock;
import dev.createannealed.blowing.BlowingMachineBlockEntity;
import dev.createannealed.client.modern.PartialDrawer.Partial;
import dev.createannealed.heat.GlassColor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Dips the blowpipe, inflates the bubble and closes the mold around it. */
public class BlowingMachineRenderer implements BlockEntityRenderer<BlowingMachineBlockEntity, BlowingMachineRenderer.State> {
    private static final float DIP = 6 / 16f;
    private static final float MOLD_TRAVEL = 3 / 16f;
    /** Height of the bubble's centre in its model, relative to the machine. */
    private static final float BUBBLE_CENTER = -6 / 16f;

    private final PartialDrawer drawer;

    public BlowingMachineRenderer(PartialDrawer drawer) {
        this.drawer = drawer;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BlowingMachineBlockEntity machine, State state, float partialTicks, Vec3 camera,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderState.extractBase(machine, state, breaking);
        state.machine = machine.getBlockState();
        Direction.Axis axis = ((BlowingMachineBlock) state.machine.getBlock()).getRotationAxis(state.machine);
        state.shaft = AllBlocks.SHAFT/*? if !fly {*/.get()/*?}*/.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
        state.shaftAngle = drawer.shaftAngle(machine, axis);

        float progress = machine.progress(partialTicks);
        // Down in the first quarter, up again in the last one.
        float dip = Mth.clamp(Math.min(progress, 1 - progress) * 4, 0, 1);
        state.dip = dip * dip * (3 - 2 * dip);
        state.hasMold = !machine.mold().isEmpty();

        boolean blown = progress > 0.2f && machine.lastOutcome() == BlowOutcome.BLOWN;
        state.bubble = blown ? Mth.lerp(Mth.clamp((progress - 0.2f) / 0.5f, 0, 1), 0.35f, 1) : 0;
        state.color = GlassColor.of(machine.lastTemperature());
    }

    @Override
    public void submit(State state, PoseStack ms, SubmitNodeCollector out, CameraRenderState camera) {
        ms.pushPose();
        ms.translate(0.5f, 0.5f, 0.5f);
        ms.mulPose((state.shaft.getValue(BlockStateProperties.AXIS) == Direction.Axis.X ? Axis.XP : Axis.ZP).rotation(state.shaftAngle));
        ms.translate(-0.5f, -0.5f, -0.5f);
        drawer.drawShaft(ms, out, state.shaft, state.lightCoords);
        ms.popPose();

        ms.pushPose();
        ms.translate(0.5f, 0.5f, 0.5f);
        ms.mulPose(Axis.YP.rotationDegrees(horizontalAngle(state.machine.getValue(BlowingMachineBlock.HORIZONTAL_FACING))));
        ms.translate(-0.5f, -0.5f, -0.5f);

        part(Partial.BLOWPIPE, 0, -state.dip * DIP, state, ms, out);
        if (state.hasMold) {
            float open = (1 - state.dip) * MOLD_TRAVEL;
            part(Partial.MOLD_LEFT, -open, 0, state, ms, out);
            part(Partial.MOLD_RIGHT, open, 0, state, ms, out);
        }
        if (state.bubble > 0) {
            ms.translate(0.5f, BUBBLE_CENTER - state.dip * DIP, 0.5f);
            ms.scale(state.bubble, state.bubble, state.bubble);
            ms.translate(-0.5f, -BUBBLE_CENTER, -0.5f);
            drawer.draw(Partial.BUBBLE, ms, out, state.machine, LightCoordsUtil.FULL_BRIGHT, state.color);
        }
        ms.popPose();
    }

    private void part(Partial partial, float x, float y, State state, PoseStack ms, SubmitNodeCollector out) {
        ms.pushPose();
        ms.translate(x, y, 0);
        drawer.draw(partial, ms, out, state.machine, state.lightCoords, PartialDrawer.UNTINTED);
        ms.popPose();
    }

    /** The same turn that Create uses for partial models: south is 0, east is 90. */
    private static float horizontalAngle(Direction facing) {
        float angle = facing.toYRot();
        return facing.getAxis() == Direction.Axis.X ? -angle : angle;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public static class State extends BlockEntityRenderState {
        private BlockState machine;
        private BlockState shaft;
        private float shaftAngle;
        private float dip;
        private boolean hasMold;
        private float bubble;
        private int color;
    }
}
