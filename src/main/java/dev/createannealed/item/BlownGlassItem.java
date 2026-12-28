package dev.createannealed.item;

import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** Blown glass that still has to be annealed. Cooled slowly it becomes the finished item, otherwise it shatters. */
public class BlownGlassItem extends HotGlassItem {
    private final Supplier<? extends ItemLike> finished;

    public BlownGlassItem(Properties properties, Supplier<? extends ItemLike> finished) {
        super(properties);
        this.finished = finished;
    }

    public ItemStack finished(int count) {
        return new ItemStack(finished.get(), count);
    }

    @Override
    protected ItemStack settle(int count, GlassHeat heat, Level level) {
        if (heat.isSound())
            return finished(count);
        return level.getRandom().nextFloat() < shatterChance(heat) ? new ItemStack(ModItems.CULLET.get(), count) : null;
    }

    @Override
    protected GlassHeat defaultHeat(long now) {
        return GlassHeat.fresh(850, WallThickness.NORMAL, now);
    }
}
