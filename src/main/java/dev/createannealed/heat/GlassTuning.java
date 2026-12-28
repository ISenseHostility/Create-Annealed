package dev.createannealed.heat;

import java.util.List;

/**
 * Every balance number in one place. Each loader builds its own config from {@link #OPTIONS}:
 * {@code <world>/serverconfig/create_annealed-server.toml} on most of them.
 */
public final class GlassTuning {
    // Plain fields, so the heat maths never touches the config while it is still loading.
    public static float airRate = 0.05f;
    public static float tunnelRate = 12.5f;
    public static float strainTop = 540;
    public static float strainBottom = 440;

    public static float furnaceKindled = 1100;
    public static float furnaceSeething = 1300;
    public static float furnaceMelting = 1050;

    public static float maxBlow = 950;
    public static float minBlowThick = 700;
    public static float minBlowNormal = 775;
    public static float minBlowThin = 850;

    public static float toleranceThick = 0.35f;
    public static float toleranceNormal = 0.15f;
    public static float toleranceThin = 0.05f;

    public static final List<Option> OPTIONS = List.of(
            new Option("cooling.airRate", "Share of its heat that glass loses per second in open air. Higher means shorter belts.",
                    0.05, 0.001, 1, v -> airRate = v),
            new Option("cooling.tunnelRate", "Degrees per second lost inside an Annealing Tunnel while in the strain range.",
                    12.5, 0.1, 1000, v -> tunnelRate = v),
            new Option("cooling.strainTop", "Glass picks up hidden stress when it cools from this temperature...",
                    540, 100, 2000, v -> strainTop = v),
            new Option("cooling.strainBottom", "...to this one in open air.",
                    440, 100, 2000, v -> strainBottom = v),
            new Option("crucible.kindled", "Temperature reached over a fuelled Blaze Burner.",
                    1100, 100, 3000, v -> furnaceKindled = v),
            new Option("crucible.seething", "Temperature reached over a Blaze Burner fed with Blaze Cakes.",
                    1300, 100, 3000, v -> furnaceSeething = v),
            new Option("crucible.melting", "The crucible has to be this hot to melt sand and to give out gathers. Keep it below 'kindled'.",
                    1050, 100, 3000, v -> furnaceMelting = v),
            new Option("blowing.maxTemperature", "A hotter gather slumps in the mold.",
                    950, 100, 3000, v -> maxBlow = v),
            new Option("blowing.minTemperatureThick", "A colder gather cracks. The limit depends on how thin it is blown.",
                    700, 0, 3000, v -> minBlowThick = v),
            new Option("blowing.minTemperatureNormal", "The same for normal walls.",
                    775, 0, 3000, v -> minBlowNormal = v),
            new Option("blowing.minTemperatureThin", "The same for thin walls.",
                    850, 0, 3000, v -> minBlowThin = v),
            new Option("blowing.stressToleranceThick", "Hidden stress, from 0 to 1, that finished thick glass survives.",
                    0.35, 0, 1, v -> toleranceThick = v),
            new Option("blowing.stressToleranceNormal", "The same for normal walls.",
                    0.15, 0, 1, v -> toleranceNormal = v),
            new Option("blowing.stressToleranceThin", "The same for thin walls.",
                    0.05, 0, 1, v -> toleranceThin = v)
    );

    private GlassTuning() {}

    /** Call this after applying options. */
    public static void validate() {
        strainBottom = Math.min(strainBottom, strainTop - 1);
    }

    /** One number that players can change. {@code path} is "section.name". */
    public record Option(String path, String comment, double fallback, double min, double max, Setter setter) {
        public void apply(double value) {
            setter.set((float) Math.max(min, Math.min(max, value)));
        }
    }

    public interface Setter {
        void set(float value);
    }
}
