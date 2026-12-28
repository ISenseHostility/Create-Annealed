package dev.createannealed.tunnel;

import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Placed on top of a belt. Glass inside crosses the strain range slowly enough to stay free of stress. */
public class AnnealingTunnelBlock extends Block implements IBE<AnnealingTunnelBlockEntity> {
    public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    private static final VoxelShape ALONG_Z =
            Shapes.or(box(0, -3, 0, 2, 16, 16), box(14, -3, 0, 16, 16, 16), box(2, 12, 0, 14, 16, 16));
    private static final VoxelShape ALONG_X =
            Shapes.or(box(0, -3, 0, 16, 16, 2), box(0, -3, 14, 16, 16, 16), box(0, 12, 2, 16, 16, 14));

    public AnnealingTunnelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        Axis axis = below.getBlock() instanceof BeltBlock
                ? below.getValue(BeltBlock.HORIZONTAL_FACING).getAxis()
                : context.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(AXIS, axis);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? state.setValue(AXIS, state.getValue(AXIS) == Axis.X ? Axis.Z : Axis.X) : state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Axis.Z ? ALONG_Z : ALONG_X;
    }

    @Override
    public boolean isPathfindable(BlockState state, /*? if <1.21 {*//*BlockGetter level, BlockPos pos, *//*?}*/PathComputationType type) {
        return false;
    }

    @Override
    public Class<AnnealingTunnelBlockEntity> getBlockEntityClass() {
        return AnnealingTunnelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AnnealingTunnelBlockEntity> getBlockEntityType() {
        return ModBlockEntities.ANNEALING_TUNNEL.get();
    }
}
