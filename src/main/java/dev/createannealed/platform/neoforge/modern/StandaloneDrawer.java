package dev.createannealed.platform.neoforge.modern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.createannealed.CreateAnnealed;
import dev.createannealed.client.modern.PartialDrawer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draws through NeoForge's standalone models, as Create: Adapted does for its own machines. */
public final class StandaloneDrawer implements PartialDrawer {
    private final Map<Partial, StandaloneModelKey<BlockStateModelPart>> keys = new EnumMap<>(Partial.class);

    public StandaloneDrawer() {
        for (Partial partial : Partial.values())
            keys.put(partial, new StandaloneModelKey<>(() -> CreateAnnealed.ID + ":" + partial.path));
    }

    public void register(ModelEvent.RegisterStandalone event) {
        keys.forEach((partial, key) ->
                event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(CreateAnnealed.id(partial.path))));
    }

    @Override
    public void draw(Partial partial, PoseStack ms, SubmitNodeCollector out, BlockState state, int light, int color) {
        BlockStateModelPart model = Minecraft.getInstance().getModelManager().getStandaloneModel(keys.get(partial));
        if (model != null)
            submit(List.of(model), ms, out, light, color == UNTINTED ? BlockModelRenderState.EMPTY_TINTS : new int[]{color});
    }

    @Override
    public void drawShaft(PoseStack ms, SubmitNodeCollector out, BlockState shaft, int light) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(shaft).collectParts(RandomSource.create(42), parts);
        submit(parts, ms, out, light, BlockModelRenderState.EMPTY_TINTS);
    }

    private static void submit(List<BlockStateModelPart> parts, PoseStack ms, SubmitNodeCollector out, int light, int[] tints) {
        out.submitBlockModel(ms, RenderTypes.cutoutMovingBlock(), parts, tints, light, OverlayTexture.NO_OVERLAY, 0);
    }

    @Override
    public float shaftAngle(KineticBlockEntity machine, Direction.Axis axis) {
        return KineticBlockEntityRenderer.getAngleForBe(machine, machine.getBlockPos(), axis);
    }
}
