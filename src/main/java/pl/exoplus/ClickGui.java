package pl.exoplus;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.*;

public class ClickGui extends Screen {
    static int ACCENT = 0xFF9D6BFF, theme = 0;
    private static final int[] COLORS = {0xFF9D6BFF, 0xFF4DA3FF, 0xFFFF5C6C, 0xFF45D98A, 0xFFFFA53D, 0xFFFF6BD6};
    private static final String[] COLOR_NAMES = {"Fiolet", "Niebieski", "Czerwony", "Zielony", "Pomarańcz", "Róż"};
    private static final String[] TABS = {"UI", "Windows", "Hud", "Theme", "Search"};
    private static final int TAB_W = 58;
    private static int tab = 0;
    private String query = "";
    private static final int W = 100, H = 14;
    record Module(int cat, String name, String field, String... settings) { }
    private static final String[] CATS = {"Combat", "Movement", "Visual", "Player"};
    static final List<Module> MODULES = List.of(
        new Module(0, "Hit Effects", "hitEnabled", "hitParticles", "hitSound", "hitMarker", "hitCombo", "hitRainbow", "hitStyle", "hitAmount", "hitFx"),
        new Module(0, "No Friend Dmg", "noFriendDamage"),
        new Module(1, "No Jump Delay", "noJumpDelay"),
        new Module(1, "No Push", "npEnabled", "npEntities", "npFluids", "npBlocks"),
        new Module(1, "Inv Move", "invMove"),
        new Module(2, "Tracers", "enabled", "players", "friends", "monsters", "stem", "distanceColor", "maxDistance", "pos"),
        new Module(2, "Name Tags", "ntEnabled", "ntItems", "ntEnchants", "ntPing", "ntDistance", "ntRange"),
        new Module(2, "ESP", "espEnabled", "espTracer"),
        new Module(2, "Anti Trap", "atEnabled", "atStands", "atMinecarts", "atBoats", "atFrames", "atItems"),
        new Module(3, "Fast Place", "fpEnabled", "fpBlocksOnly", "fpCooldown"),
        new Module(3, "Name Protect", "protEnabled", "protRainbow", "protStar"),
        new Module(3, "FPS Boost", "fpsBoost", "fpsCull"));
    private final Set<String> open = new HashSet<>();
    private record Row(int x, int y, Runnable left, Runnable right) { }
    private final List<Row> rows = new ArrayList<>();
    private int scroll;
    private String status = "PPM = ustawienia";

    static void setTheme(int i) {
        theme = Math.floorMod(i, COLORS.length);
        ACCENT = COLORS[theme];
    }

