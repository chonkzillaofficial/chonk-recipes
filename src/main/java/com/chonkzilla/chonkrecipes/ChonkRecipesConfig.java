package com.chonkzilla.chonkrecipes;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common/server config. Values are read on the dedicated server; clients do not
 * decide extraction behaviour.
 */
public final class ChonkRecipesConfig {
    private ChonkRecipesConfig() {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ROUND_ROBIN_SKIP_MISSING;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ROUND_ROBIN_SKIP_MISSING = builder
            .comment(
                "When true, a BuildCraft diamond wooden item extraction pipe in Round Robin mode",
                "skips a filter slot whose item is not in the source inventory and pulls the next",
                "available filtered item instead of waiting. When false, vanilla BCCE behaviour",
                "is kept: the pipe stays on the missing item and extracts nothing.",
                "This only runs on the server."
            )
            .define("roundRobinSkipMissing", true);
        SPEC = builder.build();
    }

    /** Default is true if the config file has not been loaded yet. */
    public static boolean isRoundRobinSkipMissing() {
        if (!SPEC.isLoaded()) {
            return true;
        }
        return ROUND_ROBIN_SKIP_MISSING.get();
    }

    /** Runtime override used by the dedicated-server harness. */
    public static void setRoundRobinSkipMissing(boolean value) {
        ROUND_ROBIN_SKIP_MISSING.set(value);
    }
}
