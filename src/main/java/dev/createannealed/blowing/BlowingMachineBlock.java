package dev.createannealed.blowing;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.createannealed.item.MoldItem;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sits two blocks above a belt or depot, like a Mechanical Press, and blows passing gathers into a mold. */
public class BlowingMachineBlock extends HorizontalKineticBlock implements IBE<BlowingMachineBlockEntity> {
    private static final VoxelShape SHAPE = box(0, 2, 0, 16, 16, 16);

    public BlowingMachineBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction preferred = getPreferredHorizontalFacing(context);
        return preferred != null
                ? defaultBlockState().setValue(HORIZONTAL_FACING, preferred)
                : super.getStateForPlacement(context);
    }

    /** A mold swaps with the one inside, an empty hand takes it out. */
    private static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!(level.getBlockEntity(pos) instanceof BlowingMachineBlockEntity machine))
            return false;
        ItemStack held = player.getItemInHand(hand);
        boolean mold = held.getItem() instanceof MoldItem;
        if (!mold && (!held.isEmpty() || hand != InteractionHand.MAIN_HAND || machine.mold().isEmpty()))
            return false;
        if (level.isClientSide())
            return true;
        ItemStack previous = machine.swapMold(mold ? held.copyWithCount(1) : ItemStack.EMPTY);
        if (mold && !player.getAbilities().instabuild)
            held.shrink(1);
        if (!previous.isEmpty())
            player.getInventory().placeItemBackInInventory(previous/*? if >=26.3 {*//*, net.minecraft.util.Prediction.SERVER_ONLY*//*?}*/);
        return true;
    }

    //? if >=1.21.2 {
    /*@Override
    public InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                       InteractionHand hand, BlockHitResult hit) {
        return use(level, pos, player, hand) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }
    *///?} elif >=1.21 {
    @Override
    public net.minecraft.world.ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                                               InteractionHand hand, BlockHitResult hit) {
        return use(level, pos, player, hand) ? net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide())
                : net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return use(level, pos, player, hand) ? InteractionResult.sidedSuccess(level.isClientSide()) : InteractionResult.PASS;
    }
    *///?}

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isPathfindable(BlockState state, /*? if <1.21 {*//*BlockGetter level, BlockPos pos, *//*?}*/PathComputationType type) {
        return false;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos/*? if >=1.21.9 {*//*, Direction side*//*?}*/) {
        return level.getBlockEntity(pos) instanceof BlowingMachineBlockEntity machine ? machine.comparatorSignal() : 0;
    }

    @Override
    public Class<BlowingMachineBlockEntity> getBlockEntityClass() {
        return BlowingMachineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BlowingMachineBlockEntity> getBlockEntityType() {
        return ModBlockEntities.BLOWING_MACHINE.get();
    }
}
