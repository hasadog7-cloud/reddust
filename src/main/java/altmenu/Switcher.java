package altmenu;

import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** Karakteri arkada baglama ve oyunu ona gecirme. */
final class Switcher {
    private Switcher() {}
    private static final Path SAVED = FabricLoader.getInstance().getConfigDir().resolve("altmenu-adres.txt");

    static String saved() {
        try { return Files.readString(SAVED).trim(); } catch (Exception e) { return null; }
    }

    static void remember(String target) {
        Panel.address = target;
        try { AtomicFiles.writeString(SAVED, target); } catch (Exception e) { Log.error("Switcher", e); }
    }

    /** Dogrulamayi kapatmaya onay verilen dunya ve onay bekleyen karakterler. */
    private static Object lanAllowed;
    private static net.minecraft.client.server.IntegratedServer lanServer;
    private static boolean lanOriginalAuthentication;
    private static boolean lanAuthenticationChanged;
    private static final java.util.Set<String> lanWaiting = new java.util.LinkedHashSet<>();

    /** Restore the original LAN authentication setting after the world/server is closed. */
    private static void restoreLanAuth(Minecraft mc) {
        if (!lanAuthenticationChanged) return;
        var current = mc.getSingleplayerServer();
        if (current == lanServer && current != null && current.isPublished()) return;
        try { if (lanServer != null) lanServer.setUsesAuthentication(lanOriginalAuthentication); }
        catch (RuntimeException e) { Log.error("LAN doğrulaması geri yüklenemedi", e); }
        lanAuthenticationChanged = false;
        lanAllowed = null;
        lanServer = null;
    }

    private static void askLan(Minecraft mc, Object world, String name) {
        lanWaiting.add(name);
        mc.gui.setScreen(new ConfirmScreen(yes -> {
            var names = java.util.List.copyOf(lanWaiting);
            lanWaiting.clear();
            if (yes) { lanAllowed = world; names.forEach(Auto::queue); }
            mc.gui.setScreen(new Overview(null));
        }, Component.literal("LAN güvenlik uyarısı"), Component.literal(
            "Botların girmesi için hesap doğrulaması kapatılacak. Aynı ağdaki herkes istediği isimle (seninkiyle de) girebilir. Devam edilsin mi?")));
    }

    /** Oyuna girmeden arkada baglar. */
    static void connect(Minecraft mc, String name) {
        Auto.cancel(name);
        Bot old = Bot.ALL.get(name);
        if (old != null && old.online()) return;
        String target, why = "Sunucu adresi boş";
        var world = mc.getSingleplayerServer();
        if (world != null) {
            why = "Önce dünyayı LAN'a aç";
            if (world.isPublished()) {
                if (world.usesAuthentication() && lanAllowed != world) { askLan(mc, world, name); return; }
                if (!lanAuthenticationChanged || lanServer != world) {
                    lanServer = world;
                    lanOriginalAuthentication = world.usesAuthentication();
                    lanAuthenticationChanged = true;
                }
                world.setUsesAuthentication(false); // Yalnizca onaylanan yerel bot baglantisi icin
                target = "127.0.0.1:" + world.getPort();
            } else target = null;
        } else target = Panel.address != null ? Panel.address : saved();
        if (target == null || target.isEmpty()) {
            Bot bot = new Bot(name, "");
            Bot.ALL.put(name, bot);
            bot.reason = why;
            bot.disconnect();
            return;
        }
        if (!target.startsWith("127.0.0.1")) remember(target);
        start(name, target, 0);
    }

    /** Otomatik tekrar deneme: ayni adres, kayitli adres degismez. */
    static void retry(String name, String address, int attempt) {
        Bot old = Bot.ALL.get(name);
        if (old == null || !old.online()) start(name, address, attempt);
    }

    private static void start(String name, String target, int attempt) {
        Memory.check();
        Bot bot = new Bot(name, target);
        bot.attempt = attempt;
        Bot.ALL.put(name, bot);
        Auto.started();
        bot.start();
    }

    /** Oyun bu isimle aracisiz, dogrudan mi bagli? */
    static boolean direct(Minecraft mc, String name) {
        boolean proxied = Bot.ALL.values().stream().anyMatch(b -> b.online() && b.attached());
        return !proxied && mc.level != null && name.equals(mc.getUser().getName());
    }

    /** Katilacak ve kapali butun karakterleri sirayla baglar. */
    static void connectAll(Minecraft mc) {
        for (String name : AltMenu.ordered(AltMenu.joining)) {
            Bot bot = Bot.ALL.get(name);
            if ((bot == null || !bot.online()) && !direct(mc, name)) Auto.queue(name);
        }
    }

    /** Oyun araciya hic baglanmadiysa (ekran iptal edildi) karakter "Bekliyor"da kalmasin. */
    private static void expire() {
        for (Bot b : Bot.ALL.values())
            if (b.manual && b.online() && b.getState() == Thread.State.NEW && System.currentTimeMillis() - b.created > 20000) {
                b.reason = "Geçiş tamamlanmadı";
                b.disconnect();
            }
    }

    private static String pending, applyTo;
    private static int waited, still, loaded;
    private static double lx, ly, lz;

    /** Gecis icin sabit durman bekleniyor mu? */
    static boolean switching() { return pending != null; }

