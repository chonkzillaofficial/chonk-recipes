package com.chonkzilla.chonkrecipes.bc;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.button.GuiAbstractButton;
import buildcraft.lib.gui.button.GuiImageButton;
import buildcraft.lib.gui.button.IButtonBehaviour;
import buildcraft.lib.gui.button.IButtonClickEventListener;
import buildcraft.lib.gui.button.IButtonClickEventTrigger;
import buildcraft.lib.gui.elem.ToolTip;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Same layout as BuildCraft's diamond wooden pipe screen, minus Round Robin. */
public class ObsidianDiamondScreen extends GuiBC8<ObsidianDiamondMenu> implements IButtonClickEventListener {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "textures/gui/obsidian_diamond_pipe.png");
    // Button art is BuildCraft's own sprite sheet.
    private static final Identifier TEXTURE_BUTTON = Identifier.parse("buildcrafttransport:textures/gui/pipe_emerald_button.png");
    private static final int SIZE_X = 175;
    private static final int SIZE_Y = 161;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE, 0.0, 0.0, SIZE_X, SIZE_Y);
    private GuiImageButton whiteListButton;
    private GuiImageButton blackListButton;

    public ObsidianDiamondScreen(ObsidianDiamondMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, SIZE_X, SIZE_Y);
    }

    @Override
    public void init() {
        super.init();
        if (this.container.behaviour == null) {
            this.minecraft.player.closeContainer();
            return;
        }
        this.whiteListButton = new GuiImageButton(this.mainGui, ObsidianDiamondMenu.BUTTON_WHITE_LIST, this.leftPos + 7, this.topPos + 41, 18, TEXTURE_BUTTON, 19, 19);
        this.whiteListButton.setToolTip(ToolTip.createLocalized(new String[] {"tip.PipeItemsEmerald.whitelist"}));
        this.whiteListButton.registerListener(this);
        this.mainGui.shownElements.add(this.whiteListButton);
        this.blackListButton = new GuiImageButton(this.mainGui, ObsidianDiamondMenu.BUTTON_BLACK_LIST, this.leftPos + 7 + 18, this.topPos + 41, 18, TEXTURE_BUTTON, 37, 19);
        this.blackListButton.setToolTip(ToolTip.createLocalized(new String[] {"tip.PipeItemsEmerald.blacklist"}));
        this.blackListButton.registerListener(this);
        this.mainGui.shownElements.add(this.blackListButton);
        IButtonBehaviour.createAndSetRadioButtons(new GuiAbstractButton[] {this.whiteListButton, this.blackListButton});
        if (this.container.getMode() == PipeBehaviourObsidianDiamond.FilterMode.BLACK_LIST) {
            this.blackListButton.activate();
        } else {
            this.whiteListButton.activate();
        }
    }

    @Override
    public void handleButtonClick(IButtonClickEventTrigger sender, int buttonKey) {
        if (sender instanceof GuiImageButton button && this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.container.containerId, Integer.parseInt(button.id));
        }
    }

    @Override
    protected void drawBackgroundLayer(PoseStack pose, int mouseX, int mouseY, float partialTicks) {
        ICON_GUI.drawAt(this.getActiveGraphics(), this.mainGui.rootElement);
    }

    @Override
    protected void drawForegroundLayer(PoseStack pose, int mouseX, int mouseY) {
        GuiGraphicsExtractor graphics = this.getActiveGraphics();
        Component title = Component.translatable("gui.chonk_recipes.obsidian_diamond_pipe.title");
        double titleX = this.mainGui.rootElement.getX() + (SIZE_X - this.font.width(title)) / 2;
        graphics.text(this.font, title, (int) titleX, (int) this.mainGui.rootElement.getY() + 6, -12566464, false);
        graphics.text(
            this.font,
            Component.translatable("gui.inventory"),
            (int) this.mainGui.rootElement.getX() + 8,
            (int) this.mainGui.rootElement.getY() + SIZE_Y - 93,
            -12566464,
            false
        );
        graphics.text(
            this.font,
            Component.translatable("gui.chonk_recipes.obsidian_diamond_pipe.hint"),
            (int) this.mainGui.rootElement.getX() + 68,
            (int) this.mainGui.rootElement.getY() + 46,
            -12566464,
            false
        );
    }
}
