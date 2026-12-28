package dev.createannealed.client.modern;

import com.mojang.serialization.MapCodec;
import dev.createannealed.client.GlassClient;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Colors an item by its temperature. The item definitions refer to it as {@code create_annealed:glass_heat}. */
public record HeatTint() implements ItemTintSource {
    public static final MapCodec<HeatTint> CODEC = MapCodec.unit(new HeatTint());

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder) {
        return GlassClient.tint(stack);
    }

    @Override
    public MapCodec<HeatTint> type() {
        return CODEC;
    }
}
