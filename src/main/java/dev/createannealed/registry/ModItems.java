package dev.createannealed.registry;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.item.BlownGlassItem;
import dev.createannealed.item.GlassGatherItem;
import dev.createannealed.item.MoldItem;
import dev.createannealed.registry.Registrar.Entry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.function.Function;
import java.util.function.Supplier;

public final class ModItems {
    /** A blob of molten glass, straight from the crucible. */
    public static final Entry<GlassGatherItem> GLASS_GATHER = item("glass_gather", 1, GlassGatherItem::new);
    public static final Entry<Item> GLASS_GLOBE = item("glass_globe", 64, Item::new);

    public static final Entry<BlownGlassItem> BLOWN_BOTTLE =
            item("blown_bottle", 16, p -> new BlownGlassItem(p, () -> Items.GLASS_BOTTLE));
    public static final Entry<BlownGlassItem> BLOWN_GLOBE =
            item("blown_globe", 16, p -> new BlownGlassItem(p, GLASS_GLOBE));

    public static final Entry<MoldItem> BOTTLE_MOLD = item("bottle_mold", 16, p -> new MoldItem(p, BLOWN_BOTTLE));
    public static final Entry<MoldItem> GLOBE_MOLD = item("globe_mold", 16, p -> new MoldItem(p, BLOWN_GLOBE));

    /** Broken glass. Three make one gather. */
    public static final Entry<Item> CULLET = item("cullet", 64, Item::new);
    /** A gather that was blown while too hot. */
    public static final Entry<Item> SLUMPED_GLASS = item("slumped_glass", 64, Item::new);

    public static final Entry<BlockItem> CRUCIBLE = blockItem("crucible_furnace", ModBlocks.CRUCIBLE);
    public static final Entry<BlockItem> BLOWING_MACHINE = blockItem("blowing_machine", ModBlocks.BLOWING_MACHINE);
    public static final Entry<BlockItem> ANNEALING_TUNNEL = blockItem("annealing_tunnel", ModBlocks.ANNEALING_TUNNEL);
    public static final Entry<BlockItem> GLOBE_LANTERN = blockItem("globe_lantern", ModBlocks.GLOBE_LANTERN);

    // Newer items go at the end. Forge numbers them in this order, and worlds remember the numbers.
    public static final Entry<BlockItem> GLASS_BRICKS = blockItem("glass_bricks", ModBlocks.GLASS_BRICKS);
    public static final Entry<BlownGlassItem> BLOWN_BRICK =
            item("blown_brick", 16, p -> new BlownGlassItem(p, GLASS_BRICKS));
    public static final Entry<MoldItem> BRICK_MOLD = item("brick_mold", 16, p -> new MoldItem(p, BLOWN_BRICK));

    private static <T extends Item> Entry<T> item(String name, int stackSize, Function<Item.Properties, T> factory) {
        return Registrar.add(Registries.ITEM, name, () -> factory.apply(properties(name).stacksTo(stackSize)));
    }

    private static Entry<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        return Registrar.add(Registries.ITEM, name, () -> new BlockItem(block.get(), properties(name)
                /*? if >=1.21.2 {*//*.useBlockDescriptionPrefix()*//*?}*/));
    }

    private static Item.Properties properties(String name) {
        Item.Properties properties = new Item.Properties();
        //? if >=1.21.2
        /*properties = properties.setId(ResourceKey.create(Registries.ITEM, CreateAnnealed.id(name)));*/
        return properties;
    }

    static void init() {}

    private ModItems() {}
}
