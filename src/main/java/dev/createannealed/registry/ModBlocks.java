package dev.createannealed.registry;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.blowing.BlowingMachineBlock;
import dev.createannealed.crucible.CrucibleBlock;
import dev.createannealed.registry.Registrar.Entry;
import dev.createannealed.tunnel.AnnealingTunnelBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Function;
import java.util.function.UnaryOperator;

public final class ModBlocks {
    public static final Entry<CrucibleBlock> CRUCIBLE = block("crucible_furnace", CrucibleBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(3, 6).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE_BRICKS).noOcclusion()
                    .lightLevel(s -> s.getValue(CrucibleBlock.LIT) ? 12 : 0));

    public static final Entry<BlowingMachineBlock> BLOWING_MACHINE = block("blowing_machine", BlowingMachineBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(3, 6).requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER).noOcclusion());

    public static final Entry<AnnealingTunnelBlock> ANNEALING_TUNNEL = block("annealing_tunnel", AnnealingTunnelBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).strength(2, 6).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE_BRICKS).noOcclusion().lightLevel(s -> 5));

    public static final Entry<LanternBlock> GLOBE_LANTERN = block("globe_lantern", LanternBlock::new,
            p -> p.mapColor(MapColor.METAL).forceSolidOn().strength(1.5f).sound(SoundType.LANTERN).noOcclusion()
                    .lightLevel(s -> 15).pushReaction(PushReaction.DESTROY));

    private static <T extends Block> Entry<T> block(String name, Function<Properties, T> factory, UnaryOperator<Properties> properties) {
        return Registrar.add(Registries.BLOCK, name, () -> {
            Properties p = Properties.of();
            //? if >=1.21.2
            /*p = p.setId(ResourceKey.create(Registries.BLOCK, CreateAnnealed.id(name)));*/
            return factory.apply(properties.apply(p));
        });
    }

    static void init() {}

    private ModBlocks() {}
}
