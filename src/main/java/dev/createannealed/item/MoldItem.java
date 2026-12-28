package dev.createannealed.item;

import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/** Goes into a Blowing Machine and decides what it makes. */
public class MoldItem extends Item {
    private final Supplier<BlownGlassItem> product;

    public MoldItem(Properties properties, Supplier<BlownGlassItem> product) {
        super(properties);
        this.product = product;
    }

    public BlownGlassItem product() {
        return product.get();
    }
}
