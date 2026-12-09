package com.chonkzilla.chonkrecipes.solar;

/**
 * The four Chonk solar panel tiers. Output is EU per tick; the IC2R source tier
 * (1 = LV, 2 = MV, 3 = HV, 4 = EV) caps the packet size the panel emits, and the
 * buffer holds 125 ticks of day output so a short cable hiccup is not lost.
 */
public enum SolarPanelTier {
    ADVANCED("advanced_solar_panel", 8, 1, 1),
    HYBRID("hybrid_solar_panel", 64, 8, 2),
    ULTIMATE("ultimate_solar_panel", 512, 64, 3),
    QUANTUM("quantum_solar_panel", 2048, 256, 4);

    /** Ticks of day output the internal buffer holds. */
    public static final int BUFFER_TICKS = 125;

    public final String id;
    public final int dayOutput;
    public final int nightOutput;
    /** IC2R energy tier of the output (1 = LV ... 4 = EV). */
    public final int sourceTier;
    public final int capacity;

    SolarPanelTier(String id, int dayOutput, int nightOutput, int sourceTier) {
        this.id = id;
        this.dayOutput = dayOutput;
        this.nightOutput = nightOutput;
        this.sourceTier = sourceTier;
        this.capacity = dayOutput * BUFFER_TICKS;
    }

    /** Largest packet IC2R allows at this tier: 8 * 4^tier (LV 32, MV 128, HV 512, EV 2048). */
    public int maxPacket() {
        return 8 << (2 * this.sourceTier);
    }

    public String voltageName() {
        return switch (this.sourceTier) {
            case 1 -> "LV";
            case 2 -> "MV";
            case 3 -> "HV";
            default -> "EV";
        };
    }

    public static SolarPanelTier byOrdinal(int ordinal) {
        SolarPanelTier[] values = values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }
}