    /** Oyundaysan once menuyu kapatir, binekten iner ve sabit durmani bekler. */
    static void go(Minecraft mc, String name) {
        Bot bot = Bot.ALL.get(name);
        if (bot != null && bot.online() && bot.attached()) return;
        if (mc.player == null) { change(mc, name); return; }
        pending = name; waited = still = 0;
        mc.player.closeContainer();
    }

    static void tick(Minecraft mc) {
        // hata oyunu cokertmesin, kayda dussun
        try { step(mc); }
        catch (Exception e) { Log.error("geçiş adımı", e); pending = applyTo = null; }
    }

    private static void step(Minecraft mc) {
        restoreLanAuth(mc);
        restore(mc);
        keep(mc);
        Auto.tick(mc);
        expire();
        if (pending == null) return;
        var player = mc.player;
        if (player == null) { pending = null; return; }
        var sneak = mc.options.keyShift;
        boolean riding = player.isPassenger();
        if (riding && waited % 10 == 0) sneak.setDown(true);
        else if (waited % 10 == 4) release(mc);
        boolean same = Math.abs(player.getX() - lx) + Math.abs(player.getY() - ly) + Math.abs(player.getZ() - lz) < 0.003;
        lx = player.getX(); ly = player.getY(); lz = player.getZ();
        still = same && !riding ? still + 1 : 0;
        waited++;
        if (still >= 10) {
            release(mc);
            String name = pending;
            pending = null;
            change(mc, name);
        } else if (waited >= 60) {
            release(mc);
            pending = null;
            Log.add("Geçiş iptal: " + (riding ? "binekten inilemedi" : "karakter sabit durmadı") + " (" + player.blockPosition() + ")");
            Notify.show("Geçiş iptal", "Lütfen sabit dur, sonra tekrar dene");
        }
    }

    private static void release(Minecraft mc) {
        var sneak = mc.options.keyShift;
        sneak.setDown(false);
        if (sneak.isDown()) sneak.setDown(true); // "egilmeyi degistir" ayari aciksa
    }

    /** Gecilen karakterin envanter kopyasini dunya yuklendikten sonra geri koyar. */
    private static void restore(Minecraft mc) {
        if (applyTo == null) return;
        Bot bot = Bot.ALL.get(applyTo);
        if (bot == null || !bot.online()) { applyTo = null; return; }
        if (!bot.attached() || mc.player == null) { loaded = 0; return; }
        if (++loaded < 20) return;
        var copy = bot.inventory;
        if (copy != null && bot.inventoryEpoch == bot.epoch()) {
            var inv = mc.player.getInventory();
            for (int i = 0; i < Math.min(copy.size(), inv.getContainerSize()); i++) inv.setItem(i, copy.get(i).copy());
            bot.replayInventory();
        }
        bot.inventory = null;
        applyTo = null;
    }

    private static Bot held;
    private static net.minecraft.world.entity.player.Inventory heldInventory;
    private static int heldEpoch;

    /** Oyundaki karakterin envanterini izler; oyundan nasil cikilirsa ciksin kopyasi kalir. */
    private static void keep(Minecraft mc) {
        // araci baglantiyi birakti: son hali sakla
        if (held != null && !held.attached()) {
            if (held.online()) {
                var copy = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
                for (int i = 0; i < heldInventory.getContainerSize(); i++) copy.add(heldInventory.getItem(i).copy());
                held.inventoryEpoch = heldEpoch;
                held.inventory = copy;
            }
            held = null;
            heldInventory = null;
        }
        if (mc.player == null) return;
        for (Bot b : Bot.ALL.values()) {
            // envanteri henuz geri yuklenmemis karakterin kopyasinin ustune yazma
            if (!b.online() || !b.attached() || b.name.equals(applyTo)) continue;
            held = b;
            heldInventory = mc.player.getInventory();
            heldEpoch = b.epoch();
        }
    }

    private static void change(Minecraft mc, String name) {
        Bot bot = Bot.ALL.get(name);
        boolean online = bot != null && bot.online();
        if (online && bot.attached()) return;
        Auto.cancel(name);
        String target = online ? bot.address : Panel.address != null ? Panel.address : saved();
        if (target == null || target.isEmpty()) { Notify.show("AltMenu", "Önce sunucu adresini yaz"); return; }
        if (!online) remember(target);
        applyTo = name; loaded = 0;
        // once oyunun kendi baglantisi kapanir: ayni isimle iki giris ust uste binmesin
        if (mc.level != null) mc.disconnectFromWorld(Component.literal("Geçiş"));
        if (!online || (bot.manual && !bot.isAlive())) {
            Memory.check();
            bot = new Bot(name, target);
            bot.manual = true; // araci, oyun baglaninca baslatir
            Bot.ALL.put(name, bot);
        }
        Log.add("Geçiş: " + name + " -> " + bot.address);
        try {
            String local = "127.0.0.1:" + Proxy.port();
            Proxy.open(bot);
            ServerData data = new ServerData(name, local, ServerData.Type.OTHER);
            if (Settings.textures()) data.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
            ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc,
                ServerAddress.parseString(local), data, false, null);
        } catch (Exception e) {
            Log.error("geçiş " + name, e);
            if (bot.getState() == Thread.State.NEW) { bot.reason = "Geçiş başlatılamadı"; bot.disconnect(); }
        }
    }

    static void disconnectAll() {
        Auto.cancelAll();
        for (Bot b : Bot.ALL.values()) if (b.online()) { b.reason = "Kesildi"; b.disconnect(); }
        Log.add("Hepsi çıkarıldı");
    }
}
