package altmenu;

import java.io.*;
import java.net.*;
import java.util.*;
import static altmenu.Codec.*;
import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.world.phys.*;

/** Giris ve ayar asamasi, kaynak paketleri. */
class BotLogin extends BotBase {
    BotLogin(String name, String address) { super(name, address); }

    /** Sunucunun atma mesaji. */
    static class Kicked extends IOException {
        final String detail;
        Kicked(String text, String detail) { super(text); this.detail = detail; }
    }

    static Kicked kicked(Object reason) { return new Kicked(text(reason), String.valueOf(reason)); }

    static Kicked readKick(DataInputStream p) {
        try {
            return kicked(nbt(p, p.readByte()));
        } catch (IOException e) {
            return new Kicked("Sunucu bağlantıyı kesti", e.getMessage() == null ? "" : e.getMessage());
        }
    }

    void toGame(byte[] raw) {
        synchronized (cache) { if (manual && client != null) client.send(raw); }
    }

    void login(int id, DataInputStream p) throws IOException {
        switch (id) {
            case 0 -> throw new IOException(string(p));
            case 1 -> throw new IOException("Sunucu premium hesap istiyor");
            case 2 -> {
                if (manual) { state = CONFIG; return; }
                send(3, d -> {});
                state = CONFIG;
                note("Aşama: giriş kabul edildi, ayarlar alınıyor");
                sendConfig("client_information", 0, d -> { string(d, "tr_tr"); d.writeByte(2); varInt(d, 0); d.writeBoolean(true);
                    d.writeByte(8); varInt(d, 1); d.writeBoolean(false); d.writeBoolean(true); varInt(d, 2); });
                sendConfig("custom_payload", 2, d -> { string(d, "minecraft:brand"); string(d, "fabric"); });
            }
            case 3 -> threshold = readVarInt(p);
            case 4 -> { int q = readVarInt(p); send(2, d -> { varInt(d, q); d.writeBoolean(false); }); }
            case 5 -> cookie(4, p);
            default -> {}
        }
    }

    void config(int id, DataInputStream p) throws IOException {
        String type = CONFIG_IN.getOrDefault(id, "");
        switch (type) {
            case "cookie_request" -> cookie(configOutId("cookie_response", 1), p);
            case "transfer" -> throw transfer(p);
            case "disconnect" -> throw readKick(p);
            case "finish_configuration" -> { sendConfig("finish_configuration", 3, d -> {}); state = PLAY; note("Aşama: dünyaya geçiliyor"); }
            case "show_dialog" -> note("Sunucu bir iletişim penceresi açtı (panelde gösterilemiyor; gerekirse doğrudan oyuna girip onayla)");
            case "keep_alive" -> { long k = p.readLong(); sendConfig("keep_alive", 4, d -> d.writeLong(k)); }
            case "ping" -> { int k = p.readInt(); sendConfig("pong", 5, d -> d.writeInt(k)); }
            case "resource_pack_push" -> pack(configOutId("resource_pack", 6), p);
            case "select_known_packs" -> sendConfig("select_known_packs", 7, d -> varInt(d, 0));
            case "code_of_conduct" -> sendConfig("accept_code_of_conduct", 9, d -> {});
            default -> {
                if (id == configCookie) cookie(configOutId("cookie_response", 1), p);
                else if (id == configTransfer) throw transfer(p);
            }
        }
    }

    /** Cerez istegine "yok" cevabi; cevapsiz kalirsa sunucu girisi bekletir. */
    void cookie(int packet, DataInputStream p) throws IOException {
        if (packet < 0) return;
        String key = string(p);
        send(packet, d -> { string(d, key); d.writeBoolean(false); });
    }

    static IOException transfer(DataInputStream p) throws IOException {
        return new IOException("Sunucu başka adrese aktarmak istedi: " + string(p) + ":" + readVarInt(p));
    }

    void keepPack(boolean push, byte[] raw) throws IOException {
        DataInputStream p = new DataInputStream(new ByteArrayInputStream(raw));
        int id = readVarInt(p);
        synchronized (cache) {
            if (push) {
                byte[] body = Arrays.copyOfRange(raw, idLength(id), raw.length);
                UUID u = new UUID(p.readLong(), p.readLong());
                cache.putPack(u, body);
                String url = string(p), hash = string(p);
                boolean required = p.readBoolean();
                String host = url.replaceFirst("^\\w+://([^/?]+).*", "$1");
                Log.add(name + " paket isteği: " + host + (url.contains("?") ? " (parametreli adres)" : "")
                    + (hash.isEmpty() ? " hash yok" : " hash var") + (required ? " zorunlu" : ""));
            } else if (p.readBoolean()) cache.packs.remove(new UUID(p.readLong(), p.readLong()));
            else cache.packs.clear();
        }
    }

    /** Saklanan paketleri ayar asamasindaki oyuna gonderir, beklenen UUID'leri dondurur. */
    Set<UUID> sendPacks(Proxy.Client c) throws IOException {
        synchronized (cache) {
            for (byte[] body : cache.packs.values()) c.send(packet(configPush, d -> d.write(body)));
            return new HashSet<>(cache.packs.keySet());
        }
    }

    void pack(int packet, DataInputStream p) throws IOException {
        UUID u = new UUID(p.readLong(), p.readLong());
        force = !Settings.textures(); // oyuna iletilmeyen istegi elle giriste de biz cevaplariz
        // Paketi oyun yuklemeyecekse sunucuya kabul (3), indirildi (4), yuklendi (0) sirasiyla bildirilir
        try {
            for (int result : new int[]{3, 4, 0}) send(packet, d -> { uuid(d, u); varInt(d, result); });
            Log.add(name + " kaynak paketi indirilmeden \"yüklendi\" bildirildi");
        }
        finally { force = false; }
    }
}
