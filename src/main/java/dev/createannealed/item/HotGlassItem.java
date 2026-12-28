package dev.createannealed.item;

import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Glass that carries a {@link GlassHeat} and turns into something else once it has cooled down. */
public abstract class HotGlassItem extends Item {
    private static final int CHECK_INTERVAL = 10;

    protected HotGlassItem(Properties properties) {
        super(properties);
    }

    /**
     * What this glass becomes now that it is cold. A stack always shares one fate, because it was made in one go.
     *
     * @return the replacement, or null to stay as it is for the moment
     */
    @Nullable
    protected abstract ItemStack settle(int count, GlassHeat heat, Level level);

    /** Heat for stacks that were made without any, such as from the creative menu. */
    protected abstract GlassHeat defaultHeat(long now);

    public static ItemStack create(HotGlassItem item, GlassHeat heat) {
        return create(item, 1, heat);
    }

    public static ItemStack create(HotGlassItem item, int count, GlassHeat heat) {
        ItemStack stack = new ItemStack(item, count);
        HeatData.set(stack, heat);
        return stack;
    }

    /** The current heat of a stack, or null if it isn't hot glass. */
    @Nullable
    public static GlassHeat heatOf(ItemStack stack, long now) {
        if (!(stack.getItem() instanceof HotGlassItem item))
            return null;
        GlassHeat heat = HeatData.get(stack);
        return heat == null ? item.defaultHeat(now) : heat.at(now);
    }

    //? if >=1.21.5 {
    /*@Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity,
                              net.minecraft.world.entity.EquipmentSlot slot) {
        tickInInventory(stack, level, entity);
    }
    *///?} else {
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        tickInInventory(stack, level, entity);
    }
    //?}

    private void tickInInventory(ItemStack stack, Level level, Entity entity) {
        if (level.isClientSide() || !(entity instanceof Player player) || player.tickCount % CHECK_INTERVAL != 0)
            return;
        ItemStack result = update(stack, level);
        if (result == null)
            return;
        // The slot argument is relative to the armor/offhand/main list, so look the stack up instead.
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) != stack)
                continue;
            inventory.setItem(i, ItemStack.EMPTY);
            inventory.placeItemBackInInventory(result/*? if >=26.3 {*//*, net.minecraft.util.Prediction.SERVER_ONLY*//*?}*/);
            playSound(result, level, player);
            return;
        }
    }
    //? if !fabric {

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        tickOnGround(stack, entity);
        return false;
    }
    //?}

    /** Called every tick for glass lying in the world. */
    public void tickOnGround(ItemStack stack, ItemEntity entity) {
        Level level = entity.level();
        if (level.isClientSide())
            return;
        long now = level.getGameTime();
        if (entity.isInWater()) {
            GlassHeat heat = heatOf(stack, now);
            if (heat != null && !heat.isCold()) {
                HeatData.set(stack, heat.quenched(now));
                level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.4f);
            }
        }
        if (entity.tickCount % CHECK_INTERVAL != 0)
            return;
        ItemStack result = update(stack, level);
        if (result != null) {
            entity.setItem(result);
            playSound(result, level, entity);
        }
    }

    @Nullable
    private ItemStack update(ItemStack stack, Level level) {
        long now = level.getGameTime();
        if (HeatData.get(stack) == null) {
            HeatData.set(stack, defaultHeat(now));
            return null;
        }
        GlassHeat heat = heatOf(stack, now);
        return heat != null && heat.isCold() ? settle(stack.getCount(), heat, level) : null;
    }

    private static void playSound(ItemStack result, Level level, Entity at) {
        boolean broke = result.is(ModItems.CULLET.get());
        level.playSound(null, at.blockPosition(), broke ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, broke ? 0.8f : 0.5f, 1.2f);
    }

    /** Chance per check that cold glass gives in to its hidden stress. */
    protected static float shatterChance(GlassHeat heat) {
        return Math.max(0, heat.stress() - heat.wall().stressTolerance()) * 0.15f;
    }

    protected static float freshTemperature() {
        return GlassTuning.furnaceKindled;
    }
}
