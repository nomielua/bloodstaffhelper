package ru.bloodstaff.client.hud;

import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodstaff.client.config.ClientConfig;
import ru.bloodstaff.client.gui.UiIcons;
import ru.bloodstaff.client.staff.StaffModules;

public final class StaffWidgets {
    private record Row(String name, long value) {}
    private StaffWidgets() {}
    public static void status(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        if (!preview && (!c.staffWorkspace.status || !StaffModules.connected())) return;
        String label = preview ? HudStyle.tr(c, "Наблюдение · Смена", "Spectator · Shift") : StaffModules.statusLabel();
        int width = Math.max(150, HudStyle.strongWidth(label) + 37), height = 25;
        HudRenderer.begin(g, "staffStatus", c.staffWorkspace.statusPosition, "LEFT", false, width, height);
        try {
            if (c.background) HudStyle.panel(g, width, height, c);
            UiIcons.draw(g, "shield", 7, 6, 13, HudStyle.MUTED);
            HudStyle.strong(g, label, 26, 8, HudStyle.TEXT, true);
        } finally { g.pose().popMatrix(); }
    }
    private static HudRenderer.Bounds timerBounds;
    private static double timerScale;
    private static int timerChoiceY, timerChoiceWidth, timerStopY;
    public static void timer(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        timerBounds = null; timerStopY = -1;
        var s = c.spectatorTimer; var clock = StaffModules.clock();
        if (!preview && s.onlyWhileSpectating && !clock.running()) return;
        long seconds = preview ? 1254 : clock.millis() / 1000;
        String value = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        boolean question = !preview && clock.prompting();
        String prompt = HudStyle.tr(c, "Оставлять вас в режиме слежки?", "Stay in tracking mode?");
        int baseHeight = c.hudTitle("spectatorTimer") ? 56 : 28;
        int width = question ? Math.max(240, HudStyle.strongWidth(prompt) + 20) : 160;
        boolean stoppable = !preview && clock.running() && !question;
        int height = baseHeight + (question ? 77 : stoppable ? 27 : 0);
        var placed = HudRenderer.begin(g, "spectatorTimer", s.position, s.alignment, s.bottom, width, height);
        try {
            if (c.background && s.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("spectatorTimer")) {
                UiIcons.draw(g, "clock", 7, 6, 13, HudStyle.MUTED);
                HudStyle.strong(g, HudStyle.tr(c, "Время в спектаторах", "Spectator time"), 25, 7, HudStyle.TEXT, s.shadow);
            }
            int y = c.hudTitle("spectatorTimer") ? 30 : 8;
            HudStyle.strong(g, value, 10, y, HudStyle.TEXT, s.shadow);
            long now = System.nanoTime() / 1_000_000L;
            String state = clock.exitGrace() ? HudStyle.tr(c, "выход · ", "leaving · ") + clock.remainingSeconds(now) + HudStyle.tr(c, " с", "s")
                    : clock.retained() ? HudStyle.tr(c, "слежка", "tracking")
                    : preview || clock.running() ? HudStyle.tr(c, "наблюдение", "watching")
                    : clock.waiting() ? HudStyle.tr(c, "переход", "joining") : HudStyle.tr(c, "пауза", "paused");
            HudStyle.label(g, state, width - 8 - HudStyle.labelWidth(state), y + 1, HudStyle.MUTED, s.shadow);
            if (stoppable) {
                timerStopY = baseHeight + 1;
                choice(g,c,8,timerStopY,width-16,HudStyle.tr(c,"Завершить", "Stop"),false);
                timerBounds = placed; timerScale = HudRenderer.renderedScale("spectatorTimer");
            }
            if (question) {
                HudStyle.strong(g, prompt, 10, baseHeight + 2, HudStyle.TEXT, s.shadow);
                String automatic = HudStyle.tr(c, "Автоматически Нет через ", "Automatic No in ") + clock.remainingSeconds(now)
                        + HudStyle.tr(c, " с", "s");
                HudStyle.label(g, automatic, 10, baseHeight + 17, HudStyle.MUTED, s.shadow);
                int buttonWidth = (width - 26) / 2, buttonY = baseHeight + 33;
                choice(g, c, 8, buttonY, buttonWidth, HudStyle.tr(c, "Да", "Yes"), true);
                choice(g, c, 18 + buttonWidth, buttonY, buttonWidth, HudStyle.tr(c, "Нет", "No"), false);
                HudStyle.label(g, HudStyle.tr(c, "Откройте чат, чтобы выбрать", "Open chat to choose"), 10, baseHeight + 61, HudStyle.MUTED, s.shadow);
                timerBounds = placed; timerScale = HudRenderer.renderedScale("spectatorTimer");
                timerChoiceY = buttonY; timerChoiceWidth = buttonWidth;
            }
        } finally { g.pose().popMatrix(); }
    }
    private static void choice(GuiGraphicsExtractor g, ClientConfig c, int x, int y, int width, String label, boolean yes) {
        int color = yes ? c.accent : c.backgroundColor;
        ru.bloodstaff.client.gui.LiquidGlass.surface(g, x, y, width, 20, 5,
                ru.bloodstaff.client.gui.UiDraw.alpha(color, yes ? 130 : 170), c);
        ru.bloodstaff.client.gui.UiDraw.outline(g, x, y, width, 20, 5,
                ru.bloodstaff.client.gui.UiDraw.alpha(yes ? c.accent : 0xB6B7BF, 150));
        HudStyle.strong(g, label, x + (width - HudStyle.strongWidth(label)) / 2, y + 6, HudStyle.TEXT, false);
    }
    public static boolean clickTimer(double x, double y, int button) {
        var clock = StaffModules.clock();
        if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || timerBounds == null || timerScale <= 0 || !clock.running()
                || !timerBounds.equals(HudRenderer.bounds().get("spectatorTimer"))) return false;
        double localX = (x - timerBounds.x()) / timerScale, localY = (y - timerBounds.y()) / timerScale;
        if (timerStopY >= 0 && localX >= 8 && localX < timerBounds.width()/timerScale-8
                && localY >= timerStopY && localY < timerStopY+20) {
            StaffModules.stopTimer(); timerBounds=null; return true;
        }
        if (!clock.prompting()) return false;
        if (localY < timerChoiceY || localY >= timerChoiceY + 20) return false;
        boolean yes = localX >= 8 && localX < 8 + timerChoiceWidth;
        boolean no = localX >= 18 + timerChoiceWidth && localX < 18 + 2 * timerChoiceWidth;
        if (!yes && !no) return false;
        clock.choose(yes, System.nanoTime() / 1_000_000L);
        FeatureAlerts.clearOwner("spectatorTimer"); timerBounds = null; return true;
    }
    public static void stats(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var s = c.staffStats; var counts = StaffModules.counters(); var rows = new ArrayList<Row>();
        if (s.showBans) rows.add(new Row(HudStyle.tr(c, "Баны", "Bans"), preview ? 12 : counts.bans));
        if (s.showMutes) rows.add(new Row(HudStyle.tr(c, "Муты", "Mutes"), preview ? 28 : counts.mutes));
        if (s.showVoiceMutes) rows.add(new Row(HudStyle.tr(c, "Войсмуты", "Voice mutes"), preview ? 7 : counts.voiceMutes));
        if (s.showReports) rows.add(new Row(HudStyle.tr(c, "Закрытые репорты", "Closed reports"), preview ? 34 : counts.reports));
        if (rows.isEmpty() && !preview) return;
        int width = 174, start = c.hudTitle("staffStats") ? 28 : 6, height = start + Math.max(1, rows.size()) * 17 + 3;
        HudRenderer.begin(g, "staffStats", s.position, s.alignment, s.bottom, width, height);
        try {
            if (c.background && s.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("staffStats")) {
                UiIcons.draw(g, "shield", 7, 6, 13, HudStyle.MUTED);
                HudStyle.strong(g, HudStyle.tr(c, "Моя модерация", "My moderation"), 25, 7, HudStyle.TEXT, s.shadow);
            }
            int y = start;
            for (Row row : rows) {
                HudStyle.text(g, row.name, 9, y, HudStyle.MUTED, s.shadow);
                String number = Long.toString(row.value);
                HudStyle.strong(g, number, width - 9 - HudStyle.strongWidth(number), y, HudStyle.TEXT, s.shadow);
                y += 17;
            }
            if (rows.isEmpty()) HudStyle.label(g, HudStyle.tr(c, "Выберите счётчики", "Choose counters"), 9, y, HudStyle.FAINT, s.shadow);
        } finally { g.pose().popMatrix(); }
    }
}
