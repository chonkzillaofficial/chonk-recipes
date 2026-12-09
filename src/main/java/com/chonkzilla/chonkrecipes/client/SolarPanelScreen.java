package com.chonkzilla.chonkrecipes.client;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.solar.SolarPanelBlockEntity;
import com.chonkzilla.chonkrecipes.solar.SolarPanelMenu;
import com.chonkzilla.chonkrecipes.solar.SolarPanelTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Solar panel window: current output, day / night / rain / no-sky status, the buffer bar and the charge slot. */
public class SolarPanelScreen extends AbstractContainerScreen<SolarPanelMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "textures/gui/solar_panel.png");
    private static final int TEXT = 0xFF404040;
    private static final int GREEN = 0xFF1E7B2E;
    private static final int BLUE = 0xFF2A4C9C;
    private static final int RED = 0xFFA02020;
    /** Buffer bar interior, inside the frame drawn on the texture. */
    static final int BAR_X = 9;
    static final int BAR_Y = 45;
    static final int BAR_W = 130;
    static final int BAR_H = 8;
    /** Status icon (sun / moon / cloud / none) on the texture sheet: 14x14 tiles at v = 166. */
    private static final int ICON_X = 8;
    private static final int ICON_Y = 18;
    private static final int ICON_SIZE = 14;

    public SolarPanelScreen(SolarPanelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        this.inventoryLabelY = SolarPanelMenu.INVENTORY_Y - 11;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0f, 0f, this.imageWidth, this.imageHeight, 256, 256);
        int status = this.menu.status();
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ICON_X, y + ICON_Y, status * ICON_SIZE, 166f, ICON_SIZE, ICON_SIZE, 256, 256);
        SolarPanelTier tier = this.menu.tier();
        int filled = (int) Math.round(BAR_W * Math.min(1.0, this.menu.stored() / (double) tier.capacity));
        if (filled > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + BAR_X, y + BAR_Y, 0f, 180f, filled, BAR_H, 256, 256);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        SolarPanelTier tier = this.menu.tier();
        int status = this.menu.status();
        int color = switch (status) {
            case SolarPanelBlockEntity.STATUS_DAY -> GREEN;
            case SolarPanelBlockEntity.STATUS_NO_SKY -> RED;
            default -> BLUE;
        };
        String key = switch (status) {
            case SolarPanelBlockEntity.STATUS_DAY -> "day";
            case SolarPanelBlockEntity.STATUS_NIGHT -> "night";
            case SolarPanelBlockEntity.STATUS_RAIN -> "rain";
            default -> "no_sky";
        };
        g.text(this.font, Component.translatable("gui.chonk_recipes.solar_panel.output", this.menu.output(), tier.voltageLabel()), 26, 19, TEXT, false);
        g.text(this.font, Component.translatable("gui.chonk_recipes.solar_panel.status." + key), 26, 30, color, false);
        g.text(this.font, Component.translatable("gui.chonk_recipes.solar_panel.stored", this.menu.stored(), tier.capacity), 8, 58, TEXT, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int bx = this.leftPos + BAR_X;
        int by = this.topPos + BAR_Y;
        if (mouseX >= bx && mouseX < bx + BAR_W && mouseY >= by && mouseY < by + BAR_H) {
            SolarPanelTier tier = this.menu.tier();
            graphics.setTooltipForNextFrame(Component.translatable("gui.chonk_recipes.solar_panel.day_night", tier.dayOutput, tier.nightOutput), mouseX, mouseY);
        }
    }
}
