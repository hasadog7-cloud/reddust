package altmenu;

import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

class Panel extends DarkScreen {
    static String address; // son bulunulan yer, ana hesap cikinca da hatirlanir
    final String botName;
    StringWidget header;
    final Screen parent;
    final List<StringWidget> lines = new ArrayList<>();
    EditBox input;
    private Button link, go, playerGuard, damageGuard, again, command;
    private StringWidget data;
    private Button clickMode, clickEvery, respawn;
    /** Gonderilenler sadece bellekte tutulur (sifre icerebilir). */
    private static final Map<String, List<String>> SENT = new HashMap<>();
    private int back, recall; // sohbette kac satir geride, gecmiste kac mesaj geride
    final Button[] walk = new Button[4];
    static final int[][] DIR = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    Panel(Screen parent, String botName) { super(Component.literal(botName)); this.parent = parent; this.botName = botName; }

    Button button(String text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, 20).build());
    }
    Bot bot() { return Bot.ALL.get(botName); }
    private AutoClick auto() { return Hand.of(minecraft, botName); }

    @Override protected void init() {
        int x = width / 2 - 150;
        header = new StringWidget(x, 50, 300, 10, Component.literal(""), font);
        addRenderableWidget(header);
        link = button("Bağlan", x, 5, 55, () -> {
            if (bot() != null && bot().online()) { bot().reason = "Kesildi"; bot().disconnect(); }
            else if (Auto.waiting(botName) >= 0) Auto.cancel(botName);
            else Switcher.connect(minecraft, botName);
        });
        go = button("Geç", x + 58, 5, 40, () -> Switcher.go(minecraft, botName));
        playerGuard = button("", x + 101, 5, 76, () -> Guard.toggle("oyuncu:" + botName));
        damageGuard = button("", x + 180, 5, 74, () -> Guard.toggle("hasar:" + botName));
        button("Geri", x + 257, 5, 43, this::onClose);
        again = button("", x, 27, 130, () -> Auto.toggleReconnect(botName));
        command = button("", x + 133, 27, 167, () -> {
            Auto.setCommand(botName, input.getValue());
            input.setValue("");
        });
        clickMode = button("", x, 72, 112, () -> { AutoClick a = auto(); if (a != null) a.nextMode(); });
        clickEvery = button("", x + 115, 72, 112, () -> { AutoClick a = auto(); if (a != null) a.nextInterval(); });
        respawn = button("", x + 230, 72, 70, () -> {
            if (bot() != null && bot().dead()) bot().respawn();
            else Guard.toggle("dogum:" + botName);
        });
        playerGuard.setTooltip(Tooltip.create(Component.literal("Açıkken: 16 blok içine yabancı oyuncu girerse karakter oyundan çıkar.")));
        damageGuard.setTooltip(Tooltip.create(Component.literal("Açıkken: karakter hasar alırsa oyundan çıkar.")));
        data = addRenderableWidget(new StringWidget(x, 61, 300, 10, Component.literal(""), font));

        lines.clear();
        for (int y = 96; y < height - 62; y += 11) {
            StringWidget line = new StringWidget(x, y, 300, 10, Component.literal(""), font);
            lines.add(line);
            addRenderableWidget(line);
        }
        input = new EditBox(font, x, height - 50, 240, 20, Component.literal("Mesaj"));
        input.setMaxLength(256);
        addRenderableWidget(input);
        button("Gönder", x + 245, height - 50, 55, this::sendInput);
        int y = height - 26;
        String[] labels = {"Kuzey", "Güney", "Batı", "Doğu"};
        for (int i = 0; i < 4; i++) {
            walk[i] = Button.builder(Component.literal(labels[i]), w -> {}).bounds(x + i * 76, y, 72, 20).build();
            addRenderableWidget(walk[i]);
        }
    }

    void sendInput() {
        if (bot() == null) return;
        String text = input.getValue();
        if (text.isBlank()) return;
        List<String> sent = SENT.computeIfAbsent(botName, k -> new ArrayList<>());
        sent.add(text);
        if (sent.size() > 20) sent.remove(0);
        back = recall = 0;
        bot().say(text);
        input.setValue("");
    }

    @Override public void tick() {
        for (int i = 0; i < 4; i++)
            if (bot() != null && minecraft.mouseHandler.isLeftPressed() && walk[i].isHovered()) bot().step(DIR[i][0], DIR[i][1]);
        header.setMessage(Component.literal(bot() == null ? botName + " - kapalı"
            : botName + " | " + bot().world() + " | " + bot().pos()));
        boolean online = bot() != null && bot().online(), you = online && bot().attached();
        long wait = online ? -1 : Auto.waiting(botName);
        link.setMessage(Component.literal(online ? "Kes" : wait >= 0 ? "İptal" : "Bağlan"));
        again.setMessage(Component.literal("Tekrar bağlan: " + (Auto.reconnect(botName) ? "AÇIK" : "kapalı")));
        command.setMessage(Component.literal(!input.getValue().isBlank() ? "Giriş komutu yap"
            : Auto.command(botName).isEmpty() ? "Giriş komutu: yok" : "Giriş komutu: VAR (sil)"));
        link.active = !you;
        AutoClick auto = auto();
        clickMode.active = clickEvery.active = auto != null;
        clickMode.setMessage(Component.literal("Oto tık: " + (auto != null ? AutoClick.NAMES[auto.mode()] : "kapalı")));
        clickEvery.setMessage(Component.literal("Süre: " + (auto != null ? auto.interval() : "-")));
        go.active = !you;
        playerGuard.setMessage(Component.literal("Oyuncu: " + (Guard.player(botName) ? "ÇIK" : "kapalı")));
        damageGuard.setMessage(Component.literal("Hasar: " + (Guard.damage(botName) ? "ÇIK" : "kapalı")));
        String detail = "";
        if (online) {
            long[] c;
            synchronized (bot().cache) { c = bot().cache.stats(); }
            detail = String.format("Chunk %d  Varlık %d  Veri %.1f MB  %s  %s", c[0], c[1], c[2] / 1048576.0,
                bot().stats.traffic(), bot().stats.ping());
        } else if (bot() != null) detail = "Çıkış " + bot().closedAt + ": " + bot().reason;
        data.setMessage(Component.literal(font.plainSubstrByWidth(detail, 300)));
        List<String> wrapped = new ArrayList<>();
        for (String m : bot() == null ? List.<String>of() : bot().last(200))
            while (!m.isEmpty()) {
                String part = font.plainSubstrByWidth(m, 300);
                if (part.isEmpty()) break;
                wrapped.add(part);
                m = m.substring(part.length());
            }
        back = Math.max(0, Math.min(back, wrapped.size() - lines.size()));
        int skip = Math.max(0, wrapped.size() - lines.size() - back);
        respawn.setMessage(Component.literal(bot() != null && bot().dead() ? "Yeniden doğ"
            : "Oto doğ: " + (Guard.respawn(botName) ? "AÇIK" : "yok")));
        for (int i = 0; i < lines.size(); i++)
            lines.get(i).setMessage(Component.literal(i + skip < wrapped.size() ? wrapped.get(i + skip) : ""));
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && input.isFocused()) { sendInput(); return true; }
        int move = event.key() == InputConstants.KEY_UP ? 1 : event.key() == InputConstants.KEY_DOWN ? -1 : 0;
        List<String> sent = SENT.getOrDefault(botName, List.of());
        if (move != 0 && input.isFocused() && !sent.isEmpty()) {
            recall = Math.max(0, Math.min(sent.size(), recall + move));
            input.setValue(recall == 0 ? "" : sent.get(sent.size() - recall));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        back = Math.max(0, back + (int) Math.signum(dy) * 3);
        return true;
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
}
