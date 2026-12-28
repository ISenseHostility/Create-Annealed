package dev.createannealed.heat;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How thin a piece of glass was blown. Thin glass gives more items per gather,
 * but it cools faster, cracks more easily and has to be blown hotter.
 */
public enum WallThickness implements StringRepresentable {
    /** An unblown gather. */
    SOLID(1, 1.0f),
    THICK(1, 0.7f),
    NORMAL(2, 1.0f),
    THIN(3, 1.5f);

    public static final int NORMAL_RPM = 32;
    public static final int THIN_RPM = 128;

    public static final Codec<WallThickness> CODEC = StringRepresentable.fromEnum(WallThickness::values);

    /** Items made from one gather. */
    public final int yield;
    /** Multiplier on every cooling rate. */
    public final float coolingFactor;

    WallThickness(int yield, float coolingFactor) {
        this.yield = yield;
        this.coolingFactor = coolingFactor;
    }

    public static WallThickness forRpm(float rpm) {
        float speed = Math.abs(rpm);
        if (speed >= THIN_RPM)
            return THIN;
        return speed >= NORMAL_RPM ? NORMAL : THICK;
    }

    /** Coldest gather, in °C, that can still be blown this thin. */
    public float minBlowingTemperature() {
        return switch (this) {
            case SOLID, THICK -> GlassTuning.minBlowThick;
            case NORMAL -> GlassTuning.minBlowNormal;
            case THIN -> GlassTuning.minBlowThin;
        };
    }

    /** Hidden stress, 0 to 1, that this glass survives. */
    public float stressTolerance() {
        return switch (this) {
            case SOLID -> 0;
            case THICK -> GlassTuning.toleranceThick;
            case NORMAL -> GlassTuning.toleranceNormal;
            case THIN -> GlassTuning.toleranceThin;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
