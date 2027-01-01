package dev.createannealed.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import dev.createannealed.CreateAnnealed;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Collects everything the mod adds, so that each loader only has to walk through one list. */
public final class Registrar {
    private static final Map<ResourceKey<?>, List<Entry<?>>> ENTRIES = new LinkedHashMap<>();

    private Registrar() {}

    static <T> Entry<T> add(ResourceKey<? extends Registry<?>> registry, String name, Supplier<? extends T> factory) {
        Entry<T> entry = new Entry<>(CreateAnnealed.id(name), factory);
        ENTRIES.computeIfAbsent(registry, k -> new ArrayList<>()).add(entry);
        return entry;
    }

    /** Fills the lists. The order matters on Fabric, because items need their blocks. */
    public static Set<ResourceKey<?>> collect() {
        //? if >=1.21
        ModComponents.init();
        ModBlocks.init();
        ModItems.init();
        ModBlockEntities.init();
        ModTab.init();
        ModArmPoints.init();
        return ENTRIES.keySet();
    }

    /** Creates everything that belongs into one registry and hands it over. */
    public static void register(ResourceKey<?> registry, BiConsumer<ResourceLocation, Object> sink) {
        for (Entry<?> entry : ENTRIES.getOrDefault(registry, List.of()))
            sink.accept(entry.id(), entry.create());
    }

    public static final class Entry<T> implements Supplier<T> {
        private final ResourceLocation id;
        private final Supplier<? extends T> factory;
        private T value;

        private Entry(ResourceLocation id, Supplier<? extends T> factory) {
            this.id = id;
            this.factory = factory;
        }

        private T create() {
            value = factory.get();
            return value;
        }

        public ResourceLocation id() {
            return id;
        }

        @Override
        public T get() {
            if (value == null)
                throw new IllegalStateException(id + " is not registered yet");
            return value;
        }
    }
}
