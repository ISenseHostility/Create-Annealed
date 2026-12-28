package dev.createannealed.platform;

import dev.createannealed.heat.GlassTuning;
//? if >=1.21 {
import net.neoforged.neoforge.common.ModConfigSpec;
//?} else {
/*import net.minecraftforge.common.ModConfigSpec;
*///?}

import java.util.LinkedHashMap;
import java.util.Map;

/** Turns {@link GlassTuning#OPTIONS} into a server config, which the loader saves per world and syncs to clients. */
public final class TuningConfig {
    private static final Map<GlassTuning.Option, ModConfigSpec.DoubleValue> VALUES = new LinkedHashMap<>();
    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        for (GlassTuning.Option option : GlassTuning.OPTIONS)
            VALUES.put(option, builder.comment(option.comment())
                    .defineInRange(option.path(), option.fallback(), option.min(), option.max()));
        SPEC = builder.build();
    }

    private TuningConfig() {}

    /** Copies the loaded values into {@link GlassTuning}. */
    public static void refresh(Object loadedSpec) {
        if (loadedSpec != SPEC)
            return;
        VALUES.forEach((option, value) -> option.apply(value.get()));
        GlassTuning.validate();
    }
}
