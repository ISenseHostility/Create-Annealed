package dev.createannealed.compat;

import dev.createannealed.crucible.CrucibleBlockEntity;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.item.BlownGlassItem;
import dev.createannealed.item.MoldItem;
import dev.createannealed.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * What the machines do, as lists that recipe viewers can show. They are made from the items themselves, so a new mold
 * or a change to a tag shows up by itself.
 */
public final class GlassProcesses {
    private GlassProcesses() {}

    /** Melts things that are worth this many thirds of a gather each into one gather. */
    public record Melting(int units) {
        /** Any one of these stacks is enough. */
        public List<ItemStack> inputs() {
            List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> CrucibleBlockEntity.unitsOf(new ItemStack(item)) == units).toList();
            return stacks(items.isEmpty() ? usualItems() : items);
        }

        /** What is in our tags if nobody changes them. On Fabric 1.20.1, JEI starts before the server has sent any tags. */
        public List<Item> usualItems() {
            return units == CrucibleBlockEntity.UNITS_PER_GATHER
                    ? List.of(Items.SAND, Items.RED_SAND, ModItems.SLUMPED_GLASS.get()) : List.of(ModItems.CULLET.get());
        }

        private List<ItemStack> stacks(List<Item> items) {
            return items.stream().map(item -> new ItemStack(item, CrucibleBlockEntity.UNITS_PER_GATHER / units)).toList();
        }
    }

    public record Blowing(MoldItem mold, WallThickness wall) {
        public ItemStack output() {
            return new ItemStack(mold.product(), wall.yield);
        }
    }

    public record Annealing(BlownGlassItem glass) {}

    /** Whole gathers and scrap. */
    public static List<Melting> melting() {
        return List.of(new Melting(CrucibleBlockEntity.UNITS_PER_GATHER), new Melting(1));
    }

    public static List<Blowing> blowing() {
        List<Blowing> found = new ArrayList<>();
        for (MoldItem mold : all(MoldItem.class))
            for (WallThickness wall : WallThickness.values())
                if (wall != WallThickness.SOLID)
                    found.add(new Blowing(mold, wall));
        return found;
    }

    public static List<Annealing> annealing() {
        return all(BlownGlassItem.class).stream().map(Annealing::new).toList();
    }

    private static <T extends Item> List<T> all(Class<T> type) {
        return BuiltInRegistries.ITEM.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
