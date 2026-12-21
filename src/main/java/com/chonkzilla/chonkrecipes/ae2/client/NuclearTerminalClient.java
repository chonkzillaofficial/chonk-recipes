package com.chonkzilla.chonkrecipes.ae2.client;

import com.chonkzilla.chonkrecipes.ae2.NuclearAe2;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Client-side registration for the Nuclear Terminal screen.
 */
public final class NuclearTerminalClient {
    private NuclearTerminalClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) ->
            e.register(NuclearAe2.NUCLEAR_TERMINAL_MENU.get(), NuclearTerminalScreen::new)
        );
    }
}
