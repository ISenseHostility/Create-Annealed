package dev.createannealed.blowing;

import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import net.minecraft.ChatFormatting;

/** How a gather fared, judged by its temperature when it reached the machine. */
public enum BlowOutcome {
    BLOWN("blown", ChatFormatting.GREEN),
    TOO_HOT("too_hot", ChatFormatting.GOLD),
    TOO_COLD("too_cold", ChatFormatting.AQUA);

    public final String key;
    public final ChatFormatting color;

    BlowOutcome(String key, ChatFormatting color) {
        this.key = key;
        this.color = color;
    }

    public static BlowOutcome judge(float temperature, WallThickness wall) {
        if (temperature > GlassTuning.maxBlow)
            return TOO_HOT;
        return temperature < wall.minBlowingTemperature() ? TOO_COLD : BLOWN;
    }
}
