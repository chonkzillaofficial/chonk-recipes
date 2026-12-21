package com.chonkzilla.chonkrecipes.ae2.client;

import com.chonkzilla.chonkrecipes.ae2.NuclearTerminalMenu;
import com.chonkzilla.chonkrecipes.ae2.NuclearTerminalPayloads;
import com.chonkzilla.chonkrecipes.ae2.ReactorLinkPart;
import com.chonkzilla.chonkrecipes.ae2.ReactorTarget;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

/**
 * Dark industrial AE2-styled GUI for the Nuclear Terminal.
 * Left sidebar: Reactor Link selector + control switches (Power, Overheat Shutoff + threshold, Auto-Refill, Auto-Craft).
 * Right main panel: Live EU/t & Core Heat telemetry header, live 6x9 reactor chamber grid, and player inventory.
 */
public class NuclearTerminalScreen extends AbstractContainerScreen<NuclearTerminalMenu> {
    private static final int GUI_W = 286;
    private static final int GUI_H = 258;

    private static final int LIST_X = 6;
    private static final int LIST_Y = 20;
    private static final int LIST_W = 102;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 5;

    private static final int CTRL_X = 6;
    private static final int CTRL_Y = 148;
    private static final int CTRL_W = 102;

    // Dark industrial AE2 palette with cyan-green & nuclear amber accents
    private static final int BG_OUTER = 0xFF181C22;
    private static final int BG_PANEL = 0xFF222831;
    private static final int BG_WELL = 0xFF12161B;
    private static final int BORDER_LIGHT = 0xFF39424E;
    private static final int BORDER_DARK = 0xFF0C0F13;
    private static final int SLOT_BG = 0xFF2B323C;
    private static final int SLOT_LOCKED = 0xFF15191F;
    private static final int TEXT_MAIN = 0xFFE6EDF3;
    private static final int TEXT_DIM = 0xFF8B949E;
    private static final int ACCENT_CYAN = 0xFF39D9B8;
    private static final int ACCENT_GREEN = 0xFF4ADE80;
    private static final int ACCENT_AMBER = 0xFFF5B731;
    private static final int ACCENT_RED = 0xFFFF5A5F;

    private int scrollOffset = 0;

    public NuclearTerminalScreen(NuclearTerminalMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, GUI_W, GUI_H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = NuclearTerminalMenu.INV_X;
        this.inventoryLabelY = NuclearTerminalMenu.INV_Y - 10;
    }

    private void sendAction(int action, BlockPos pos, Direction side, int intArg, String textArg) {
        ClientPacketDistributor.sendToServer(new NuclearTerminalPayloads.ControlAction(
            this.menu.containerId, action, pos, side, intArg, textArg
        ));
    }

