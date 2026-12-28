package dev.createannealed.platform.fabric.modern;

import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.client.AllBlockEntityBehaviours;
import com.zurrtum.create.client.api.goggles.IHaveGoggleInformation;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.audio.KineticAudioBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.tooltip.KineticTooltipBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.tooltip.TooltipBehaviour;
import com.zurrtum.create.foundation.blockEntity.SmartBlockEntity;
import dev.createannealed.blowing.BlowingMachineBlockEntity;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.network.chat.Component;

import java.util.List;

/** In Create Fly, goggle texts are client behaviours instead of something the block entity itself has. */
final class GoggleBehaviours {
    private GoggleBehaviours() {}

    static void register() {
        AllBlockEntityBehaviours.add(ModBlockEntities.CRUCIBLE.get(), be -> new Goggles<>(be, be::addToGoggleTooltip));
        AllBlockEntityBehaviours.add(ModBlockEntities.ANNEALING_TUNNEL.get(), be -> new Goggles<>(be, be::addToGoggleTooltip));
        AllBlockEntityBehaviours.add(ModBlockEntities.BLOWING_MACHINE.get(), Machine::new, KineticAudioBehaviour::new);
    }

    @FunctionalInterface
    private interface Text {
        boolean addTo(List<Component> tooltip, boolean sneaking);
    }

    private static final class Goggles<T extends SmartBlockEntity> extends TooltipBehaviour<T> implements IHaveGoggleInformation {
        private final Text text;

        private Goggles(T blockEntity, Text text) {
            super(blockEntity);
            this.text = text;
        }

        @Override
        public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
            return text.addTo(tooltip, sneaking);
        }
    }

    private static final class Machine extends KineticTooltipBehaviour<BlowingMachineBlockEntity> {
        private Machine(BlowingMachineBlockEntity machine) {
            super(machine);
        }

        @Override
        public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
            blockEntity.addToGoggleTooltip(tooltip, sneaking);
            super.addToGoggleTooltip(tooltip, sneaking);
            return true;
        }
    }
}
