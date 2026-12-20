package com.chonkzilla.chonkrecipes.flashlight;

/**
 * Flashlight brightness by distance. Plain math with no client or Sophisticated Backpacks
 * classes, so both the client lighting code and dedicated-server checks can use it.
 */
public final class FlashlightCurve {
    /** Same visual strength as a torch/glowstone. */
    public static final double LUMINANCE = 15.0;
    /** Base Flashlight Upgrade: falloff radius in blocks. */
    public static final double RANGE = 7.75;
    /** Advanced Flashlight Upgrade: full-bright core radius in blocks. */
    public static final double ADVANCED_CORE = 9.0;
    /** Advanced Flashlight Upgrade: distance in blocks where the light reaches zero (3x the base radius). */
    public static final double ADVANCED_RANGE = 23.25;

    private FlashlightCurve() {
    }

    /** Distance from the source at which its light reaches zero. */
    public static double range(boolean advanced) {
        return advanced ? ADVANCED_RANGE : RANGE;
    }

    /**
     * Light level (0..15) at a distance from one source. The base flashlight fades linearly from 15
     * at the source to 0 at {@link #RANGE}. The advanced one stays at 15 out to {@link #ADVANCED_CORE}
     * and then fades with a smoothstep curve to 0 at {@link #ADVANCED_RANGE}.
     */
    public static double levelAt(double dist, boolean advanced) {
        if (!advanced) {
            return dist >= RANGE ? 0.0 : (1.0 - dist / RANGE) * LUMINANCE;
        }
        if (dist <= ADVANCED_CORE) {
            return LUMINANCE;
        }
        if (dist >= ADVANCED_RANGE) {
            return 0.0;
        }
        double t = (dist - ADVANCED_CORE) / (ADVANCED_RANGE - ADVANCED_CORE);
        double smooth = t * t * (3.0 - 2.0 * t);
        return (1.0 - smooth) * LUMINANCE;
    }
}
