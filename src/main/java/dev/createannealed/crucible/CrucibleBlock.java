package dev.createannealed.crucible;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.block.IBE;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Melts sand and cullet over a Blaze Burner and hands out hot gathers. */
public class CrucibleBlock extends Block implements IBE<CrucibleBlockEntity> {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Shapes.join(Shapes.block(), box(3, 4, 3, 13, 16, 13), BooleanOp.ONLY_FIRST);

    public CrucibleBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    /** Material goes in, and any other click takes out a gather. */
    private static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible))
            return false;
        ItemStack held = player.getItemInHand(hand);
        if (CrucibleBlockEntity.unitsOf(held) > 0) {
            if (!level.isClientSide()) {
                ItemStack left = crucible.addMaterial(held);
                if (!player.getAbilities().instabuild)
                    player.setItemInHand(hand, left);
            }
            return true;
        }
        // Clicks with an arm in hand pick what it works with. Only the client knows that, so the server has to stay out of it
        if (held.is(AllBlocks.MECHANICAL_ARM.asItem()))
            return false;
        if (hand != InteractionHand.MAIN_HAND || crucible.gathers() == 0)
            return false;
        if (level.isClientSide())
            return true;
        ItemStack gather = crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1);
        if (gather.isEmpty())
            return false;
        player.getInventory().placeItemBackInInventory(gather/*? if >=26.3 {*//*, net.minecraft.util.Prediction.SERVER_ONLY*//*?}*/);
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

    //? if <1.21.5 {
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        IBE.onRemove(state, level, pos, newState);
    }
    //?}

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
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos/*? if >=1.21.9 {*//*, net.minecraft.core.Direction side*//*?}*/) {
        return level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible ? crucible.comparatorSignal() : 0;
    }

    @Override
    public Class<CrucibleBlockEntity> getBlockEntityClass() {
        return CrucibleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CrucibleBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CRUCIBLE.get();
    }
}
