package com.chonkzilla.chonkrecipes.client;

import com.chonkzilla.chonkrecipes.solar.SolarPanels;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only wiring for the solar panel window. */
public final class SolarPanelClient {
    private SolarPanelClient() {
    }

    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(SolarPanels.MENU.get(), SolarPanelScreen::new);
    }
}
