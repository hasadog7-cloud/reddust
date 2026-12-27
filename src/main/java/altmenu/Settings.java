package altmenu;

import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

/** Genel ayarlar. Su an tek ayar: sunucu kaynak paketi (varsayilan acik). */
final class Settings {
    private Settings() {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu-texture.txt");
    private static volatile boolean textures = load();

    private static boolean load() {
        try { return !Files.readString(FILE).trim().equals("0"); } catch (Exception e) { return true; }
    }
    static boolean textures() { return textures; }

    private static final Path CARDS = FabricLoader.getInstance().getConfigDir().resolve("altmenu-kart.txt");
    private static int cards = loadCards();
    private static int loadCards() {
        try { return Math.max(1, Math.min(10, Integer.parseInt(Files.readString(CARDS).trim()))); } catch (Exception e) { return 10; }
    }
    static int cards() { return cards; }
    static void nextCards() {
        cards = cards <= 1 ? 10 : cards - 1;
        try { AtomicFiles.writeString(CARDS, String.valueOf(cards)); } catch (Exception e) { Log.error("Settings", e); }
    }
    static void toggleTextures() {
        textures = !textures;
        try { AtomicFiles.writeString(FILE, textures ? "1" : "0"); } catch (Exception e) { Log.error("Settings", e); }
    }
}
