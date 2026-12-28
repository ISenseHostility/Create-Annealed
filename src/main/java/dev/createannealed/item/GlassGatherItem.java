package dev.createannealed.item;

import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Molten glass. If nobody blows it in time, it cracks as it goes cold. */
public class GlassGatherItem extends HotGlassItem {
    /** Cullet from one cracked gather. Worth exactly one gather again. */
    public static final int CULLET = 3;

    public GlassGatherItem(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemStack settle(int count, GlassHeat heat, Level level) {
        return new ItemStack(ModItems.CULLET.get(), CULLET * count);
    }

    @Override
    protected GlassHeat defaultHeat(long now) {
        return GlassHeat.fresh(freshTemperature(), WallThickness.SOLID, now);
    }
}
