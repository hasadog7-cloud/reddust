package altmenu;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public class AltMenu implements ClientModInitializer {
    static final List<String> names = new java.util.concurrent.CopyOnWriteArrayList<>();
    static final Set<String> joining = new LinkedHashSet<>();
    static String main = "";
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu.txt");

    @Override public void onInitializeClient() {
        Codec.translate = k -> net.minecraft.locale.Language.getInstance().getOrDefault(k);
        load();
        Keys.register();
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)
                Log.add("Kopma ekranı: " + screen.getNarrationMessage().getString());
            boolean list = screen instanceof JoinMultiplayerScreen;
            if (!list && !(screen instanceof net.minecraft.client.gui.screens.PauseScreen
                    || screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)) return;
            // her sey tek dugmenin arkasinda
            Screens.getWidgets(screen).add(Button.builder(Component.literal("AltMenu"), b -> mc.gui.setScreen(new Overview(screen)))
                .bounds(5, list ? h - 25 : 5, list ? 60 : 80, 20).build());
        });
    }

    public static void open(net.minecraft.client.gui.screens.Screen parent) {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new Overview(parent));
    }

    public static void toMain() {
        Keys.toMain(net.minecraft.client.Minecraft.getInstance());
    }

    /** Ana hesap listenin basinda. */
    static List<String> ordered(Collection<String> list) {
        List<String> out = new ArrayList<>(list);
        if (out.remove(main)) out.add(0, main);
        return out;
    }

    // Dosya satiri: isim,katil(0/1),ana(0/1)
    static void load() {
        try {
            if (!Files.exists(FILE)) return;
            for (String line : Files.readAllLines(FILE)) {
                String[] p = line.trim().split(",");
                if (p.length < 3) continue;
                String nm = p[0].trim();
                if (nm.isEmpty() || names.contains(nm)) continue;
                names.add(nm);
                if (p[1].trim().equals("1")) joining.add(nm);
                if (p[2].trim().equals("1")) main = nm;
            }
        } catch (Exception e) { Log.error("AltMenu", e); }
    }

    static void save() {
        try {
            AtomicFiles.writeLines(FILE, names.stream().map(n -> n + "," + (joining.contains(n) ? 1 : 0)
                + "," + (n.equals(main) ? 1 : 0)).toList());
        } catch (Exception e) { Log.error("AltMenu", e); }
    }

    static class Accounts extends DarkScreen {
        final Screen parent;
        EditBox input;
        int page;
        private String error = "";

        Accounts(Screen parent) { super(Component.literal("Hesaplar")); this.parent = parent; }

        void button(String text, int x, int y, int w, Runnable action) {
            addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, 20).build());
        }

        @Override protected void init() {
            int x = width / 2 - 130;
            input = new EditBox(font, x, 20, 200, 20, Component.literal("Isim"));
            input.setMaxLength(16);
            addRenderableWidget(input);
            button("+", x + 205, 20, 55, this::add);
            addRenderableWidget(new StringWidget(x, 8, 260, 10, Component.literal(error).withColor(0xFF5555), font));
            addRenderableWidget(new StringWidget(x, height - 42, 260, 10,
                Component.literal("İsme dokun: ana hesap (★) yap"), font));

            int rows = Math.max(1, (height - 90) / 22);
            int pages = Math.max(1, (names.size() + rows - 1) / rows);
            page %= pages;
            List<String> list = ordered(names);
            for (int i = page * rows; i < Math.min(list.size(), (page + 1) * rows); i++) {
                String n = list.get(i);
                int y = 48 + (i - page * rows) * 22;
                button((n.equals(main) ? "★ " : "") + n, x, y, 130, () -> {
                    main = n; select(n); done();
                });
                button(joining.contains(n) ? "Katılacak ✔" : "Katılmayacak", x + 135, y, 90, () -> {
                    if (joining.remove(n)) { if (n.equals(main)) main = ""; drop(n); } else select(n);
                    done();
                });
                button("Sil", x + 230, y, 30, () -> minecraft.gui.setScreen(new ConfirmScreen(yes -> {
                    if (yes) {
                        drop(n); Auto.forget(n); Guard.forget(n); names.remove(n); joining.remove(n); if (n.equals(main)) main = ""; save();
                    }
                    minecraft.gui.setScreen(this);
                }, Component.literal(n + " silinsin mi?"),
                    Component.literal("Tekrar bağlanma, giriş komutu ve güven modu ayarları da silinir."))));
            }
            button("Sayfa " + (page + 1) + "/" + pages, x, height - 30, 100, () -> { page++; rebuildWidgets(); });
            button("Geri", x + 160, height - 30, 100, this::onClose);
        }

        /** Listeden cikan karakter arkada bagli kalmasin. */
        void drop(String n) {
            Auto.cancel(n);
            Bot bot = Bot.ALL.get(n);
            if (bot != null && bot.online() && !bot.attached()) { bot.reason = "Listeden çıkarıldı"; bot.disconnect(); }
        }

        void select(String n) {
            joining.add(n);
        }

        void add() {
            String n = input.getValue().trim();
            if (n.isEmpty()) {
                String[] words = {"Tas", "Kurt", "Ay", "Demir", "Bulut"};
                Random r = new Random();
                n = words[r.nextInt(words.length)] + "_" + (1000 + r.nextInt(9000));
            }
            String typed = n;
            // sunucular buyuk-kucuk harf farkini ayni hesap sayar
            if (!typed.matches("[A-Za-z0-9_]{3,16}")) error = "İsim 3-16 karakter olmalı: harf, rakam, _";
            else if (names.stream().anyMatch(typed::equalsIgnoreCase)) error = "Bu isim zaten listede";
            else error = "";
            if (!error.isEmpty()) {
                String keep = input.getValue();
                rebuildWidgets();
                input.setValue(keep);
                return;
            }
            names.add(n);
            done();
        }

        void done() { save(); rebuildWidgets(); }

        @Override public boolean keyPressed(KeyEvent event) {
            if (event.isConfirmation() && input.isFocused()) { add(); return true; }
            return super.keyPressed(event);
        }

        @Override public void onClose() { minecraft.gui.setScreen(parent); }
    }
}