    private static void round(DrawContext g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + h, color);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, color);
        g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 3, x + 1, y + h - 3, color);
        g.fill(x + w - 1, y + 3, x + w, y + h - 3, color);
    }

    public ClickGui() { super(Text.literal("Exo")); }

    private void row(DrawContext g, int x, int y, int mx, int my, String text, String value, boolean on, Runnable l, Runnable r) {
        boolean hover = mx >= x && mx < x + W && my >= y && my < y + H;
        round(g, x, y + 1, W, H - 1, hover ? 0xE0454C5C : 0xC8222733);
        if (on) g.fill(x + 1, y + 4, x + 3, y + H - 3, ACCENT);
        g.drawText(textRenderer, text, x + 6, y + 3, on ? ACCENT : 0xFFD0CDDA, false);
        g.drawText(textRenderer, value, x + W - 4 - textRenderer.getWidth(value), y + 3, 0xFF8A8799, false);
        rows.add(new Row(x, y, l, r));
    }

    private void setting(DrawContext g, int x, int y, int mx, int my, String f) {
        Object v = Exo.get(f);
        String label = f.replaceFirst("^(hit|np|at|fp|nt|prot|fps|esp)(?=[A-Z])", "");
        if (v instanceof Boolean b) row(g, x, y, mx, my, "  " + label, b ? "on" : "off", false,
                () -> Exo.set(f, !b), () -> Exo.set(f, !b));
        else if (v instanceof Integer i) {
            int step = f.equals("maxDistance") || f.equals("ntRange") ? 16 : 1;
            int max = f.equals("maxDistance") || f.equals("ntRange") ? 256 : f.equals("pos") ? 2 : f.equals("fpCooldown") ? 4 : 10;
            row(g, x, y, mx, my, "  " + label, "" + i, false,
                    () -> Exo.set(f, Math.min(max, i + step)), () -> Exo.set(f, Math.max(0, i - step)));
        }
    }

    private int barX() { return width / 2 - TABS.length * TAB_W / 2; }

    private int header(DrawContext g, int x, int y, String title) {
        round(g, x, y, W, 17, 0xE0323949);
        g.drawCenteredTextWithShadow(textRenderer, title, x + W / 2, y + 5, ACCENT);
        return y + 18;
    }

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x50000000);
        rows.clear();
        if (tab == 0 || tab == 4) modules(g, mx, my);
        else {
            int x = width / 2 - W / 2, y = 44 - scroll;
            if (tab == 1) windows(g, x, y, mx, my);
            else if (tab == 2) hud(g, x, y, mx, my);
            else themes(g, x, y, mx, my);
        }
        // górny pasek na wierzchu
        round(g, barX() - 3, 5, TABS.length * TAB_W + 6, 22, 0xF04A5263);
        for (int i = 0; i < TABS.length; i++) {
            int x = barX() + i * TAB_W;
            if (i == tab) round(g, x, 7, TAB_W, 18, 0xFF636B7D);
            g.drawCenteredTextWithShadow(textRenderer, TABS[i], x + TAB_W / 2, 12, i == tab ? ACCENT : 0xFFFFFFFF);
        }
        if (tab == 4) g.drawCenteredTextWithShadow(textRenderer, "Szukaj: " + query + "_", width / 2, 32, 0xFFFFFFFF);
        g.drawTextWithShadow(textRenderer, status, 6, height - 11, 0xFFBBBBBB);
    }

    private void modules(DrawContext g, int mx, int my) {
        int cols = Math.max(1, Math.min(CATS.length, width / (W + 6)));
        int left = (width - cols * (W + 6) + 6) / 2;
        int[] bottom = new int[cols];
        Arrays.fill(bottom, 44 - scroll);
        for (int c = 0; c < CATS.length; c++) {
            int col = c % cols, x = left + col * (W + 6);
            int y = header(g, x, bottom[col], CATS[c]);
            for (Module m : MODULES) {
                if (m.cat() != c) continue;
                if (tab == 4 && !m.name().toLowerCase().contains(query.toLowerCase())) continue;
                row(g, x, y, mx, my, m.name(), m.settings().length > 0 ? (open.contains(m.name()) ? "-" : "+") : "", Exo.on(m.field()),
                        () -> Exo.set(m.field(), !Exo.on(m.field())),
                        () -> { if (!open.remove(m.name())) open.add(m.name()); });
                y += H;
                if (open.contains(m.name()))
                    for (String f : m.settings()) { setting(g, x, y, mx, my, f); y += H; }
            }
            bottom[col] = y + 8;
        }
    }

    private void hud(DrawContext g, int x, int y, int mx, int my) {
        y = header(g, x, y, "Hud");
        Runnable a = () -> ExoPlus.logoutSpots = !ExoPlus.logoutSpots;
        row(g, x, y, mx, my, "Logout Spots", ExoPlus.logoutSpots ? "on" : "off", ExoPlus.logoutSpots, a, a); y += H;
        Runnable b = () -> ExoPlus.arrayList = !ExoPlus.arrayList;
        row(g, x, y, mx, my, "Lista funkcji", ExoPlus.arrayList ? "on" : "off", ExoPlus.arrayList, b, b); y += H;
        Runnable c = () -> ExoPlus.hover = !ExoPlus.hover;
        row(g, x, y, mx, my, "Air Stuck lewit.", ExoPlus.hover ? "on" : "off", ExoPlus.hover, c, c); y += H;
        row(g, x, y, mx, my, "Cząsteczki", ExoPlus.HITS[ExoPlus.hitType], false,
                () -> ExoPlus.hitType = (ExoPlus.hitType + 1) % ExoPlus.HITS.length,
                () -> ExoPlus.hitType = (ExoPlus.hitType + ExoPlus.HITS.length - 1) % ExoPlus.HITS.length);
    }

    private void themes(DrawContext g, int x, int y, int mx, int my) {
        y = header(g, x, y, "Theme");
        for (int i = 0; i < COLORS.length; i++) {
            int n = i;
            Runnable pick = () -> setTheme(n);
            row(g, x, y, mx, my, COLOR_NAMES[i], "", theme == i, pick, pick);
            g.fill(x + W - 12, y + 4, x + W - 5, y + 11, COLORS[i]);
            y += H;
        }
    }

    private void windows(DrawContext g, int x, int y, int mx, int my) {
        y = header(g, x, y, "Configi");
        for (int i = 1; i <= 3; i++) {
            int n = i;
            row(g, x, y, mx, my, "Profil " + n, "L / P", false,
                    () -> status = Exo.loadProfile(n) ? "Wczytano profil " + n : "Brak profilu " + n,
                    () -> { Exo.saveProfile(n); status = "Zapisano profil " + n; });
            y += H;
        }
        Runnable ex = () -> { client.keyboard.setClipboard(Exo.export()); status = "Config w schowku"; };
        row(g, x, y, mx, my, "Eksport", "", false, ex, ex); y += H;
        Runnable im = () -> status = Exo.load(client.keyboard.getClipboard()) ? "Zaimportowano" : "Zły config w schowku";
        row(g, x, y, mx, my, "Import", "", false, im, im);
    }

    @Override
    public boolean charTyped(char ch, int mods) {
        if (tab == 4 && query.length() < 20) query += ch;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (tab == 4 && key == 259 && !query.isEmpty()) {
            query = query.substring(0, query.length() - 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (my >= 5 && my < 27) {
            int i = (int) Math.floor((mx - barX()) / TAB_W);
            if (i >= 0 && i < TABS.length) { tab = i; scroll = 0; }
            return true;
        }
        for (Row r : rows)
            if (mx >= r.x() && mx < r.x() + W && my >= r.y() && my < r.y() + H) {
                (button == 1 ? r.right() : r.left()).run();
                return true;
            }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, scroll - (int) (v * 14));
        return true;
    }

    @Override
    public void removed() {
        Exo.save();
        ExoPlus.saveSettings();
    }

    @Override
    public boolean shouldPause() { return false; }
}
