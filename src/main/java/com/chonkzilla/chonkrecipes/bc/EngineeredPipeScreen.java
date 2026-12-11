package com.chonkzilla.chonkrecipes.bc;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.button.GuiButtonDrawable;
import buildcraft.lib.gui.button.IButtonBehaviour;
import buildcraft.lib.gui.button.IButtonClickEventListener;
import buildcraft.lib.gui.button.IButtonClickEventTrigger;
import buildcraft.lib.gui.button.StandardSpriteButtons;
import buildcraft.lib.gui.elem.ToolTip;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Small BuildCraft-style panel with one on/off button. */
public class EngineeredPipeScreen extends GuiBC8<EngineeredPipeMenu> implements IButtonClickEventListener {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "textures/gui/engineered_wood_pipe.png");
    private static final int SIZE_X = 220;
    private static final int SIZE_Y = 78;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE, 0.0, 0.0, SIZE_X, SIZE_Y);
    private static final int TEXT_COLOUR = -12566464;
    private GuiButtonDrawable toggleButton;

    public EngineeredPipeScreen(EngineeredPipeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, SIZE_X, SIZE_Y);
    }

    @Override
    protected boolean shouldAddHelpLedger() {
        return false;
    }

    @Override
    public void init() {
        super.init();
        if (this.container.behaviour == null) {
            this.minecraft.player.closeContainer();
            return;
        }
        this.toggleButton = new GuiButtonDrawable(
            this.mainGui,
            String.valueOf(EngineeredPipeMenu.BUTTON_TOGGLE),
            this.mainGui.rootElement.offset((SIZE_X - 100) / 2, 22),
            StandardSpriteButtons.HALF_BUTTON_DRAWABLE
        );
        this.toggleButton.setToolTip(ToolTip.createLocalized(new String[] {"gui.chonk_recipes.engineered_wood_pipe.toggle.tip"}));
        // Fire on press: the default fires on release, but containerTick resets the lit state between press and release.
        this.toggleButton.setBehaviour(IButtonBehaviour.TOGGLE);
        this.toggleButton.registerListener(this);
        this.mainGui.shownElements.add(this.toggleButton);
        this.mainGui.shownElements.add(this.toggleButton.createTextElement(() -> Component.translatable(
            this.container.isOn() ? "gui.chonk_recipes.engineered_wood_pipe.on" : "gui.chonk_recipes.engineered_wood_pipe.off")));
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.toggleButton != null) {
            this.toggleButton.setActive(this.container.isOn());
        }
    }

    @Override
    public void handleButtonClick(IButtonClickEventTrigger sender, int buttonKey) {
        if (sender == this.toggleButton && this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.container.containerId, EngineeredPipeMenu.BUTTON_TOGGLE);
        }
    }

    @Override
    protected void drawBackgroundLayer(PoseStack pose, int mouseX, int mouseY, float partialTicks) {
        ICON_GUI.drawAt(this.getActiveGraphics(), this.mainGui.rootElement);
    }

    @Override
    protected void drawForegroundLayer(PoseStack pose, int mouseX, int mouseY) {
        GuiGraphicsExtractor graphics = this.getActiveGraphics();
        int x0 = (int) this.mainGui.rootElement.getX();
        int y0 = (int) this.mainGui.rootElement.getY();
        Component title = this.title;
        graphics.text(this.font, title, x0 + (SIZE_X - this.font.width(title)) / 2, y0 + 8, TEXT_COLOUR, false);
        Component hint = Component.translatable(this.container.isOn()
            ? "gui.chonk_recipes.engineered_wood_pipe.hint.on"
            : "gui.chonk_recipes.engineered_wood_pipe.hint.off");
        graphics.text(this.font, hint, x0 + (SIZE_X - this.font.width(hint)) / 2, y0 + 52, TEXT_COLOUR, false);
    }
}
