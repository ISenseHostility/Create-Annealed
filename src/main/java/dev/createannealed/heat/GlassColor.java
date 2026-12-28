package dev.createannealed.heat;


/** The colour glass glows at a given temperature. */
public final class GlassColor {
    private static final int CLEAR = 0xFFDDF2F0;
    private static final float[] STOPS = {380, 520, 700, 850, 950, 1100, 1300};
    private static final int[] COLORS = {CLEAR, 0xFFA83232, 0xFFE8481C, 0xFFFF7F1E, 0xFFFFAE34, 0xFFFFE07A, 0xFFFFFBE6};

    private GlassColor() {}

    /** Opaque ARGB. */
    public static int of(float celsius) {
        if (celsius <= STOPS[0])
            return COLORS[0];
        for (int i = 1; i < STOPS.length; i++) {
            if (celsius < STOPS[i])
                return lerp((celsius - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]), COLORS[i - 1], COLORS[i]);
        }
        return COLORS[COLORS.length - 1];
    }

    private static int lerp(float t, int from, int to) {
        int color = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            color = color << 8 | Math.round(a + (b - a) * t);
        }
        return color;
    }

    /** RGB for text on a dark tooltip. */
    public static int text(float celsius) {
        return of(Math.max(celsius, 0)) & 0xFFFFFF;
    }
}
