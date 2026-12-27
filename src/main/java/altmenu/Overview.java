package altmenu;

import java.util.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;

/** Ana ekran: defter gibi sayfalanan karakter kartlari. Isme dokununca detay ve sohbet acilir. */
class Overview extends DarkScreen {
    private static final int[] COLOR = {0xFF5555, 0xFFFF55, 0x55FF55};
    private static final int ROWS = 12;
    private final net.minecraft.client.gui.screens.Screen parent;
    private List<String> bots = List.of();
    private final List<Button> titles = new ArrayList<>(), goes = new ArrayList<>(), links = new ArrayList<>();
    private final List<StringWidget[]> info = new ArrayList<>();
    private StringWidget total;
    private int w, ticks, page, shown = ROWS;

    Overview(net.minecraft.client.gui.screens.Screen parent) { super(Component.literal("AltMenu")); this.parent = parent; }

    private Button button(String text, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, width, 20).build());
    }

    @Override protected void init() {
        var server = minecraft.getCurrentServer();
        if (server != null && !server.ip.startsWith("127.0.0.1")) Panel.address = server.ip;
        if (Panel.address == null) Panel.address = Switcher.saved();
        EditBox address = new EditBox(font, 5, 5, Math.max(60, Math.min(220, width - 200)), 20, Component.literal("Sunucu adresi"));
        address.setMaxLength(128);
        address.setHint(Component.literal("Sunucu adresini yaz"));
        address.setValue(Panel.address == null ? "" : Panel.address);
        address.setResponder(s -> Panel.address = s.trim());
        addRenderableWidget(address);

        button("Kart: " + Settings.cards(), width - 190, 5, 80, () -> { Settings.nextCards(); page = 0; rebuildWidgets(); });

        button("Texture: " + (Settings.textures() ? "Açık" : "Kapalı"), width - 105, 5, 100,
            () -> { Settings.toggleTextures(); rebuildWidgets(); });

        List<String> all = AltMenu.ordered(AltMenu.joining);
        int most = Math.max(1, Math.min(5, (width - 10) / 100));
        int want = Settings.cards();
        int lines = want > most && height >= 240 ? 2 : 1;
        int cols = Math.min(most, (want + lines - 1) / lines);
        int per = Math.min(want, cols * lines);
        int pages = Math.max(1, (all.size() + per - 1) / per);
        page = Math.floorMod(page, pages);
        bots = all.subList(Math.min(all.size(), page * per), Math.min(all.size(), (page + 1) * per));
        titles.clear();
        goes.clear();
        links.clear();
        info.clear();
        ticks = 0;
        int count = Math.max(1, Math.min(cols, bots.size()));
        w = Math.min(count == 1 ? 300 : count <= 3 ? 180 : 140, (width - 10) / count - 5);
        int left0 = (width - count * (w + 5)) / 2;
        // iki sira varsa bilgi satiri sayisi ekran yuksekligine gore
        int block = bots.size() > cols ? (height - 70) / 2 : height - 70;
        shown = Math.max(1, Math.min(ROWS, (block - 45) / 11));
        for (int k = 0; k < bots.size(); k++) {
            String n = bots.get(k);
            int x = left0 + (k % cols) * (w + 5), top = 30 + (k / cols) * (45 + shown * 11);
            titles.add(button(n, x, top, w, () -> minecraft.gui.setScreen(new Panel(this, n))));
            StringWidget[] rows = new StringWidget[ROWS];
            for (int i = 0; i < ROWS; i++) {
                rows[i] = new StringWidget(x, top + 23 + i * 11, w, 10, Component.literal(""), font);
                if (i < shown) addRenderableWidget(rows[i]);
            }
            info.add(rows);
            goes.add(button("Geç", x, top + 24 + shown * 11, w / 2 - 1, () -> Switcher.go(minecraft, n)));
            links.add(button("Bağlan", x + w / 2 + 1, top + 24 + shown * 11, w / 2 - 1, () -> {
                Bot bot = Bot.ALL.get(n);
                if (bot != null && bot.online()) { bot.reason = "Kesildi"; bot.disconnect(); }
                else if (Auto.waiting(n) >= 0) Auto.cancel(n);
                else Switcher.connect(minecraft, n);
                ticks = 0;
            }));
        }
        if (all.isEmpty())
            addRenderableWidget(new StringWidget(5, 60, width - 10, 10, Component.literal("Karakter yok: Hesaplar'dan ekle"), font));
        total = addRenderableWidget(new StringWidget(5, height - 38, width - 10, 10, Component.literal(""), font));

        int y = height - 24, left = width / 2 - 138;
        button("Hesaplar", left, y, 50, () -> minecraft.gui.setScreen(new AltMenu.Accounts(this)));
        button("Kayıt", left + 52, y, 36, () -> minecraft.gui.setScreen(new Log(this)));
        button("Hepsini bağla", left + 90, y, 74, () -> { Switcher.connectAll(minecraft); ticks = 0; });
        button("Hepsini çıkar", left + 166, y, 74, Switcher::disconnectAll);
        button("Geri", left + 242, y, 34, this::onClose);
        if (pages > 1) {
            button("<", left - 21, y, 20, () -> { page--; rebuildWidgets(); });
            button(">", left + 278, y, 20, () -> { page++; rebuildWidgets(); });
        }
    }

    @Override public void tick() {
        if (ticks++ % 10 != 0) return;
        boolean proxied = Bot.ALL.values().stream().anyMatch(b -> b.online() && b.attached());
        for (int i = 0; i < bots.size(); i++) {
            String name = bots.get(i);
            Bot bot = Bot.ALL.get(name);
            int s = bot == null ? 0 : bot.status();
            boolean you = s != 0 && bot.attached();
            // oyuna dogrudan (aracisiz) bagli karakter
            boolean direct = s == 0 && !proxied && minecraft.level != null && name.equals(minecraft.getUser().getName());
            long wait = s == 0 ? Auto.waiting(name) : -1;
            titles.get(i).setMessage(Component.literal("● " + name).withColor(COLOR[direct ? 2 : s]));
            goes.get(i).active = !you && !direct;
            links.get(i).active = !you && !direct;
            links.get(i).setMessage(Component.literal(wait >= 0 ? "İptal" : s == 0 ? "Bağlan" : "Kes"));
            String[] text = new String[ROWS];
            Arrays.fill(text, "");
            text[0] = direct ? "Sen (doğrudan)" : you ? "Sen" : s == 2 ? "Arkada" : s == 1 ? "Bekliyor" : wait >= 0 ? "Sırada " + wait + " sn" : "Kapalı";
            if (bot != null && !direct) {
                text[1] = bot.pos();
                text[2] = bot.health < 0 ? "" : "Can " + (int) Math.ceil(bot.health) + "  Açlık " + bot.food;
                if (s != 0) {
                    text[0] += " " + bot.stats.uptime();
                    long[] c;
                    synchronized (bot.cache) { c = bot.cache.stats(); }
                    text[3] = String.format("Veri %.1f MB ", c[2] / 1048576.0) + bot.stats.ping();
                    // tek kartta daha cok ayrinti
                    boolean big = Settings.cards() == 1;
                    if (big) { text[4] = "Chunk " + c[0] + "  Varlık " + c[1]; text[5] = bot.stats.traffic(); }
                    int at = big ? 6 : 4;
                    List<String> last = bot.last(big ? Math.max(1, shown - at) : 1);
                    for (int r = 0; r < last.size() && at + r < ROWS; r++) text[at + r] = last.get(r);
                } else {
                    text[3] = "Çıkış: " + bot.closedAt;
                    String why = String.valueOf(bot.reason);
                    text[4] = font.plainSubstrByWidth(why, w);
                    text[5] = why.substring(text[4].length());
                }
            }
            for (int r = 0; r < ROWS; r++)
                info.get(i)[r].setMessage(Component.literal(font.plainSubstrByWidth(text[r], w)));
        }
        long stored = 0;
        for (Bot b : Bot.ALL.values())
            if (b.online()) synchronized (b.cache) { stored += b.cache.stats()[2]; }
        Runtime rt = Runtime.getRuntime();
        total.setMessage(Component.literal(String.format("Oyun RAM: %d / %d MB  |  Kayıtlar: %.1f MB",
            (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20, stored / 1048576.0)));
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
}
