package dev.createannealed.registry;

import dev.createannealed.CreateAnnealed;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    /** Melts into one full gather each. */
    public static final TagKey<Item> CRUCIBLE_FULL = item("crucible_full");
    /** Melts into a third of a gather each. */
    public static final TagKey<Item> CRUCIBLE_SCRAP = item("crucible_scrap");

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, CreateAnnealed.id(path));
    }

    private ModTags() {}
}
