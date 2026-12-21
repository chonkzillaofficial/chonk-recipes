package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * AE2-safe entry point for the dedicated-server Nuclear Terminal smoke test.
 * Never loads any AE2 classes unless -Dchonk.test=nuclear is set.
 */
@EventBusSubscriber(modid = ChonkRecipes.MODID)
public final class NuclearTerminalTest {
    private static final boolean ENABLED = "nuclear".equals(System.getProperty("chonk.test"));

    private NuclearTerminalTest() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        NuclearTerminalTestRunner.onServerTick(event);
    }
}
