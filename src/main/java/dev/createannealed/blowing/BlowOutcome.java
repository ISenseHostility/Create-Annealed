package dev.createannealed.blowing;

import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import net.minecraft.ChatFormatting;

/** How a gather fared, judged by its temperature when it reached the machine. */
public enum BlowOutcome {
    BLOWN("blown", ChatFormatting.GREEN, 10),
    TOO_HOT("too_hot", ChatFormatting.GOLD, 15),
    TOO_COLD("too_cold", ChatFormatting.AQUA, 5);

    public final String key;
    public final ChatFormatting color;
    /** What a comparator gives. The hotter the gather, the stronger the signal. */
    public final int signal;

    BlowOutcome(String key, ChatFormatting color, int signal) {
        this.key = key;
        this.color = color;
        this.signal = signal;
    }

    public static BlowOutcome judge(float temperature, WallThickness wall) {
        if (temperature > GlassTuning.maxBlow)
            return TOO_HOT;
        return temperature < wall.minBlowingTemperature() ? TOO_COLD : BLOWN;
    }
}
