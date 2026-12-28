package dev.createannealed.item;

import dev.createannealed.heat.GlassHeat;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
//? if >=1.21 {
import dev.createannealed.registry.ModComponents;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
*///?}

/** Where a stack keeps its {@link GlassHeat}: in a component, or in its NBT on Minecraft 1.20.1. */
public final class HeatData {
    private HeatData() {}

    /** The snapshot as it was saved. Usually you want {@link HotGlassItem#heatOf} instead. */
    @Nullable
    public static GlassHeat get(ItemStack stack) {
        //? if >=1.21 {
        return stack.get(ModComponents.GLASS_HEAT.get());
        //?} else {
        /*CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(KEY) ? null
                : GlassHeat.CODEC.parse(NbtOps.INSTANCE, tag.get(KEY)).result().orElse(null);
        *///?}
    }

    public static void set(ItemStack stack, GlassHeat heat) {
        //? if >=1.21 {
        stack.set(ModComponents.GLASS_HEAT.get(), heat);
        //?} else {
        /*GlassHeat.CODEC.encodeStart(NbtOps.INSTANCE, heat).result()
                .ifPresent(tag -> stack.getOrCreateTag().put(KEY, tag));
        *///?}
    }
    //? if <1.21 {

    /*private static final String KEY = "GlassHeat";
    *///?}
}
