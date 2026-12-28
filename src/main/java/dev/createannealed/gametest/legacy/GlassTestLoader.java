package dev.createannealed.gametest.legacy;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.gametest.GlassGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;

import java.util.Collection;

/** Hands {@link GlassGameTests} to the game. */
//? if neoforge
@net.neoforged.neoforge.gametest.GameTestHolder(CreateAnnealed.ID)
//? if forge
/*@net.minecraftforge.gametest.GameTestHolder(CreateAnnealed.ID)*/
public class GlassTestLoader {
    @GameTestGenerator
    public static Collection<TestFunction> glassTests() {
        return GlassGameTests.ALL.entrySet().stream().map(test -> new TestFunction("defaultBatch",
                CreateAnnealed.ID + "." + test.getKey(), CreateAnnealed.ID + ":line", Rotation.NONE,
                test.getValue().ticks(), 0, true, test.getValue().body())).toList();
    }
}
