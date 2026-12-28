package dev.createannealed.registry;

import dev.createannealed.blowing.BlowingMachineBlockEntity;
import dev.createannealed.crucible.CrucibleBlockEntity;
import dev.createannealed.registry.Registrar.Entry;
import dev.createannealed.tunnel.AnnealingTunnelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.BiFunction;
import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final Entry<BlockEntityType<CrucibleBlockEntity>> CRUCIBLE =
            type("crucible_furnace", CrucibleBlockEntity::new, ModBlocks.CRUCIBLE);
    public static final Entry<BlockEntityType<BlowingMachineBlockEntity>> BLOWING_MACHINE =
            type("blowing_machine", BlowingMachineBlockEntity::new, ModBlocks.BLOWING_MACHINE);
    public static final Entry<BlockEntityType<AnnealingTunnelBlockEntity>> ANNEALING_TUNNEL =
            type("annealing_tunnel", AnnealingTunnelBlockEntity::new, ModBlocks.ANNEALING_TUNNEL);

    private static <T extends BlockEntity> Entry<BlockEntityType<T>> type(String name, BiFunction<BlockPos, BlockState, T> factory,
                                                                          Supplier<? extends Block> block) {
        return Registrar.add(Registries.BLOCK_ENTITY_TYPE, name, () ->
                //? if <1.21.2 {
                BlockEntityType.Builder.of(factory::apply, block.get()).build(null));
                //?} elif fabric {
                /*net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(factory::apply, block.get()).build());
                *///?} else {
                /*new BlockEntityType<>(factory::apply, java.util.Set.of(block.get())));
                *///?}
    }

    static void init() {}

    private ModBlockEntities() {}
}
