package dev.createannealed.tunnel;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.createannealed.AnnealedLang;
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.item.BlownGlassItem;
import dev.createannealed.item.HeatData;
import dev.createannealed.item.HotGlassItem;
import dev.createannealed.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class AnnealingTunnelBlockEntity extends SmartBlockEntity
        /*? if !fly {*/implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation/*?}*/ {
    /**
     * Every tunnel scans on the same game ticks, so glass anywhere in a row of them is seen on each scan,
     * however fast the belt is.
     */
    private static final int SCAN_INTERVAL = 4;
    /** Slightly longer than the interval, so there is no gap between two scans. */
    private static final int SHIELD_TICKS = SCAN_INTERVAL + 1;
    private static final int SYNC_INTERVAL = 20;
    /** Just over half a block, so that glass between two tunnel blocks belongs to at least one of them. */
    private static final float REACH = 0.51f;

    public AnnealingTunnelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANNEALING_TUNNEL.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour/*? if fly {*//*<?>*//*?}*/> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide())
            return;
        long now = level.getGameTime();
        if (now % SCAN_INTERVAL != 0)
            return;
        TransportedItemStackHandlerBehaviour carrier = carrier();
        if (carrier == null)
            return;

        boolean[] touched = {false};
        carrier.handleCenteredProcessingOnAllItems(REACH, transported -> {
            GlassHeat heat = HotGlassItem.heatOf(transported.stack, now);
            if (heat == null)
                return TransportedResult.doNothing();
            if (heat.isSet() && heat.isSound() && transported.stack.getItem() instanceof BlownGlassItem blown)
                return finish(transported, blown);
            HeatData.set(transported.stack, heat.shielded(now, SHIELD_TICKS));
            touched[0] = true;
            return TransportedResult.doNothing();
        });
        if (touched[0])
            sync(carrier, now);
    }

    private TransportedResult finish(TransportedItemStack transported, BlownGlassItem blown) {
        TransportedItemStack output = transported.copy();
        output.stack = blown.finished(transported.stack.getCount());
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4f, 1.6f);
        return TransportedResult.convertTo(output);
    }

    /** The heat is changed in place, so the belt has to be told to save it, and now and then to send it. */
    private static void sync(TransportedItemStackHandlerBehaviour carrier, long now) {
        SmartBlockEntity owner = carrier.blockEntity;
        if (owner instanceof BeltBlockEntity belt && belt.getControllerBE() != null)
            owner = belt.getControllerBE();
        if (now % SYNC_INTERVAL == 0)
            owner.notifyUpdate();
        else
            owner.setChanged();
    }

    @Nullable
    private TransportedItemStackHandlerBehaviour carrier() {
        return BlockEntityBehaviour.get(level, worldPosition.below(), TransportedItemStackHandlerBehaviour.TYPE);
    }

    /*? if !fly {*/@Override/*?}*/
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        AnnealedLang.goggles(tooltip, 0, AnnealedLang.translate("goggles.tunnel"));
        TransportedItemStackHandlerBehaviour carrier = carrier();
        if (carrier == null) {
            AnnealedLang.goggles(tooltip, 1, AnnealedLang.translate("goggles.tunnel.no_belt").withStyle(ChatFormatting.RED));
            return true;
        }
        boolean[] found = {false};
        carrier.handleCenteredProcessingOnAllItems(REACH, transported -> {
            GlassHeat saved = HeatData.get(transported.stack);
            GlassHeat heat = saved != null ? saved.inTunnel(level.getGameTime()) : HotGlassItem.heatOf(transported.stack, level.getGameTime());
            if (heat != null) {
                AnnealedLang.line(tooltip, "goggles.temperature", AnnealedLang.temperature(heat.temperature()));
                AnnealedLang.line(tooltip, "goggles.stress", AnnealedLang.stress(heat));
                found[0] = true;
            }
            return TransportedResult.doNothing();
        });
        if (!found[0])
            AnnealedLang.goggles(tooltip, 1, AnnealedLang.translate("goggles.tunnel.empty").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }
}
