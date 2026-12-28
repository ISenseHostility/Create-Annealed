package dev.createannealed.platform.fabric.modern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.catnip.render.SuperByteBuffer;
import com.zurrtum.create.client.content.kinetics.base.KineticBlockEntityRenderer;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.modern.PartialDrawer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;
import java.util.Map;

/** Draws through Create Fly's own buffers. */
public final class FlyDrawer implements PartialDrawer {
    private final Map<Partial, PartialModel> models = new EnumMap<>(Partial.class);

    /** Has to happen before models are baked, that is while the game starts. */
    public FlyDrawer() {
        for (Partial partial : Partial.values())
            models.put(partial, PartialModel.of(CreateAnnealed.id(partial.path)));
    }

    @Override
    public void draw(Partial partial, PoseStack ms, SubmitNodeCollector out, BlockState state, int light, int color) {
        SuperByteBuffer buffer = CachedBuffers.partial(models.get(partial), state).light(light);
        if (color != UNTINTED)
            buffer.color(color).disableDiffuse();
        buffer.submit(ms, out);
    }

    @Override
    public void drawShaft(PoseStack ms, SubmitNodeCollector out, BlockState shaft, int light) {
        CachedBuffers.block(KineticBlockEntityRenderer.KINETIC_BLOCK, shaft).light(light).submit(ms, out);
    }

    @Override
    public float shaftAngle(KineticBlockEntity machine, Direction.Axis axis) {
        return KineticBlockEntityRenderer.getAngleForBe(machine, machine.getBlockPos(), axis);
    }
}
