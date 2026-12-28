package dev.createannealed.client.modern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the moving parts of our machines on Minecraft 26.x. The two ports of Create load and draw such models in
 * their own ways, so each platform brings its own drawer.
 */
public interface PartialDrawer {
    int UNTINTED = -1;

    /** @param color opaque ARGB, or {@link #UNTINTED} */
    void draw(Partial partial, PoseStack ms, SubmitNodeCollector out, BlockState state, int light, int color);

    void drawShaft(PoseStack ms, SubmitNodeCollector out, BlockState shaft, int light);

    /** The angle of the shaft in radians. */
    float shaftAngle(KineticBlockEntity machine, Direction.Axis axis);

    enum Partial {
        MOLTEN_SURFACE, BLOWPIPE, BUBBLE, MOLD_LEFT, MOLD_RIGHT;

        public final String path = "block/partial/" + name().toLowerCase(java.util.Locale.ROOT);
    }
}
