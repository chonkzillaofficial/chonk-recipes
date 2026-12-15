package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.platform.client.PlatformClientRegistration;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only wiring; registered by ChonkRecipes only on the client and only when BuildCraft Transport is loaded. */
public final class ObsidianDiamondClient {
    private ObsidianDiamondClient() {}

    public static void registerScreens(RegisterMenuScreensEvent event) {
        PlatformClientRegistration.screens(event).register(ObsidianDiamondPipes.MENU.get(), ObsidianDiamondScreen::new);
        PlatformClientRegistration.screens(event).register(EngineeredPipes.MENU.get(), EngineeredPipeScreen::new);
        PlatformClientRegistration.screens(event).register(EngineeredPipes.MENU_DIAMOND.get(), EngineeredDiamondPipeScreen::new);
    }
}
