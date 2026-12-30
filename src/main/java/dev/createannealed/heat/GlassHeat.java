package dev.createannealed.heat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The heat of one piece of glass, stored as a snapshot instead of being ticked.
 * <p>
 * An item only remembers how hot it was at {@link #time}. Its current state is worked out on demand
 * with {@link #at(long)}, so a belt full of hot glass costs nothing while nobody asks about it.
 * <p>
 * An Annealing Tunnel "shields" glass by pushing {@link #shieldedUntil} a few ticks into the future.
 * Glass that leaves the tunnel stops being renewed and falls back to open-air cooling by itself.
 *
 * @param temperature   °C at {@code time}
 * @param stress        0 to 1, the share of the strain range that was crossed in open air
 * @param time          game time of this snapshot
 * @param shieldedUntil game time until which the glass cools under tunnel conditions
 */
public record GlassHeat(float temperature, float stress, WallThickness wall, long time, long shieldedUntil) {

    public static final Codec<GlassHeat> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("temperature").forGetter(GlassHeat::temperature),
            Codec.FLOAT.optionalFieldOf("stress", 0f).forGetter(GlassHeat::stress),
            WallThickness.CODEC.optionalFieldOf("wall", WallThickness.SOLID).forGetter(GlassHeat::wall),
            Codec.LONG.fieldOf("time").forGetter(GlassHeat::time),
            Codec.LONG.optionalFieldOf("shielded_until", 0L).forGetter(GlassHeat::shieldedUntil)
    ).apply(i, GlassHeat::new));

    public static final float AMBIENT = 20;
    /** Below this, glass is safe to touch and its fate is settled. */
    public static final float COLD = 80;
    /** Above this, glass visibly glows. */
    public static final float GLOWING = 480;

    public static GlassHeat fresh(float temperature, WallThickness wall, long now) {
        return new GlassHeat(temperature, 0, wall, now, 0);
    }

    /** The state of this glass at the given game time. */
    public GlassHeat at(long now) {
        if (now <= time)
            return this;
        GlassHeat result = this;
        long shieldEnd = Math.min(now, shieldedUntil);
        if (shieldEnd > time)
            result = result.coolInTunnel(shieldEnd);
        if (now > result.time)
            result = result.coolInAir(now);
        return result;
    }

    /**
     * The state of glass that is inside a tunnel right now, as a client sees it. Clients get a new snapshot only once
     * in a while, and would take the time since the last one for time in open air.
     */
    public GlassHeat inTunnel(long now) {
        boolean shielded = shieldedUntil > time;
        return shielded ? new GlassHeat(temperature, stress, wall, time, Math.max(shieldedUntil, now)).at(now) : at(now);
    }

    /** Moves the snapshot to {@code now} and keeps the glass under tunnel conditions for a few ticks. */
    public GlassHeat shielded(long now, int ticks) {
        GlassHeat current = at(now);
        return new GlassHeat(current.temperature, current.stress, wall, now, now + ticks);
    }

    /** The same glass, blown out to a new wall thickness. */
    public GlassHeat blown(WallThickness newWall, long now) {
        GlassHeat current = at(now);
        return new GlassHeat(current.temperature, current.stress, newWall, now, 0);
    }

    /** Dunked in water: cold at once, with all remaining stress locked in. */
    public GlassHeat quenched(long now) {
        GlassHeat current = at(now);
        float locked = current.stress + strainCrossed(current.temperature, AMBIENT);
        return new GlassHeat(AMBIENT, Math.min(1, locked), wall, now, 0);
    }

    public boolean isCold() {
        return temperature <= COLD;
    }

    /** True once the glass has passed the strain range, so its stress can no longer change. */
    public boolean isSet() {
        return temperature <= GlassTuning.strainBottom;
    }

    public boolean isSound() {
        return stress <= wall.stressTolerance();
    }

    private GlassHeat coolInAir(long now) {
        double end = newton(temperature, (now - time) / 20.0);
        float newStress = Math.min(1, stress + strainCrossed(temperature, (float) end));
        return new GlassHeat((float) end, newStress, wall, now, shieldedUntil);
    }

    /** Like open air, except that the strain range is crossed slowly and without picking up stress. */
    private GlassHeat coolInTunnel(long now) {
        double seconds = (now - time) / 20.0;
        double t = temperature;
        double top = GlassTuning.strainTop;
        double bottom = GlassTuning.strainBottom;

        if (t > top) {
            double untilRange = Math.log((t - AMBIENT) / (top - AMBIENT)) / airRate();
            double spent = Math.min(seconds, untilRange);
            t = spent < untilRange ? newton(t, spent) : top;
            seconds -= spent;
        }
        if (seconds > 0 && t > bottom) {
            double perSecond = GlassTuning.tunnelRate * wall.coolingFactor;
            double spent = Math.min(seconds, (t - bottom) / perSecond);
            t -= perSecond * spent;
            seconds -= spent;
        }
        if (seconds > 0)
            t = newton(t, seconds);
        return new GlassHeat((float) t, stress, wall, now, shieldedUntil);
    }

    /** Newton's law of cooling. */
    private double newton(double from, double seconds) {
        return AMBIENT + (from - AMBIENT) * Math.exp(-airRate() * seconds);
    }

    private double airRate() {
        return GlassTuning.airRate * wall.coolingFactor;
    }

    private static float strainCrossed(float from, float to) {
        float top = Math.min(from, GlassTuning.strainTop);
        float bottom = Math.max(to, GlassTuning.strainBottom);
        return Math.max(0, top - bottom) / (GlassTuning.strainTop - GlassTuning.strainBottom);
    }
}
