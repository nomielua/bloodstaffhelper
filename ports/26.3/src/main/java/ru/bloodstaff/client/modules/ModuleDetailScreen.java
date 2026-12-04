package ru.bloodstaff.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.gui.CustomFont;
import ru.bloodstaff.client.gui.UiDraw;
import ru.bloodstaff.client.gui.ThemeColors;
import ru.bloodstaff.client.gui.LiquidGlass;

import static ru.bloodstaff.client.hud.HudStyle.tr;

/** Compact auxiliary windows. Content and pointer events share one coordinate transform. */
public abstract class ModuleDetailScreen extends Screen {
    protected static final float PANEL_SCALE = .70f;
    protected static final int TEXT = 0xFFEAE9EC, MUTED = 0xFF93939F;
    protected final Screen parent;
    protected int left, top, panelWidth, panelHeight, bodyTop, bodyBottom;
    protected int scroll, maximumScroll;
    private final ru.bloodstaff.client.gui.ScrollBarDrag scrollBar=new ru.bloodstaff.client.gui.ScrollBarDrag();
    private float drawnScale=PANEL_SCALE,drawnLift;
    /** Optional opening motion; input uses exactly the last rendered transform. */
    protected double appearance(long now){return 1;}
    protected final List<Action> actions = new ArrayList<>();
    protected record Action(int x, int y, int width, int height, Runnable click) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }

    protected ModuleDetailScreen(Screen parent, String title) { super(Component.literal(title)); this.parent = parent; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xA0080A10);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override public final void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        // Dim the entire viewport before scaling only the window. OTF glyphs retain their
        // normal antialiased rendering; this does not resize an intermediate bitmap.
        double appear=Math.clamp(appearance(System.nanoTime()),0,1);
        drawnScale=(float)(PANEL_SCALE*(.94+.06*appear));drawnLift=(float)(12*(1-appear));
        g.fill(0, 0, width, height, UiDraw.alpha(0x09090B,(int)(144*appear)));
        g.pose().pushMatrix();
        try {
            g.pose().translate(width * .5f, height * .5f+drawnLift);
            g.pose().scale(drawnScale, drawnScale);
            g.pose().translate(-width * .5f, -height * .5f);
            renderPanel(g, (int)Math.floor(panelX(mx)), (int)Math.floor(panelY(my)), delta);
        } finally { g.pose().popMatrix(); }
    }

    protected abstract void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta);
    protected int preferredPanelWidth() { return 560; }
    protected int preferredPanelHeight() { return 410; }

    protected final void layoutFrame() {
        panelWidth = Math.max(1, Math.min(preferredPanelWidth(), (int)((width - 20) / PANEL_SCALE)));
        panelHeight = Math.max(1, Math.min(preferredPanelHeight(), (int)((height - 20) / PANEL_SCALE)));
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2;
        bodyTop = top + 48; bodyBottom = top + panelHeight - 26;
        actions.clear(); scrollBar.hide();
    }

    /** Header, footer and a bounded number of rows; empty lists do not reserve a full screen. */
    protected static int listPanelHeight(int header, int rows, int rowHeight, int emptyHeight) {
        return Math.min(410, header + 26 + Math.max(emptyHeight, Math.min(256, rows) * rowHeight));
    }

    protected void frame(GuiGraphicsExtractor g, String title, int mx, int my) {
        layoutFrame();
        LiquidGlass.surfaceMenu(g, left, top, panelWidth, panelHeight, 12,
                ThemeColors.surface(0xFA19191D), BloodStaffClient.config());
        if (!"OUTLINE".equals(BloodStaffClient.config().surfaceStyle))
            UiDraw.outline(g, left, top, panelWidth, panelHeight, 12, ThemeColors.surface(0xFF34343C));
        g.fill(left + 14, top + 37, left + panelWidth - 14, top + 38, ThemeColors.surface(0xFF303038));
        CustomFont.medium().draw(g, CustomFont.medium().ellipsize(title, 14, Math.max(0, panelWidth - 112)),
                left + 14, top + 12, 14, TEXT);
        button(g, left + panelWidth - 76, top + 10, 62, tr("Назад", "Back"), mx, my, this::onClose);
    }

    protected void button(GuiGraphicsExtractor g, int x, int y, int w, String text, int mx, int my, Runnable callback) {
        Action action = new Action(x, y, w, 21, callback);
        actions.add(action);
        boolean hovered = action.contains(mx, my);
        UiDraw.rounded(g, x, y, w, 21, 6, ThemeColors.surface(hovered ? 0xFF51454B : 0xFF33333A));
        UiDraw.outline(g, x, y, w, 21, 6,
                hovered ? UiDraw.alpha(BloodStaffClient.config().accent, 180) : ThemeColors.surface(0xFF55555F));
        var font = CustomFont.medium();
        String label = font.ellipsize(text, 10, Math.max(0, w - 10));
        font.draw(g, label, x + (w - font.width(label, 10)) / 2, y + 5, 10, TEXT);
    }

    protected void text(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        CustomFont.regular().draw(g, text, x, y, 11, color);
    }

    protected void footer(GuiGraphicsExtractor g, String label) {
        g.fill(left + 1, bodyBottom + 6, left + panelWidth - 1, bodyBottom + 7, ThemeColors.line());
        CustomFont.regular().draw(g, CustomFont.regular().ellipsize(label, 9, Math.max(0, panelWidth - 28)),
                left + 14, top + panelHeight - 15, 9, MUTED);
    }

    protected void scrollbar(GuiGraphicsExtractor g, int contentHeight) {
        int available = Math.max(1, bodyBottom - bodyTop);
        maximumScroll = Math.max(0, contentHeight - available);
        scroll = Math.clamp(scroll, 0, maximumScroll);
        scrollBar.configure(left+panelWidth-7,bodyTop,2,available,16,scroll,maximumScroll);
        if (maximumScroll == 0) return;
        int barHeight = Math.max(16, available * available / Math.max(1, contentHeight));
        int position = bodyTop + (available - barHeight) * scroll / Math.max(1, maximumScroll);
        UiDraw.rounded(g, left + panelWidth - 7, position, 2, barHeight, 1, 0xFF64646F);
    }

    protected static List<String> wrap(String value, float maxWidth) {
        return CustomFont.regular().wrap(value, 11, Math.max(1, maxWidth));
    }

    private double panelX(double x) { return width * .5 + (x - width * .5) / drawnScale; }
    private double panelY(double y) { return height * .5 + (y - height * .5-drawnLift) / drawnScale; }
    private MouseButtonEvent panelEvent(MouseButtonEvent event) {
        return new MouseButtonEvent(panelX(event.x()), panelY(event.y()), event.buttonInfo());
    }

    @Override public final boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        var local=panelEvent(event);
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && scrollBar.press(local.x(),local.y())){scroll=(int)Math.round(scrollBar.value());return true;}
        return panelMouseClicked(local, doubled);
    }
    @Override public final boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        var local=panelEvent(event);
        if(scrollBar.drag(local.y())){scroll=(int)Math.round(scrollBar.value());return true;}
        return panelMouseDragged(local, dx / drawnScale, dy / drawnScale);
    }
    @Override public final boolean mouseReleased(MouseButtonEvent event) {
        if(scrollBar.release())return true;
        return panelMouseReleased(panelEvent(event));
    }
    @Override public final boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return panelMouseScrolled(panelX(x), panelY(y), horizontal, vertical);
    }
    protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        return super.mouseDragged(event, dx, dy);
    }
    protected boolean panelMouseReleased(MouseButtonEvent event) { return super.mouseReleased(event); }

    protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) for (Action action : List.copyOf(actions)) if (action.contains(event.x(), event.y())) {
            action.click.run(); return true;
        }
        return super.mouseClicked(event, doubled);
    }
    protected boolean panelMouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x >= left && x < left + panelWidth && y >= bodyTop && y < bodyBottom) {
            scroll = Math.clamp(scroll - (int)Math.round(vertical * 28), 0, maximumScroll);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
}
