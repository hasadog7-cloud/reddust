package altmenu;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Otomatik isler: tekrar baglanma (karakter basina, varsayilan kapali), sirayla baglanma, giris komutu. */
final class Auto {
    private Auto() {}
    private static final Path ON_FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu-tekrar.txt");
    private static final Path CMD_FILE = FabricLoader.getInstance().getConfigDir().resolve("altmenu-giris.txt");
    private static final Path KEY_FILE = Path.of(System.getProperty("user.home", "."), ".altmenu.key");
    private static final Set<String> ON = ConcurrentHashMap.newKeySet();
    /** Cozulemeyen satirlar silinmesin diye oldugu gibi saklanir. */
    private static final Map<String, String> LOCKED = new ConcurrentHashMap<>();
    private static final Map<String, String> COMMANDS = new ConcurrentHashMap<>();
    /** Deneme oncesi bekleme (saniye); liste bitince vazgecilir. */
    static long[] delays = {15, 30, 60, 120, 300, 300};
    /** Bu kadar oyunda kalan baglantida deneme sayaci sifirlanir (ms). */
    static long stableMs = 5 * 60000;
    /** Iki baglanti arasi en az sure; sunucularin varsayilan siniri 4 sn. */
    static long gapMs = 5000;

    static {
        try {
            if (Files.exists(ON_FILE)) for (String line : Files.readAllLines(ON_FILE)) {
                String nm = line.trim();
                if (!nm.isEmpty()) ON.add(nm);
            }
        } catch (Exception e) { Log.error("Auto", e); }
        try {
            if (Files.exists(CMD_FILE)) for (String line : Files.readAllLines(CMD_FILE)) {
                int i = line.indexOf('=');
                if (i <= 0) continue;
                String name = line.substring(0, i), value = line.substring(i + 1);
                try { COMMANDS.put(name, Secret.open(value, KEY_FILE)); }
                catch (Exception e) { LOCKED.put(name, value); Log.error("giriş komutu çözülemedi " + name, e); }
            }
            // eski surumun duz metin satirlarini hemen sifrele
            if (!COMMANDS.isEmpty()) saveCommands(true);
        } catch (Exception e) { Log.error("Auto", e); }
    }

    /** Sifrelenemeyen komut diske yazilmaz, sadece bu oturumda kalir. */
    /** migrating: anahtar calismiyorsa eski dosyaya hic dokunma, yoksa komutlar silinir. */
    private static void saveCommands(boolean migrating) {
        List<String> lines = new ArrayList<>();
        boolean[] failed = {false};
        LOCKED.forEach((n, v) -> lines.add(n + "=" + v));
        COMMANDS.forEach((n, v) -> {
            try { lines.add(n + "=" + Secret.seal(v, KEY_FILE)); }
            catch (Exception e) { failed[0] = true; Log.error("giriş komutu kaydedilemedi " + n, e); Notify.show(n, "Giriş komutu diske kaydedilemedi"); }
        });
        if (migrating && failed[0]) return;
        try { AtomicFiles.writeLines(CMD_FILE, lines); } catch (Exception e) { Log.error("Auto", e); }
    }

    static boolean reconnect(String name) { return ON.contains(name); }
    static void toggleReconnect(String name) {
        if (!ON.remove(name)) ON.add(name);
        else cancel(name);
        try { AtomicFiles.writeLines(ON_FILE, ON); } catch (Exception e) { Log.error("Auto", e); }
    }

    /** Silinen hesabin tekrar baglanma ve giris komutu kayitlarini siler. */
    static void forget(String name) {
        cancel(name);
        if (ON.remove(name)) {
            try { AtomicFiles.writeLines(ON_FILE, ON); } catch (Exception e) { Log.error("Auto", e); }
        }
        if (COMMANDS.containsKey(name) || LOCKED.containsKey(name)) setCommand(name, "");
    }

    static String command(String name) { return COMMANDS.getOrDefault(name, ""); }
    /** Bos deger siler. Birden fazla komut ";/" ile ayrilir. */
    static void setCommand(String name, String value) {
        if (value.isBlank()) COMMANDS.remove(name); else COMMANDS.put(name, value.trim());
        LOCKED.remove(name);
        saveCommands(false);
    }

    /** address null ise "Baglan" dugmesiyle ayni yol izlenir. */
    private record Plan(String address, long due, int attempt) {}
    private static final Map<String, Plan> PLANS = new ConcurrentHashMap<>();
    private static volatile long lastStart;

    static void started() { lastStart = System.currentTimeMillis(); }
    static void cancel(String name) { PLANS.remove(name); }
    static void cancelAll() { PLANS.clear(); }
    static void queue(String name) { PLANS.put(name, new Plan(null, System.currentTimeMillis(), 0)); }

    /** Bekleyen baglanti icin kalan saniye, yoksa -1. */
    static long waiting(String name) {
        Plan p = PLANS.get(name);
        return p == null ? -1 : Math.max(0, (p.due() - System.currentTimeMillis() + 999) / 1000);
    }

    /** Baglanti kendiliginden koptugunda (kullanici kesmediyse) bot cagirir. */
    static void dropped(Bot bot, String detail, boolean wasPlaying) {
        if (!reconnect(bot.name) || wasPlaying) return;
        // hic oyuna girememis ilk baglanti tekrar denenmez (dogrulama, yanlis adres)
        if (bot.playedAt == 0 && bot.attempt == 0) return;
        if (Rejoin.refused(detail)) { Log.add(bot.name + ": sunucu geri çevirdi, tekrar denenmeyecek"); return; }
        int attempt = Rejoin.attempt(bot.playedAt, bot.attempt, System.currentTimeMillis(), stableMs);
        if (attempt >= delays.length) {
            Log.add(bot.name + ": " + attempt + " denemede bağlanılamadı, vazgeçildi");
            Notify.show(bot.name, "Tekrar bağlanmadan vazgeçildi");
            return;
        }
        PLANS.put(bot.name, new Plan(bot.address, System.currentTimeMillis() + delays[attempt] * 1000, attempt + 1));
        Log.add(bot.name + ": " + delays[attempt] + " sn sonra tekrar denenecek (" + (attempt + 1) + "/" + delays.length + ")");
    }

    /** Her tikte: sirasi gelen tek baglantiyi baslatir. */
    static void tick(Minecraft mc) {
        if (PLANS.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now - lastStart < gapMs) return;
        String name = null;
        Plan next = null;
        for (var e : PLANS.entrySet())
            if (e.getValue().due() <= now && (next == null || e.getValue().due() < next.due())) { name = e.getKey(); next = e.getValue(); }
        if (next == null) return;
        PLANS.remove(name);
        // ayni isimle zaten dogrudan oyundaysan baglanmak seni atar
        if (Switcher.direct(mc, name)) return;
        if (next.address() == null) Switcher.connect(mc, name);
        else Switcher.retry(name, next.address(), next.attempt());
    }
}
