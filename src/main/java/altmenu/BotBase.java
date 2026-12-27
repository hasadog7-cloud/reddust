package altmenu;

import java.io.*;
import java.net.*;
import java.util.*;
import static altmenu.Codec.*;
import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.world.phys.*;
import net.minecraft.network.protocol.game.GameProtocols;

/** Ortak durum, paket yazma ve durum sorgulari. */
class BotBase extends Thread {
    static final Map<String, Bot> ALL = new java.util.concurrent.ConcurrentHashMap<>();
    static final int LOGIN = 0, CONFIG = 1, PLAY = 2;
    // Play ve Configuration paket numaralari oyunun kendisinden okunur
    static final Map<Integer, String> IN = new HashMap<>();
    static final Map<String, Integer> OUT = new HashMap<>();
    static final Map<Integer, String> OUT_NAME = new HashMap<>();
    static final Map<Integer, String> CONFIG_IN = new HashMap<>();
    static final Map<String, Integer> CONFIG_OUT = new HashMap<>();
    static int playerType = -1;
    static int configPush = 9, configPop = 8, configCookie = 0, configTransfer = 12;
    static final Set<String> CONFIG_SKIP_CACHE = Set.of(
        "disconnect", "finish_configuration", "keep_alive", "ping",
        "reset_chat", "select_known_packs", "show_dialog", "code_of_conduct",
        "cookie_request", "transfer", "resource_pack_push", "resource_pack_pop"
    );
    static {
        net.minecraft.network.protocol.configuration.ConfigurationProtocols.CLIENTBOUND_TEMPLATE.details().listPackets((type, id) -> {
            String path = type.id().getPath();
            CONFIG_IN.put(id, path);
            if (path.equals("resource_pack_push")) configPush = id;
            if (path.equals("resource_pack_pop")) configPop = id;
            if (path.equals("cookie_request")) configCookie = id;
            if (path.equals("transfer")) configTransfer = id;
        });
        net.minecraft.network.protocol.configuration.ConfigurationProtocols.SERVERBOUND_TEMPLATE.details().listPackets((type, id) ->
            CONFIG_OUT.put(type.id().getPath(), id));
        GameProtocols.CLIENTBOUND_TEMPLATE.details().listPackets((type, id) -> { if (type.id().getPath().equals("block_update")) Cache.blockUpdateId = id; });
        for (var t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE)
            if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath().equals("player"))
                playerType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getId(t);
        GameProtocols.CLIENTBOUND_TEMPLATE.details().listPackets((type, id) -> IN.put(id, type.id().getPath()));
        GameProtocols.SERVERBOUND_TEMPLATE.details().listPackets((type, id) -> {
            String path = type.id().getPath();
            OUT.put(path, id);
            OUT_NAME.put(id, path);
        });
    }

    final String name, address;
    final Cache cache = new Cache();
    Proxy.Client client;
    volatile String reason = "bilinmiyor";
    final Map<String, Integer> inIds = new HashMap<>();
    final Notes log = new Notes(200);
    Socket socket;
    DataInputStream in;
    OutputStream out;
    volatile int state = LOGIN;
    volatile int threshold = -1;
    final Object writeLock = new Object();
    volatile boolean force;
    /** Ilk giris: paketleri oyun cevaplar, biz sadece aktarip kaydederiz. */
    volatile boolean manual;
    /** Okunan son oyun paketi oyuna iletildiyse cevabini oyun verir. Sadece bot is parcacigi kullanir. */
    boolean delivered;
    /** Oyuna iletilip henuz onaylanmamis chunk gruplari (cache kilidiyle). */
    int unackedBatches;
    /** Gecisteki kopya chunk grubunun onayi sunucuya gitmemeli (cache kilidiyle). */
    boolean skipBatchAck;
    double x, y, z;
    volatile String world = "?";
    volatile boolean spawned;
    float yaw, pitch;
    volatile float health = -1;
    volatile int food = -1;
    int selfId = -1;
    final Nearby nearby = new Nearby(), entities = new Nearby(true);
    final AutoClick auto = new AutoClick();
    final Stats stats = new Stats();
    volatile boolean closed;
    /** Son cikis zamani, panelde gosterilir. */
    volatile String closedAt = "";
    /** Dunyaya ilk giris zamani (0: girilemedi) ve kacinci tekrar denemesi oldugu. */
    volatile long playedAt;
    int attempt;
    final long created = System.currentTimeMillis();

    boolean ready() { synchronized (cache) { return cache.loginOk != null && cache.join != null && spawned; } }
    boolean attached() { synchronized (cache) { return client != null; } }

    int epoch() { synchronized (cache) { return cache.epoch; } }

    static int idLength(int id) { return varIntLength(id); }

    static byte[] packet(int id, Body body) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(raw);
        varInt(d, id);
        body.write(d);
        return raw.toByteArray();
    }

    boolean online() { return !closed; }
    /** 0 kapali, 1 bekliyor, 2 oyunda */
    int status() { return closed ? 0 : state == PLAY && spawned ? 2 : 1; }
    String world() { return world.replace("minecraft:", ""); }
    synchronized String pos() { return spawned ? String.format("X %.0f  Y %.0f  Z %.0f", x, y, z) : "konum yok"; }
    void note(String s) { log.add(s); }
    List<String> last(int n) { return log.last(n); }

    void disconnect() {
        if (!closed) closedAt = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm"));
        closed = true;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
    }

    int inId(String type) { return inIds.getOrDefault(type, -1); }
    int outId(String type) { return OUT.getOrDefault(type, -1); }
    int configOutId(String type, int fallback) { return CONFIG_OUT.getOrDefault(type, fallback); }
    void sendConfig(String type, int fallback, Body body) throws IOException {
        int id = configOutId(type, fallback);
        if (id >= 0) send(id, body);
    }

    interface Body { void write(DataOutputStream d) throws IOException; }

    void play(String type, Body body) throws IOException {
        Integer id = OUT.get(type);
        if (id != null) send(id, body);
    }

    void send(int id, Body body) throws IOException {
        synchronized (writeLock) { write(id, body); }
    }

    void write(int id, Body body) throws IOException {
        // elle giriste otomatik cevap yok: cevabi oyun (sen) verir
        if (manual && !force && state != LOGIN && Thread.currentThread() == this) return;
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(raw);
        varInt(d, id);
        body.write(d);
        byte[] frame = Frames.encode(raw.toByteArray(), threshold);
        out.write(frame);
        out.flush();
        stats.out(frame.length);
    }
    BotBase(String name, String address) {
        this.name = name; this.address = address; setDaemon(true);
        IN.forEach((id, n) -> inIds.put(n, id));
    }
}
