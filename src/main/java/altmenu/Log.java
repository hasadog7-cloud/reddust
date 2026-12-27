package altmenu;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Hatalar ve asamalar: oyun icinde gorulur, config/altmenu-kayit.txt dosyasina da yazilir. */
class Log extends DarkScreen {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu-kayit.txt");
    private static final List<String> LINES = new ArrayList<>();
    static {
        try { if (Files.exists(FILE)) LINES.addAll(Files.readAllLines(FILE)); } catch (Exception e) { e.printStackTrace(); }
    }

    private static int diskLines;

    static synchronized void add(String s) {
        String entry = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")) + " " + s.replace('\n', ' ');
        LINES.add(entry);
        while (LINES.size() > 400) LINES.remove(0);
        try {
            if (++diskLines >= 400) {
                AtomicFiles.writeLines(FILE, LINES);
                diskLines = 0;
            } else {
                Files.writeString(FILE, entry + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }
    private static final Map<String, Integer> SEEN = new HashMap<>();

    /** Ayrintili hata: nerede, ne, sebep zinciri ve cagri satirlari. Tekrarlayan hata kaydi doldurmaz. */
    static synchronized void error(String where, Throwable t) {
        t.printStackTrace();
        int n = SEEN.merge(where + "|" + t.getClass().getName(), 1, Integer::sum);
        if (n > 3 && n != 10 && n != 100 && n % 1000 != 0) return;
        add("HATA [" + where + "] (" + n + ". kez) " + t);
        int depth = 0;
        for (Throwable c = t; c != null && depth < 4; c = c.getCause(), depth++) {
            if (depth > 0) add("  sebep: " + c);
            StackTraceElement[] s = c.getStackTrace();
            for (int i = 0; i < s.length; i++)
                if (i < 6 || s[i].getClassName().startsWith("altmenu")) add("    " + s[i]);
        }
    }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("yok");
    }

    /** Gonderilecek rapor: surumler, ayarlar, karakterler, kayit ve oyun logunun ilgili satirlari. */
    static String report() {
        StringBuilder r = new StringBuilder("=== AltMenu rapor ===\n");
        Runtime rt = Runtime.getRuntime();
        r.append("reddustpanel ").append(version("reddustpanel")).append("  minecraft ").append(version("minecraft"))
            .append("  fabric-api ").append(version("fabric-api")).append("  java ").append(System.getProperty("java.version")).append('\n');
        r.append("texture ").append(Settings.textures() ? "açık" : "kapalı")
            .append("  RAM ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append('/').append(rt.maxMemory() >> 20).append(" MB\n");
        r.append("modlar: ");
        for (var m : FabricLoader.getInstance().getAllMods()) {
            String id = m.getMetadata().getId();
            if (!id.startsWith("fabric-")) r.append(id).append(' ');
        }
        r.append('\n');
        for (Bot b : Bot.ALL.values())
            r.append(b.name).append(": durum ").append(b.status()).append(b.attached() ? " (sen)" : "")
                .append("  ").append(b.world()).append("  son sebep: ").append(b.reason).append('\n');
        r.append("\n=== kayıt ===\n");
        for (String line : copy()) r.append(line).append('\n');
        r.append("\n=== oyun logu ===\n");
        try {
            Deque<String> found = new ArrayDeque<>();
            var game = FabricLoader.getInstance().getGameDir().resolve("logs/latest.log");
            var text = new String(Files.readAllBytes(game), java.nio.charset.StandardCharsets.UTF_8);
            for (String line : text.split("\n")) {
                if (line.contains("[CHAT]")) continue;
                String low = line.toLowerCase(Locale.ROOT);
                if (low.contains("altmenu") || low.contains("resource pack") || low.contains("resourcepack")
                        || low.contains("download") || low.contains("/error]")) {
                    // adresteki anahtar gibi bilgiler gitmesin
                    found.add(line.replaceAll("\\?\\S+", "?..."));
                    if (found.size() > 80) found.removeFirst();
                }
            }
            for (String line : found) r.append(line).append('\n');
        } catch (Exception e) { r.append("okunamadı: ").append(e).append('\n'); }
        return r.toString();
    }

    private static synchronized List<String> copy() { return new ArrayList<>(LINES); }

    private final Screen parent;
    private int back; // kac satir geriye bakiliyor

    Log(Screen parent) { super(Component.literal("Kayıt")); this.parent = parent; }

    private String done = "Kopyala";

    private void button(String text, int x, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, height - 26, 60, 20).build());
    }

    @Override protected void init() {
        List<String> wrapped = new ArrayList<>();
        for (String m : copy())
            while (!m.isEmpty()) {
                String part = font.plainSubstrByWidth(m, width - 10);
                if (part.isEmpty()) break;
                wrapped.add(part);
                m = m.substring(part.length());
            }
        int rows = Math.max(1, (height - 36) / 11);
        back = Math.max(0, Math.min(back, wrapped.size() - rows));
        int end = wrapped.size() - back;
        int y = 5;
        for (int i = Math.max(0, end - rows); i < end; i++) {
            addRenderableWidget(new StringWidget(5, y, width - 10, 10, Component.literal(wrapped.get(i)), font));
            y += 11;
        }
        int x = width / 2 - 154;
        button("Eski", x, () -> { back += rows; rebuildWidgets(); });
        button("Yeni", x + 62, () -> { back -= rows; rebuildWidgets(); });
        button(done, x + 124, () -> {
            String text = report();
            minecraft.keyboardHandler.setClipboard(text);
            try { Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("altmenu-rapor.txt"), text); }
            catch (Exception e) { error("rapor yazma", e); }
            done = "Kopyalandı";
            rebuildWidgets();
        });
        button("Temizle", x + 186, () -> { synchronized (Log.class) { LINES.clear(); SEEN.clear(); diskLines = 0; try { AtomicFiles.writeLines(FILE, LINES); } catch (Exception e) { e.printStackTrace(); } } add("Kayıt temizlendi"); rebuildWidgets(); });
        button("Geri", x + 248, this::onClose);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
}
