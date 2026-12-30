package altmenu;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static altmenu.Codec.*;
import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.world.phys.*;

/** Grafiksiz baglanti: dunya tutulmaz, sadece sohbet, konum ve canli kalma paketleri. */
class Bot extends BotPlay {
    Bot(String name, String address) { super(name, address); }


    /** Saklanan dunyayi oyuna yukler, sonra canli akisi baglar. */
    boolean attach(Proxy.Client c, int epoch) throws IOException {
        synchronized (cache) {
            if (cache.join == null || cache.epoch != epoch) return false;
            if (client != null) client.close();
            c.send(cache.join);
            if (cache.respawn != null) c.send(cache.respawn);
            cache.misc.values().forEach(c::send);
            int batchStart = inId("chunk_batch_start"), batchEnd = inId("chunk_batch_finished");
            int infoRemove = inId("player_info_remove"), posId = inId("player_position");
            if (batchStart < 0 || batchEnd < 0 || posId < 0) return false;
            c.send(packet(batchStart, d -> {}));
            for (Cache.Chunk k : cache.chunks.values()) {
                c.send(Cache.inflate(k.data));
                k.updates.values().forEach(c::send);
            }
            c.send(packet(batchEnd, d -> varInt(d, cache.chunks.size())));
            cache.entities.values().forEach(e -> e.forEach((k, v) -> { if (!k.equals("set_passengers")) c.send(v); }));
            // binici bilgisi, iki varlik da olustuktan sonra
            cache.entities.values().forEach(e -> { byte[] v = e.get("set_passengers"); if (v != null) c.send(v); });
            if (!cache.hidden.isEmpty() && infoRemove >= 0) c.send(packet(infoRemove, d -> {
                varInt(d, cache.hidden.size());
                for (UUID u : cache.hidden) uuid(d, u);
            }));
            synchronized (this) {
                c.send(packet(posId, d -> {
                    varInt(d, 0); d.writeDouble(x); d.writeDouble(y); d.writeDouble(z);
                    d.writeDouble(0); d.writeDouble(0); d.writeDouble(0);
                    d.writeFloat(yaw); d.writeFloat(pitch); d.writeInt(0);
                }));
            }
            // binek bilgisi konumdan sonra tekrar: minderde oturan ayaga kalkmasin
            boolean seated = false;
            for (var e : cache.entities.values()) {
                byte[] v = e.get("set_passengers");
                if (v != null && Cache.rides(v, selfId)) { c.send(v); seated = true; }
            }
            Log.add(name + (seated ? " binek kaydı gönderildi" : " binek kaydı yok"));
            client = c;
            skipBatchAck = true;
            unackedBatches = 0;
            auto.pause();
            return true;
        }
    }

    /** Ilk giris: oyun aktarimi basindan itibaren alsin diye baglanmadan once takilir. */
    void startManual(Proxy.Client c) {
        synchronized (cache) { client = c; }
        start();
    }

    /** Oyunun giris ve ayar paketini oldugu gibi sunucuya iletir. */
    void forward(byte[] raw) throws IOException {
        int id = readVarInt(new DataInputStream(new ByteArrayInputStream(raw)));
        send(id, d -> d.write(raw, idLength(id), raw.length - idLength(id)));
    }

    void detach(Proxy.Client c) {
        synchronized (cache) {
            if (client != c) return;
            client = null;
            manual = false;
            skipBatchAck = false;
            auto.pause();
            // bundan sonra gelen envanter degisiklikleri, saklanacak kopyanin ustune uygulanir
            if (inventory == null) cache.changed.clear();
        }
        if (closed) return;
        // oyundan sen ciktin: otomatik tekrar baglanma
        if (state != PLAY) { drop("sunucu değişimi ya da giriş yarıda kaldı", "", true); return; }
        // oyunun onaylamadan biraktigi chunk gruplarini onayla, yoksa sunucu chunk gondermeyi keser
        int left;
        synchronized (cache) { left = unackedBatches; unackedBatches = 0; }
        try { for (; left > 0; left--) play("chunk_batch_received", d -> d.writeFloat(1f)); }
        catch (IOException e) { Log.error("chunk onayi", e); }
        // tasarruf modu: sunucudan 8 chunk gorus mesafesi iste
        try { play("client_information", d -> { string(d, "tr_tr"); d.writeByte(2); varInt(d, 0); d.writeBoolean(true);
            d.writeByte(8); varInt(d, 1); d.writeBoolean(false); d.writeBoolean(true); varInt(d, 2); }); }
        catch (IOException e) { note("Tasarruf moduna geçilemedi"); Log.error("Tasarruf moduna geçilemedi", e); }
        checkPlayers();
    }

