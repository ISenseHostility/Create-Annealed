package dev.createannealed.client.legacy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.createannealed.blowing.BlowOutcome;
import dev.createannealed.blowing.BlowingMachineBlock;
import dev.createannealed.blowing.BlowingMachineBlockEntity;
import dev.createannealed.heat.GlassColor;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/** Dips the blowpipe, inflates the bubble and closes the mold around it. */
public class BlowingMachineRenderer extends KineticBlockEntityRenderer<BlowingMachineBlockEntity> {
    private static final float DIP = 6 / 16f;
    private static final float MOLD_TRAVEL = 3 / 16f;
    /** Height of the bubble's centre in its model, relative to the machine. */
    private static final float BUBBLE_CENTER = -6 / 16f;

    public BlowingMachineRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(BlowingMachineBlockEntity machine, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = machine.getBlockState();
        Direction facing = state.getValue(BlowingMachineBlock.HORIZONTAL_FACING);
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());

        // Drawn here and not by the parent, which leaves it to Flywheel. This machine has no Flywheel visual.
        renderRotatingKineticBlock(machine, shaft(getRotationAxisOf(machine)), ms, solid, light);

        float progress = machine.progress(partialTicks);
        // Down in the first quarter, up again in the last one.
        float dip = Mth.clamp(Math.min(progress, 1 - progress) * 4, 0, 1);
        dip = dip * dip * (3 - 2 * dip);
        partial(ModPartials.BLOWPIPE, state, facing, 0, -dip * DIP, ms, solid, light);

        if (!machine.mold().isEmpty()) {
            float open = (1 - dip) * MOLD_TRAVEL;
            partial(ModPartials.MOLD_LEFT, state, facing, -open, 0, ms, solid, light);
            partial(ModPartials.MOLD_RIGHT, state, facing, open, 0, ms, solid, light);
        }

        if (progress > 0.2f && machine.lastOutcome() == BlowOutcome.BLOWN) {
            float inflated = Mth.clamp((progress - 0.2f) / 0.5f, 0, 1);
            float size = Mth.lerp(inflated, 0.35f, 1);
            local(ModPartials.BUBBLE, state, facing)
                    .translate(0.5f, BUBBLE_CENTER - dip * DIP, 0.5f)
                    .scale(size)
                    .translate(-0.5f, -BUBBLE_CENTER, -0.5f)
                    .color(GlassColor.of(machine.lastTemperature()))
                    .light(LightTexture.FULL_BRIGHT)
                    .disableDiffuse()
                    .renderInto(ms, solid);
        }
    }

    private static void partial(PartialModel model, BlockState state, Direction facing, float x, float y,
                                PoseStack ms, VertexConsumer buffer, int light) {
        local(model, state, facing)
                .translate(x, y, 0)
                .light(light)
                .renderInto(ms, buffer);
    }

    /**
     * Turns the model at draw time, so that moves applied afterwards follow the machine's own axes.
     * {@code partialFacing} bakes the turn in, and the mold halves would then move along the world's axes.
     */
    private static SuperByteBuffer local(PartialModel model, BlockState state, Direction facing) {
        return CachedBuffers.partial(model, state)
                .rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing)), Direction.UP);
    }

    @Override
    public boolean shouldRenderOffScreen(BlowingMachineBlockEntity machine) {
        return true;
    }
}
