package dev.createannealed;

import com.simibubi.create.api.stress.BlockStressValues;
import dev.createannealed.registry.ModBlocks;
import net.minecraft.resources.ResourceLocation;

/** What all loaders have in common. Their entry points are in {@code dev.createannealed.platform}. */
public final class CreateAnnealed {
    public static final String ID = "create_annealed";
    /** The released jars don't contain the tests, but they do run in the development setups of other addons. */
    public static final boolean HAS_TESTS = CreateAnnealed.class.getResource("gametest/GlassGameTests.class") != null;

    private CreateAnnealed() {}

    public static ResourceLocation id(String path) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
        //?} else {
        /*return new ResourceLocation(ID, path);
        *///?}
    }

    /** Runs once everything is registered. */
    public static void setup() {
        BlockStressValues.IMPACTS.register(ModBlocks.BLOWING_MACHINE.get(), () -> 4);
    }
}