    /** Oyunun ayar paketi (config, id 0) oyun asamasinda sunucuya iletilir. */
    void settings(byte[] raw) throws IOException {
        int id = Codec.packetId(raw);
        if (id < 0) return;
        int off = idLength(id);
        if (off > raw.length) return;
        play("client_information", d -> d.write(raw, off, raw.length - off));
    }

    /** Arkaya alinirken oyundaki envanterin kopyasi; sunucuya bir sey gonderilmez. */
    volatile List<net.minecraft.world.item.ItemStack> inventory;
    /** Kopyanin alindigi dunya; sunucu degistiyse kopya kullanilmaz. */
    volatile int inventoryEpoch;

    /** Kopya yuklendikten sonra, arkadayken gelen envanter degisiklikleri tekrar uygulanir. */
    void replayInventory() {
        synchronized (cache) { if (client != null) cache.changed.values().forEach(client::send); }
    }

    void fromClient(byte[] raw) throws IOException {
        int id = Codec.packetId(raw);
        if (id < 0) return;
        int off = idLength(id);
        if (off > raw.length) return;
        DataInputStream p = new DataInputStream(new ByteArrayInputStream(raw, off, raw.length - off));
        String type = OUT_NAME.getOrDefault(id, "");
        try {
            if (type.equals("resource_pack") && raw.length - off >= 17) {
                p.readLong(); p.readLong();
                Proxy.packResult(name, readVarInt(p));
            }
            switch (type) {
                case "keep_alive", "pong", "accept_teleportation", "player_loaded",
                     "configuration_acknowledged", "chat_session_update", "cookie_response" -> { if (!manual) return; }
                // doku acikken paketi oyun yukler, sonucu da o bildirir
                case "resource_pack" -> { if (!manual && !Settings.textures()) return; }
                case "chunk_batch_received" -> {
                    synchronized (cache) {
                        if (!manual) {
                            if (skipBatchAck) { skipBatchAck = false; return; }
                            if (unackedBatches == 0) return;
                            unackedBatches--;
                        }
                    }
                }
                case "move_player_pos", "move_player_pos_rot" -> {
                    synchronized (this) {
                        x = p.readDouble(); y = p.readDouble(); z = p.readDouble();
                        if (type.endsWith("rot")) { yaw = p.readFloat(); pitch = p.readFloat(); }
                    }
                }
                case "move_player_rot" -> { synchronized (this) { yaw = p.readFloat(); pitch = p.readFloat(); } }
                case "set_carried_item" -> {
                    int slot = p.readShort();
                    int heldId = inId("set_held_slot");
                    if (heldId >= 0) synchronized (cache) { Cache.put(cache.misc, "set_held_slot", packet(heldId, d -> varInt(d, slot))); }
                }
                default -> {}
            }
        } catch (IOException e) {
            Log.error("istemci paketi " + type, e);
        }
        send(id, d -> d.write(raw, off, raw.length - off));
    }

    /** detail: ceviri anahtarlarini da iceren ham sebep; wasPlaying: kopunca karakterde sen vardin. */
    void drop(String why, String detail, boolean wasPlaying) {
        if (closed) return;
        reason = why;
        note("Bağlantı koptu: " + why);
        Log.add(name + " sunucudan koptu: " + why);
        Notify.show(name + " düştü", why);
        disconnect();
        Auto.dropped(this, detail + " " + why, wasPlaying);
    }