    private void sendSelectedAction(int action, int intArg) {
        NuclearTerminalPayloads.ReactorEntry sel = this.menu.getClientSelectedEntry();
        if (sel != null) {
            sendAction(action, sel.pos(), sel.side(), intArg, "");
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        int rx = (int) mx - this.leftPos;
        int ry = (int) my - this.topPos;
        if (rx >= LIST_X && rx <= LIST_X + LIST_W && ry >= LIST_Y && ry <= LIST_Y + VISIBLE_ROWS * ROW_H) {
            int maxScroll = Math.max(0, this.menu.getClientEntries().size() - VISIBLE_ROWS);
            this.scrollOffset = Math.max(0, Math.min(maxScroll, this.scrollOffset - (scrollY > 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Minecraft 26.x numbers mouse buttons from 1 (left = InputConstants.MOUSE_BUTTON_LEFT = 1), so compare against the constant.
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int rx = (int) event.x() - this.leftPos;
            int ry = (int) event.y() - this.topPos;

            // Reactor list click
            List<NuclearTerminalPayloads.ReactorEntry> entries = this.menu.getClientEntries();
            if (rx >= LIST_X && rx < LIST_X + LIST_W && ry >= LIST_Y && ry < LIST_Y + VISIBLE_ROWS * ROW_H) {
                int row = (ry - LIST_Y) / ROW_H;
                int idx = this.scrollOffset + row;
                if (idx >= 0 && idx < entries.size()) {
                    NuclearTerminalPayloads.ReactorEntry e = entries.get(idx);
                    sendAction(NuclearTerminalPayloads.ACTION_SELECT_LINK, e.pos(), e.side(), 0, "");
                    return true;
                }
            }

            // Control panel clicks
            if (this.menu.getClientSelectedEntry() != null && rx >= CTRL_X && rx < CTRL_X + CTRL_W) {
                // Power toggle: CTRL_Y .. CTRL_Y + 16
                if (ry >= CTRL_Y && ry < CTRL_Y + 16) {
                    sendSelectedAction(NuclearTerminalPayloads.ACTION_TOGGLE_POWER, 0);
                    return true;
                }
                // Overheat shutoff toggle: CTRL_Y + 20 .. CTRL_Y + 34
                if (ry >= CTRL_Y + 20 && ry < CTRL_Y + 34) {
                    sendSelectedAction(NuclearTerminalPayloads.ACTION_TOGGLE_OVERHEAT, 0);
                    return true;
                }
                // Threshold - / + buttons: CTRL_Y + 37 .. CTRL_Y + 51
                if (ry >= CTRL_Y + 37 && ry < CTRL_Y + 51) {
                    if (rx < CTRL_X + 24) {
                        sendSelectedAction(NuclearTerminalPayloads.ACTION_ADJUST_THRESHOLD, -5);
                        return true;
                    }
                    if (rx >= CTRL_X + CTRL_W - 24) {
                        sendSelectedAction(NuclearTerminalPayloads.ACTION_ADJUST_THRESHOLD, 5);
                        return true;
                    }
                }
                // Auto-refill toggle: CTRL_Y + 56 .. CTRL_Y + 70
                if (ry >= CTRL_Y + 56 && ry < CTRL_Y + 70) {
                    sendSelectedAction(NuclearTerminalPayloads.ACTION_TOGGLE_AUTO_REFILL, 0);
                    return true;
                }
                // Auto-craft toggle: CTRL_Y + 74 .. CTRL_Y + 88
                if (ry >= CTRL_Y + 74 && ry < CTRL_Y + 88) {
                    sendSelectedAction(NuclearTerminalPayloads.ACTION_TOGGLE_AUTO_CRAFT, 0);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, ACCENT_CYAN, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, TEXT_DIM, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x0 = this.leftPos;
        int y0 = this.topPos;

        // Outer frame
        drawPanel(g, x0, y0, GUI_W, GUI_H, BG_OUTER, BORDER_LIGHT, BORDER_DARK);
        // Subtle hazard top accent strip
        g.fill(x0 + 2, y0 + 2, x0 + GUI_W - 2, y0 + 3, ACCENT_CYAN);

        // Left sidebar well (reactor list)
        drawPanel(g, x0 + LIST_X - 1, y0 + LIST_Y - 1, LIST_W + 2, VISIBLE_ROWS * ROW_H + 2, BG_WELL, BORDER_DARK, BORDER_LIGHT);
        drawReactorList(g, x0, y0, mouseX, mouseY);

        // Left control panel
        drawControlPanel(g, x0, y0, mouseX, mouseY);

        // Top telemetry header (right side)
        drawTelemetryHeader(g, x0, y0);

        // 6x9 Reactor Grid slots
        int cols = this.menu.activeColumnCount();
        drawPanel(g, x0 + NuclearTerminalMenu.GRID_X - 2, y0 + NuclearTerminalMenu.GRID_Y - 2, 9 * 18 + 4, 6 * 18 + 4, BG_WELL, BORDER_DARK, BORDER_LIGHT);
        for (int y = 0; y < ReactorTarget.ROWS; y++) {
            for (int x = 0; x < ReactorTarget.MAX_COLS; x++) {
                int sx = x0 + NuclearTerminalMenu.GRID_X + x * 18 - 1;
                int sy = y0 + NuclearTerminalMenu.GRID_Y + y * 18 - 1;
                boolean active = x < cols;
                g.fill(sx, sy, sx + 18, sy + 18, BORDER_DARK);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, active ? SLOT_BG : SLOT_LOCKED);
                if (!active) {
                    // Subtle diagonal cross for unavailable chamber column
                    g.fill(sx + 4, sy + 8, sx + 14, sy + 9, 0xFF232933);
                }
            }
        }

        // Player inventory slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(g, x0 + NuclearTerminalMenu.INV_X + col * 18 - 1, y0 + NuclearTerminalMenu.INV_Y + row * 18 - 1);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(g, x0 + NuclearTerminalMenu.INV_X + col * 18 - 1, y0 + NuclearTerminalMenu.INV_Y + 58 - 1);
        }
    }

    private void drawReactorList(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        List<NuclearTerminalPayloads.ReactorEntry> entries = this.menu.getClientEntries();
        if (entries.isEmpty()) {
            g.text(this.font, Component.translatable("gui.chonk_recipes.nuclear_terminal.no_links"), x0 + LIST_X + 4, y0 + LIST_Y + 8, TEXT_DIM, false);
            return;
        }
        int selIdx = this.menu.getClientSelectedIndex();
        int maxScroll = Math.max(0, entries.size() - VISIBLE_ROWS);
        if (this.scrollOffset > maxScroll) this.scrollOffset = maxScroll;

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = this.scrollOffset + row;
            if (idx >= entries.size()) break;
            NuclearTerminalPayloads.ReactorEntry e = entries.get(idx);
            int rx = x0 + LIST_X;
            int ry = y0 + LIST_Y + row * ROW_H;
            boolean selected = idx == selIdx;
            boolean hovered = mouseX >= rx && mouseX < rx + LIST_W && mouseY >= ry && mouseY < ry + ROW_H;
            int fill = selected ? 0xFF2B3A4A : (hovered ? 0xFF242D38 : BG_PANEL);
            g.fill(rx, ry, rx + LIST_W, ry + ROW_H - 1, fill);
            if (selected) {
                g.fill(rx, ry, rx + 2, ry + ROW_H - 1, ACCENT_CYAN);
            }

            // Status LED
            int ledColor = !e.linked() || e.overheatTripped() ? ACCENT_RED : (e.running() ? ACCENT_GREEN : ACCENT_AMBER);
            g.fill(rx + 5, ry + 5, rx + 9, ry + 9, ledColor);

            String label = trim(e.name(), LIST_W - 16);
            g.text(this.font, label, rx + 12, ry + 3, TEXT_MAIN, false);

            int pct = ReactorTarget.heatPercent(e.heat(), e.maxHeat());
            String sub = e.linked() ? ((int) Math.round(e.euPerTick()) + " EU/t  " + pct + "%") : "Unlinked";
            g.text(this.font, sub, rx + 12, ry + 13, e.overheatTripped() ? ACCENT_RED : TEXT_DIM, false);
        }
    }

    private void drawTelemetryHeader(GuiGraphicsExtractor g, int x0, int y0) {
        int hx = x0 + 114;
        int hy = y0 + 16;
        int hw = 166;
        int hh = 38;
        drawPanel(g, hx, hy, hw, hh, BG_PANEL, BORDER_LIGHT, BORDER_DARK);

        NuclearTerminalPayloads.ReactorEntry sel = this.menu.getClientSelectedEntry();
        if (sel == null) {
            g.text(this.font, Component.translatable("gui.chonk_recipes.nuclear_terminal.select_prompt"), hx + 6, hy + 14, TEXT_DIM, false);
            return;
        }

        // Row 1: EU/t + Status badge
        int eu = (int) Math.round(sel.euPerTick());
        g.text(this.font, eu + " EU/t", hx + 6, hy + 5, ACCENT_CYAN, false);

        String badge;
        int badgeColor;
        if (!sel.linked()) {
            badge = "NO REACTOR";
            badgeColor = ACCENT_RED;
        } else if (sel.overheatTripped()) {
            badge = "OVERHEAT TRIP";
            badgeColor = ACCENT_RED;
        } else if (sel.running()) {
            badge = "ACTIVE";
            badgeColor = ACCENT_GREEN;
        } else {
            badge = "STANDBY";
            badgeColor = ACCENT_AMBER;
        }
        int bw = this.font.width(badge);
        g.text(this.font, badge, hx + hw - bw - 6, hy + 5, badgeColor, false);

        // Row 2: Heat bar + exact reading
        int pct = ReactorTarget.heatPercent(sel.heat(), sel.maxHeat());
        String heatTxt = "Heat: " + sel.heat() + "/" + sel.maxHeat() + " (" + pct + "%)";
        g.text(this.font, heatTxt, hx + 6, hy + 16, TEXT_MAIN, false);

        int barX = hx + 6;
        int barY = hy + 27;
        int barW = hw - 12;
        int barH = 7;
        g.fill(barX, barY, barX + barW, barY + barH, BG_WELL);
        int fillW = (int) Math.round(barW * (pct / 100.0));
        int barColor = pct >= sel.overheatThreshold() ? ACCENT_RED : (pct >= 50 ? ACCENT_AMBER : ACCENT_CYAN);
        if (fillW > 0) {
            g.fill(barX, barY, barX + fillW, barY + barH, barColor);
        }
        if (sel.overheatShutoff()) {
            int markerX = barX + (int) Math.round(barW * (sel.overheatThreshold() / 100.0));
            g.fill(markerX, barY - 1, markerX + 1, barY + barH + 1, 0xFFFFFFFF);
        }
    }

    private void drawControlPanel(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        int cx = x0 + CTRL_X;
        int cy = y0 + CTRL_Y;
        NuclearTerminalPayloads.ReactorEntry sel = this.menu.getClientSelectedEntry();
        if (sel == null) {
            drawPanel(g, cx, cy, CTRL_W, 102, BG_WELL, BORDER_DARK, BORDER_LIGHT);
            return;
        }

        // Power button
        boolean powerOn = sel.remoteEnabled() && !sel.overheatTripped();
        drawButton(g, cx, cy, CTRL_W, 16,
            powerOn ? "POWER: ON" : "POWER: OFF",
            powerOn ? 0xFF1F4D36 : 0xFF4D2228,
            powerOn ? ACCENT_GREEN : ACCENT_RED,
            mouseX, mouseY);

        // Overheat shutoff toggle
        drawButton(g, cx, cy + 20, CTRL_W, 14,
            "OVERHEAT: " + (sel.overheatShutoff() ? "ON" : "OFF"),
            sel.overheatShutoff() ? 0xFF283845 : BG_PANEL,
            sel.overheatShutoff() ? ACCENT_AMBER : TEXT_DIM,
            mouseX, mouseY);

        // Threshold - [XX%] +
        drawButton(g, cx, cy + 37, 24, 14, "-5", BG_PANEL, TEXT_MAIN, mouseX, mouseY);
        drawPanel(g, cx + 26, cy + 37, CTRL_W - 52, 14, BG_WELL, BORDER_DARK, BORDER_LIGHT);
        String th = sel.overheatThreshold() + "%";
        g.text(this.font, th, cx + 26 + (CTRL_W - 52 - this.font.width(th)) / 2, cy + 40, ACCENT_AMBER, false);
        drawButton(g, cx + CTRL_W - 24, cy + 37, 24, 14, "+5", BG_PANEL, TEXT_MAIN, mouseX, mouseY);

        // Auto-Refill toggle
        drawButton(g, cx, cy + 56, CTRL_W, 14,
            "REFILL: " + (sel.autoRefill() ? "ON" : "OFF"),
            sel.autoRefill() ? 0xFF1D3F3B : BG_PANEL,
            sel.autoRefill() ? ACCENT_CYAN : TEXT_DIM,
            mouseX, mouseY);

        // Auto-Craft fallback toggle
        drawButton(g, cx, cy + 74, CTRL_W, 14,
            "CRAFT: " + (sel.autoCraft() ? "ON" : "OFF"),
            sel.autoCraft() ? 0xFF1D3F3B : BG_PANEL,
            sel.autoCraft() ? ACCENT_CYAN : TEXT_DIM,
            mouseX, mouseY);

        // Status / active craft readout
        String status = switch (sel.statusCode()) {
            case ReactorLinkPart.STATUS_NO_REACTOR -> "No reactor attached";
            case ReactorLinkPart.STATUS_OVERHEAT_TRIPPED -> "Tripped: Overheat";
            case ReactorLinkPart.STATUS_REFILL_CRAFTING -> "Crafting rods (" + sel.activeCrafts() + ")";
            case ReactorLinkPart.STATUS_REFILL_NO_FUEL -> "Missing fresh rods";
            case ReactorLinkPart.STATUS_REFILL_STORAGE_FULL -> "ME storage full";
            default -> sel.activeCrafts() > 0 ? ("Crafting (" + sel.activeCrafts() + ")") : "Telemetry OK";
        };
        g.text(this.font, trim(status, CTRL_W), cx + 2, cy + 92,
            sel.statusCode() == ReactorLinkPart.STATUS_OK ? TEXT_DIM : ACCENT_AMBER, false);
    }

    private void drawButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int bg, int fg, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        int fill = hover ? brighten(bg) : bg;
        drawPanel(g, x, y, w, h, fill, BORDER_LIGHT, BORDER_DARK);
        int tw = this.font.width(label);
        g.text(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, fg, false);
    }

    private static int brighten(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >>> 16) & 0xFF) + 18);
        int gr = Math.min(255, ((argb >>> 8) & 0xFF) + 18);
        int b = Math.min(255, (argb & 0xFF) + 18);
        return (a << 24) | (r << 16) | (gr << 8) | b;
    }

    private static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int topLeft, int bottomRight) {
        g.fill(x, y, x + w, y + h, bg);
        g.fill(x, y, x + w, y + 1, topLeft);
        g.fill(x, y, x + 1, y + h, topLeft);
        g.fill(x, y + h - 1, x + w, y + h, bottomRight);
        g.fill(x + w - 1, y, x + w, y + h, bottomRight);
    }

    private static void drawSlotBox(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, BORDER_DARK);
        g.fill(x + 1, y + 1, x + 17, y + 17, SLOT_BG);
    }

    private String trim(String s, int maxWidth) {
        if (this.font.width(s) <= maxWidth) return s;
        String out = s;
        while (out.length() > 1 && this.font.width(out + "...") > maxWidth) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "...";
    }
}
