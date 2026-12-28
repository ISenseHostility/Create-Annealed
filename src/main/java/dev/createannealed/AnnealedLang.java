package dev.createannealed;

import dev.createannealed.heat.GlassColor;
import dev.createannealed.heat.GlassHeat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** Text helpers. Keys are looked up under {@code create_annealed.*}. */
public final class AnnealedLang {
    private AnnealedLang() {}

    public static MutableComponent translate(String key, Object... args) {
        return Component.translatable(CreateAnnealed.ID + "." + key, args);
    }

    /** Adds a line to a goggle tooltip. Create indents every line by four spaces, to clear the goggle icon. */
    public static void goggles(List<Component> tooltip, int indent, Component text) {
        tooltip.add(Component.literal(" ".repeat(4 + indent)).append(text));
    }

    /** Adds a grey "label: value" line to a goggle tooltip. */
    public static void line(List<Component> tooltip, String key, Component value) {
        goggles(tooltip, 1, label(key, value));
    }

    public static MutableComponent label(String key, Component value) {
        return Component.empty().append(translate(key).append(": ").withStyle(ChatFormatting.GRAY)).append(value);
    }

    /** "850°C", tinted the way glass of that temperature glows. */
    public static MutableComponent temperature(float celsius) {
        return Component.literal(Math.round(celsius) + "°C").withStyle(s -> s.withColor(GlassColor.text(celsius)));
    }

    /** "40%", green while the glass survives it and red once it doesn't. */
    public static MutableComponent stress(GlassHeat heat) {
        return Component.literal(Math.round(heat.stress() * 100) + "%")
                .withStyle(heat.isSound() ? ChatFormatting.GREEN : ChatFormatting.RED);
    }
}