    static String explain(Exception e) {
        if (e instanceof EOFException) return "sunucu bağlantıyı kapattı";
        if (e instanceof SocketTimeoutException) return "sunucudan 30 saniye veri gelmedi";
        if (e instanceof ConnectException) return "sunucuya ulaşılamadı";
        if (e instanceof UnknownHostException || e instanceof NoSuchElementException) return "sunucu adresi bulunamadı";
        if (e.getClass() == IOException.class || e instanceof Kicked) return e.getMessage();
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }

    @Override public void run() {
        try {
            note("Bağlanıyor...");
            ResolvedServerAddress r = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(address)).orElseThrow();
            socket = new Socket();
            socket.connect(r.asInetSocketAddress(), 10000);
            socket.setSoTimeout(30000);
            socket.setTcpNoDelay(true);
            if (closed) { socket.close(); return; }
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            out = socket.getOutputStream();
            send(0, d -> { varInt(d, net.minecraft.SharedConstants.getProtocolVersion()); string(d, r.getHostName()); d.writeShort(r.getPort()); varInt(d, 2); });
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
            send(0, d -> { string(d, name); uuid(d, id); });
            while (!closed) read();
        } catch (Exception e) {
            if (!closed) Log.error("bağlantı " + name + " aşama " + state, e);
            if (!closed) drop(explain(e), e instanceof Kicked k ? k.detail : "", attached());
        }
        disconnect();
        Proxy.Client c;
        synchronized (cache) { c = client; }
        if (c != null) c.fail("Sunucu bağlantısı: " + reason);
        synchronized (cache) { cache.clear(); }
    }

    int disconnectId() { return inId("disconnect"); }

    void read() throws IOException {
        byte[] data = Frames.read(in);
        stats.in(data.length);
        byte[] raw = Frames.decode(data, threshold);
        DataInputStream p;
        p = new DataInputStream(new ByteArrayInputStream(raw));
        int id = readVarInt(p);
        if (state == LOGIN) {
            if (id == 2) synchronized (cache) { cache.loginOk = raw; cache.config.clear(); }
            if (id == 2) toGame(raw);
            login(id, p);
        } else if (state == CONFIG) {
            delivered = false;
            String ctype = CONFIG_IN.getOrDefault(id, "");
            if (id == configPush || id == configPop) keepPack(id == configPush, raw);
            else if (!CONFIG_SKIP_CACHE.contains(ctype) && id != configCookie && id != configTransfer) synchronized (cache) { cache.addConfig(raw); }
            if (id != configTransfer && (Settings.textures() || (id != configPush && id != configPop))) toGame(raw);
            config(id, p);
        } else {
            String type = IN.getOrDefault(id, "");
            synchronized (cache) {
                if (type.equals("start_configuration")) {
                    auto.reset(); entities.clear();
                    cache.config.clear(); cache.join = null; cache.epoch++; spawned = false;
                    // bagliysan kopma yok: yeni sunucunun ayarlarini oyun kendisi cevaplar
                    if (client != null) manual = true;
                }
                if (type.equals("resource_pack_push") || type.equals("resource_pack_pop")) keepPack(type.endsWith("push"), raw);
                // kayit hatasi baglantiyi koparmasin
                try { cache.record(type, raw); } catch (Exception e) { Log.error("dünya kaydı " + type, e); }
                boolean hidden = type.equals("transfer") || (!Settings.textures() && type.startsWith("resource_pack_"));
                delivered = !hidden && client != null && (manual || !type.equals("bundle_delimiter"));
                if (delivered) {
                    client.send(raw);
                    if (type.equals("chunk_batch_finished")) unackedBatches++;
                }
            }
            try { play(type, p); }
            catch (Kicked k) { throw k; }
            catch (IOException e) {
                if (type.equals("transfer")) throw e;
                Log.error("paket isleme " + type, e);
            }
            checkPlayers();
            runCommands();
            hourly();
            // gecikme olcumu: cevap oyuna gitmesin diye sadece arkadayken
            if (state == PLAY && !manual && !attached() && stats.pingDue())
                play("ping_request", d -> d.writeLong(System.currentTimeMillis()));
        }
    }
}
