package dev.createannealed.registry;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import dev.createannealed.registry.Registrar.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What Create's Mechanical Arms can reach into. */
public final class ModArmPoints {
    public static final Entry<ArmInteractionPointType> CRUCIBLE = Registrar.add(
            //? if fly {
            /*com.zurrtum.create.api.registry.CreateRegistries.ARM_INTERACTION_POINT_TYPE.key(),
            *///?} else
            com.simibubi.create.api.registry.CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE.key(),
            "crucible_furnace", CrucibleType::new);

    /** The arm uses the crucible's inventory from above: material goes in, and only gathers come out. */
    private static final class CrucibleType extends ArmInteractionPointType {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.is(ModBlocks.CRUCIBLE.get());
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new ArmInteractionPoint(this, level, pos, state) {
                /** The rim. Any lower, and the arm would reach through the bricks. */
                @Override
                protected Vec3 getInteractionPositionVector() {
                    return Vec3.atLowerCornerOf(pos).add(0.5, 1, 0.5);
                }
            };
        }
    }

    static void init() {}

    private ModArmPoints() {}
}
