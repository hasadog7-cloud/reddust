package altmenu;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;

/** Karakter basina guven modu anahtarlari (sadece arkadaki karaktere uygulanir). */
class Guard {
    static final int RANGE = 16; // blok
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu-koruma.txt");
    private static final Set<String> ON = ConcurrentHashMap.newKeySet(); // "oyuncu:isim" / "hasar:isim"
    static {
        try { if (Files.exists(FILE)) ON.addAll(Files.readAllLines(FILE)); } catch (Exception e) { Log.error("Guard", e); }
    }
    static boolean player(String name) { return ON.contains("oyuncu:" + name); }
    static boolean damage(String name) { return ON.contains("hasar:" + name); }
    /** Silinen hesabin guven modu anahtarlarini siler. */
    static void forget(String name) {
        if (ON.remove("oyuncu:" + name) | ON.remove("hasar:" + name) | ON.remove("dogum:" + name)) {
            try { AtomicFiles.writeLines(FILE, ON); } catch (Exception e) { Log.error("Guard", e); }
        }
    }
    /** Olunce otomatik yeniden dogma; varsayilan kapali. */
    static boolean respawn(String name) { return ON.contains("dogum:" + name); }
    static void toggle(String key) {
        if (!ON.remove(key)) ON.add(key);
        try { AtomicFiles.writeLines(FILE, ON); } catch (Exception e) { Log.error("Guard", e); }
    }
}
