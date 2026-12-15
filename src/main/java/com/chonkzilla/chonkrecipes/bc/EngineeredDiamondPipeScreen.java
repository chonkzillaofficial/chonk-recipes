package com.chonkzilla.chonkrecipes.bc;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.button.GuiAbstractButton;
import buildcraft.lib.gui.button.GuiButtonDrawable;
import buildcraft.lib.gui.button.GuiImageButton;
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

/**
 * BuildCraft diamond wooden pipe layout with a second row of filters (18 slots), the same four
 * mode buttons, plus the Engineered pipe's Extraction ON/OFF button.
 */
public class EngineeredDiamondPipeScreen extends GuiBC8<EngineeredDiamondPipeMenu> implements IButtonClickEventListener {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "textures/gui/engineered_diamond_wood_pipe.png");
    // Mode button art is BuildCraft's own sprite sheet, as on the Obsidian Diamond Pipe screen.
    private static final Identifier TEXTURE_BUTTON = Identifier.parse("buildcrafttransport:textures/gui/pipe_emerald_button.png");
    private static final int SIZE_X = 175;
    private static final int SIZE_Y = 198;
    private static final GuiIcon ICON_GUI = new GuiIcon(TEXTURE, 0.0, 0.0, SIZE_X, SIZE_Y);
    private static final GuiIcon ICON_ROUND_ROBIN_INDEX = new GuiIcon(TEXTURE, 176.0, 0.0, 20.0, 20.0);
    private static final GuiIcon ICON_ROUND_ROBIN_NONE = new GuiIcon(TEXTURE, 197.0, 0.0, 20.0, 20.0);
    private static final int TEXT_COLOUR = -12566464;
    private static final int MODE_Y = 59;
    private static final int TOGGLE_Y = 82;

    private final GuiImageButton[] modeButtons = new GuiImageButton[4];
    private GuiButtonDrawable toggleButton;

    public EngineeredDiamondPipeScreen(EngineeredDiamondPipeMenu menu, Inventory inv, Component title) {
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
        String[] tips = {
            "tip.PipeItemsEmerald.whitelist",
            "tip.PipeItemsEmerald.blacklist",
            "tip.PipeItemsEmerald.roundrobin",
            "tip.PipeItemsEmerald.blocking"
        };
        int[] us = {19, 37, 55, 73};
        for (int i = 0; i < 4; i++) {
            GuiImageButton button = new GuiImageButton(this.mainGui, EngineeredDiamondPipeMenu.BUTTON_MODE_BASE + i,
                this.leftPos + 7 + 18 * i, this.topPos + MODE_Y, 18, TEXTURE_BUTTON, us[i], 19);
            button.setToolTip(ToolTip.createLocalized(new String[] {tips[i]}));
            button.registerListener(this);
            this.mainGui.shownElements.add(button);
            this.modeButtons[i] = button;
        }
        IButtonBehaviour.createAndSetRadioButtons(new GuiAbstractButton[] {
            this.modeButtons[0], this.modeButtons[1], this.modeButtons[2], this.modeButtons[3]});

        this.toggleButton = new GuiButtonDrawable(
            this.mainGui,
            String.valueOf(EngineeredDiamondPipeMenu.BUTTON_TOGGLE),
            this.mainGui.rootElement.offset((SIZE_X - 100) / 2, TOGGLE_Y),
            StandardSpriteButtons.HALF_BUTTON_DRAWABLE
        );
        this.toggleButton.setToolTip(ToolTip.createLocalized(new String[] {"gui.chonk_recipes.engineered_wood_pipe.toggle.tip"}));
        // Fire on press, same as the Engineered Wooden Extraction Pipe screen.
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
        if (this.modeButtons[0] != null) {
            this.modeButtons[this.container.getMode().ordinal()].activate();
        }
    }

    @Override
    public void handleButtonClick(IButtonClickEventTrigger sender, int buttonKey) {
        if (this.minecraft == null || this.minecraft.gameMode == null) {
            return;
        }
        if (sender == this.toggleButton) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.container.containerId, EngineeredDiamondPipeMenu.BUTTON_TOGGLE);
        } else if (sender instanceof GuiImageButton button) {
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
        int x0 = (int) this.mainGui.rootElement.getX();
        int y0 = (int) this.mainGui.rootElement.getY();
        Component title = Component.translatable("gui.pipes.emerald.title");
        graphics.text(this.font, title, x0 + (SIZE_X - this.font.width(title)) / 2, y0 + 6, TEXT_COLOUR, false);
        graphics.text(this.font, Component.translatable("gui.inventory"), x0 + 8,
            y0 + EngineeredDiamondPipeMenu.PLAYER_INV_Y - 11, TEXT_COLOUR, false);
        if (this.container.behaviour == null) {
            return;
        }
        if (this.container.getMode().usesRoundRobinCursor()) {
            boolean valid = this.container.isFilterValid();
            int current = this.container.getCurrentFilter();
            GuiIcon icon = valid ? ICON_ROUND_ROBIN_INDEX : ICON_ROUND_ROBIN_NONE;
            int slot = valid ? current : 0;
            icon.drawAt(graphics, x0 + 6 + 18 * (slot % 9), y0 + 16 + 18 * (slot / 9));
        }
    }
}
