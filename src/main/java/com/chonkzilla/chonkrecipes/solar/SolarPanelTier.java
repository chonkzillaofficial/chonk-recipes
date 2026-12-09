package com.chonkzilla.chonkrecipes.solar;

/**
 * The four Chonk solar panel tiers. Output is EU per tick; the IC2R source tier
 * (1 = LV, 2 = MV, 3 = HV, 4 = EV) caps the size of each packet the panel emits, {@link #packets} is how
 * many packets it may send per tick, and the buffer holds 125 ticks of day output so a short cable hiccup
 * is not lost.
 */
public enum SolarPanelTier {
    ADVANCED("advanced_solar_panel", 8, 1, 1, 1),
    HYBRID("hybrid_solar_panel", 64, 8, 2, 1),
    ULTIMATE("ultimate_solar_panel", 512, 64, 3, 1),
    /**
     * 4096 EU/t is above one EV packet (2048). IC2R's tier maths goes on to tier 5 (8192) but nothing in IC2R
     * accepts more than 2048 per packet (the MFSU is the top), so a tier 5 packet would only blow up what it
     * touches. Quantum sends two EV packets per tick instead, which IC2R's energy net carries and every EV
     * sink, cable and transformer already takes.
     */
    QUANTUM("quantum_solar_panel", 4096, 512, 4, 2);

    /** Ticks of day output the internal buffer holds. */
    public static final int BUFFER_TICKS = 125;

    public final String id;
    public final int dayOutput;
    public final int nightOutput;
    /** IC2R energy tier of the output (1 = LV ... 4 = EV). */
    public final int sourceTier;
    public final int capacity;
    /** Packets per tick the panel may send (each at most {@link #maxPacket()}). */
    public final int packets;

    SolarPanelTier(String id, int dayOutput, int nightOutput, int sourceTier, int packets) {
        this.packets = packets;
        this.id = id;
        this.dayOutput = dayOutput;
        this.nightOutput = nightOutput;
        this.sourceTier = sourceTier;
        this.capacity = dayOutput * BUFFER_TICKS;
    }

    /** Largest single packet IC2R allows at this tier: 8 * 4^tier (LV 32, MV 128, HV 512, EV 2048). */
    public int maxPacket() {
        return 8 << (2 * this.sourceTier);
    }

    /** Most EU the panel can hand to the energy net in one tick. */
    public int maxPerTick() {
        return this.maxPacket() * this.packets;
    }

    public String voltageName() {
        return switch (this.sourceTier) {
            case 1 -> "LV";
            case 2 -> "MV";
            case 3 -> "HV";
            default -> "EV";
        };
    }

    /** Voltage name for the window: "EV x2" when the panel sends more than one packet per tick. */
    public String voltageLabel() {
        return this.packets > 1 ? this.voltageName() + " x" + this.packets : this.voltageName();
    }

    public static SolarPanelTier byOrdinal(int ordinal) {
        SolarPanelTier[] values = values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }
}
