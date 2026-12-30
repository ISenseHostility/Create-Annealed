package dev.createannealed.blowing;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.createannealed.AnnealedLang;
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.item.GlassGatherItem;
import dev.createannealed.item.HotGlassItem;
import dev.createannealed.item.MoldItem;
import dev.createannealed.registry.ModBlockEntities;
import dev.createannealed.registry.ModItems;
import dev.createannealed.util.SaveData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BlowingMachineBlockEntity extends KineticBlockEntity {
    private static final int SLOWEST_CYCLE = 40;
    private static final int FASTEST_CYCLE = 10;
    /** Give up if the glass was taken away mid-cycle. */
    private static final int ABANDON_AFTER = 10;

    private ItemStack mold = ItemStack.EMPTY;

    private boolean running;
    private int ticks;
    private int duration = SLOWEST_CYCLE;

    // The latest gather, kept for the goggle readout so the line can be tuned.
    @Nullable
    private BlowOutcome lastOutcome;
    private float lastTemperature;
    private WallThickness lastWall = WallThickness.NORMAL;

    public BlowingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLOWING_MACHINE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour/*? if fly {*//*<?>*//*?}*/> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new BeltProcessingBehaviour(this)
                .whenItemEnters(this::onItemEnters)
                .whileItemHeld(this::whileItemHeld));
    }

    public ItemStack mold() {
        return mold;
    }

    public ItemStack swapMold(ItemStack newMold) {
        ItemStack previous = mold;
        mold = newMold;
        level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON/*? if >=1.21 {*/.value()/*?}*/, SoundSource.BLOCKS, 0.6f, 1.2f);
        notifyUpdate();
        return previous;
    }

    @Nullable
    public BlowOutcome lastOutcome() {
        return lastOutcome;
    }

    /** How the last gather arrived, or 0 before the first one. */
    public int comparatorSignal() {
        return lastOutcome == null ? 0 : lastOutcome.signal;
    }

    public float lastTemperature() {
        return lastTemperature;
    }

    /** 0 to 1 while blowing, otherwise 0. */
    public float progress(float partialTicks) {
        return running ? Mth.clamp((ticks + (getSpeed() == 0 ? 0 : partialTicks)) / duration, 0, 1) : 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!running || getSpeed() == 0)
            return;
        ticks++;
        if (!level.isClientSide() && ticks > duration + ABANDON_AFTER) {
            running = false;
            sendData();
        }
    }

    private ProcessingResult onItemEnters(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        if (getSpeed() == 0 || mold.isEmpty() || !transported.stack.is(ModItems.GLASS_GATHER.get()))
            return ProcessingResult.PASS;
        if (running)
            return ProcessingResult.HOLD;

        GlassHeat heat = HotGlassItem.heatOf(transported.stack, level.getGameTime());
        lastWall = WallThickness.forRpm(getSpeed());
        lastTemperature = heat.temperature();
        lastOutcome = BlowOutcome.judge(lastTemperature, lastWall);

        running = true;
        ticks = 0;
        duration = Math.round(Mth.lerp(Mth.clamp(Math.abs(getSpeed()) / 256f, 0, 1), SLOWEST_CYCLE, FASTEST_CYCLE));
        play(SoundEvents.FIRE_EXTINGUISH, 0.25f, 0.6f);
        notifyUpdate();
        return ProcessingResult.HOLD;
    }

    private ProcessingResult whileItemHeld(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        if (!running || getSpeed() == 0 || lastOutcome == null || mold.isEmpty() || !transported.stack.is(ModItems.GLASS_GATHER.get()))
            return ProcessingResult.PASS;
        if (ticks < duration)
            return ProcessingResult.HOLD;

        TransportedItemStack output = transported.copy();
        output.stack = finish(transported.stack);
        output.locked = true;
        handler.handleProcessingOnItem(transported, TransportedResult.convertTo(output));
        running = false;
        notifyUpdate();
        return ProcessingResult.HOLD;
    }

    private ItemStack finish(ItemStack gather) {
        switch (lastOutcome) {
            case TOO_HOT -> {
                play(SoundEvents.SLIME_BLOCK_PLACE, 0.8f, 0.6f);
                return new ItemStack(ModItems.SLUMPED_GLASS.get());
            }
            case TOO_COLD -> {
                play(SoundEvents.GLASS_BREAK, 0.8f, 1);
                return new ItemStack(ModItems.CULLET.get(), GlassGatherItem.CULLET);
            }
            default -> {
                long now = level.getGameTime();
                GlassHeat heat = HotGlassItem.heatOf(gather, now).blown(lastWall, now);
                play(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.3f);
                return HotGlassItem.create(((MoldItem) mold.getItem()).product(), lastWall.yield, heat);
            }
        }
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        level.playSound(null, worldPosition.below(), sound, SoundSource.BLOCKS, volume, pitch);
    }

    @Override
    public void destroy() {
        super.destroy();
        if (!mold.isEmpty())
            Block.popResource(level, worldPosition, mold);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, -1.5, 0);
    }

    private void save(SaveData.Out out) {
        out.put("Mold", mold);
        out.put("Running", running);
        out.put("Ticks", ticks);
        out.put("Duration", duration);
        out.put("LastOutcome", lastOutcome == null ? 0 : lastOutcome.ordinal() + 1);
        out.put("LastTemperature", lastTemperature);
        out.put("LastWall", lastWall.ordinal());
    }

    private void load(SaveData.In in) {
        mold = in.getStack("Mold");
        running = in.getBoolean("Running");
        ticks = in.getInt("Ticks");
        duration = Math.max(1, in.getInt("Duration"));
        int outcome = in.getInt("LastOutcome");
        lastOutcome = outcome == 0 ? null : BlowOutcome.values()[outcome - 1];
        lastTemperature = in.getFloat("LastTemperature");
        lastWall = WallThickness.values()[in.getInt("LastWall")];
    }

    //? if fly {
    /*@Override
    protected void write(net.minecraft.world.level.storage.ValueOutput data, boolean clientPacket) {
        super.write(data, clientPacket);
        save(new SaveData.Out(data));
    }

    @Override
    protected void read(net.minecraft.world.level.storage.ValueInput data, boolean clientPacket) {
        super.read(data, clientPacket);
        load(new SaveData.In(data));
    }
    *///?} elif >=1.21 {
    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        save(new SaveData.Out(tag, registries));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        load(new SaveData.In(tag, registries));
    }
    //?} else {
    /*@Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        save(new SaveData.Out(tag));
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        load(new SaveData.In(tag));
    }
    *///?}

    /*? if !fly {*/@Override/*?}*/
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        AnnealedLang.goggles(tooltip, 0, AnnealedLang.translate("goggles.blowing"));
        if (mold.isEmpty())
            AnnealedLang.goggles(tooltip, 1, AnnealedLang.translate("goggles.blowing.no_mold").withStyle(ChatFormatting.RED));
        else
            AnnealedLang.line(tooltip, "goggles.blowing.mold", mold.getHoverName().copy().withStyle(ChatFormatting.WHITE));

        if (getSpeed() != 0) {
            WallThickness wall = WallThickness.forRpm(getSpeed());
            AnnealedLang.line(tooltip, "goggles.blowing.walls",
                    AnnealedLang.translate("wall." + wall.getSerializedName(), wall.yield).withStyle(ChatFormatting.WHITE));
            AnnealedLang.line(tooltip, "goggles.blowing.range", Component.empty()
                    .append(AnnealedLang.temperature(wall.minBlowingTemperature()))
                    .append(Component.literal(" - ").withStyle(ChatFormatting.GRAY))
                    .append(AnnealedLang.temperature(GlassTuning.maxBlow)));
        }
        if (lastOutcome != null)
            AnnealedLang.line(tooltip, "goggles.blowing.last", Component.empty()
                    .append(AnnealedLang.temperature(lastTemperature)).append(" ")
                    .append(AnnealedLang.translate("outcome." + lastOutcome.key).withStyle(lastOutcome.color)));
        //? if !fly
        super.addToGoggleTooltip(tooltip, sneaking);
        return true;
    }
}
