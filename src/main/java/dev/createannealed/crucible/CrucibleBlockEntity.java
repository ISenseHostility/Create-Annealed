package dev.createannealed.crucible;

import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.createannealed.AnnealedLang;
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.item.HeatData;
import dev.createannealed.item.HotGlassItem;
import dev.createannealed.registry.ModBlockEntities;
import dev.createannealed.registry.ModItems;
import dev.createannealed.registry.ModTags;
import dev.createannealed.util.SaveData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** It is a plain {@link WorldlyContainer}, so that hoppers, funnels and pipes of every loader understand it. */
public class CrucibleBlockEntity extends SmartBlockEntity implements WorldlyContainer
        /*? if !fly {*/, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation/*?}*/ {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    /** Output first: funnels in Create's Fabric ports stop looking at the first item they can't take out. */
    private static final int[] SLOTS = {OUTPUT, INPUT};

    /** Molten glass is counted in thirds of a gather, because that is what one cullet is worth. */
    private static final int UNITS_PER_GATHER = 3;
    private static final int CAPACITY = 8 * UNITS_PER_GATHER;
    private static final int MELT_TICKS = 40;
    /**
     * Time between two gathers. Long enough for the slowest blowing cycle plus one block of travel on a
     * 16 RPM belt, so one crucible never outruns one Blowing Machine. Otherwise gathers would queue up
     * on the belt and go cold there.
     */
    private static final int DRAW_TICKS = 80;
    private static final int INPUT_SYNC_INTERVAL = 10;

    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    private float temperature = GlassHeat.AMBIENT;
    private float syncedTemperature = temperature;
    private int molten;
    private int meltProgress;
    private int drawCooldown;
    /** What clients think is waiting to melt. */
    private ItemStack syncedInput = ItemStack.EMPTY;
    /** Whether a gather was waiting in the output slot when we last looked. */
    private boolean offering;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRUCIBLE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour/*? if fly {*//*<?>*//*?}*/> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(this));
    }

    public float temperature() {
        return temperature;
    }

    /** Molten glass, including the gather that is ready to be taken. */
    private int units() {
        return molten + (offering ? UNITS_PER_GATHER : 0);
    }

    /** How full the crucible is, 0 to 1. */
    public float fill() {
        return Math.min(1, units() / (float) CAPACITY);
    }

    public int gathers() {
        return units() / UNITS_PER_GATHER;
    }

    /** Like a chest: 0 when empty, 15 when full, and at least 1 with any glass in it. */
    public int comparatorSignal() {
        return units() == 0 ? 0 : 1 + units() * 14 / CAPACITY;
    }

    /** What a stack melts down to, per item, in thirds of a gather. 0 if it doesn't melt. */
    public static int unitsOf(ItemStack stack) {
        if (stack.is(ModTags.CRUCIBLE_FULL))
            return UNITS_PER_GATHER;
        return stack.is(ModTags.CRUCIBLE_SCRAP) ? 1 : 0;
    }

    private boolean isHotEnough() {
        return temperature >= GlassTuning.furnaceMelting;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;

        // Heats up in roughly 10 seconds and holds its heat a while longer.
        float target = targetTemperature();
        temperature += (target - temperature) * (target > temperature ? 0.015f : 0.004f);

        if (level.isClientSide()) {
            spawnParticles();
            return;
        }

        melt();
        offerGather();

        boolean lit = temperature > GlassHeat.GLOWING;
        if (getBlockState().getValue(CrucibleBlock.LIT) != lit)
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(CrucibleBlock.LIT, lit));
        // Hoppers, funnels and arms only tell the server about new material
        boolean inputChanged = level.getGameTime() % INPUT_SYNC_INTERVAL == 0 && !ItemStack.matches(items.get(INPUT), syncedInput);
        if (Math.abs(temperature - syncedTemperature) > 10 || inputChanged) {
            syncedTemperature = temperature;
            syncedInput = items.get(INPUT).copy();
            notifyUpdate();
        }
    }

    private float targetTemperature() {
        HeatLevel heat = BasinBlockEntity.getHeatLevelOf(level.getBlockState(worldPosition.below()));
        return switch (heat) {
            case SEETHING -> GlassTuning.furnaceSeething;
            case KINDLED, FADING -> GlassTuning.furnaceKindled;
            case SMOULDERING -> 450;
            case NONE -> GlassHeat.AMBIENT;
        };
    }

    private void melt() {
        ItemStack stack = items.get(INPUT);
        int units = unitsOf(stack);
        if (units == 0 || !isHotEnough() || units() + units > CAPACITY) {
            meltProgress = 0;
            return;
        }
        if (++meltProgress < MELT_TICKS)
            return;
        meltProgress = 0;
        molten += units;
        stack.shrink(1);
        syncedInput = stack.copy();
        level.playSound(null, worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.5f, 0.8f);
        notifyUpdate();
    }

    /** Keeps one gather ready in the output slot. It only starts to cool down once somebody takes it. */
    private void offerGather() {
        ItemStack waiting = items.get(OUTPUT);
        if (offering && waiting.isEmpty()) {
            offering = false;
            drawCooldown = DRAW_TICKS;
            notifyUpdate();
        }
        if (drawCooldown > 0)
            drawCooldown--;

        if (!isHotEnough()) {
            if (offering) {
                items.set(OUTPUT, ItemStack.EMPTY);
                offering = false;
                molten += UNITS_PER_GATHER;
            }
            return;
        }
        GlassHeat heat = GlassHeat.fresh(temperature, WallThickness.SOLID, level.getGameTime());
        if (offering) {
            HeatData.set(waiting, heat);
        } else if (drawCooldown == 0 && molten >= UNITS_PER_GATHER) {
            molten -= UNITS_PER_GATHER;
            offering = true;
            items.set(OUTPUT, HotGlassItem.create(ModItems.GLASS_GATHER.get(), heat));
            setChanged();
        }
    }

    private void spawnParticles() {
        if (!isHotEnough() || level.getRandom().nextInt(12) != 0)
            return;
        double x = worldPosition.getX() + 0.3 + level.getRandom().nextDouble() * 0.4;
        double z = worldPosition.getZ() + 0.3 + level.getRandom().nextDouble() * 0.4;
        level.addParticle(ParticleTypes.SMOKE, x, worldPosition.getY() + 1, z, 0, 0.03, 0);
    }

    /** Molten glass comes out as cullet, which is worth exactly as much. A gather that was ready comes out as it is. */
    @Override
    public void destroy() {
        super.destroy();
        // On Minecraft 26.x the game may have dropped both slots already, and then they are empty here
        Containers.dropContents(level, worldPosition, this);
        clearContent();
        if (molten > 0)
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    new ItemStack(ModItems.CULLET.get(), molten));
        molten = 0;
    }

    // --- saving -------------------------------------------------------------------------------

    private void save(SaveData.Out out) {
        out.put("Input", items.get(INPUT));
        out.put("Output", items.get(OUTPUT));
        out.put("Temperature", temperature);
        out.put("Molten", molten);
        out.put("MeltProgress", meltProgress);
        out.put("DrawCooldown", drawCooldown);
        out.put("Offering", offering);
    }

    private void load(SaveData.In in) {
        items.set(INPUT, in.getStack("Input"));
        items.set(OUTPUT, in.getStack("Output"));
        temperature = in.getFloat("Temperature");
        molten = in.getInt("Molten");
        meltProgress = in.getInt("MeltProgress");
        drawCooldown = in.getInt("DrawCooldown");
        offering = in.getBoolean("Offering");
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

    // --- inventory ----------------------------------------------------------------------------

    /** Puts as much of the stack as possible into the input slot and returns the rest. */
    public ItemStack addMaterial(ItemStack stack) {
        ItemStack present = items.get(INPUT);
        if (unitsOf(stack) == 0 || !present.isEmpty() && present.getItem() != stack.getItem())
            return stack;
        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - present.getCount());
        if (moved <= 0)
            return stack;
        ItemStack rest = stack.copy();
        ItemStack merged = rest.split(moved);
        merged.grow(present.getCount());
        setItem(INPUT, merged);
        return rest;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT && unitsOf(stack) > 0;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty())
            setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
    }
    //? if forge {

    /*private final net.minecraftforge.common.util.LazyOptional<net.minecraftforge.items.IItemHandler> handler =
            net.minecraftforge.common.util.LazyOptional.of(() -> new net.minecraftforge.items.wrapper.SidedInvWrapper(this, Direction.UP));

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> type, @Nullable Direction side) {
        return type == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER ? handler.cast() : super.getCapability(type, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handler.invalidate();
    }
    *///?}

    // --- goggles ------------------------------------------------------------------------------

    /*? if !fly {*/@Override/*?}*/
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        AnnealedLang.goggles(tooltip, 0, AnnealedLang.translate("goggles.crucible"));
        AnnealedLang.line(tooltip, "goggles.temperature", AnnealedLang.temperature(temperature));
        AnnealedLang.line(tooltip, "goggles.crucible.gathers",
                Component.literal(gathers() + " / " + CAPACITY / UNITS_PER_GATHER).withStyle(ChatFormatting.AQUA));
        ItemStack waiting = items.get(INPUT);
        if (!waiting.isEmpty())
            AnnealedLang.line(tooltip, "goggles.crucible.waiting", Component.literal(waiting.getCount() + "x ")
                    .append(waiting.getHoverName()).withStyle(ChatFormatting.WHITE));
        if (!isHotEnough()) {
            boolean heating = targetTemperature() >= GlassTuning.furnaceMelting;
            AnnealedLang.goggles(tooltip, 1, AnnealedLang.translate(heating ? "goggles.crucible.heating" : "goggles.crucible.no_heat")
                    .withStyle(heating ? ChatFormatting.YELLOW : ChatFormatting.RED));
        }
        return true;
    }
}
