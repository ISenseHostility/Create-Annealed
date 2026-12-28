package dev.createannealed.gametest.modern;

import dev.createannealed.gametest.GlassGameTests;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Since Minecraft 1.21.5 tests are data. The build writes a {@code test_instance} file for every entry of
 * {@link GlassGameTests#ALL}, and this registers the code that those files refer to.
 */
public final class GlassTestFunctions {
    private GlassTestFunctions() {}

    public static void register(ResourceKey<?> registry, BiConsumer<String, Consumer<GameTestHelper>> sink) {
        if (registry.equals(Registries.TEST_FUNCTION))
            GlassGameTests.ALL.forEach((name, test) -> sink.accept(name, test.body()));
    }
}
